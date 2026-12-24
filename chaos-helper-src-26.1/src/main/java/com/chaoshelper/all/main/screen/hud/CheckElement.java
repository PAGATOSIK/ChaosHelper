package com.chaoshelper.all.main.screen.hud;

import com.chaoshelper.api.configs.Configs;
import com.chaoshelper.api.render.ClientRendererFacade;
import com.chaoshelper.all.utils.other.Lang;

/**
 * HUD element: "Проверка: player" progress bar shown while AutoBan checks a player.
 * Draggable via chat (left click in ChatScreen).
 */
public class CheckElement extends HudElement {
    private static final long DISPLAY_DURATION_MS = 3000;
    private static final float W = 150, H = 24;

    private static String currentCheckedPlayer = null;
    private static long displayStartTime = 0;

    public CheckElement() {
        super("AutoBanCheck", 5, 5);
        width = W;
        height = H;
    }

    public static void show(String playerName) {
        if (!Configs.autoBanHudEnabled) return;
        currentCheckedPlayer = playerName;
        displayStartTime = System.currentTimeMillis();
    }

    public static boolean isVisible() {
        return Configs.autoBanHudEnabled && currentCheckedPlayer != null;
    }

    @Override
    protected void draw(int mouseX, int mouseY) {
        width = 0;
        height = 0;
        if (!Configs.autoBanHudEnabled) return;

        boolean preview = previewMode && currentCheckedPlayer == null;
        if (currentCheckedPlayer == null && !preview) return;

        long elapsed = System.currentTimeMillis() - displayStartTime;
        if (!preview && elapsed > DISPLAY_DURATION_MS) {
            currentCheckedPlayer = null;
            return;
        }

        String player = preview ? Lang.t("Игрок_Пример", "Player_Example") : currentCheckedPlayer;
        float x = drag.x, y = drag.y;
        float alpha = 1f;
        float progress;
        if (preview) {
            progress = 0.5f;
        } else {
            if (elapsed < 250) alpha = elapsed / 250f;
            else if (elapsed > DISPLAY_DURATION_MS - 250) alpha = (DISPLAY_DURATION_MS - elapsed) / 250f;
            progress = Math.min(1f, elapsed / (float) DISPLAY_DURATION_MS);
        }

        width = W;
        height = H;

        ClientRendererFacade.rect(x, y, W, H, 6, argb(withAlpha(COL_CARD, alpha * 0.92f)));
        ClientRendererFacade.outline(x, y, W, H, 0.6f, 6, argb(withAlpha(COL_BORDER, alpha)));

        String label = Lang.t("Проверка: ", "Check: ") + player;
        drawText(label, x + 8, y + (H - 8) / 2f, withAlpha(COL_TEXT, alpha), 7);

        // progress bar
        float bx = x + 8, bw = W - 16, bh = 3, by = y + H - 7;
        ClientRendererFacade.rect(bx, by, bw, bh, 1.5f, argb(withAlpha(COL_BORDER, alpha * 0.8f)));
        float fill = Math.max(4, bw * progress);
        ClientRendererFacade.rect(bx, by, fill, bh, 1.5f, argb(withAlpha(COL_ACCENT, alpha)));
    }
}
