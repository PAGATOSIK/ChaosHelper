package com.chaoshelper.all.main.screen.hud;

import com.chaoshelper.api.configs.Configs;
import com.chaoshelper.api.render.ClientRendererFacade;
import com.chaoshelper.all.utils.other.Lang;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * HUD element: report list — players with fewer than 3 reports.
 * Sorted by report count (desc), then name. Draggable via chat.
 */
public class ReportListElement extends HudElement {
    private static final int MAX_ROWS = 8;
    private static final float PAD = 7, HEADER_H = 15, ROW_H = 11, MIN_W = 96;

    public ReportListElement() {
        super("ReportList", 5, 36);
    }

    @Override
    protected void draw(int mouseX, int mouseY) {
        width = 0;
        height = 0;
        if (!Configs.reportListHudEnabled) return;

        List<Map.Entry<String, Integer>> rows = new ArrayList<>();
        for (Map.Entry<String, Integer> e : Configs.reportCounts.entrySet()) {
            if (e.getValue() != null && e.getValue() < 3) rows.add(e);
        }
        if (rows.isEmpty()) {
            if (!previewMode) return;
            // chat preview placeholders
            rows.add(Map.entry(Lang.t("Игрок_1", "Player_1"), 0));
            rows.add(Map.entry(Lang.t("Игрок_2", "Player_2"), 1));
            rows.add(Map.entry(Lang.t("Игрок_3", "Player_3"), 2));
        } else {
            rows.sort(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                    .thenComparing(Map.Entry::getKey, String.CASE_INSENSITIVE_ORDER));
        }
        if (rows.size() > MAX_ROWS) rows = rows.subList(0, MAX_ROWS);

        String header = Lang.t("Репорты <3", "Reports <3");
        float w = MIN_W;
        for (Map.Entry<String, Integer> e : rows) {
            w = Math.max(w, tw(e.getKey(), 7) + tw("x" + e.getValue(), 7) + PAD * 2 + 8);
        }
        w = Math.min(w, 170);
        float h = PAD + HEADER_H + rows.size() * ROW_H + PAD - 2;

        float x = drag.x, y = drag.y;
        width = w;
        height = h;

        ClientRendererFacade.rect(x, y, w, h, 6, argb(withAlpha(COL_CARD, 0.92f)));
        ClientRendererFacade.outline(x, y, w, h, 0.6f, 6, argb(withAlpha(COL_BORDER, 1f)));

        drawText(header, x + PAD, y + PAD + 1, withAlpha(COL_ACCENT, 1f), 7);

        float ry = y + PAD + HEADER_H;
        for (int i = 0; i < rows.size(); i++) {
            Map.Entry<String, Integer> e = rows.get(i);
            int count = e.getValue();
            String countText = "x" + count;
            float cy = ry + i * ROW_H + (ROW_H - 8) / 2f;
            drawText(e.getKey(), x + PAD, cy, withAlpha(COL_TEXT, 1f), 7);
            if (count > 0) {
                drawText(countText, x + w - PAD - tw(countText, 7), cy,
                        withAlpha(COL_ACCENT, 1f), 7);
            }
        }
    }
}
