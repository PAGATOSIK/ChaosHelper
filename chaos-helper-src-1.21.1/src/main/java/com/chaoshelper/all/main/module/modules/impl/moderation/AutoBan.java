package com.chaoshelper.all.main.module.modules.impl.moderation;

import com.chaoshelper.all.main.module.modules.Category;
import com.chaoshelper.all.main.module.modules.Module;
import com.chaoshelper.all.main.module.settings.impl.button.ButtonSetting;
import com.chaoshelper.all.main.module.settings.impl.checkbox.CheckBox;
import com.chaoshelper.all.main.module.settings.impl.slider.SliderSetting;
import com.chaoshelper.all.main.screen.hud.CheckElement;
import com.chaoshelper.all.main.screen.screens.ingame.ActionLogScreen;
import com.chaoshelper.all.main.screen.screens.ingame.AutoBanScreen;
import com.chaoshelper.all.utils.other.ActionLog;
import com.chaoshelper.api.configs.Configs;
import com.chaoshelper.api.events.list.EventChatMessage;
import com.chaoshelper.api.events.list.EventGameTick;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;

import java.util.*;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AutoBan extends Module {
    public static final AutoBan INSTANCE = new AutoBan();

    private CheckBox autoReportCheck;
    private SliderSetting reportDelay;
    private SliderSetting reportTimeout;
    private CheckBox consoleReportsOnly;
    private CheckBox autoBanHudEnabled;
    private CheckBox hideReportMessages;
    private CheckBox respectCooldown;
    private CheckBox commandQueueEnabled;
    private SliderSetting commandQueueGap;
    private CheckBox banModerators;
    private CheckBox banFriendEnabled;
    private SliderSetting resetInterval;
    private CheckBox debugEnabled;
    private ButtonSetting openAutoBanScreen;
    private ButtonSetting openActionLogScreen;

    private static final Pattern REPORT_HEADER_PATTERN = Pattern.compile(
            "Репорты\\s+на\\s*[«<\"'“”„]?\\s*([A-Za-z0-9_]{3,16})\\s*[»>\"'“”„]?\\s*\\(\\s*(\\d+)\\s*жалоб(?:а|ы)?\\s*\\)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern REPORT_COUNT_FALLBACK_PATTERN = Pattern.compile(
            "Репорты\\s+на\\s*[«<\"'“”„]?\\s*([A-Za-z0-9_]{3,16})[^0-9]{0,80}?(\\d+)\\s*жалоб",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern REPORT_LINE_PATTERN = Pattern.compile(
            "^\\s*\\d+\\.\\s*\\d{2}\\.\\d{2}-\\d{2}:\\d{2}\\s*\\|",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern NO_REPORTS_PATTERN = Pattern.compile(
            "(\u043d\u0435\u0442\\s+\u0440\u0435\u0444\u043e\u0440\u0442|\u043d\u0435\u0442\\s+\u0440\u0435\u043f\u043e\u0440\u0442\u043e\u0432|\u0440\u0435\u043f\u043e\u0440\u0442\u043e\u0432\\s+\u043d\u0435\\s+\u043d\u0430\u0439\u0434\u0435\u043d\u043e|\u0436\u0430\u043b\u043e\u0431\\s+\u043d\u0435\\s+\u043d\u0430\u0439\u0434\u0435\u043d\u043e)",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern CONSOLE_REPORT_PATTERN = Pattern.compile(
            "\\|\\s*>_",
            Pattern.CASE_INSENSITIVE
    );
    // Bounded groups — avoid catastrophic regex backtracking on long chat lines
    private static final Pattern PLAYER_CHAT_PATTERN = Pattern.compile(
            "([A-Za-z0-9_]{3,16})\\s*(?:\\[[^\\]]{0,40}\\])?\\s*(?:\\([^)]{0,20}\\))?\\s*[\\u2794\\u279C\\u2192\\u00BB\\u25B8\\u25B6>:]\\s*(.{1,256})$"
    );
    private static final Pattern PLAYER_CHAT_LOOSE = Pattern.compile(
            "\\]\\s+([A-Za-z0-9_]{3,16})\\s+\\[[^\\]]{0,40}\\][^\\u2794\\u279C\\u2192\\u00BB\\u25B8\\u25B6>]{0,80}[\\u2794\\u279C\\u2192\\u00BB\\u25B8\\u25B6>]\\s*(.{1,256})$"
    );
    /**
     * BanFriend: "! Nick 2.2" (ban) or "! Nick 2.10" (kick).
     * Variants: 2.2 / 2,2 / 2.,2 / 2,.2 and 2.10 / 2,10 / 2.,10 / 2,.10
     * group1 = nick, group2 = reason token
     */
    private static final Pattern BAN_FRIEND_BODY = Pattern.compile(
            "[!！]\\s*([A-Za-z0-9_]{3,16})\\s+(2[.,]?[.,]?2|2[.,]?10)\\b"
    );
    /** Free-form BanFriend: "! nick <reason...>" (reason = any text). */
    private static final Pattern BAN_FRIEND_ANY = Pattern.compile(
            "[!！]\\s*([A-Za-z0-9_]{3,16})\\s+(.{1,120}?)\\s*$"
    );
    /** Server ban notice: "Игрок Nick получил бан!" */
    private static final Pattern SERVER_BAN_VICTIM = Pattern.compile(
            "Игрок\\s+([A-Za-z0-9_]{3,16})\\s+получил\\s+бан",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    /** "Модератор Nick выдал на ..." */
    private static final Pattern SERVER_BAN_MOD = Pattern.compile(
            "Модератор\\s+([A-Za-z0-9_]{3,16})\\s+выдал",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern COMMAND_COOLDOWN_PATTERN = Pattern.compile(
            "попробуй эту команду через:?\\s*(\\d+)\\s*[сc]\\.?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static boolean autoBanRunning = false;
    private static List<String> autoBanQueue = new ArrayList<>();
    private static int autoBanQueueIndex = 0;
    private static boolean waitingForReport = false;
    private static String waitingForPlayer = null;
    private static int sendTimer = 0;
    private static int currentReportCount = 0;
    private static long reportWaitStart = 0;
    private static final long COOLDOWN_BUFFER_MS = 2_000;
    private static final long MIN_REPORT_INTERVAL_MS = 5_000;
    private static final long MODERATOR_PAUSE_MS = 10_000;
    private static final int MAX_CONSECUTIVE_BLOCKS = 3;
    private static long commandCooldownUntil = 0;
    private static long lastReportSentAt = 0;
    private static long lastBlockedResponseAt = 0;
    private static int consecutiveBlockedChecks = 0;
    private static long resetTime = System.currentTimeMillis();
    private static final Set<String> autoBannedPlayers = new HashSet<>();
    /** Prevents StackOverflow when debugLog/showLocalMessage re-enter chat handlers. */
    private static final ThreadLocal<Boolean> processingChat = ThreadLocal.withInitial(() -> false);

    /** Pending server ban notice (lines may arrive separately). */
    private static String pendingServerBanVictim = null;
    private static String pendingServerBanMod = null;
    private static long pendingServerBanAt = 0L;
    private static final long SERVER_BAN_NOTICE_TTL_MS = 5_000L;

    /** Commands scheduled to run later (e.g. mute after unmute). */
    private static final java.util.concurrent.ConcurrentLinkedQueue<DelayedCommand> delayedCommands =
            new java.util.concurrent.ConcurrentLinkedQueue<>();

    private static final class DelayedCommand {
        final String command;
        final long executeAtMs;
        final String trackType; // mute/ban/kick/unban/null
        final String trackPlayer;
        DelayedCommand(String command, long executeAtMs) {
            this(command, executeAtMs, null, null);
        }
        DelayedCommand(String command, long executeAtMs, String trackType, String trackPlayer) {
            this.command = command;
            this.executeAtMs = executeAtMs;
            this.trackType = trackType;
            this.trackPlayer = trackPlayer;
        }
    }

    /** Единая очередь модераторских команд (если commandQueueEnabled). */
    private static final java.util.concurrent.ConcurrentLinkedQueue<QueuedCommand> commandQueue =
            new java.util.concurrent.ConcurrentLinkedQueue<>();

    private static final class QueuedCommand {
        final String command;
        final String trackType;
        final String trackPlayer;
        QueuedCommand(String command, String trackType, String trackPlayer) {
            this.command = command;
            this.trackType = trackType;
            this.trackPlayer = trackPlayer;
        }
    }

    private static long lastQueuedCommandAt = 0L;

    /** Последние отправленные команды — для отката статистики при отказе сервера. */
    private static final class PendingOutcome {
        final String type; // mute / ban / kick
        final String player;
        final long sentAt;
        final boolean countedMute;
        final boolean countedFriendBan;
        PendingOutcome(String type, String player, boolean countedMute, boolean countedFriendBan) {
            this.type = type;
            this.player = player;
            this.sentAt = System.currentTimeMillis();
            this.countedMute = countedMute;
            this.countedFriendBan = countedFriendBan;
        }
    }
    private static final java.util.concurrent.ConcurrentLinkedQueue<PendingOutcome> pendingOutcomes =
            new java.util.concurrent.ConcurrentLinkedQueue<>();
    private static final long PENDING_OUTCOME_TTL_MS = 8_000L;

    private AutoBan() {
        super("AutoBan", Category.MODERATION, "Автопроверка репортов и банов");
        autoReportCheck = checkbox("Автопроверка", Configs.autoReportCheck)
                .onChanged(v -> Configs.autoReportCheck = v);
        reportDelay = slider("Задержка", Configs.reportDelay, 0.1f, 3.0f)
                .onChanged(v -> Configs.reportDelay = v);
        reportTimeout = slider("Таймаут отчёта", Configs.reportTimeoutSeconds, 0.3f, 30.0f)
                .onChanged(v -> Configs.reportTimeoutSeconds = v);
        consoleReportsOnly = checkbox("Только консоль", Configs.consoleReportsOnly)
                .onChanged(v -> Configs.consoleReportsOnly = v);
        autoBanHudEnabled = checkbox("HUD проверки", Configs.autoBanHudEnabled)
                .onChanged(v -> Configs.autoBanHudEnabled = v);
        hideReportMessages = checkbox("Скрывать /report", Configs.hideReportMessages)
                .onChanged(v -> Configs.hideReportMessages = v);
        respectCooldown = checkbox("Ждать КД", Configs.respectCommandCooldown)
                .onChanged(v -> Configs.respectCommandCooldown = v);
        commandQueueEnabled = checkbox("Очередь команд", Configs.commandQueueEnabled)
                .onChanged(v -> Configs.commandQueueEnabled = v);
        commandQueueGap = slider("Пауза очереди", Configs.commandQueueGapMs, 200f, 3000f)
                .onChanged(v -> Configs.commandQueueGapMs = Math.round(v));
        banModerators = checkbox("Банить модеров", Configs.banModerators)
                .onChanged(v -> Configs.banModerators = v);
        banFriendEnabled = checkbox("BanFriend", Configs.banFriendEnabled)
                .onChanged(v -> Configs.banFriendEnabled = v);
        resetInterval = slider("Автосброс (мин)", Configs.resetIntervalMinutes, 1f, 120f)
                .onChanged(v -> Configs.resetIntervalMinutes = Math.round(v));
        debugEnabled = checkbox("Debug", Configs.debugEnabled)
                .onChanged(v -> Configs.debugEnabled = v);
        openAutoBanScreen = button("AutoBan Screen", () -> mc.setScreen(new AutoBanScreen()));
        openActionLogScreen = button("Action Log", () -> mc.setScreen(new ActionLogScreen()));
    }

    @Override
    protected void onEnable() {
        Configs.autoBanEnabled = true;
        Configs.save();
    }

    @Override
    protected void onDisable() {
        autoBanRunning = false;
        waitingForReport = false;
        waitingForPlayer = null;
        Configs.autoBanEnabled = false;
        Configs.save();
    }

    public void onEvent(EventGameTick event) {
        onClientTick(mc);
    }

    public void onEvent(EventChatMessage event) {
        Text message = event.getMessage();
        if (message == null) return;
        if (handleChatMessage(message)) {
            event.cancel();
        }
    }

    private static void onClientTick(MinecraftClient mc) {
        if (mc.player == null) return;

        processDelayedCommands();
        processCommandQueue();
        tryAutoReset();

        if (mc.currentScreen instanceof ChatScreen) {
            autoBanRunning = false;
            waitingForReport = false;
            waitingForPlayer = null;
            return;
        }

        if (Configs.autoBanEnabled && Configs.autoReportCheck) {
            runAutoBanLogic(mc);
        }
    }

    private static Set<String> getServerPlayerNames(MinecraftClient mc) {
        Set<String> names = new HashSet<>();
        if (mc.getNetworkHandler() == null) return names;
        for (PlayerListEntry info : mc.getNetworkHandler().getPlayerList()) {
            if (info.getProfile() != null && info.getProfile().getName() != null) {
                names.add(info.getProfile().getName());
            }
        }
        return names;
    }

    private static boolean isPlayerModeratorByName(String playerName, MinecraftClient mc) {
        if (mc.getNetworkHandler() == null) return false;
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(playerName);
        if (entry != null && entry.getDisplayName() != null) {
            String lowerDisplay = entry.getDisplayName().getString().toLowerCase();
            return lowerDisplay.contains("ᴍᴏᴅᴇʀ") || lowerDisplay.contains("модер") || lowerDisplay.contains("moder") || lowerDisplay.contains("мгрд");
        }
        return false;
    }

    private static boolean isBoldStyled(Text text) {
        if (text == null) return false;
        if (text.getStyle().isBold()) return true;
        for (Text child : text.getSiblings()) {
            if (isBoldStyled(child)) return true;
        }
        return false;
    }

    public static boolean isAutoBanned(String name) {
        return autoBannedPlayers.contains(name);
    }

    private static void runAutoBanLogic(MinecraftClient mc) {
        if (Configs.respectCommandCooldown && System.currentTimeMillis() < commandCooldownUntil) {
            return;
        }

        if (!autoBanRunning) {
            rebuildQueue(mc);
            if (autoBanQueue.isEmpty()) return;

            autoBanRunning = true;
            autoBanQueueIndex = 0;
            sendTimer = 0;
        }

        if (waitingForReport) {
            if (Configs.respectCommandCooldown && System.currentTimeMillis() < commandCooldownUntil) {
                return;
            }
            long timeoutMs = (long) (Math.max(0.3f, Configs.reportTimeoutSeconds) * 1000L);
            if (System.currentTimeMillis() - reportWaitStart > timeoutMs) {
                if (waitingForPlayer != null) {
                    // Если заголовок не пришёл, используем количество,
                    // которое успели собрать из строк консоли.
                    finishReportWait(waitingForPlayer, currentReportCount);
                }
                waitingForReport = false;
                waitingForPlayer = null;
            }
            return;
        }

        Set<String> online = getServerPlayerNames(mc);

        while (autoBanQueueIndex < autoBanQueue.size() && !online.contains(autoBanQueue.get(autoBanQueueIndex))) {
            autoBanQueueIndex++;
        }

        if (autoBanQueueIndex >= autoBanQueue.size()) {
            autoBanRunning = false;
            return;
        }

        sendTimer++;
        // Задержка из *delay / настроек. Жёстких 5 с больше нет.
        float effectiveDelay = Math.max(0.05f, Configs.reportDelay);
        int delayTicks = Math.max(1, Math.round(effectiveDelay * 20.0f));

        if (sendTimer >= delayTicks) {
            long now = System.currentTimeMillis();
            long minIntervalMs = (long) (effectiveDelay * 1000L);
            if (now < lastReportSentAt + minIntervalMs) {
                return;
            }

            String player = autoBanQueue.get(autoBanQueueIndex);
            autoBanQueueIndex++;

            // Сбрасываем результат именно для текущей проверки.
            currentReportCount = 0;
            Configs.reportCounts.put(player, 0);

            sendChat("/report @check " + player);
            debugLog("check delay=" + effectiveDelay + "s timeout=" + Configs.reportTimeoutSeconds + "s player=" + player);

            CheckElement.show(player);

            waitingForReport = true;
            waitingForPlayer = player;
            reportWaitStart = now;
            lastReportSentAt = now;
            sendTimer = 0;
        }
    }

    private static void rebuildQueue(MinecraftClient mc) {
        autoBanQueue.clear();
        autoBanQueueIndex = 0;

        if (mc.getNetworkHandler() == null) return;

        String self = mc.player != null ? mc.player.getName().getString() : "";
        for (PlayerListEntry info : mc.getNetworkHandler().getPlayerList()) {
            if (info.getProfile() == null) continue;
            String name = info.getProfile().getName();
            if (name.equals(self)) continue;
            if (Configs.checkedPlayers.contains(name)) continue;
            autoBanQueue.add(name);
        }
        Collections.shuffle(autoBanQueue);
    }

    public static long getResetIntervalMs() {
        return Configs.resetIntervalMinutes * 60_000L;
    }

    public static long getResetTimeRemaining() {
        long elapsed = System.currentTimeMillis() - resetTime;
        return Math.max(0, getResetIntervalMs() - elapsed);
    }

    public static void tryAutoReset() {
        if (System.currentTimeMillis() - resetTime >= getResetIntervalMs()) {
            resetCheckedPlayers();
        }
    }

    public static void resetCheckedPlayers() {
        Configs.checkedPlayers.clear();
        autoBannedPlayers.clear();
        AutoBanScreen.previousCheckMessages.clear();
        resetTime = System.currentTimeMillis();
        autoBanRunning = false;
        waitingForReport = false;
        waitingForPlayer = null;
        currentReportCount = 0;
        sendTimer = 0;
    }

    public static boolean handleChatMessage(Text message) {
        if (message == null) return false;
        if (Boolean.TRUE.equals(processingChat.get())) return false;
        processingChat.set(true);
        try {
            String msg = message.getString();
            // Never process our own local feedback lines
            if (msg.contains("[CH]") || msg.contains("BanFriend:")) {
                return false;
            }
            trackPlayerChat(msg);
            processWl2BanProtection(msg);
            processCommandFeedback(msg);
            processReportResponse(msg);
            return shouldHideFromChat(msg);
        } finally {
            processingChat.set(false);
        }
    }

    private static void trackPlayerChat(String msg) {
        if (msg == null || msg.isEmpty()) return;
        String plain = msg.replaceAll("§.", "").replaceAll("\\u00A7.", "");
        if (isServerPunishmentNotice(plain)) return;
        Matcher chatMatcher = PLAYER_CHAT_PATTERN.matcher(plain);
        if (chatMatcher.find()) {
            String speaker = chatMatcher.group(1);
            String message = chatMatcher.group(2).trim();
            AutoBanScreen.lastPlayerMessages.put(speaker, message);
            processBanFriendCommand(speaker, message);
        } else {
            chatMatcher = PLAYER_CHAT_LOOSE.matcher(plain);
            if (chatMatcher.find()) {
                String speaker = chatMatcher.group(1);
                String message = chatMatcher.group(2).trim();
                AutoBanScreen.lastPlayerMessages.put(speaker, message);
                processBanFriendCommand(speaker, message);
            }
        }
        // Always also try full-line BanFriend (covers odd chat formats)
        tryProcessBanFriendRawLine(plain);
    }

    /**
     * When chat format is unknown: find "! Nick 2.2" and a *wl2 nick before it.
     */
    private static void tryProcessBanFriendRawLine(String plain) {
        if (!Configs.banFriendEnabled) return;
        if (Configs.whitelist2.isEmpty()) return;
        if (isServerPunishmentNotice(plain)) return;

        Matcher body = BAN_FRIEND_BODY.matcher(plain);
        String targetRaw;
        String reasonTok;
        int bodyStart;
        if (body.find()) {
            // Ignore if command is buried in longer text after it
            String after = plain.substring(body.end()).trim();
            if (!after.isEmpty() && !after.matches("[.!?;,]+")) {
                return;
            }
            targetRaw = body.group(1);
            reasonTok = body.groupCount() >= 2 ? body.group(2) : "2.2";
            bodyStart = body.start();
        } else {
            // Free-form: "! nick <reason text>" anywhere in the line
            Matcher any = BAN_FRIEND_ANY.matcher(plain);
            if (!any.find()) return;
            targetRaw = any.group(1);
            reasonTok = any.group(2).trim();
            bodyStart = any.start();
        }

        String before = plain.substring(0, bodyStart);
        String beforeLower = before.toLowerCase(Locale.ROOT);

        // Whole-word match only — no substring false positives
        String speaker = null;
        for (String wl : Configs.whitelist2) {
            if (wl == null || wl.isEmpty()) continue;
            String w = wl.toLowerCase(Locale.ROOT);
            java.util.regex.Matcher wm = java.util.regex.Pattern.compile(
                    "(?<![A-Za-z0-9_])" + java.util.regex.Pattern.quote(w) + "(?![A-Za-z0-9_])"
            ).matcher(beforeLower);
            if (wm.find()) {
                speaker = wl;
                break;
            }
        }
        if (speaker == null) return;
        processBanFriendCommand(speaker, "! " + targetRaw + " " + reasonTok);
    }

    /** Server ban/kick/mute broadcast — never BanFriend input. */
    private static boolean isServerPunishmentNotice(String plain) {
        if (plain == null || plain.isEmpty()) return false;
        String s = plain.toLowerCase(Locale.ROOT);
        return s.contains("получил бан")
                || s.contains("был кикнут")
                || s.contains("причина кика")
                || s.contains("причина выдачи")
                || s.contains("выгнал игрока")
                || s.contains("выдал на")
                || s.contains("получил мут");
    }

    /**
     * BanFriend: if a whitelist2 (*wl2) player writes "! PlayerName 2.2" in chat,
     * check privilege of the target and ban with reason 2.2:
     *   moderator / privileged → 3дня
     *   ordinary player        → 3часа
     */
    /**
     * If a *wl2 (BanFriend) player is banned by anyone, immediately /unban them
     * and /ban the issuer for 24 hours with reason 3.1.
     * Parses multi-line notices like:
     *   Игрок Nick получил бан!
     *   Модератор Mod выдал на 3ч, 0м, 0с.
     *   Причина выдачи: 2.2
     */
    private static void processWl2BanProtection(String msg) {
        if (msg == null || msg.isEmpty()) return;
        if (Configs.whitelist2 == null || Configs.whitelist2.isEmpty()) return;

        String plain = msg.replaceAll("§.", "").replaceAll("\\u00A7.", "");
        long now = System.currentTimeMillis();

        // Expire stale partial state
        if (pendingServerBanAt > 0 && now - pendingServerBanAt > SERVER_BAN_NOTICE_TTL_MS) {
            pendingServerBanVictim = null;
            pendingServerBanMod = null;
            pendingServerBanAt = 0L;
        }

        Matcher v = SERVER_BAN_VICTIM.matcher(plain);
        if (v.find()) {
            pendingServerBanVictim = v.group(1);
            pendingServerBanAt = now;
            debugLog("WL2 protect: saw ban victim=" + pendingServerBanVictim);
        }
        Matcher m = SERVER_BAN_MOD.matcher(plain);
        if (m.find()) {
            pendingServerBanMod = m.group(1);
            if (pendingServerBanAt == 0L) pendingServerBanAt = now;
            debugLog("WL2 protect: saw ban mod=" + pendingServerBanMod);
        }

        if (pendingServerBanVictim == null || pendingServerBanMod == null) {
            return;
        }

        String victim = pendingServerBanVictim;
        String mod = pendingServerBanMod;
        // Clear state before acting so repeated lines don't double-fire
        pendingServerBanVictim = null;
        pendingServerBanMod = null;
        pendingServerBanAt = 0L;

        if (!Configs.whitelist2.contains(victim.toLowerCase(Locale.ROOT))) {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        String self = mc.player != null ? mc.player.getName().getString() : "";
        if (self != null && !self.isEmpty() && self.equalsIgnoreCase(mod)) {
            // We issued the ban ourselves — do not unban / ban self
            debugLog("WL2 protect: skip (issuer is self)");
            return;
        }
        if (victim.equalsIgnoreCase(mod)) {
            return;
        }

        debugLog("WL2 protect: unban " + victim + " + ban " + mod + " 24часа 3.1");
        enqueueModeration("/unban " + victim, "unban", victim, false, false);
        // Slight delay so server applies unban before we punish the issuer
        sendChatDelayedTracked("/ban " + mod + " 24часа 3.1", 800L, "ban", mod);
        if (Configs.debugEnabled) {
            showLocalMessage("§aWL2: §7разбан §f" + victim + " §7→ бан §f" + mod + " §724ч 3.1");
        }
    }

    private static void processBanFriendCommand(String speaker, String message) {
        if (!Configs.banFriendEnabled) {
            return;
        }
        if (speaker == null || message == null) return;
        if (!Configs.whitelist2.contains(speaker.toLowerCase(Locale.ROOT))) {
            return;
        }

        String trimmed = message.trim();
        // Must start with ! — ignore mid-sentence "text ! nick 2.10"
        if (!trimmed.startsWith("!") && !trimmed.startsWith("！")) {
            return;
        }
        Matcher body = BAN_FRIEND_BODY.matcher(trimmed);
        String targetRaw;
        String reasonToken = null;
        String freeReason = null;
        if (body.find() && body.start() <= 1) {
            targetRaw = body.group(1);
            reasonToken = body.group(2);
            String after = trimmed.substring(body.end()).trim();
            if (!after.isEmpty() && !after.matches("[.!?;,]+")) {
                return;
            }
        } else {
            String normalized = trimmed.replace('！', '!');
            if (!normalized.startsWith("!")) return;
            String rest = normalized.substring(1).trim();
            int sp = rest.indexOf(' ');
            if (sp <= 0) return;
            targetRaw = rest.substring(0, sp).trim();
            freeReason = rest.substring(sp + 1).trim();
            if (freeReason.isEmpty()) return;
        }
        if (!targetRaw.matches("[A-Za-z0-9_]{3,16}")) return;

        // Normalize reason: 2.2-style → "2.2", 2.10-style → "2.10"
        String reason = reasonToken == null ? null : normalizeBanFriendReason(reasonToken);
        if (reasonToken != null && reason == null) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        String self = mc.player != null ? mc.player.getName().getString() : "";
        if (targetRaw.equalsIgnoreCase(self)) {
            debugLog("BanFriend skip: cannot punish self");
            return;
        }

        String target = findOnlinePlayerName(targetRaw, mc);
        if (target == null) {
            debugLog("BanFriend skip: offline: " + targetRaw);
            if (Configs.debugEnabled) showLocalMessage("§eBanFriend: §7игрок §f" + targetRaw + " §7не в сети.");
            return;
        }

        if (Configs.whitelist.contains(target.toLowerCase(Locale.ROOT))
                || Configs.whitelist2.contains(target.toLowerCase(Locale.ROOT))) {
            debugLog("BanFriend skip: target protected: " + target);
            if (Configs.debugEnabled) showLocalMessage("§eBanFriend: §7" + target + " §7в whitelist — пропуск.");
            return;
        }

        if (Configs.respectCommandCooldown && isOnCommandCooldown()) {
            debugLog("BanFriend skip: command cooldown");
            if (Configs.debugEnabled) showLocalMessage("§eBanFriend: §7КД команд — подождите.");
            return;
        }

        // "! nick <свободная причина>" — нарушение правил: бан + мут на 3 часа
        if (freeReason != null) {
            String rsn = sanitizeBanReason(freeReason);
            String dur = "3часа";
            autoBannedPlayers.add(target);
            Configs.checkedPlayers.add(target);
            Configs.mutesIssued++;
            Configs.bansFromFriend++;
            Configs.save();
            ActionLog.addMute(target, freeReason, rsn, "banfriend");
            ActionLog.addBan(speaker, target, dur);
            debugLog("BanFriend RULE: /mute + /ban " + target + " " + dur + " " + rsn
                    + " (from " + speaker + ")");
            enqueueModeration("/mute " + target + " " + dur + " " + rsn, "mute", target, true, false);
            enqueueModeration("/ban " + target + " " + dur + " " + rsn, "ban", target, false, true);
            if (Configs.debugEnabled) {
                showLocalMessage("§aBanFriend: §7бан+мут §f" + target + " §7на §f" + dur
                        + " §7(" + rsn + ") §7(от §f" + speaker + "§7)");
            }
            return;
        }

        if ("2.10".equals(reason)) {
            // Kick — do not mark as banned / do not count as ban
            debugLog("BanFriend KICK: /kick " + target + " 2.10 (from " + speaker + ")");
            enqueueModeration("/kick " + target + " 2.10", "kick", target, false, false);
            if (Configs.debugEnabled) {
                showLocalMessage("§aBanFriend: §7кик §f" + target + " §7по 2.10 §7(от §f" + speaker + "§7)");
            }
            return;
        }

        // 2.2 — ban
        if (autoBannedPlayers.contains(target)) {
            debugLog("BanFriend skip: already auto-banned: " + target);
            return;
        }

        boolean privileged = isPlayerModeratorByName(target, mc) || hasPrivilegeRank(target, mc);
        String duration = privileged ? "3дня" : "3часа";

        autoBannedPlayers.add(target);
        Configs.checkedPlayers.add(target);
        Configs.bansFromFriend++;
        Configs.save();
        ActionLog.addBan(speaker, target, duration);
        debugLog("BanFriend BAN: /ban " + target + " " + duration + " 2.2 (from " + speaker
                + ", privileged=" + privileged + ")");
        enqueueModeration("/ban " + target + " " + duration + " 2.2", "ban", target, false, true);
        if (Configs.debugEnabled) {
            showLocalMessage("§aBanFriend: §7бан §f" + target + " §7на §f" + duration
                    + " §7по 2.2" + (privileged ? " §8(привилегия)" : "")
                    + " §7(от §f" + speaker + "§7)");
        }
    }

    /** Free-text reason from "! nick <reason>" — single line, no command-breaking chars. */
    private static String sanitizeBanReason(String raw) {
        String r = raw.replaceAll("[\\p{Cntrl}§]+", " ")
                .replaceAll("[/\\\\]+", " ")
                .replaceAll("\\s+", " ").trim();
        if (r.length() > 100) r = r.substring(0, 100).trim();
        return r.isEmpty() ? "2.2" : r;
    }

    /** "2,2" / "2.,2" → "2.2"; "2,10" / "2.10" → "2.10" */
    private static String normalizeBanFriendReason(String token) {
        if (token == null) return null;
        String t = token.replace(" ", "");
        if (t.matches("2[.,]?[.,]?2")) return "2.2";
        if (t.matches("2[.,]?10")) return "2.10";
        return null;
    }

    /**
     * Privilege markers in tab-list display name (moderator already checked separately).
     * Used only to choose ban duration for BanFriend.
     */
    private static boolean hasPrivilegeRank(String playerName, MinecraftClient mc) {
        if (mc.getNetworkHandler() == null) return false;
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(playerName);
        if (entry == null || entry.getDisplayName() == null) return false;
        String lower = entry.getDisplayName().getString().toLowerCase(Locale.ROOT);
        return lower.contains("ᴍᴏᴅᴇʀ") || lower.contains("модер") || lower.contains("moder")
                || lower.contains("мгрд") || lower.contains("helper") || lower.contains("хелпер")
                || lower.contains("staff") || lower.contains("admin") || lower.contains("админ")
                || lower.contains("curator") || lower.contains("куратор");
    }

    public static boolean isSkipBanMessage(String msg) {
        if (msg == null || msg.isEmpty()) {
            return false;
        }
        return isModeratorMessage(msg) || isCommandCooldownMessage(msg);
    }

    public static boolean isModeratorMessage(String msg) {
        if (msg == null || msg.isEmpty()) {
            return false;
        }
        return msg.toLowerCase(Locale.ROOT).contains("этот игрок модератор");
    }

    public static boolean isCommandCooldownMessage(String msg) {
        return parseCommandCooldownSeconds(msg) >= 0;
    }

    public static boolean isOnCommandCooldown() {
        return Configs.respectCommandCooldown && System.currentTimeMillis() < commandCooldownUntil;
    }

    public static void clearCommandCooldown() {
        commandCooldownUntil = 0;
        consecutiveBlockedChecks = 0;
        lastBlockedResponseAt = 0;
    }

    private static void applyPause(long until) {
        if (!Configs.respectCommandCooldown) {
            return;
        }
        if (until > commandCooldownUntil) {
            commandCooldownUntil = until;
        }
        sendTimer = 0;
    }

    private static void registerBlockedResponse() {
        if (!autoBanRunning) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastBlockedResponseAt < 2_000) {
            return;
        }
        lastBlockedResponseAt = now;

        consecutiveBlockedChecks++;
        if (consecutiveBlockedChecks >= MAX_CONSECUTIVE_BLOCKS) {
            consecutiveBlockedChecks = 0;
            stopAutoBan("Автопроверка остановлена: слишком много блокировок подряд.");
        }
    }

    private static void stopAutoBan(String reason) {
        autoBanRunning = false;
        waitingForReport = false;
        waitingForPlayer = null;
        currentReportCount = 0;
        sendTimer = 0;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal("§8[§cChaosHelper§8] §7" + reason), false);
        }
    }

    private static int parseCommandCooldownSeconds(String msg) {
        if (msg == null || msg.isEmpty()) {
            return -1;
        }
        Matcher matcher = COMMAND_COOLDOWN_PATTERN.matcher(msg.toLowerCase(Locale.ROOT));
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }
        return -1;
    }

    private static void applyCommandCooldown(String msg) {
        if (waitingForReport && waitingForPlayer != null && autoBanQueueIndex > 0) {
            autoBanQueueIndex--;
        }

        waitingForReport = false;
        waitingForPlayer = null;

        if (!Configs.respectCommandCooldown) {
            return;
        }

        int seconds = parseCommandCooldownSeconds(msg);
        if (seconds < 0) {
            return;
        }

        applyPause(System.currentTimeMillis() + (seconds * 1000L) + COOLDOWN_BUFFER_MS);
        registerBlockedResponse();
    }

    private static void applyModeratorBlock() {
        if (waitingForReport && waitingForPlayer != null) {
            String player = waitingForPlayer;
            Configs.reportCounts.putIfAbsent(player, 0);
            Configs.checkedPlayers.add(player);
            waitingForReport = false;
            waitingForPlayer = null;
            consecutiveBlockedChecks = 0;

            MinecraftClient mc = MinecraftClient.getInstance();
            Set<String> online = getServerPlayerNames(mc);
            if (Configs.banModerators && !Configs.whitelist.contains(player.toLowerCase(Locale.ROOT)) && online.contains(player)) {
                autoBannedPlayers.add(player);
                Configs.bansFromReports++;
                Configs.save();
                debugLog("BAN(mod): " + player);
                enqueueModeration("/ban " + player + " 3дня 2.2", "ban", player, false, false);
            } else {
                debugLog("modblock no-ban: " + player + " banMods=" + Configs.banModerators + " whitelist=" + Configs.whitelist.contains(player.toLowerCase(Locale.ROOT)) + " online=" + online.contains(player));
            }
        }

        if (!Configs.respectCommandCooldown) {
            return;
        }

        applyPause(System.currentTimeMillis() + MODERATOR_PAUSE_MS);
        registerBlockedResponse();
    }

    private static void processReportResponse(String msg) {
        if (isModeratorMessage(msg)) {
            if (autoBanRunning) {
                applyModeratorBlock();
            }
            return;
        }

        if (isCommandCooldownMessage(msg)) {
            if (autoBanRunning) {
                applyCommandCooldown(msg);
            }
            return;
        }

        Matcher headerMatcher = REPORT_HEADER_PATTERN.matcher(msg);
        if (headerMatcher.find()) {
            processParsedReport(headerMatcher.group(1), Integer.parseInt(headerMatcher.group(2)));
            return;
        }

        // Запасной разбор: некоторые версии сервера/чата меняют скобки, кавычки
        // или добавляют форматирование вокруг заголовка.
        Matcher fallbackMatcher = REPORT_COUNT_FALLBACK_PATTERN.matcher(msg);
        if (fallbackMatcher.find()) {
            processParsedReport(fallbackMatcher.group(1), Integer.parseInt(fallbackMatcher.group(2)));
            return;
        }

        if (!autoBanRunning) {
            return;
        }

        if (!waitingForReport || waitingForPlayer == null) {
            return;
        }

        if (NO_REPORTS_PATTERN.matcher(msg).find()) {
            // "Нет репортов" = 0, а не 5.
            currentReportCount = 0;
            finishReportWait(waitingForPlayer, 0);
            return;
        }

        // Режим «только консоль»: считаем только строки с "| >_",
        // итог применяется по таймауту (не по заголовку с общим числом жалоб).
        if (Configs.consoleReportsOnly) {
            Matcher consoleMatcher = CONSOLE_REPORT_PATTERN.matcher(msg);
            if (consoleMatcher.find()) {
                currentReportCount++;
                Configs.reportCounts.put(waitingForPlayer, currentReportCount);
                debugLog("CONSOLE REPORT LINE: " + waitingForPlayer + " count=" + currentReportCount);
            }
        }
    }

    private static void processParsedReport(String parsedName, int count) {
        if (parsedName == null || parsedName.trim().isEmpty()) {
            return;
        }

        String playerName = parsedName.trim();
        if (waitingForPlayer != null && playerName.equalsIgnoreCase(waitingForPlayer)) {
            playerName = waitingForPlayer;
        }

        // В режиме «только консоль» заголовок «N жалоб» — это ВСЕ репорты (игроки + консоль).
        // Нельзя банить по этому числу: сбрасываем счётчик и ждём строки "| >_" до таймаута.
        if (Configs.consoleReportsOnly) {
            if (waitingForReport && waitingForPlayer != null
                    && playerName.equalsIgnoreCase(waitingForPlayer)) {
                currentReportCount = 0;
                Configs.reportCounts.put(playerName, 0);
                debugLog("CONSOLE-ONLY: header ignored total=" + count + " for " + playerName
                        + " (counting only | >_ lines until timeout)");
            }
            return;
        }

        currentReportCount = count;
        Configs.reportCounts.put(playerName, count);
        debugLog("REPORT RESULT: name=[" + playerName + "] count=" + count + " waiting=[" + waitingForPlayer + "]");
        applyReportResult(playerName, count);
    }

    private static void finishReportWait(String playerName, int count) {
        applyReportResult(playerName, count);
    }

    private static void applyReportResult(String playerName, int count) {
        if (playerName == null || playerName.trim().isEmpty()) {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        String canonicalName = findOnlinePlayerName(playerName, mc);

        // Если сервер прислал имя в другом регистре, используем настоящее имя из tab-list.
        if (canonicalName != null) {
            playerName = canonicalName;
        } else if (waitingForPlayer != null && playerName.equalsIgnoreCase(waitingForPlayer)) {
            playerName = waitingForPlayer;
        }

        if (waitingForPlayer != null && playerName.equalsIgnoreCase(waitingForPlayer)) {
            waitingForReport = false;
            waitingForPlayer = null;
        }

        Configs.reportCounts.put(playerName, count);
        Configs.checkedPlayers.add(playerName);
        consecutiveBlockedChecks = 0;

        if (Configs.whitelist.contains(playerName.toLowerCase(Locale.ROOT))) {
            debugLog("skip: whitelist: " + playerName + " count=" + count);
            return;
        }

        if (canonicalName == null) {
            debugLog("skip: player is not online: " + playerName + " count=" + count);
            return;
        }

        boolean isMod = isPlayerModeratorByName(playerName, mc);
        if (isMod && !Configs.banModerators) {
            debugLog("skip: moderator protection: " + playerName + " count=" + count);
            return;
        }

        // 3+ репорта = бан. Поэтому 4, 5, 6... тоже гарантированно попадают сюда.
        if (count >= 3) {
            if (autoBannedPlayers.contains(playerName)) {
                debugLog("skip: already banned: " + playerName);
                return;
            }

            String banDuration = isMod ? "3дня" : "3часа";
            autoBannedPlayers.add(playerName);
            Configs.bansFromReports++;
            Configs.save();
            debugLog("BAN SEND: /ban " + playerName + " " + banDuration + " 2.2 | reports=" + count);
            enqueueModeration("/ban " + playerName + " " + banDuration + " 2.2", "ban", playerName, false, false);
        } else {
            debugLog("NO BAN: " + playerName + " reports=" + count + " (need 3+)");
        }
    }

    private static String findOnlinePlayerName(String name, MinecraftClient mc) {
        if (name == null || mc.getNetworkHandler() == null) {
            return null;
        }

        for (PlayerListEntry info : mc.getNetworkHandler().getPlayerList()) {
            if (info.getProfile() == null || info.getProfile().getName() == null) {
                continue;
            }
            String onlineName = info.getProfile().getName();
            if (onlineName.equalsIgnoreCase(name)) {
                return onlineName;
            }
        }
        return null;
    }

    private static boolean shouldHideFromChat(String msg) {
        if (!Configs.hideReportMessages) {
            return false;
        }
        if (msg == null || msg.trim().isEmpty()) {
            return false;
        }
        if (REPORT_HEADER_PATTERN.matcher(msg).find()) {
            return true;
        }
        if (REPORT_LINE_PATTERN.matcher(msg).find()) {
            return true;
        }
        if (NO_REPORTS_PATTERN.matcher(msg).find()) {
            return true;
        }
        return msg.contains("Тебе нужна привилегия") && msg.contains("ᴍᴏᴅᴇʀ");
    }

    public static void sendChat(String command) {
        sendChatTracked(command, null, null, false, false);
    }

    /**
     * Модераторская команда: при включённой очереди — в queue, иначе сразу.
     * trackType: mute/ban/kick; counted* — откатывать ли счётчики при ошибке сервера.
     */
    public static void enqueueModeration(String command, String trackType, String trackPlayer,
                                  boolean countedMute, boolean countedFriendBan) {
        if (command == null || command.isEmpty()) return;
        if (Configs.commandQueueEnabled) {
            commandQueue.add(new QueuedCommand(command, trackType, trackPlayer));
            // запомним флаги через pending только после реальной отправки
            // храним intent в QueuedCommand — расширим при send
            if (trackType != null && trackPlayer != null) {
                // intent flags carried by processCommandQueue via side map
                queueIntentFlags(command, countedMute, countedFriendBan);
            }
            debugLog("QUEUE >> " + command + " (size=" + commandQueue.size() + ")");
        } else {
            sendChatTracked(command, trackType, trackPlayer, countedMute, countedFriendBan);
        }
    }

    private static final java.util.concurrent.ConcurrentHashMap<String, boolean[]> intentFlags =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static void queueIntentFlags(String command, boolean countedMute, boolean countedFriendBan) {
        intentFlags.put(command, new boolean[]{countedMute, countedFriendBan});
    }

    public static void sendChatTracked(String command, String trackType, String trackPlayer,
                                boolean countedMute, boolean countedFriendBan) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && mc.getNetworkHandler() != null) {
            debugLog("SEND >> " + command);
            String cmd = command;
            if (cmd.startsWith("/")) {
                cmd = cmd.substring(1);
            }
            mc.getNetworkHandler().sendChatCommand(cmd);
            lastQueuedCommandAt = System.currentTimeMillis();
            if (trackType != null && trackPlayer != null) {
                pendingOutcomes.add(new PendingOutcome(trackType, trackPlayer, countedMute, countedFriendBan));
                prunePendingOutcomes();
            }
        }
    }

    /** Queue a command to be sent after delayMs (processed on client tick). */
    public static void sendChatDelayed(String command, long delayMs) {
        sendChatDelayedTracked(command, delayMs, null, null);
    }

    public static void sendChatDelayedTracked(String command, long delayMs, String trackType, String trackPlayer) {
        long at = System.currentTimeMillis() + Math.max(0L, delayMs);
        delayedCommands.add(new DelayedCommand(command, at, trackType, trackPlayer));
        debugLog("DELAYED +" + delayMs + "ms >> " + command);
    }

    private static void processDelayedCommands() {
        long now = System.currentTimeMillis();
        DelayedCommand next;
        while ((next = delayedCommands.peek()) != null) {
            if (next.executeAtMs > now) break;
            delayedCommands.poll();
            if (Configs.commandQueueEnabled) {
                commandQueue.add(new QueuedCommand(next.command, next.trackType, next.trackPlayer));
            } else {
                sendChatTracked(next.command, next.trackType, next.trackPlayer, false, false);
            }
        }
    }

    private static void processCommandQueue() {
        if (!Configs.commandQueueEnabled) {
            // если очередь выключили — сливаем всё сразу
            QueuedCommand q;
            while ((q = commandQueue.poll()) != null) {
                boolean[] flags = intentFlags.remove(q.command);
                boolean cm = flags != null && flags[0];
                boolean cf = flags != null && flags[1];
                sendChatTracked(q.command, q.trackType, q.trackPlayer, cm, cf);
            }
            return;
        }
        if (commandQueue.isEmpty()) return;
        long now = System.currentTimeMillis();
        if (Configs.respectCommandCooldown && now < commandCooldownUntil) {
            return;
        }
        int gap = Math.max(200, Configs.commandQueueGapMs);
        if (now - lastQueuedCommandAt < gap) {
            return;
        }
        QueuedCommand q = commandQueue.poll();
        if (q == null) return;
        boolean[] flags = intentFlags.remove(q.command);
        boolean cm = flags != null && flags[0];
        boolean cf = flags != null && flags[1];
        sendChatTracked(q.command, q.trackType, q.trackPlayer, cm, cf);
    }

    private static void prunePendingOutcomes() {
        long now = System.currentTimeMillis();
        while (true) {
            PendingOutcome p = pendingOutcomes.peek();
            if (p == null) break;
            if (now - p.sentAt <= PENDING_OUTCOME_TTL_MS) break;
            pendingOutcomes.poll();
        }
    }

    /**
     * Разбор ответа сервера: КД, нет прав, игрок оффлайн → пауза очереди и откат счётчиков.
     */
    private static void processCommandFeedback(String msg) {
        if (msg == null || msg.isEmpty()) return;
        String plain = msg.replaceAll("§.", "").replaceAll("\u00A7.", "");
        String low = plain.toLowerCase(Locale.ROOT);

        // КД команд
        int sec = parseCommandCooldownSeconds(plain);
        if (sec >= 0 && Configs.respectCommandCooldown) {
            applyPause(System.currentTimeMillis() + (sec * 1000L) + COOLDOWN_BUFFER_MS);
            debugLog("CMD feedback: cooldown " + sec + "s");
        }

        boolean fail = low.contains("не онлайн") || low.contains("не в сети")
                || low.contains("игрок не найден") || low.contains("player not found")
                || low.contains("unknown player") || low.contains("не найден")
                || low.contains("нет прав") || low.contains("недостаточно прав")
                || low.contains("не имеете права") || low.contains("нет разрешения")
                || low.contains("you do not have") || low.contains("no permission")
                || low.contains("не можете использовать") || low.contains("недоступн")
                || (low.contains("ошибка") && (low.contains("мут") || low.contains("бан") || low.contains("команд")));

        if (!fail) return;

        prunePendingOutcomes();
        PendingOutcome hit = pendingOutcomes.poll();
        if (hit == null) return;

        debugLog("CMD feedback FAIL for " + hit.type + " " + hit.player + ": " + plain);
        if ("mute".equals(hit.type) && hit.countedMute) {
            if (Configs.mutesIssued > 0) Configs.mutesIssued--;
            ActionLog.removeLatestMute(hit.player);
            if (Configs.debugEnabled) {
                showLocalMessage("§e[CH] §7мут §f" + hit.player + " §7отклонён сервером — откат.");
            }
        }
        if ("ban".equals(hit.type) && hit.countedFriendBan) {
            if (Configs.bansFromFriend > 0) Configs.bansFromFriend--;
            ActionLog.removeLatestBan(hit.player);
            if (Configs.debugEnabled) {
                showLocalMessage("§e[CH] §7бан §f" + hit.player + " §7отклонён сервером — откат.");
            }
        }
        // при отказе — небольшая пауза очереди
        if (Configs.commandQueueEnabled) {
            lastQueuedCommandAt = System.currentTimeMillis() + 400;
        }
    }

    private static void debugLog(String s) {
        if (!Configs.debugEnabled) return;
        // Console only — sending to player chat re-enters ChatHud mixins → StackOverflow
        System.out.println("[ChaosHelper] " + s);
    }

    /** Handles local commands typed with an asterisk; they are never sent to the server. */
    public static boolean handleLocalCommand(String input) {
        if (input == null) return false;
        String[] parts = input.trim().split("\\s+");
        if (parts.length == 0) return false;

        if ("*".equals(parts[0]) || "*help".equalsIgnoreCase(parts[0])) {
            showLocalMessage("§e*reset *banmods *debug *delay *timeout *check *bl *wl *wl2");
            showLocalMessage("§7*bl add1/add2/list1/list2 — оск / оск.род");
            showLocalMessage("§7*wl add/remove/list — общий whitelist");
            showLocalMessage("§7*wl2 add/remove/list — BanFriend whitelist");
            return true;
        }

        if ("*reset".equalsIgnoreCase(parts[0])) {
            if (parts.length == 1) {
                showLocalMessage("Автосброс каждые §f" + Configs.resetIntervalMinutes + " §7мин. Использование: §f*reset [минуты]");
                return true;
            }
            try {
                int minutes = Integer.parseInt(parts[1].trim());
                if (minutes <= 0) {
                    showLocalMessage("Минуты должны быть больше 0.");
                    return true;
                }
                Configs.resetIntervalMinutes = minutes;
                Configs.save();
                resetTime = System.currentTimeMillis();
                showLocalMessage("Автосброс теперь каждые §f" + minutes + " §7мин.");
            } catch (NumberFormatException e) {
                showLocalMessage("Некорректное число минут.");
            }
            return true;
        }

        if ("*banmods".equalsIgnoreCase(parts[0])) {
            if (parts.length == 1) {
                Configs.banModerators = !Configs.banModerators;
                Configs.save();
                showLocalMessage("Бан модеров: " + (Configs.banModerators ? "§aвкл" : "§cвыкл"));
                return true;
            }
            if ("on".equalsIgnoreCase(parts[1]) || "вкл".equalsIgnoreCase(parts[1])) {
                Configs.banModerators = true;
            } else if ("off".equalsIgnoreCase(parts[1]) || "выкл".equalsIgnoreCase(parts[1])) {
                Configs.banModerators = false;
            } else {
                showLocalMessage("Использование: §f*banmods [on/off]");
                return true;
            }
            Configs.save();
            showLocalMessage("Бан модеров: " + (Configs.banModerators ? "§aвкл" : "§cвыкл"));
            return true;
        }

        if ("*debug".equalsIgnoreCase(parts[0])) {
            Configs.debugEnabled = !Configs.debugEnabled;
            Configs.save();
            showLocalMessage("Debug: " + (Configs.debugEnabled ? "§aвкл" : "§cвыкл"));
            return true;
        }

        if ("*delay".equalsIgnoreCase(parts[0])) {
            if (parts.length == 1) {
                showLocalMessage("Задержка: §f" + Configs.reportDelay + " §7с. Пример: §f*delay 0.4");
                return true;
            }
            try {
                float seconds = Float.parseFloat(parts[1].trim().replace(',', '.'));
                if (seconds < 0.05f) {
                    showLocalMessage("Минимум §f0.05 §7с.");
                    return true;
                }
                if (seconds > 60f) {
                    showLocalMessage("Максимум §f60 §7с.");
                    return true;
                }
                Configs.reportDelay = seconds;
                Configs.save();
                showLocalMessage("Задержка: §a" + seconds + " §7с");
            } catch (NumberFormatException e) {
                showLocalMessage("Использование: §f*delay [секунды]");
            }
            return true;
        }

        if ("*timeout".equalsIgnoreCase(parts[0])) {
            if (parts.length == 1) {
                showLocalMessage("Таймаут ответа: §f" + Configs.reportTimeoutSeconds + " §7с. Пример: §f*timeout 1.5");
                return true;
            }
            try {
                float seconds = Float.parseFloat(parts[1].trim().replace(',', '.'));
                if (seconds < 0.3f) {
                    showLocalMessage("Минимум §f0.3 §7с.");
                    return true;
                }
                if (seconds > 30f) {
                    showLocalMessage("Максимум §f30 §7с.");
                    return true;
                }
                Configs.reportTimeoutSeconds = seconds;
                Configs.save();
                showLocalMessage("Таймаут ответа: §a" + seconds + " §7с");
            } catch (NumberFormatException e) {
                showLocalMessage("Использование: §f*timeout [секунды]");
            }
            return true;
        }

        if ("*aiurl".equalsIgnoreCase(parts[0])) {
            if (parts.length == 1) {
                showLocalMessage("LM Studio: §f" + Configs.lmStudioUrl);
                showLocalMessage("Использование: §f*aiurl [http://хост:порт/v1/chat/completions]");
                return true;
            }
            String url = parts[1].trim();
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                showLocalMessage("URL должен начинаться с http:// или https://");
                return true;
            }
            Configs.lmStudioUrl = url;
            Configs.save();
            showLocalMessage("URL ИИ сохранён: §a" + url);
            return true;
        }

        if ("*check".equalsIgnoreCase(parts[0])) {
            Configs.hideReportMessages = !Configs.hideReportMessages;
            Configs.save();
            showLocalMessage("Скрытие строк /report @check: " +
                    (Configs.hideReportMessages ? "§aвкл" : "§cвыкл"));
            return true;
        }

        if ("*bl".equalsIgnoreCase(parts[0])) {
            // *bl | *bl list | *bl list1 | *bl list2
            if (parts.length == 1
                    || "list".equalsIgnoreCase(parts[1])
                    || "list1".equalsIgnoreCase(parts[1])
                    || "list2".equalsIgnoreCase(parts[1])) {
                boolean show1 = parts.length == 1 || "list".equalsIgnoreCase(parts[1]) || "list1".equalsIgnoreCase(parts[1]);
                boolean show2 = parts.length == 1 || "list".equalsIgnoreCase(parts[1]) || "list2".equalsIgnoreCase(parts[1]);
                if (show1) {
                    if (Configs.wordBlacklist.isEmpty()) {
                        showLocalMessage("§71.1 оск: §8пусто §7(§f*bl add1 слово§7)");
                    } else {
                        showLocalMessage("§71.1 оск (§f" + Configs.wordBlacklist.size() + "§7): §e"
                                + String.join("§7, §e", Configs.wordBlacklist));
                    }
                }
                if (show2) {
                    if (Configs.familyBlacklist.isEmpty()) {
                        showLocalMessage("§71.2 оск.род: §8пусто §7(§f*bl add2 фраза§7)");
                    } else {
                        showLocalMessage("§71.2 оск.род (§f" + Configs.familyBlacklist.size() + "§7): §e"
                                + String.join("§7, §e", Configs.familyBlacklist));
                    }
                }
                return true;
            }

            String action = parts[1].toLowerCase(Locale.ROOT);
            int listType = 1;
            boolean adding;
            if (action.equals("add1") || action.equals("add")) {
                adding = true; listType = 1;
            } else if (action.equals("add2")) {
                adding = true; listType = 2;
            } else if (action.equals("remove1") || action.equals("del1")
                    || action.equals("remove") || action.equals("del")) {
                adding = false; listType = 1;
            } else if (action.equals("remove2") || action.equals("del2")) {
                adding = false; listType = 2;
            } else {
                showLocalMessage("§f*bl add1/add2/remove1/remove2/list1/list2 [слово]");
                return true;
            }

            if (parts.length < 3) {
                showLocalMessage("§f*bl " + action + " [слово или фраза]");
                return true;
            }

            StringBuilder sb = new StringBuilder();
            for (int i = 2; i < parts.length; i++) {
                if (i > 2) sb.append(' ');
                sb.append(parts[i]);
            }
            String word = sb.toString().trim().toLowerCase(Locale.ROOT);
            if (word.isEmpty() || word.length() > 64) {
                showLocalMessage("Некорректное слово (1–64 символа).");
                return true;
            }

            Set<String> target = listType == 2 ? Configs.familyBlacklist : Configs.wordBlacklist;
            String label = listType == 2 ? "1.2 оск.род" : "1.1 оск";
            boolean changed = adding ? target.add(word) : target.remove(word);
            Configs.save();
            if (adding) {
                showLocalMessage(changed
                        ? "§a«" + word + "» §7→ §f" + label
                        : "§e«" + word + "» §7уже в §f" + label);
            } else {
                showLocalMessage(changed
                        ? "§a«" + word + "» §7удалено из §f" + label
                        : "§e«" + word + "» §7не найдено в §f" + label);
            }
            return true;
        }

        if ("*wl".equalsIgnoreCase(parts[0])) {
            return handleWhitelistCommand(parts, Configs.whitelist, "whitelist", "*wl");
        }

        if ("*wl2".equalsIgnoreCase(parts[0])) {
            return handleWhitelistCommand(parts, Configs.whitelist2, "BanFriend whitelist", "*wl2");
        }

        return false;
    }

    private static boolean handleWhitelistCommand(String[] parts, Set<String> list, String label, String cmd) {
        if (parts.length == 1 || "list".equalsIgnoreCase(parts[1])) {
            if (list.isEmpty()) {
                showLocalMessage("§7" + label + ": §8пусто §7(§f" + cmd + " add Nick§7)");
            } else {
                showLocalMessage("§7" + label + " (§f" + list.size() + "§7): §e" + String.join("§7, §e", list));
            }
            return true;
        }

        if (parts.length != 3 || (!"add".equalsIgnoreCase(parts[1]) && !"remove".equalsIgnoreCase(parts[1]))) {
            showLocalMessage("Использование: §f" + cmd + " add/remove/list [PlayerName]");
            return true;
        }

        String playerName = parts[2].trim();
        if (!playerName.matches("[A-Za-z0-9_]{3,16}")) {
            showLocalMessage("Некорректное имя игрока.");
            return true;
        }

        String normalizedName = playerName.toLowerCase(Locale.ROOT);
        boolean adding = "add".equalsIgnoreCase(parts[1]);
        boolean changed = adding ? list.add(normalizedName) : list.remove(normalizedName);
        Configs.save();
        if (adding) {
            showLocalMessage(changed
                    ? "§a" + playerName + " §7→ §f" + label
                    : "§e" + playerName + " §7уже в §f" + label);
        } else {
            showLocalMessage(changed
                    ? "§a" + playerName + " §7удалён из §f" + label
                    : "§e" + playerName + " §7не найден в §f" + label);
        }
        return true;
    }

    /**
     * Builds vanilla-style command suggestions for local * commands.
     * Called from ChatInputSuggestor mixin when the chat text starts with '*'.
     */
    public static CompletableFuture<Suggestions> buildStarSuggestions(String fullText, int cursor) {
        String text = fullText == null ? "" : fullText;
        if (cursor < 0) cursor = text.length();
        if (cursor > text.length()) cursor = text.length();

        String before = text.substring(0, cursor);
        // Only suggest when input starts with *
        if (!before.startsWith("*")) {
            return Suggestions.empty();
        }

        String[] tokens = before.split("\\s+", -1);
        int start;
        List<String> suggestions = new ArrayList<>();

        if (tokens.length <= 1) {
            // Completing the command name itself: "*he" -> *help
            start = 0;
            String prefix = tokens[0].toLowerCase(Locale.ROOT);
            for (String cmd : STAR_COMMANDS) {
                if (cmd.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    suggestions.add(cmd);
                }
            }
        } else {
            String cmd = tokens[0].toLowerCase(Locale.ROOT);
            String last = tokens[tokens.length - 1];
            // start of the last token
            start = before.lastIndexOf(last);
            if (start < 0) start = before.length();

            if ("*wl".equals(cmd) || "*wl2".equals(cmd)) {
                if (tokens.length == 2) {
                    for (String a : new String[]{"add", "remove", "list"}) {
                        if (a.startsWith(last.toLowerCase(Locale.ROOT))) suggestions.add(a);
                    }
                } else if (tokens.length == 3
                        && ("add".equalsIgnoreCase(tokens[1]) || "remove".equalsIgnoreCase(tokens[1]))) {
                    // suggest online player names
                    MinecraftClient mc = MinecraftClient.getInstance();
                    if (mc.getNetworkHandler() != null) {
                        String lp = last.toLowerCase(Locale.ROOT);
                        for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
                            if (e.getProfile() != null && e.getProfile().getName() != null) {
                                String n = e.getProfile().getName();
                                if (n.toLowerCase(Locale.ROOT).startsWith(lp)) suggestions.add(n);
                            }
                        }
                    }
                }
            } else if ("*bl".equals(cmd)) {
                if (tokens.length == 2) {
                    for (String a : new String[]{"add1", "add2", "remove1", "remove2", "list", "list1", "list2"}) {
                        if (a.startsWith(last.toLowerCase(Locale.ROOT))) suggestions.add(a);
                    }
                }
            } else if ("*banmods".equals(cmd) && tokens.length == 2) {
                for (String a : new String[]{"on", "off", "вкл", "выкл"}) {
                    if (a.startsWith(last.toLowerCase(Locale.ROOT))) suggestions.add(a);
                }
            } else if ("*delay".equals(cmd) && tokens.length == 2) {
                for (String a : new String[]{"0.2", "0.4", "0.5", "1", "2", "3"}) {
                    if (a.startsWith(last)) suggestions.add(a);
                }
            } else if ("*timeout".equals(cmd) && tokens.length == 2) {
                for (String a : new String[]{"0.5", "1", "1.5", "2", "3"}) {
                    if (a.startsWith(last)) suggestions.add(a);
                }
            } else if ("*reset".equals(cmd) && tokens.length == 2) {
                for (String a : new String[]{"5", "10", "15", "30", "60"}) {
                    if (a.startsWith(last)) suggestions.add(a);
                }
            }
        }

        SuggestionsBuilder builder = new SuggestionsBuilder(text, start);
        for (String s : suggestions) {
            builder.suggest(s);
        }
        return builder.buildFuture();
    }

    private static final String[] STAR_COMMANDS = {
            "*help", "*reset", "*banmods", "*debug", "*delay", "*timeout",
            "*check", "*bl", "*wl", "*wl2", "*aiurl"
    };

    private static void showLocalMessage(String message) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal("§8[§bChaosHelper§8] §7" + message), false);
        }
    }
}