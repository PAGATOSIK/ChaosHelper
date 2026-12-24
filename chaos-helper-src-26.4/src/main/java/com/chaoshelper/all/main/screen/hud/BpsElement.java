package com.chaoshelper.all.main.screen.hud;

import com.chaoshelper.api.render.system.IconUse;
import net.minecraft.client.MinecraftClient;

/** BPS widget: icon + blocks-per-second (Helix-style per-tick distance). */
public class BpsElement extends HudElement {
    private static final float H = 16, TEXT = 6.5f, ICON = 9, PAD = 7, GAP = 4;
    private static final float TIMER = 1.0f;

    public BpsElement() {
        super("Bps", 8, 48);
        width = 80;
        height = H;
    }

    @Override
    protected void draw(int mouseX, int mouseY) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) { width = height = 0; return; }

        String value = String.format("%.1f bps", getBps(mc.player));
        float w = PAD + ICON + GAP + tw(value, TEXT) + PAD;

        float vis = approachVis(true);
        float x = drag.x, y = drag.y + (1f - vis) * 6f;
        width = w;
        height = H;

        drawPanel(x, y, w, H, 5, vis);
        float iy = y + (H - ICON) / 2f - 1f;
        float ty = y + (H - TEXT) / 2f - 0.5f;
        drawIcon(IconUse.BPS, x + PAD, iy, ICON, COL_TEXT, vis);
        drawText(value, x + PAD + ICON + GAP, ty, withAlpha(COL_ACCENT, vis), TEXT);
    }

    /** Helix MoveUtility.getBPS: 3D distance since last tick * 20 * timer multiplier. */
    private static float getBps(net.minecraft.entity.player.PlayerEntity player) {
        double dx = player.getX() - player.lastX;
        double dy = player.getY() - player.lastY;
        double dz = player.getZ() - player.lastZ;
        return (float) (Math.hypot(dx, Math.hypot(dy, dz)) * 20d) * TIMER;
    }
}
