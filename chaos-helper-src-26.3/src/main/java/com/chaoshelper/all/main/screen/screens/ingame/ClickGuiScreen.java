package com.chaoshelper.all.main.screen.screens.ingame;

import com.chaoshelper.Client;
import com.chaoshelper.all.main.module.modules.Category;
import com.chaoshelper.all.main.module.modules.Module;
import com.chaoshelper.all.main.module.settings.Setting;
import com.chaoshelper.all.main.module.settings.impl.button.ButtonSetting;
import com.chaoshelper.all.main.module.settings.impl.checkbox.CheckBox;
import com.chaoshelper.all.main.module.settings.impl.enumsetting.EnumSetting;
import com.chaoshelper.all.main.module.settings.impl.slider.SliderSetting;
import com.chaoshelper.all.main.module.settings.impl.text.TextSetting;
import com.chaoshelper.all.utils.animations.Animation;
import com.chaoshelper.all.utils.other.Lang;
import com.chaoshelper.all.utils.animations.Easings;
import com.chaoshelper.api.configs.Configs;
import com.chaoshelper.api.render.ClientRendererFacade;
import com.chaoshelper.api.render.UiTransform;
import com.chaoshelper.api.render.system.IconUse;
import com.chaoshelper.api.render.system.TextureUse;
import com.chaoshelper.api.render.system.sys2d.CRenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Vector4f;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * ClickGUI — dark graphite theme (mockup style): icon sidebar, module cards
 * with inline expandable settings, bottom search pill, yellow accent.
 */
public class ClickGuiScreen extends Screen {

    public ClickGuiScreen() {
        super(Text.literal("ClickGUI"));
    }

    // ---------- palette ----------
    private static final Color COL_BG = new Color(23, 23, 23);
    private static final Color COL_SIDEBAR = new Color(21, 21, 21);
    private static final Color COL_SIDEBAR_LINE = new Color(32, 32, 32);
    private static final Color COL_LOGO_BG = new Color(18, 18, 18);
    private static final Color COL_LOGO_BORDER = new Color(42, 42, 42);
    private static final Color COL_NAV_ACT = new Color(34, 34, 34);
    private static final Color COL_NAV_ACT_BORDER = new Color(50, 50, 50);
    private static final Color COL_NAV_HOVER = new Color(30, 30, 30);
    private static final Color COL_ICON_DIM = new Color(107, 110, 117);
    private static final Color COL_ICON_TXT = new Color(228, 228, 231);
    private static final Color COL_CARD = new Color(34, 34, 34);
    private static final Color COL_CARD_BORDER = new Color(43, 43, 43);
    private static final Color COL_TEXT = new Color(244, 244, 245);
    private static final Color COL_MUTED = new Color(119, 122, 128);
    private static final Color COL_FAINT = new Color(138, 141, 147);
    private static final Color COL_ACCENT = new Color(250, 204, 21);
    private static final Color COL_ACCENT_SOFT = new Color(250, 204, 21, 46);
    private static final Color COL_TRACK = new Color(58, 58, 58);
    private static final Color COL_CONTROL = new Color(27, 27, 27);
    private static final Color COL_CONTROL_BORDER = new Color(53, 53, 53);
    private static final Color COL_KNOB = new Color(35, 35, 38);
    private static final Color COL_SEARCH_BG = new Color(32, 32, 32);
    private static final Color COL_SEARCH_BORDER = new Color(45, 45, 45);
    private static final Color COL_CHIP = new Color(41, 41, 41);
    private static final Color COL_CHIP_BORDER = new Color(53, 53, 53);
    private static final Color COL_BTN = new Color(42, 42, 42);
    private static final Color COL_BTN_BORDER = new Color(56, 56, 56);
    private static final Color COL_FOOTER = new Color(28, 28, 30);
    private static final Color COL_FOOTER_BORDER = new Color(45, 45, 48);

    private static final Identifier LOGO_TEX = Identifier.of("chaos-helper", "images/logo.png");
    private static final int LOGO_COLS = 11, LOGO_ROWS = 8, LOGO_FRAMES = 88;
    private static final long LOGO_FRAME_MS = 100;
    private static boolean logoTexTried;

    private static final float SIDEBAR_W = 64;
    private static final float BOTTOM_H = 58;
    private static final float CARD_GAP = 12;
    private static final float CARD_R = 6;
    private static final float HEADER_H = 54;

    // ---------- state ----------
    private final Animation openAnim = new Animation();
    private int activeCategory = -1; // -1 = all
    private String searchText = "";
    private boolean searchFocused;
    private boolean draggingScroll;
    private float dragStartY, scrollStart;
    private float scrollTarget, scrollOffset;
    private final Set<Module> expanded = new HashSet<>();
    private final Map<Module, Animation> expandAnims = new HashMap<>();
    private final Map<Object, Animation> hoverAnims = new HashMap<>();
    private final Map<Object, Animation> toggleAnims = new HashMap<>();
    private final Map<Object, Animation> navAnims = new HashMap<>();
    private SliderSetting draggedSlider;
    private float draggedSliderX, draggedSliderW;
    private TextSetting editingText;
    private Module listeningModule;
    private float contentHeight;
    private final List<CardLayout> lastLayout = new ArrayList<>();

    private record CardLayout(Module module, float x, float y, float w, float h,
                              float settingsY, float settingsH) {}

    // ---------- helpers ----------

    private static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    private static float textY(float y, float h, float size) {
        return y + h / 2f - size * 0.45f;
    }

    private static float footerY(float py, float ph) {
        return py + ph - BOTTOM_H - 8;
    }

    private static float cardsBottom(float py, float ph) {
        return footerY(py, ph) - 10;
    }

    private void ensureLogoTexture() {
        if (logoTexTried) return;
        logoTexTried = true;
        try {
            var res = this.client.getResourceManager().getResource(LOGO_TEX);
            if (res.isEmpty()) return;
            try (var in = res.get().getInputStream()) {
                NativeImage img = NativeImage.read(in);
                var tex = new NativeImageBackedTexture(() -> "chaos_helper_logo", img);
                this.client.getTextureManager().registerTexture(LOGO_TEX, tex);
                tex.upload();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void renderLogo(float lx, float ly, float ls, int ga) {
        ensureLogoTexture();
        int frame = (int) ((System.currentTimeMillis() / LOGO_FRAME_MS) % LOGO_FRAMES);
        int col = frame % LOGO_COLS, row = frame / LOGO_COLS;
        Vector4f uv2 = new Vector4f(col / (float) LOGO_COLS, row / (float) LOGO_ROWS,
                (col + 1) / (float) LOGO_COLS, (row + 1) / (float) LOGO_ROWS);
        float s = ls - 4;
        Color w = alpha(Color.WHITE, ga);
        Client.RENDERER.texture(LOGO_TEX, lx + 2, ly + 2, s, s, 0f, uv2,
                new Vector4f(6), w, w, w, w);
    }

    private <K> Animation animFor(Map<K, Animation> map, K key) {
        return map.computeIfAbsent(key, k -> new Animation());
    }

    private void setAnim(Animation a, double target, double dur) {
        a.run(target, dur, Easings.CUBIC_OUT);
    }

    private IconUse iconForCategory(int index) {
        if (index < 0) return IconUse.HOME;
        return switch (Category.values()[index]) {
            case MODERATION -> IconUse.PERSONS;
            case CHAT -> IconUse.KEYBOARD;
            case MISC -> IconUse.MISC;
        };
    }

    private String keyName(int key) {
        if (key == -1) return "None";
        try {
            var k = net.minecraft.client.util.InputUtil.fromKeyCode(key, 0);
            return Text.translatable(k.getTranslationKey()).getString();
        } catch (Exception e) {
            return "Key " + key;
        }
    }

    private List<Module> visibleModules() {
        List<Module> out = new ArrayList<>();
        String q = searchText.trim().toLowerCase(Locale.ROOT);
        for (Module m : Client.MODULES.getModules()) {
            if (!q.isEmpty()) {
                String hay = (m.getName() + " " + m.getDescription()).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            } else if (activeCategory >= 0 && m.getCategory() != Category.values()[activeCategory]) {
                continue;
            }
            out.add(m);
        }
        return out;
    }

    private float settingsHeight(Module m) {
        float h = 10;
        for (Setting<?> s : m.allSettings()) {
            if (!s.getVisible().get()) continue;
            h += switch (s) {
                case SliderSetting sl -> 36;
                case ButtonSetting b -> 38;
                case CheckBox c -> 28;
                case EnumSetting<?> e -> 30;
                case TextSetting t -> 30;
                default -> 8;
            };
        }
        return h;
    }

    private void layoutCards(float lx, float ly, float lw, float lb) {
        lastLayout.clear();
        contentHeight = 0;
        float y = ly - scrollOffset;
        for (Module m : visibleModules()) {
            Animation ea = expandAnims.computeIfAbsent(m, k -> new Animation());
            ea.update();
            float prog = (float) ea.get();
            float sh = m.allSettings().isEmpty() ? 0 : settingsHeight(m) * prog;
            float h = HEADER_H + sh + (prog > 0.01f ? 10 : 0);
            if (y + h >= ly && y <= lb) {
                lastLayout.add(new CardLayout(m, lx, y, lw, h, y + HEADER_H + 4, sh));
            }
            y += h + CARD_GAP;
            contentHeight = y - ly + scrollOffset;
        }
    }

    // ---------- render ----------

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        openAnim.update();
        expandAnims.values().forEach(Animation::update);
        hoverAnims.values().forEach(Animation::update);
        toggleAnims.values().forEach(Animation::update);
        navAnims.values().forEach(Animation::update);
        scrollOffset += (scrollTarget - scrollOffset) * 0.35f;

        float t = Math.min(1f, openAnim.get());
        float ease = 1f - (float) Math.pow(1f - t, 3f);
        int ga = (int) (255 * ease);

        float pw = Math.min(960, this.width - 16) * (0.94f + 0.06f * ease);
        float ph = Math.min(580, this.height - 16) * (0.94f + 0.06f * ease);
        float px = this.width / 2f - pw / 2f;
        float py = this.height / 2f - ph / 2f + (1f - ease) * 14f;

        context.fill(0, 0, this.width, this.height, (int) (110 * ease) << 24);

        Client.RENDERER.getCrenderSystem().layer(CRenderSystem.RenderLayer.OVERLAY);
        Client.RENDERER.getCrenderSystem().disableScissor();

        float scX = Configs.clickGuiScaleX, scY = Configs.clickGuiScaleY;
        int lmx = (int) Math.round(toLocalX(mouseX));
        int lmy = (int) Math.round(toLocalY(mouseY));

        // panel — scaled around its center
        try (UiTransform uiT = new UiTransform(px + pw / 2f, py + ph / 2f, scX, scY)) {
            ClientRendererFacade.rect(px, py, pw, ph, 10, alpha(COL_BG, ga));
            ClientRendererFacade.outline(px, py, pw, ph, 0.7f, 10, alpha(COL_SEARCH_BORDER, ga));

            renderSidebar(px, py, pw, ph, lmx, lmy, ease, ga);
            renderContent(px, py, pw, ph, lmx, lmy, ease, ga);
        }
        if (GuiScale.hoverNear(mouseX, mouseY, px + pw / 2f, py + ph / 2f, pw * scX, ph * scY)) {
            GuiScale.drawEdgeHandles(px + pw / 2f, py + ph / 2f, pw * scX, ph * scY, ga);
        }

        super.render(context, mouseX, mouseY, delta);
    }

    private void renderSidebar(float px, float py, float pw, float ph,
                               int mouseX, int mouseY, float ease, int ga) {
        float sx = px, sw = SIDEBAR_W;
        ClientRendererFacade.rect(sx, py, sw, ph, new org.joml.Vector4f(10, 10, 0, 0), alpha(COL_SIDEBAR, ga));
        ClientRendererFacade.rect(sx + sw - 1, py, 1, ph, 0, alpha(COL_SIDEBAR_LINE, ga));

        // logo
        float lx = sx + 10, ly = py + 14, ls = 44;
        ClientRendererFacade.rect(lx, ly, ls, ls, 6, alpha(COL_LOGO_BG, ga));
        ClientRendererFacade.outline(lx, ly, ls, ls, 0.6f, 6, alpha(COL_LOGO_BORDER, ga));
        renderLogo(lx, ly, ls, ga);

        // nav: All + categories
        int count = Category.values().length + 1;
        for (int i = 0; i < count; i++) {
            int cat = i - 1;
            float ny = py + 74 + i * 52;
            float ns = 44;
            boolean active = activeCategory == cat;
            boolean hovered = mouseX >= lx && mouseX <= lx + ns && mouseY >= ny && mouseY <= ny + ns;
            Animation a = animFor(navAnims, cat);
            setAnim(a, active ? 1 : 0, 0.18);
            float av = a.get();
            if (active || hovered) {
                Color bg = active ? alpha(COL_NAV_ACT, (int) (ga * Math.max(av, hovered ? 0.6 : 0)))
                        : alpha(COL_NAV_HOVER, (int) (ga * 0.6));
                ClientRendererFacade.rect(lx, ny, ns, ns, 6, bg);
            }
            if (active) {
                ClientRendererFacade.outline(lx, ny, ns, ns, 0.6f, 6, alpha(COL_NAV_ACT_BORDER, ga));
            }
            Color ic = active ? COL_ICON_TXT : (hovered ? alpha(COL_ICON_TXT, 200) : COL_ICON_DIM);
            Client.RENDERER.text(iconForCategory(cat), lx + ns / 2f - 11, ny + ns / 2f - 8,
                    TextureUse.ICONS, 16, alpha(ic, ga));
        }

        // reset-size button (GUI panels + HUD elements)
        float bx = sx + 10, bw = sw - 20, bh = 30;
        float by = py + ph - 56;
        boolean bhov = mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + bh;
        Animation ba = animFor(hoverAnims, "resetSize");
        setAnim(ba, bhov ? 1 : 0, 0.15);
        ClientRendererFacade.rect(bx, by, bw, bh, 6, alpha(COL_CONTROL, ga));
        ClientRendererFacade.outline(bx, by, bw, bh, 0.6f, 6,
                alpha(bhov ? new Color(80, 80, 85) : COL_CONTROL_BORDER, ga));
        Client.RENDERER.text(IconUse.REFRESH, bx + bw / 2f - 7, by + bh / 2f - 7,
                TextureUse.ICONS, 14, alpha(bhov ? COL_ICON_TXT : COL_ICON_DIM, ga));
    }


    private void renderContent(float px, float py, float pw, float ph,
                               int mouseX, int mouseY, float ease, int ga) {
        float cx = px + SIDEBAR_W;
        float cw = pw - SIDEBAR_W;

        // cards area
        float lx = cx + 16, lw = cw - 32;
        float ly = py + 16;
        float lb = cardsBottom(py, ph);

        layoutCards(lx, ly, lw, lb);

        var crs = Client.RENDERER.getCrenderSystem();
        crs.push(lx - 8, ly, lw + 16, lb - ly);
        try {
            int ci = 0;
            for (CardLayout card : lastLayout) {
                float ct = Math.min(1f, Math.max(0f, (ease * 1.6f - ci * 0.05f)));
                float ce = 1f - (float) Math.pow(1f - ct, 3f);
                renderCard(card, mouseX, mouseY, ease, (int) (ga * ce));
                ci++;
            }
        } finally {
            crs.pop();
        }

        // floating bottom bar with search pill
        float fy = footerY(py, ph), fh = BOTTOM_H;
        float fx = cx + 10, fw = cw - 20;
        ClientRendererFacade.rect(fx, fy, fw, fh, 10, alpha(COL_FOOTER, ga));
        ClientRendererFacade.outline(fx, fy, fw, fh, 0.6f, 10, alpha(COL_FOOTER_BORDER, ga));

        float sw = 320, sh = 40;
        float sx = fx + fw / 2f - sw / 2f;
        float sy = fy + (fh - sh) / 2f;
        ClientRendererFacade.rect(sx, sy, sw, sh, 10, alpha(COL_SEARCH_BG, ga));
        ClientRendererFacade.outline(sx, sy, sw, sh, 0.6f, 10,
                alpha(searchFocused ? new Color(120, 120, 125) : COL_SEARCH_BORDER, ga));
        Client.RENDERER.text(IconUse.SEARCH, sx + 11, textY(sy, sh, 8), TextureUse.ICONS, 8,
                alpha(searchFocused ? COL_MUTED : COL_FAINT, ga));

        String shown = searchText.isEmpty() && !searchFocused ? Lang.t("Поиск......", "Search......") : searchText;
        Color tc = searchText.isEmpty() && !searchFocused ? COL_FAINT : COL_TEXT;
        Client.RENDERER.text(shown, sx + 28, textY(sy, sh, 7), TextureUse.SFMEDIUM, 7, alpha(tc, ga));
        if (searchFocused && System.currentTimeMillis() % 1000 < 500) {
            float tw = Client.RENDERER.textWidth(searchText, TextureUse.SFMEDIUM, 7);
            ClientRendererFacade.rect(sx + 28 + tw + 1, sy + 10, 1.4f, sh - 20, 0, alpha(COL_TEXT, ga));
        }
    }

    private void renderCard(CardLayout card, int mouseX, int mouseY, float ease, int ga) {
        Module m = card.module();
        float x = card.x(), y = card.y(), w = card.w(), h = card.h();
        if (h < 4) return;

        boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
        Animation ha = animFor(hoverAnims, m);
        setAnim(ha, hovered ? 1 : 0, 0.15);

        ClientRendererFacade.rect(x, y, w, h, CARD_R, alpha(COL_CARD, ga));
        ClientRendererFacade.outline(x, y, w, h, 0.6f, CARD_R, alpha(COL_CARD_BORDER, ga));

        // header
        Client.RENDERER.text(iconForCategory(m.getCategory().ordinal()), x + 13, y + 17,
                TextureUse.ICONS, 9, alpha(COL_FAINT, ga));
        Client.RENDERER.text(m.getName(), x + 34, y + 12, TextureUse.SFMEDIUM, 7.6f, alpha(COL_TEXT, ga));
        String desc = Lang.disp(m.getDescription());
        if (desc != null && !desc.isEmpty()) {
            Client.RENDERER.text(trim(desc, w * 0.5f), x + 34, y + 27, TextureUse.SFMEDIUM, 5.8f, alpha(COL_MUTED, ga));
        }

        // bind chip
        float bw = 52, bh = 20;
        float bx = x + w - 14 - 40 - 8 - bw;
        float by = y + (HEADER_H - bh) / 2f;
        boolean listening = listeningModule == m;
        boolean bindHover = mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + bh;
        Animation bhA = animFor(hoverAnims, "bind" + m.getName());
        setAnim(bhA, bindHover ? 1 : 0, 0.12);
        ClientRendererFacade.rect(bx, by, bw, bh, 5, alpha(COL_CONTROL, ga));
        ClientRendererFacade.outline(bx, by, bw, bh, 0.6f, 5,
                alpha(listening ? COL_ACCENT : (bindHover ? new Color(80, 80, 85) : COL_CONTROL_BORDER), ga));
        String kt = listening ? "..." : keyName(m.getKey());
        float ktw = Client.RENDERER.textWidth(kt, TextureUse.SFMEDIUM, 5.8f);
        Client.RENDERER.text(kt, bx + bw / 2f - ktw / 2f, textY(by, bh, 5.8f),
                TextureUse.SFMEDIUM, 5.8f, alpha(listening ? COL_ACCENT : COL_FAINT, ga));

        // toggle
        float tw = 40, th = 20;
        float tx = x + w - 14 - tw;
        float ty = y + (HEADER_H - th) / 2f;
        boolean enabled = m.isEnabled();
        Animation t = animFor(toggleAnims, m);
        setAnim(t, enabled ? 1 : 0, 0.2);
        float tv = t.get();
        Color track = alpha(enabled ? COL_ACCENT : COL_TRACK, (int) (ga * (0.6 + 0.4 * tv)));
        ClientRendererFacade.rect(tx, ty, tw, th, th / 2f, track);
        float knob = 14;
        float kx = tx + 3 + (tw - knob - 6) * tv;
        ClientRendererFacade.rect(kx, ty + 3, knob, knob, knob / 2f, alpha(COL_KNOB, ga));

        // settings
        float prog = expandAnims.containsKey(m) ? (float) expandAnims.get(m).get() : 0;
        if (prog > 0.01f && card.settingsH() > 0) {
            int setAlpha = (int) (ga * prog);
            var crs = Client.RENDERER.getCrenderSystem();
            float sx = x + 14, sw = w - 28;
            crs.push(sx - 4, card.settingsY(), sw + 8, card.settingsH());
            try {
                float cy = card.settingsY() + 4 - (1f - prog) * 6f;
                for (Setting<?> s : m.allSettings()) {
                    if (!s.getVisible().get()) continue;
                    cy = drawSetting(s, sx, sw, cy, mouseX, mouseY, setAlpha);
                }
            } finally {
                crs.pop();
            }
        }
    }

    private float drawSetting(Setting<?> s, float x, float w, float y, int mouseX, int mouseY, int ga) {
        if (s instanceof CheckBox cb) {
            boolean hovered = mouseY >= y && mouseY <= y + 28 && mouseX >= x && mouseX <= x + w;
            Animation h = animFor(hoverAnims, cb);
            setAnim(h, hovered ? 1 : 0, 0.12);
            if (hovered) ClientRendererFacade.rect(x - 4, y, w + 8, 28, 5, alpha(new Color(255, 255, 255, 10), ga));
            boolean on = cb.get();
            Animation t = animFor(toggleAnims, cb);
            setAnim(t, on ? 1 : 0, 0.18);
            float tv = t.get();
            Client.RENDERER.text(Lang.disp(cb.getName()), x, textY(y, 28, 6.4f), TextureUse.SFMEDIUM, 6.4f,
                    alpha(on ? COL_TEXT : COL_MUTED, ga));
            float sw = 30, sh = 15;
            float sx = x + w - sw, sy = y + (28 - sh) / 2f;
            ClientRendererFacade.rect(sx, sy, sw, sh, sh / 2f, alpha(on ? COL_ACCENT : COL_TRACK, (int) (ga * (0.55 + 0.45 * tv))));
            ClientRendererFacade.rect(sx + 2 + (sw - 10 - 4) * tv, sy + 2.5f, 10, 10, 5, alpha(COL_KNOB, ga));
            return y + 28;
        }
        if (s instanceof SliderSetting sl) {
            float v = sl.get();
            float ratio = (v - sl.min) / (sl.max - sl.min);
            Client.RENDERER.text(Lang.disp(sl.getName()), x, y + 2, TextureUse.SFMEDIUM, 6.4f, alpha(COL_TEXT, ga));
            String val = fmt(v);
            Client.RENDERER.text(val, x + w - Client.RENDERER.textWidth(val, TextureUse.SFMEDIUM, 6.4f), y + 2,
                    TextureUse.SFMEDIUM, 6.4f, alpha(COL_ACCENT, ga));
            float by = y + 18;
            ClientRendererFacade.rect(x, by, w, 5, 2.5f, alpha(COL_TRACK, ga));
            ClientRendererFacade.rect(x, by, Math.max(5, w * ratio), 5, 2.5f, alpha(COL_ACCENT, ga));
            float kx = x + w * ratio - 5.5f;
            ClientRendererFacade.rect(kx - 1.5f, by - 4, 14, 13, 6.5f, alpha(COL_ACCENT, ga));
            ClientRendererFacade.rect(kx, by - 3, 11, 11, 5.5f, alpha(Color.WHITE, ga));
            return y + 36;
        }
        if (s instanceof EnumSetting<?> en) {
            String val = String.valueOf(en.get());
            Client.RENDERER.text(Lang.disp(en.getName()), x, textY(y, 30, 6.4f), TextureUse.SFMEDIUM, 6.4f, alpha(COL_TEXT, ga));
            String label = "> " + val;
            float tw = Client.RENDERER.textWidth(label, TextureUse.SFMEDIUM, 5.8f);
            float cw = tw + 18, ch = 20;
            float cx = x + w - cw, cy = y + (30 - ch) / 2f;
            ClientRendererFacade.rect(cx, cy, cw, ch, 5, alpha(COL_CHIP, ga));
            ClientRendererFacade.outline(cx, cy, cw, ch, 0.5f, 5, alpha(COL_CHIP_BORDER, ga));
            Client.RENDERER.text(label, cx + 9, textY(cy, ch, 5.8f), TextureUse.SFMEDIUM, 5.8f, alpha(COL_FAINT, ga));
            return y + 30;
        }
        if (s instanceof ButtonSetting btn) {
            ClientRendererFacade.rect(x, y, w, 32, 8, alpha(COL_BTN, ga));
            ClientRendererFacade.outline(x, y, w, 32, 0.6f, 8, alpha(COL_BTN_BORDER, ga));
            String label = Lang.disp(btn.getName());
            float tw = Client.RENDERER.textWidth(label, TextureUse.SFMEDIUM, 6.8f);
            Client.RENDERER.text(label, x + w / 2f - tw / 2f, textY(y, 32, 6.8f),
                    TextureUse.SFMEDIUM, 6.8f, alpha(COL_TEXT, ga));
            return y + 38;
        }
        if (s instanceof TextSetting tx) {
            boolean editing = editingText == tx;
            Client.RENDERER.text(Lang.disp(tx.getName()), x, textY(y, 30, 6.4f), TextureUse.SFMEDIUM, 6.4f, alpha(COL_TEXT, ga));
            float vw = w * 0.55f, vh = 20;
            float vx = x + w - vw, vy = y + (30 - vh) / 2f;
            ClientRendererFacade.rect(vx, vy, vw, vh, 5, alpha(editing ? new Color(40, 40, 44) : COL_CONTROL, ga));
            ClientRendererFacade.outline(vx, vy, vw, vh, 0.6f, 5,
                    alpha(editing ? new Color(120, 120, 125) : COL_CONTROL_BORDER, ga));
            String val = trim(tx.get() + (editing ? "_" : ""), vw - 12);
            Client.RENDERER.text(val, vx + 6, textY(vy, vh, 5.8f), TextureUse.SFMEDIUM, 5.8f,
                    alpha(editing ? COL_TEXT : COL_MUTED, ga));
            return y + 30;
        }
        return y + 8;
    }

    private String trim(String s, float maxW) {
        if (Client.RENDERER.textWidth(s, TextureUse.SFMEDIUM, 5.8f) <= maxW) return s;
        while (s.length() > 1 && Client.RENDERER.textWidth(s + "...", TextureUse.SFMEDIUM, 5.8f) > maxW) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "...";
    }

    private static String fmt(float v) {
        return v == Math.floor(v) && !Float.isInfinite(v) ? String.valueOf((int) v)
                : String.format(Locale.ROOT, "%.1f", v);
    }

    // ---------- gui scale (Ctrl+wheel) ----------

    private double panelCenterX() {
        return this.width / 2.0;
    }

    private double panelCenterY() {
        float t = Math.min(1f, openAnim.get());
        float ph = Math.min(580, this.height - 16) * (0.94f + 0.06f * t);
        float py = this.height / 2f - ph / 2f + (1f - t) * 14f;
        return py + ph / 2.0;
    }

    private double toLocalX(double mx) {
        return GuiScale.toLocal(mx, panelCenterX(), Configs.clickGuiScaleX);
    }

    private double toLocalY(double my) {
        return GuiScale.toLocal(my, panelCenterY(), Configs.clickGuiScaleY);
    }

    private void applyGuiScale(double vertical) {
        Configs.clickGuiScaleX = GuiScale.step(Configs.clickGuiScaleX, vertical);
        Configs.clickGuiScaleY = GuiScale.step(Configs.clickGuiScaleY, vertical);
        Configs.save();
    }

    private void resetGuiAndHudSizes() {
        Configs.clickGuiScaleX = Configs.clickGuiScaleY = 1f;
        Configs.autoBanScreenScaleX = Configs.autoBanScreenScaleY = 1f;
        Configs.actionLogScaleX = Configs.actionLogScaleY = 1f;
        if (Client.HUD != null) Client.HUD.resetScales();
        Configs.save();
    }

    private int edgeResize = 0;

    /** 0=none, 1=right arrow (width), 2=top arrow (height). Screen coords. */
    private int edgeResizeAt(double sx, double sy) {
        double cx = panelCenterX(), cy = panelCenterY();
        double pw = panelW() * Configs.clickGuiScaleX;
        double ph = panelH() * Configs.clickGuiScaleY;
        if (GuiScale.rightZone(sx, sy, cx, cy, pw, ph)) return 1;
        if (GuiScale.topZone(sx, sy, cx, cy, pw, ph)) return 2;
        return 0;
    }

    // ---------- input ----------

    private float panelX() {
        float t = Math.min(1f, openAnim.get());
        float pw = Math.min(960, this.width - 16) * (0.94f + 0.06f * t);
        return this.width / 2f - pw / 2f;
    }

    private float panelY() {
        float t = Math.min(1f, openAnim.get());
        float ph = Math.min(580, this.height - 16) * (0.94f + 0.06f * t);
        return this.height / 2f - ph / 2f + (1f - t) * 14f;
    }

    private float panelW() {
        float t = Math.min(1f, openAnim.get());
        return Math.min(960, this.width - 16) * (0.94f + 0.06f * t);
    }

    private float panelH() {
        float t = Math.min(1f, openAnim.get());
        return Math.min(580, this.height - 16) * (0.94f + 0.06f * t);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (openAnim.get() < 0.7f) return true;
        edgeResize = edgeResizeAt(mouseX, mouseY);
        if (edgeResize != 0) return true;
        double mx = toLocalX(mouseX), my = toLocalY(mouseY);

        float px = panelX(), py = panelY(), pw = panelW(), ph = panelH();

        if (mx < px || mx > px + pw || my < py || my > py + ph) {
            if (listeningModule != null) { listeningModule = null; return true; }
            close();
            return true;
        }

        // sidebar nav
        float sx = px;
        if (mx >= sx && mx <= sx + SIDEBAR_W && my >= py && my <= py + ph) {
            int count = Category.values().length + 1;
            for (int i = 0; i < count; i++) {
                int cat = i - 1;
                float ny = py + 74 + i * 52;
                if (my >= ny && my <= ny + 44 && mx >= px + 10 && mx <= px + 54) {
                    activeCategory = cat;
                    searchText = "";
                    searchFocused = false;
                    scrollTarget = 0;
                    return true;
                }
            }
            // reset-size button
            float bx = px + 10, bw = SIDEBAR_W - 20, bh = 30, by = py + ph - 56;
            if (my >= by && my <= by + bh && mx >= bx && mx <= bx + bw) {
                resetGuiAndHudSizes();
                return true;
            }
            // configs / avatar area — ignore
            if (my >= py + ph - 130) return true;
        }

        // search pill
        float cx = px + SIDEBAR_W;
        float cw = pw - SIDEBAR_W;
        float sw = 320, sh = 40;
        float srx = cx + cw / 2f - sw / 2f;
        float sry = footerY(py, ph) + (BOTTOM_H - sh) / 2f;
        if (mx >= srx && mx <= srx + sw && my >= sry && my <= sry + sh) {
            searchFocused = !searchFocused;
            editingText = null;
            return true;
        }
        searchFocused = false;

        // cards
        if (lastLayout.isEmpty()) {
            // clicked empty area — start drag scroll if inside list region
            float lx = cx + 16, ly = py + 16, lb = cardsBottom(py, ph);
            if (mx >= lx && mx <= lx + cw - 32 && my >= ly && my <= lb) {
                draggingScroll = true;
                dragStartY = (float) my;
                scrollStart = scrollTarget;
            }
            return true;
        }

        for (CardLayout card : lastLayout) {
            Module m = card.module();
            float x = card.x(), y = card.y(), w = card.w();
            if (my < y || my > y + card.h() || mx < x || mx > x + w) continue;

            // bind chip
            float bw = 52, bh = 20;
            float bx = x + w - 14 - 40 - 8 - bw;
            float by = y + (HEADER_H - bh) / 2f;
            if (my >= by && my <= by + bh && mx >= bx && mx <= bx + bw) {
                listeningModule = (listeningModule == m) ? null : m;
                return true;
            }
            // toggle
            float tx = x + w - 14 - 40, ty = y + (HEADER_H - 20) / 2f;
            if (my >= ty && my <= ty + 20 && mx >= tx && mx <= tx + 40) {
                m.toggle();
                return true;
            }
            // header → toggle expand
            if (my <= y + HEADER_H) {
                if (expanded.contains(m)) {
                    expanded.remove(m);
                    setAnim(expandAnims.computeIfAbsent(m, k -> new Animation()), 0, 0.2);
                } else {
                    expanded.add(m);
                    Animation a = expandAnims.computeIfAbsent(m, k -> new Animation());
                    a.set(0);
                    a.run(1, 0.22, Easings.CUBIC_OUT);
                }
                return true;
            }
            // settings area
            if (card.settingsH() > 0 && my > card.settingsY() - 8) {
                if (handleSettingsClick(m, x + 14, w - 28, card.settingsY(), mx, my)) return true;
            }
            return true;
        }

        // empty space inside list → drag scroll
        float lx = cx + 16, ly = py + 16, lb = cardsBottom(py, ph);
        if (mx >= lx && mx <= lx + cw - 32 && my >= ly && my <= lb) {
            draggingScroll = true;
            dragStartY = (float) my;
            scrollStart = scrollTarget;
        }
        editingText = null;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean handleSettingsClick(Module m, float x, float w, float y0, double mx, double my) {
        float cy = y0 + 4;
        for (Setting<?> s : m.allSettings()) {
            if (!s.getVisible().get()) continue;
            float sh = switch (s) {
                case SliderSetting sl -> 36;
                case ButtonSetting b -> 38;
                case CheckBox c -> 28;
                case EnumSetting<?> e -> 30;
                case TextSetting t -> 30;
                default -> 8;
            };
            if (my >= cy && my <= cy + sh && mx >= x - 4 && mx <= x + w + 4) {
                if (s instanceof CheckBox cb) { cb.set(!cb.get()); return true; }
                if (s instanceof SliderSetting sl) {
                    draggedSlider = sl;
                    draggedSliderX = x; draggedSliderW = w;
                    applySlider(sl, mx);
                    return true;
                }
                if (s instanceof EnumSetting<?> en) { en.next(); return true; }
                if (s instanceof ButtonSetting btn) { btn.press(); return true; }
                if (s instanceof TextSetting tx) {
                    editingText = tx;
                    searchFocused = false;
                    return true;
                }
                return true;
            }
            cy += sh;
        }
        return false;
    }

    private void applySlider(SliderSetting sl, double mx) {
        float ratio = (float) ((mx - draggedSliderX) / draggedSliderW);
        ratio = Math.max(0, Math.min(1, ratio));
        sl.set(sl.min + ratio * (sl.max - sl.min));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double offsetX, double offsetY) {
        if (edgeResize != 0) {
            if (edgeResize == 1) {
                Configs.clickGuiScaleX = GuiScale.clamp((float) (2 * Math.abs(mouseX - panelCenterX()) / panelW()));
            } else {
                Configs.clickGuiScaleY = GuiScale.clamp((float) (2 * Math.abs(mouseY - panelCenterY()) / panelH()));
            }
            return true;
        }
        if (draggedSlider != null) {
            applySlider(draggedSlider, toLocalX(mouseX));
            return true;
        }
        if (draggingScroll) {
            scrollTarget = scrollStart + (dragStartY - (float) toLocalY(mouseY));
            scrollTarget = Math.max(0, scrollTarget);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (edgeResize != 0) Configs.save();
            edgeResize = 0;
            draggedSlider = null;
            draggingScroll = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (GuiScale.ctrlDown()) {
            applyGuiScale(verticalAmount);
            return true;
        }
        double lmx = toLocalX(mouseX), lmy = toLocalY(mouseY);
        float px = panelX(), py = panelY(), pw = panelW(), ph = panelH();
        if (lmx >= px && lmx <= px + pw && lmy >= py && lmy <= py + ph) {
            scrollTarget = Math.max(0, scrollTarget - (float) (verticalAmount * 26));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (chr != 0) {
            if (editingText != null) {
                editingText.set(editingText.get() + chr);
                Configs.save();
                return true;
            }
            if (searchFocused) {
                if (searchText.length() < 64) searchText += chr;
                return true;
            }
        }
        return super.charTyped(chr, modifiers);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (listeningModule != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                listeningModule.setKey(-1);
            } else {
                listeningModule.setKey(key);
            }
            listeningModule = null;
            Configs.save();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (editingText != null) { editingText = null; return true; }
            close();
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (editingText != null && !editingText.get().isEmpty()) {
                String v = editingText.get();
                editingText.set(v.substring(0, v.length() - 1));
                Configs.save();
                return true;
            }
            if (searchFocused && !searchText.isEmpty()) {
                searchText = searchText.substring(0, searchText.length() - 1);
                return true;
            }
        }
        if (key == GLFW.GLFW_KEY_ENTER && editingText != null) {
            editingText = null;
            Configs.save();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public void init() {
        super.init();
        openAnim.set(0);
        openAnim.run(1, 0.28, Easings.CUBIC_OUT);
    }

    /** Затемнение без blur — иначе applyBlur падает с "Can only blur once per frame". */
    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        if (this.client != null && this.client.world != null) {
            this.renderInGameBackground(context);
        } else {
            super.renderBackground(context, mouseX, mouseY, delta);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
