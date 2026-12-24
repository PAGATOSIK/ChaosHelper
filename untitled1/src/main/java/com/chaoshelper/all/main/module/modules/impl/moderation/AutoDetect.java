package com.chaoshelper.all.main.module.modules.impl.moderation;

import com.chaoshelper.all.main.module.modules.Category;
import com.chaoshelper.all.main.module.modules.Module;
import com.chaoshelper.all.main.module.settings.impl.checkbox.CheckBox;
import com.chaoshelper.all.main.module.settings.impl.slider.SliderSetting;
import com.chaoshelper.api.configs.Configs;
import com.chaoshelper.api.events.list.EventGameTick;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * AutoDetect — cheat detection with 25 numeric types, all feeding one strike
 * counter per player. A ban is issued only when strikes reach the threshold
 * AND the player has at least one report (optional gate).
 *
 * Groups:
 *  1-6   packet/desync analysis (ping-limited)
 *  7-18  kinematic movement analysis (speed/fly/water/phase/vehicle)
 *  19-22 combat analysis (reach, no-swing, multi-aura, fast attacks)
 *  23-25 physics edge cases (velocity ignore, jump spam, air speed)
 */
public class AutoDetect extends Module {
    public static final AutoDetect INSTANCE = new AutoDetect();

    /** Numeric detection types — printed to chat on enable / via button. */
    public enum DetectType {
        PACKET_DESYNC(1, "Пакетный десинк"),
        POSITION_SYNC(2, "Позиционный синк"),
        IMPOSSIBLE_DELTA(3, "Невозможная дельта пакета"),
        Y_DESYNC(4, "Вертикальный десинк"),
        TELEPORT_NO_SYNC(5, "Телепорт без синхронизации"),
        PACKET_FLOOD(6, "Флуд пакетами движения"),
        SPEED(7, "Скорость"),
        ICE_SPEED(8, "Скорость на льду"),
        WATER_SPEED(9, "Скорость в воде"),
        ELYTRA_SPEED(10, "Скорость на элитре"),
        ELYTRA_NO_ITEM(11, "Элитра без предмета"),
        AIR_JUMP(12, "Прыжок в воздухе"),
        HOVER_FLY(13, "Зависание в воздухе"),
        FLY(14, "Полёт"),
        AIR_WALK(15, "Воздушная ходьба"),
        WATER_WALK(16, "Хождение по воде"),
        PHASE(17, "Фаза"),
        VEHICLE_SPEED(18, "Скорость в транспорте"),
        REACH(19, "Reach"),
        NO_SWING_DAMAGE(20, "Урон без взмаха"),
        MULTI_AURA(21, "Мульти-аура"),
        FAST_ATTACK(22, "Быстрые удары"),
        VELOCITY_IGNORED(23, "Игнор отбрасывания"),
        JUMP_SPAM(24, "Спам прыжков"),
        AIR_SPEED(25, "Скорость в воздухе");

        public final int id;
        public final String label;

        DetectType(int id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    // legit envelopes, blocks per tick
    private static final double CAP_WALK_FLOOR = 0.24;
    private static final double CAP_ELYTRA = 2.6;
    private static final double CAP_VEHICLE = 1.6;
    private static final double CAP_REACH = 4.0;
    private static final double MAX_PKT_DELTA = 1.5;   // blocks per single packet — impossible legit
    private static final double MAX_PKT_SPEED = 30.0;  // blocks/sec implied by packet delta
    private static final int SWING_WINDOW_TICKS = 10;
    private static final int MULTI_AURA_LIMIT = 5;

    private final CheckBox packetCheck;
    private final CheckBox moveCheck;
    private final CheckBox reachCheck;
    private final CheckBox onlyWithReport;
    private final SliderSetting strikeLimit;
    private final SliderSetting maxPing;
    private final SliderSetting speedTolerance;

    private final Map<UUID, Track> tracks = new HashMap<>();
    /** entityId -> {sumDx, sumDy, sumDz, packetCount, maxHorizDelta} per tick. */
    private final Map<Integer, double[]> packetDeltas = new HashMap<>();
    private final Set<Integer> positionSyncs = new HashSet<>();
    private final Set<UUID> banned = new HashSet<>();
    /** entityId -> client tick of last swing animation. */
    private final Map<Integer, Integer> lastSwingTick = new HashMap<>();
    /** entityId -> {lastTick, fastStreak} for fast-attack detection. */
    private final Map<Integer, int[]> swingStats = new HashMap<>();
    /** attackerId -> damage events this tick (multi-aura). */
    private final Map<Integer, Integer> damageThisTick = new HashMap<>();
    /** entityId -> {tick, vx, vy, vz} expected velocity from velocity packets. */
    private final Map<Integer, double[]> expectedVelocity = new HashMap<>();
    private int tickCounter;

    private AutoDetect() {
        super("AutoDetect", Category.MODERATION, "Автодетект читов");

        packetCheck = checkbox("Пакетная проверка", true)
                .onChanged(v -> { if (!v) clearPacketState(); });
        moveCheck = checkbox("Анализ движения", true);
        reachCheck = checkbox("Проверка рича", true);
        onlyWithReport = checkbox("Только с жалобой", true);
        strikeLimit = slider("Порог нарушений", 300f, 50f, 1000f);
        maxPing = slider("Макс. пинг", 100f, 20f, 500f);
        speedTolerance = slider("Запас ×", 1.15f, 0.5f, 3.0f);
        button("Типы детектов", this::printDetectTypes);
    }

    private void printDetectTypes() {
        try {
            mc.inGameHud.getChatHud().addMessage(Text.literal("[AutoDetect] Типы детектов:"));
            for (DetectType t : DetectType.values()) {
                mc.inGameHud.getChatHud().addMessage(Text.literal("  " + t.id + " — " + t.label));
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onEnable() {
        printDetectTypes();
    }

    // ---------- packet hooks (called from mixin) ----------

    public static void onEntityMovePacket(int entityId, double dx, double dy, double dz) {
        if (INSTANCE == null || !INSTANCE.isEnabled() || !INSTANCE.packetCheck.get()) return;
        double[] d = INSTANCE.packetDeltas.computeIfAbsent(entityId, k -> new double[5]);
        d[0] += dx;
        d[1] += dy;
        d[2] += dz;
        d[3] += 1;
        d[4] = Math.max(d[4], Math.sqrt(dx * dx + dz * dz));
    }

    public static void onEntityPositionSync(int entityId) {
        if (INSTANCE == null || !INSTANCE.isEnabled()) return;
        INSTANCE.positionSyncs.add(entityId);
    }

    public static void onEntityVelocity(int entityId, double vx, double vy, double vz) {
        if (INSTANCE == null || !INSTANCE.isEnabled() || !INSTANCE.moveCheck.get()) return;
        INSTANCE.expectedVelocity.put(entityId, new double[]{INSTANCE.tickCounter, vx, vy, vz});
    }

    public static void onEntitySwing(int entityId) {
        if (INSTANCE == null || !INSTANCE.isEnabled()) return;
        INSTANCE.lastSwingTick.put(entityId, INSTANCE.tickCounter);
        INSTANCE.trackSwing(entityId);
    }

    public static void onEntityDamage(int victimId, int directId, int causeId) {
        if (INSTANCE == null || !INSTANCE.isEnabled() || !INSTANCE.reachCheck.get()) return;
        // direct damage dealer first — arrows/projectiles resolve to the projectile,
        // so melee hits are the only ones where directId is the player
        int attackerId = directId >= 0 ? directId : causeId;
        INSTANCE.checkCombat(victimId, attackerId);
    }

    // ---------- tick ----------

    public void onEvent(EventGameTick event) {
        if (mc.player == null || mc.world == null) {
            tracks.clear();
            packetDeltas.clear();
            positionSyncs.clear();
            banned.clear();
            lastSwingTick.clear();
            swingStats.clear();
            damageThisTick.clear();
            expectedVelocity.clear();
            return;
        }
        tick();
    }

    private void tick() {
        tickCounter++;
        damageThisTick.clear();
        Set<UUID> seen = new HashSet<>();
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || p.isSpectator() || !p.isAlive()) continue;
            UUID id = p.getUuid();
            seen.add(id);
            Track t = tracks.computeIfAbsent(id, k -> new Track());
            t.name = p.getName().getString();
            t.update(p, this);
        }
        Iterator<Map.Entry<UUID, Track>> it = tracks.entrySet().iterator();
        while (it.hasNext()) {
            if (!seen.contains(it.next().getKey())) it.remove();
        }
        packetDeltas.clear();
        positionSyncs.clear();
        // expire old velocity expectations
        expectedVelocity.values().removeIf(v -> tickCounter - (int) v[0] > 5);
        lastSwingTick.entrySet().removeIf(e -> tickCounter - e.getValue() > 60);
        swingStats.entrySet().removeIf(e -> tickCounter - e.getValue()[0] > 60);
    }

    private void clearPacketState() {
        packetDeltas.clear();
        positionSyncs.clear();
    }

    private int pingOf(AbstractClientPlayerEntity p) {
        if (mc.getNetworkHandler() == null) return -1;
        var entry = mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
        return entry != null ? entry.getLatency() : -1;
    }

    private int reportCount(String name) {
        for (Map.Entry<String, Integer> e : Configs.reportCounts.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(name)) {
                return e.getValue() == null ? 0 : e.getValue();
            }
        }
        return 0;
    }

    private void addStrike(Track t, DetectType type) {
        t.strikes++;
        t.lastType = type;
        t.lastStrikeAt = System.currentTimeMillis();
        if (t.strikes < strikeLimit.getInt() || banned.contains(t.uuid)) return;
        // gate: with "Только с жалобой" enabled the ban waits until a report exists
        if (canBan(t)) {
            banned.add(t.uuid);
            ban(t, type);
        }
    }

    private boolean canBan(Track t) {
        return !onlyWithReport.get() || reportCount(t.name) >= 1;
    }

    private void ban(Track t, DetectType type) {
        String reason = "2.2";
        AutoBan.enqueueModeration("/ban " + t.name + " 3часа " + reason, "ban", t.name, false, false);
        try {
            mc.inGameHud.getChatHud().addMessage(Text.literal(
                    "[AutoDetect] " + t.name + " забанен (тип " + type.id + " — " + type.label
                            + "), нарушений: " + t.strikes));
        } catch (Throwable ignored) {
        }
    }

    // ---------- combat checks ----------

    private void trackSwing(int entityId) {
        int[] st = swingStats.computeIfAbsent(entityId, k -> new int[]{tickCounter, 0});
        int interval = tickCounter - st[0];
        if (interval > 0 && interval < 3) st[1]++; else st[1] = Math.max(0, st[1] - 1);
        st[0] = tickCounter;
        if (st[1] >= 5) {
            var e = mc.world != null ? mc.world.getEntityById(entityId) : null;
            if (e instanceof AbstractClientPlayerEntity p && p != mc.player) {
                Track t = tracks.get(p.getUuid());
                if (t != null) addStrike(t, DetectType.FAST_ATTACK);
            }
            st[1] = 0;
        }
    }

    private void checkCombat(int victimId, int attackerId) {
        if (mc.world == null || attackerId < 0) return;
        var attacker = mc.world.getEntityById(attackerId);
        var victim = mc.world.getEntityById(victimId);
        if (!(attacker instanceof AbstractClientPlayerEntity ap) || ap == mc.player) return;
        if (victim == null || !victim.isAlive()) return;

        Track t = tracks.get(ap.getUuid());
        if (t == null || banned.contains(ap.getUuid())) return;

        // multi-aura: too many damage events from one attacker in a single tick.
        // sweep edge legitimately hits groups — exempt players holding it.
        int hits = damageThisTick.merge(attackerId, 1, Integer::sum);
        if (hits > MULTI_AURA_LIMIT && !hasSweep(ap)) {
            addStrike(t, DetectType.MULTI_AURA);
        }

        Integer swingTick = lastSwingTick.get(attackerId);
        boolean swung = swingTick != null && tickCounter - swingTick <= SWING_WINDOW_TICKS;
        if (!swung) {
            addStrike(t, DetectType.NO_SWING_DAMAGE);
            return;
        }

        double dist = ap.getPos().distanceTo(victim.getPos());
        if (dist > CAP_REACH * speedTolerance.get()) {
            addStrike(t, DetectType.REACH);
        }
    }

    private boolean hasSweep(AbstractClientPlayerEntity p) {
        try {
            var comp = EnchantmentHelper.getEnchantments(p.getMainHandStack());
            for (var e : comp.getEnchantments()) {
                if (e.getKey().map(k -> k.equals(Enchantments.SWEEPING_EDGE)).orElse(false)
                        && comp.getLevel(e) > 0) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    // ---------- per-player tracker ----------

    private class Track {
        UUID uuid;
        String name = "?";
        Vec3d lastPos;
        int airTicks;
        int ticksSinceGround;
        int jumpCycles;
        int jumpCycleWindowStart;
        int desyncTicksH, desyncTicksV, syncTicks, floodTicks, velMissTicks, phaseTicks;
        double prevVy;
        int strikes;
        DetectType lastType;
        long lastStrikeAt;
        int warmup;

        void update(AbstractClientPlayerEntity p, AutoDetect mod) {
            if (uuid == null) uuid = p.getUuid();
            Vec3d pos = p.getPos();
            if (lastPos == null) {
                lastPos = pos;
                return;
            }

            double dx = pos.x - lastPos.x;
            double dy = pos.y - lastPos.y;
            double dz = pos.z - lastPos.z;
            double hSpeed = Math.sqrt(dx * dx + dz * dz);
            lastPos = pos;

            // strikes slowly decay so old flags don't accumulate forever
            if (System.currentTimeMillis() - lastStrikeAt > 30_000 && strikes > 0) {
                strikes--;
                lastStrikeAt = System.currentTimeMillis();
            }

            if (mod.packetCheck.get()) checkPackets(p, hSpeed, dy, mod);
            if (mod.moveCheck.get()) checkMovement(p, hSpeed, dy, mod);
            if (mod.reachCheck.get()) checkVelocity(p, hSpeed, mod);
        }

        // ---- types 1-6: packet vs world divergence ----

        private void checkPackets(AbstractClientPlayerEntity p, double worldH, double worldDy, AutoDetect mod) {
            int ping = mod.pingOf(p);
            if (ping < 0 || ping >= mod.maxPing.getInt()) {
                desyncTicksH = desyncTicksV = syncTicks = floodTicks = 0;
                return;
            }

            boolean synced = mod.positionSyncs.contains(p.getId());

            // type 5: huge world-space jump with no sync packet = teleport hack
            // (end pearls / teleports always arrive as EntityPosition packets)
            if (worldH > 8.0 && !synced) {
                mod.addStrike(this, DetectType.TELEPORT_NO_SYNC);
                return;
            }

            // type 2: repeated server position corrections
            if (synced) {
                if (++syncTicks >= 5) {
                    mod.addStrike(this, DetectType.POSITION_SYNC);
                    syncTicks = 0;
                }
                return; // corrected position — don't judge this tick
            }
            syncTicks = 0;

            double[] d = mod.packetDeltas.get(p.getId());
            if (d == null) return;
            double pktH = Math.sqrt(d[0] * d[0] + d[2] * d[2]);
            double pktDy = d[1];
            int count = (int) d[3];
            double maxDelta = d[4];

            // type 3: single packet delta beyond any legit speed
            if (maxDelta > MAX_PKT_DELTA) {
                mod.addStrike(this, DetectType.IMPOSSIBLE_DELTA);
            }
            // type 6: packet flood — vanilla sends at most ~1 move packet/tick
            if (count > 2) {
                if (++floodTicks >= 5) {
                    mod.addStrike(this, DetectType.PACKET_FLOOD);
                    floodTicks = 0;
                }
            } else {
                floodTicks = 0;
            }

            // warmup
            if (warmup++ < 3) return;

            // types 1/4: sustained divergence between packet deltas and world pos
            double denomH = Math.max(worldH, 0.02);
            double denomV = Math.max(Math.abs(worldDy), 0.05);
            boolean moving = worldH > 0.02 || pktH > 0.02;
            if (moving && Math.abs(pktH - worldH) / denomH > 0.8) {
                if (++desyncTicksH >= 5) {
                    mod.addStrike(this, DetectType.PACKET_DESYNC);
                    desyncTicksH = 0;
                }
            } else desyncTicksH = 0;

            if (moving && Math.abs(pktDy - worldDy) / denomV > 0.8 && Math.abs(worldDy) > 0.05) {
                if (++desyncTicksV >= 5) {
                    mod.addStrike(this, DetectType.Y_DESYNC);
                    desyncTicksV = 0;
                }
            } else desyncTicksV = 0;
        }

        // ---- types 7-18: kinematic movement ----

        private void checkMovement(AbstractClientPlayerEntity p, double hSpeed, double vy, AutoDetect mod) {
            boolean gliding = p.isGliding();
            boolean vehicle = p.hasVehicle();
            boolean grounded = p.isOnGround();
            boolean inWater = p.isTouchingWater();
            boolean inLava = p.isInLava();
            BlockPos support = BlockPos.ofFloored(p.getX(), p.getY() - 0.05, p.getZ());
            boolean onIce = isIce(support);
            double attr = movementSpeed(p);
            double tol = mod.speedTolerance.get();

            // ---- ground speed caps ----
            if (!gliding) {
                if (vehicle) {
                    // type 18: vehicles are fast but capped (~horse gallop ≈ 0.7 b/t)
                    if (hSpeed > CAP_VEHICLE * tol) mod.addStrike(this, DetectType.VEHICLE_SPEED);
                } else if (inLava) {
                    // no reliable lava cap — skip
                } else if (inWater) {
                    // type 9: swimming has its own envelope
                    double waterCap = attr * 2.2 * 1.3 * tol * 1.6;
                    if (hSpeed > waterCap) mod.addStrike(this, DetectType.WATER_SPEED);
                    // type 16: standing on water (feet block is water while grounded)
                    if (grounded && mc.world.getBlockState(BlockPos.ofFloored(p.getX(), p.getY(), p.getZ()))
                            .isOf(Blocks.WATER)) {
                        mod.addStrike(this, DetectType.WATER_WALK);
                    }
                } else {
                    double cap = attr * 2.2 * 1.3 * tol;
                    cap = Math.max(cap, CAP_WALK_FLOOR * 0.8 * tol);
                    if (onIce) {
                        // type 8: ice slide is legitimately ~1.5x faster
                        if (hSpeed > cap * 1.5) mod.addStrike(this, DetectType.ICE_SPEED);
                    } else if (hSpeed > cap) {
                        mod.addStrike(this, DetectType.SPEED);
                    }
                }
            } else {
                // types 10/11: elytra
                if (!isElytraEquipped(p)) mod.addStrike(this, DetectType.ELYTRA_NO_ITEM);
                if (hSpeed > CAP_ELYTRA * tol) mod.addStrike(this, DetectType.ELYTRA_SPEED);
            }

            // type 17: phase — inside solid blocks
            if (p.isInsideWall()) {
                if (++phaseTicks > 10) mod.addStrike(this, DetectType.PHASE);
            } else phaseTicks = 0;

            // ---- air state ----
            double lastVy = prevVy;
            prevVy = vy;
            if (grounded || gliding || vehicle || inWater || inLava) {
                // landing after real airtime — count jump cycles (type 24)
                if (airTicks > 3) {
                    if (tickCounter - jumpCycleWindowStart > 15) {
                        jumpCycleWindowStart = tickCounter;
                        jumpCycles = 0;
                    }
                    if (++jumpCycles > 4) {
                        mod.addStrike(this, DetectType.JUMP_SPAM);
                        jumpCycles = 0;
                    }
                }
                airTicks = 0;
                ticksSinceGround = 0;
            } else {
                airTicks++;
                ticksSinceGround++;
            }

            // types 12-15, 25: airborne kinematics (skip bounce/landing ticks)
            boolean recentGround = ticksSinceGround <= 3;
            if (airTicks > 0 && !recentGround && !gliding && !vehicle && !inWater && !inLava
                    && effectLevel(p, StatusEffects.SLOW_FALLING) == 0
                    && effectLevel(p, StatusEffects.JUMP_BOOST) == 0
                    && effectLevel(p, StatusEffects.LEVITATION) == 0) {
                if (airTicks >= 6 && vy > 0.10 && lastVy <= 0.02) {
                    mod.addStrike(this, DetectType.AIR_JUMP);
                }
                if (airTicks > 30 && vy > -0.05) {
                    mod.addStrike(this, DetectType.HOVER_FLY);
                }
                if (airTicks > 100 && hSpeed > 0.1) {
                    mod.addStrike(this, DetectType.FLY);
                }
                if (airTicks > 10 && Math.abs(vy) < 0.04 && hSpeed > 0.15) {
                    mod.addStrike(this, DetectType.AIR_WALK);
                }
                // type 25: horizontal speed above the ground cap while airborne
                double cap = movementSpeed(p) * 2.2 * 1.3 * tol;
                if (hSpeed > cap * 1.3) {
                    mod.addStrike(this, DetectType.AIR_SPEED);
                }
            }
        }

        // ---- type 23: ignored knockback velocity ----

        private void checkVelocity(AbstractClientPlayerEntity p, double hSpeed, AutoDetect mod) {
            double[] v = mod.expectedVelocity.get(p.getId());
            if (v == null) return;
            double expectedH = Math.sqrt(v[1] * v[1] + v[3] * v[3]);
            if (expectedH > 0.4 && hSpeed < expectedH * 0.35) {
                if (++velMissTicks >= 3) {
                    mod.addStrike(this, DetectType.VELOCITY_IGNORED);
                    velMissTicks = 0;
                }
            } else {
                velMissTicks = 0;
            }
            mod.expectedVelocity.remove(p.getId());
        }

        private boolean isIce(BlockPos pos) {
            if (mc.world == null) return false;
            var s = mc.world.getBlockState(pos);
            return s.isOf(Blocks.ICE) || s.isOf(Blocks.PACKED_ICE)
                    || s.isOf(Blocks.BLUE_ICE) || s.isOf(Blocks.FROSTED_ICE);
        }

        private boolean isElytraEquipped(AbstractClientPlayerEntity p) {
            try {
                var stack = p.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST);
                return LivingEntity.canGlideWith(stack, net.minecraft.entity.EquipmentSlot.CHEST);
            } catch (Throwable e) {
                return true; // can't verify — don't accuse
            }
        }

        private double movementSpeed(AbstractClientPlayerEntity p) {
            try {
                double v = p.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
                if (v > 0 && !Double.isNaN(v)) return v;
            } catch (Throwable ignored) {
            }
            return 0.1;
        }

        private int effectLevel(AbstractClientPlayerEntity p, RegistryEntry<StatusEffect> type) {
            StatusEffectInstance e = p.getStatusEffect(type);
            return e == null ? 0 : e.getAmplifier() + 1;
        }
    }
}
