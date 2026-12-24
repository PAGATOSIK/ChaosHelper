package com.chaoshelper.all.main.screen.hud;

import com.chaoshelper.Client;
import com.chaoshelper.api.render.ClientRendererFacade;
import com.chaoshelper.all.utils.other.Lang;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Vector4f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Potion list widget: header + effect icon, name and remaining time. */
public class PotionElement extends HudElement {
    private static final float PAD = 6, HEADER_H = 14, ROW_H = 15, ICON = 10, GAP = 4, R = 5;
    private static final float TEXT = 6.5f, HEADER_TEXT = 7f;

    /** Keyed by effect TYPE (stable) — StatusEffectInstance hashCode changes with duration. */
    private final Map<RegistryEntry<StatusEffect>, Track> tracks = new HashMap<>();

    private static final class Track {
        float alpha;
        int duration;
        Row row;
    }

    private record Row(Identifier icon, String name, String time) {}

    public PotionElement() {
        super("Potions", 8, 70);
    }

    @Override
    protected void draw(int mouseX, int mouseY) {
        MinecraftClient mc = MinecraftClient.getInstance();
        width = height = 0;
        if (mc.player == null) { tracks.clear(); return; }

        List<Row> rows = new ArrayList<>();
        List<Float> rowAlpha = new ArrayList<>();
        boolean preview = previewMode;

        if (preview && mc.player.getStatusEffects().isEmpty()) {
            rows.add(new Row(null, Lang.t("Скорость", "Speed"), "0:45"));
            rowAlpha.add(1f);
            rows.add(new Row(null, Lang.t("Сила", "Strength"), "1:20"));
            rowAlpha.add(1f);
        } else {
            // fade in active effects
            for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                Track t = tracks.computeIfAbsent(e.getEffectType(), k -> new Track());
                t.alpha = Math.min(1f, t.alpha + 0.25f);
                t.duration = e.getDuration();
                t.row = toRow(e);
            }
            // fade out expired ones, drop when invisible
            List<RegistryEntry<StatusEffect>> fading = new ArrayList<>(tracks.keySet());
            for (RegistryEntry<StatusEffect> key : fading) {
                boolean active = false;
                for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                    if (e.getEffectType() == key) { active = true; break; }
                }
                Track t = tracks.get(key);
                if (!active) {
                    t.alpha -= 0.06f;
                    if (t.alpha <= 0.02f) tracks.remove(key);
                }
            }

            List<Map.Entry<RegistryEntry<StatusEffect>, Track>> all =
                    new ArrayList<>(tracks.entrySet());
            all.sort(Comparator.comparingInt(en -> -en.getValue().duration));
            for (Map.Entry<RegistryEntry<StatusEffect>, Track> en : all) {
                Track t = en.getValue();
                if (t.alpha < 0.03f || t.row == null) continue;
                rows.add(t.row);
                rowAlpha.add(t.alpha);
            }
        }

        boolean want = !rows.isEmpty();
        float vis = approachVis(want || previewMode);
        if (vis < 0.02f && !previewMode) return;

        float w = 90;
        for (Row r : rows) {
            float rw = PAD + ICON + GAP + tw(r.name(), TEXT) + 8 + tw(r.time(), TEXT) + PAD;
            w = Math.max(w, rw);
        }
        w = Math.min(w, 170);
        float h = PAD + HEADER_H + rows.size() * ROW_H + PAD - 2;

        float x = drag.x, y = drag.y + (1f - vis) * 6f;
        width = w;
        height = h;

        drawPanel(x, y, w, h, R, vis);
        drawText(Lang.t("Зелья", "Potions"), x + PAD, y + PAD + 1, withAlpha(COL_ACCENT, vis), HEADER_TEXT);

        float ry = y + PAD + HEADER_H;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            float ra = vis * (i < rowAlpha.size() ? rowAlpha.get(i) : 1f);
            float cy = ry + i * ROW_H;
            float iy = cy + (ROW_H - ICON) / 2f;
            if (r.icon() != null) {
                Color ic = argb(withAlpha(0xFFFFFFFF, ra));
                Client.RENDERER.textureRaw(r.icon(), x + PAD, iy, ICON, ICON, 0f, new Vector4f(0), ic, ic, ic, ic);
            }
            float tx = x + PAD + ICON + GAP;
            drawText(r.name(), tx, cy + (ROW_H - TEXT) / 2f - 0.5f, withAlpha(COL_TEXT, ra), TEXT);
            drawText(r.time(), x + w - PAD - tw(r.time(), TEXT), cy + (ROW_H - TEXT) / 2f - 0.5f,
                    withAlpha(COL_TEXT_DIM, ra), TEXT);
        }
    }

    private Row toRow(StatusEffectInstance e) {
        String name = Text.translatable(e.getTranslationKey()).getString();
        if (e.getAmplifier() > 0) name += " " + (e.getAmplifier() + 1);
        int totalSec = Math.max(0, e.getDuration() / 20);
        String time = totalSec >= 3600
                ? String.format("%d:%02d:%02d", totalSec / 3600, (totalSec % 3600) / 60, totalSec % 60)
                : String.format("%d:%02d", totalSec / 60, totalSec % 60);

        Identifier icon = null;
        try {
            var key = e.getEffectType().getKey();
            if (key.isPresent()) {
                var id = key.get().getValue();
                icon = Identifier.of(id.getNamespace(), "textures/mob_effect/" + id.getPath() + ".png");
            }
        } catch (Throwable ignored) {
        }
        return new Row(icon, name, time);
    }
}
