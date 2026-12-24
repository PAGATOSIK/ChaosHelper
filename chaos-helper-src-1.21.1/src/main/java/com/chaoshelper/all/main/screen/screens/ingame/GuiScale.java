package com.chaoshelper.all.main.screen.screens.ingame;

import com.chaoshelper.Client;
import com.chaoshelper.all.utils.math.MathUtility;
import com.chaoshelper.api.render.ClientRendererFacade;
import com.chaoshelper.api.render.system.IconUse;
import com.chaoshelper.api.render.system.TextureUse;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;

/** Shared helpers for Ctrl+wheel GUI panel scaling and edge-arrow resize (ClickGUI / AutoBan / ActionLog). */
public final class GuiScale {
    public static final float MIN = 0.5f;
    public static final float MAX = 2f;
    /** Arrow glyph size. */
    public static final float ARROW = 9;
    /** Gap between the panel wall and the arrow drawn outside of it. */
    public static final float GAP = 6;

    private GuiScale() {}

    /** Screen coord -> unscaled layout coord around a center point. */
    public static double toLocal(double v, double center, float scale) {
        return center + (v - center) / scale;
    }

    public static float clamp(float scale) {
        return Math.max(MIN, Math.min(MAX, scale));
    }

    public static float step(float scale, double vertical) {
        return clamp(scale * (float) (vertical > 0 ? 1.1 : 0.9));
    }

    public static boolean ctrlDown() {
        long h = net.minecraft.client.MinecraftClient.getInstance().getWindow().getHandle();
        return GLFW.glfwGetKey(h, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(h, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
    }

    /** Right arrow zone (width resize) — just outside the right wall, vertically centered. */
    public static boolean rightZone(double sx, double sy, double cx, double cy, double w, double h) {
        double x0 = cx + w / 2 + GAP - 3;
        double x1 = cx + w / 2 + GAP + ARROW + 6;
        return sx >= x0 && sx <= x1 && Math.abs(sy - cy) <= ARROW / 2 + 8;
    }

    /** Top arrow zone (height resize) — just above the top wall, horizontally centered. */
    public static boolean topZone(double sx, double sy, double cx, double cy, double w, double h) {
        double y1 = cy - h / 2 - GAP + 3;
        double y0 = cy - h / 2 - GAP - ARROW - 6;
        return sy >= y0 && sy <= y1 && Math.abs(sx - cx) <= ARROW / 2 + 8;
    }

    /** True when the point is over the panel or near either resize arrow (used to keep arrows visible). */
    public static boolean hoverNear(double sx, double sy, double cx, double cy, double w, double h) {
        if (sx >= cx - w / 2 && sx <= cx + w / 2 && sy >= cy - h / 2 && sy <= cy + h / 2) return true;
        return rightZone(sx, sy, cx, cy, w, h) || topZone(sx, sy, cx, cy, w, h);
    }

    /** Two resize arrows drawn OUTSIDE the panel: right of the right wall (width) + above the top wall (height). */
    public static void drawEdgeHandles(float cx, float cy, float w, float h, int alpha) {
        int c = (250 << 16) | (204 << 8) | 21 | (Math.max(0, Math.min(255, (int) (alpha * 0.85f))) << 24);
        // right arrow — outside the right wall, points right
        drawIconRot(IconUse.UP, (float) (cx + w / 2 + GAP), cy - ARROW / 2f, ARROW, 90, c);
        // top arrow — above the top wall, points up
        drawIconRot(IconUse.UP, cx - ARROW / 2f, (float) (cy - h / 2 - GAP - ARROW), ARROW, 0, c);
    }

    /** ICONS-glyph centered in (cx,cy) box of size, optionally rotated. */
    private static void drawIconRot(IconUse icon, float left, float top, float size, float angleDeg, int argb) {
        var font = Client.FONTS.get(TextureUse.ICONS);
        if (font == null) return;
        Color c = new Color(argb, true);
        var stack = Client.RENDERER.getStack();
        stack.push();
        stack.translate(MathUtility.scaledX(left + size / 2f), MathUtility.scaledY(top + size / 2f), 0);
        if (angleDeg != 0) {
            stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angleDeg));
        }
        float glyphTop = -size * 0.52f;
        float baseline = glyphTop + font.getMetrics().baselineHeight() * size;
        font.applyGlyphs(new Matrix4f(), icon.glyph, size, 0, 0.3f, -size * 0.5f, baseline, 0,
                c, c, c, c, TextureUse.ICONS);
        stack.pop();
    }
}
