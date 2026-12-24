package com.chaoshelper.all.main.screen.hud;

import com.chaoshelper.Client;
import com.chaoshelper.api.drags.Drag;
import com.chaoshelper.api.render.ClientRendererFacade;
import com.chaoshelper.api.render.UiTransform;
import com.chaoshelper.api.render.system.IconUse;
import com.chaoshelper.api.render.system.TextureUse;
import com.chaoshelper.all.utils.math.MathUtility;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;
import net.minecraft.util.math.RotationAxis;

import java.awt.Color;

/**
 * Base class for draggable in-game HUD elements.
 * Elements are positioned via {@link Drag} and rendered through {@link Client#RENDERER}
 * (msdf font + rounded rects, same style as the ClickGUI).
 * Dragging is handled by {@link Hud} from ChatScreen mouse events.
 *
 * Chat-open interactions:
 *  - hover        → accent outline + resize handles + optional hint text
 *  - LMB          → element {@link #primaryAction} or drag-move
 *  - RMB          → drag-move
 *  - MMB          → toggle visibility ({@link #enabled})
 *  - Ctrl+wheel   → resize ({@link #scale})
 */
public abstract class HudElement {
    // GUI palette — same as ClickGuiScreen/AutoBanScreen
    protected static final int COL_BG = 0xFF171717;
    protected static final int COL_CARD = 0xFF222222;
    protected static final int COL_BORDER = 0xFF2F2F2F;
    protected static int COL_ACCENT = 0xFFFACC15; // mutable — driven by HudTheme
    protected static final int COL_TEXT = 0xFFF5F5F5;
    protected static final int COL_TEXT_DIM = 0xFF9A9A9A;
    protected static final int COL_GREEN = 0xFF55C46A;
    protected static final int COL_RED = 0xFFE5484D;

    public static final float MIN_SCALE = 0.4f;
    public static final float MAX_SCALE = 3f;

    public final String name;
    public final Drag drag;
    public boolean enabled = true;
    /** Proportional scale applied around the element's top-left corner. */
    public float scaleX = 1f, scaleY = 1f;

    /** Last measured size (unscaled) — synced back into drag after each draw. */
    protected float width, height;
    /** True while ChatScreen is open — elements may render preview placeholders. */
    protected boolean previewMode;
    /** True while the mouse is over the element (updated every render). */
    protected boolean hovered;
    /** 0..1 visibility animation — elements lerp it toward their "want" state. */
    protected float visAnim = 0;
    /** Chat-open dim factor: ~0.55 while chat is open, 1.0 on hover / outside chat. */
    protected float dim = 1f;
    private static final float CHAT_DIM = 0.55f;

    /** Edge-arrow resize drag: 0=none, 1=right (width), 2=top (height). */
    private int resizeAxis = 0;

    public HudElement(String name, float x, float y) {
        this.name = name;
        this.drag = new Drag(name).bound(x, y, 0, 0);
    }

    public final void render(int mouseX, int mouseY) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getWindow() == null) return;

        if (drag.dragging) {
            drag.x = mouseX - drag.dX;
            drag.y = mouseY - drag.dY;
            float sw = mc.getWindow().getScaledWidth();
            float sh = mc.getWindow().getScaledHeight();
            drag.x = Math.max(0, Math.min(drag.x, sw - Math.max(drag.width, 1)));
            drag.y = Math.max(0, Math.min(drag.y, sh - Math.max(drag.height, 1)));
        }

        // edge-arrow resize: left/top edges stay pinned, far edge follows the mouse
        if (resizeAxis == 1 && width > 0) {
            scaleX = Math.max(MIN_SCALE, Math.min(MAX_SCALE, (mouseX - drag.x) / width));
        } else if (resizeAxis == 2 && height > 0) {
            scaleY = Math.max(MIN_SCALE, Math.min(MAX_SCALE, (mouseY - drag.y) / height));
        }

        // chat-open translucency: dim everything, restore on hover
        hovered = MathUtility.mouseIn(drag.x, drag.y,
                Math.max(drag.width, 1), Math.max(drag.height, 1), mouseX, mouseY)
                || rightArrowAt(mouseX, mouseY) || topArrowAt(mouseX, mouseY);
        float dimTarget = (previewMode && !hovered) ? CHAT_DIM : 1f;
        dim += (dimTarget - dim) * 0.18f;
        if (Math.abs(dim - dimTarget) < 0.01f) dim = dimTarget;

        if (scaleX == 1f && scaleY == 1f) {
            draw(mouseX, mouseY);
        } else {
            try (UiTransform t = new UiTransform(drag.x, drag.y, scaleX, scaleY)) {
                draw(mouseX, mouseY);
            }
        }
        drag.width = width * scaleX;
        drag.height = height * scaleY;

        if (previewMode && hovered && !drag.dragging) {
            drawHoverChrome(mouseX, mouseY);
        }
    }

    /** Draw the element at drag.x/drag.y; must set {@link #width}/{@link #height} (unscaled). */
    protected abstract void draw(int mouseX, int mouseY);

    /**
     * Optional LMB action inside the element (coordinates are unscaled/local).
     * Return true to consume the click instead of starting a drag.
     */
    protected boolean primaryAction(float localX, float localY) {
        return false;
    }

    /** Hint drawn under the element while hovered in chat. Null = no hint. */
    protected String hintText() {
        return null;
    }

    /** Hover chrome: accent outline, corner resize handles, hint text. */
    private void drawHoverChrome(int mouseX, int mouseY) {
        float x = drag.x, y = drag.y, w = Math.max(drag.width, 1), h = Math.max(drag.height, 1);
        Color accentC = argb(withAlpha(COL_ACCENT, 0.85f));
        ClientRendererFacade.outline(x - 1, y - 1, w + 2, h + 2, 0.8f, 3, accentC);

        // edge resize arrows — outside the walls, centered on the edges
        float as = 9, gap = 5;
        drawIconRot(IconUse.UP, x + w + gap, y + h / 2f - as / 2f, as, 90, accentC.getRGB());
        drawIconRot(IconUse.UP, x + w / 2f - as / 2f, y - gap - as, as, 0, accentC.getRGB());

        String hint = hintText();
        if (hint != null && !hint.isEmpty()) {
            float hx = x;
            float hy = y + h + 3;
            drawText(hint, hx, hy, withAlpha(COL_TEXT_DIM, 0.95f), 5.5f);
        }
    }

    protected void drawText(String text, float x, float y, int argb, float size) {
        Client.RENDERER.text(text, x, y, TextureUse.SFMEDIUM, size, new Color(argb, true));
    }

    protected void drawTextCentered(String text, float cx, float y, int argb, float size) {
        drawText(text, cx - tw(text, size) / 2f, y, argb, size);
    }

    protected float tw(String text, float size) {
        return Client.RENDERER.textWidth(text, TextureUse.SFMEDIUM, size);
    }

    protected int withAlpha(int color, float alpha) {
        int a = (int) (Math.min(1f, Math.max(0f, alpha * dim)) * 255);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    protected Color argb(int argb) {
        return new Color(argb, true);
    }

    /** Lerp {@link #visAnim} toward want (1/0); returns current value. */
    protected float approachVis(boolean want) {
        visAnim += ((want ? 1f : 0f) - visAnim) * 0.22f;
        if (Math.abs(visAnim - (want ? 1f : 0f)) < 0.005f) visAnim = want ? 1f : 0f;
        return visAnim;
    }

    /** GUI-style panel: dark card + thin border, alpha-scaled. */
    protected void drawPanel(float x, float y, float w, float h, float round, float alpha) {
        ClientRendererFacade.rect(x, y, w, h, round, argb(withAlpha(COL_CARD, alpha * 0.92f)));
        ClientRendererFacade.outline(x, y, w, h, 0.6f, round, argb(withAlpha(COL_BORDER, alpha)));
    }

    /** ICONS-glyph at (x,y) with given size (same convention as screens). */
    protected void drawIcon(IconUse icon, float x, float y, float size, int argb, float alpha) {
        Client.RENDERER.text(icon, x, y, TextureUse.ICONS, size, argb(withAlpha(argb, alpha)));
    }

    // ---------- coordinate helpers (scaled <-> local) ----------

    /** Screen coords -> element-local (unscaled) coords. */
    protected float toLocalX(float mx) {
        return drag.x + (mx - drag.x) / scaleX;
    }

    protected float toLocalY(float my) {
        return drag.y + (my - drag.y) / scaleY;
    }

    private boolean inBounds(int mouseX, int mouseY) {
        return MathUtility.mouseIn(drag.x, drag.y,
                Math.max(drag.width, 1), Math.max(drag.height, 1), mouseX, mouseY);
    }

    private void startDrag(int mouseX, int mouseY) {
        drag.dX = mouseX - drag.x;
        drag.dY = mouseY - drag.y;
        drag.dragging = true;
    }

    /** Right-edge arrow zone (width) — just outside the right wall, centered vertically. */
    private boolean rightArrowAt(int mouseX, int mouseY) {
        float w = Math.max(drag.width, 1), h = Math.max(drag.height, 1);
        float x = drag.x + w + 1, y = drag.y + h / 2f - 13, ww = 21, hh = 26;
        return mouseX >= x && mouseX <= x + ww && mouseY >= y && mouseY <= y + hh;
    }

    /** Top-edge arrow zone (height) — just above the top wall, centered horizontally. */
    private boolean topArrowAt(int mouseX, int mouseY) {
        float w = Math.max(drag.width, 1);
        float x = drag.x + w / 2f - 13, y = drag.y - 21, ww = 26, hh = 22;
        return mouseX >= x && mouseX <= x + ww && mouseY >= y && mouseY <= y + hh;
    }

    /** ICONS-glyph centered in (x,y,size,size), optionally rotated around its center. */
    private void drawIconRot(IconUse icon, float x, float y, float size, float angleDeg, int argb) {
        var font = Client.FONTS.get(TextureUse.ICONS);
        if (font == null) return;
        Color c = new Color(argb, true);
        var stack = Client.RENDERER.getStack();
        stack.push();
        stack.translate(MathUtility.scaledX(x + size / 2f), MathUtility.scaledY(y + size / 2f), 0);
        if (angleDeg != 0) {
            stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angleDeg));
        }
        float top = -size * 0.52f;
        float baseline = top + font.getMetrics().baselineHeight() * size;
        font.applyGlyphs(new Matrix4f(), icon.glyph, size, 0, 0.3f, -size * 0.5f, baseline, 0,
                c, c, c, c, TextureUse.ICONS);
        stack.pop();
    }

    /** Ctrl+wheel resize (uniform). Returns true if scale changed. */
    public boolean resize(double vertical) {
        float f = vertical > 0 ? 1.12f : 0.89f;
        float nx = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scaleX * f));
        float ny = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scaleY * f));
        if (Math.abs(nx - scaleX) < 0.001f && Math.abs(ny - scaleY) < 0.001f) return false;
        scaleX = nx; scaleY = ny;
        return true;
    }

    // ---------- input (chat only, routed by Hud) ----------

    /** LMB (0) or RMB (1) press inside the element. */
    public final boolean click(int mouseX, int mouseY, int button) {
        if (button != 0 && button != 1) return false;
        if (button == 0 && previewMode) {
            if (rightArrowAt(mouseX, mouseY)) {
                resizeAxis = 1;
                return true;
            }
            if (topArrowAt(mouseX, mouseY)) {
                resizeAxis = 2;
                return true;
            }
        }
        if (!inBounds(mouseX, mouseY)) return false;
        if (button == 0) {
            if (primaryAction(toLocalX(mouseX), toLocalY(mouseY))) return true;
        }
        startDrag(mouseX, mouseY);
        return true;
    }

    /** MMB press — toggle visibility. Works on hidden elements too (ghost area). */
    public final boolean middleClick(int mouseX, int mouseY) {
        if (!inBounds(mouseX, mouseY)) return false;
        enabled = !enabled;
        return true;
    }

    public void release(int button) {
        drag.dragging = false;
        resizeAxis = 0;
    }

    public boolean isDragging() {
        return drag.dragging || resizeAxis != 0;
    }

    /** Scroll wheel over the element (chat only). Return true to consume. */
    public boolean scroll(double mouseX, double mouseY, double vertical) {
        return false;
    }

    /** Right mouse button press inside the element (chat only). Return true to consume. */
    public boolean rightClick(int mouseX, int mouseY) {
        return false;
    }

    /** Ghost placeholder drawn in chat while the element is hidden via MMB. */
    public void renderDisabled(int mouseX, int mouseY) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getWindow() == null || Client.RENDERER == null) return;
        float w = Math.max(Math.min(drag.width, 160), 60);
        float h = 13;
        float x = drag.x, y = drag.y;
        drag.width = w;
        drag.height = h;
        hovered = MathUtility.mouseIn(x, y, w, h, mouseX, mouseY);
        dim = 1f;
        ClientRendererFacade.rect(x, y, w, h, 4, argb(withAlpha(COL_CARD, 0.35f * (hovered ? 1.6f : 1f))));
        ClientRendererFacade.outline(x, y, w, h, 0.6f, 4, argb(withAlpha(COL_BORDER, 0.6f)));
        String label = name + (hovered ? " — СКМ: показать" : " (скрыт)");
        drawTextCentered(label, x + w / 2f, y + (h - 6) / 2f, withAlpha(COL_TEXT_DIM, 0.9f), 5.5f);
    }

    public void save(StringBuilder sb) {
        sb.append(name).append('=').append(drag.x).append(',').append(drag.y)
                .append(',').append(scaleX).append(',').append(scaleY).append(';');
    }

    public void load(String data) {
        // data = "x,y[,scaleX[,scaleY]]" — legacy "x,y,scale" maps to both axes
        String[] parts = data.split(",");
        if (parts.length < 2) return;
        try {
            drag.x = Float.parseFloat(parts[0]);
            drag.y = Float.parseFloat(parts[1]);
            if (parts.length > 2) {
                scaleX = Math.max(MIN_SCALE, Math.min(MAX_SCALE, Float.parseFloat(parts[2])));
                scaleY = parts.length > 3
                        ? Math.max(MIN_SCALE, Math.min(MAX_SCALE, Float.parseFloat(parts[3])))
                        : scaleX;
            }
        } catch (NumberFormatException ignored) {
        }
    }
}
