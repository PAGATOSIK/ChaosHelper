package com.chaoshelper.all.main.screen.hud;

import com.chaoshelper.MinecraftHolder;
import com.chaoshelper.api.render.system.IconUse;
import net.minecraft.client.MinecraftClient;

/** Coordinates widget: compass icon + "x y z". */
public class CordElement extends HudElement {
    private static final float H = 16, TEXT = 6.5f, ICON = 9, PAD = 7, GAP = 4;

    public CordElement() {
        super("Cord", 8, 28);
        width = 90;
        height = H;
    }

    @Override
    protected void draw(int mouseX, int mouseY) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) { width = height = 0; return; }

        String value = (int) mc.player.getX() + " " + (int) mc.player.getY() + " " + (int) mc.player.getZ();
        float w = PAD + ICON + GAP + tw(value, TEXT) + PAD;

        float vis = approachVis(true);
        float x = drag.x, y = drag.y + (1f - vis) * 6f;
        width = w;
        height = H;

        drawPanel(x, y, w, H, 5, vis);
        float iy = y + (H - ICON) / 2f - 1f;
        float ty = y + (H - TEXT) / 2f - 0.5f;
        drawIcon(IconUse.CORD, x + PAD, iy, ICON, COL_TEXT, vis);
        drawText(value, x + PAD + ICON + GAP, ty, withAlpha(COL_ACCENT, vis), TEXT);
    }
}
