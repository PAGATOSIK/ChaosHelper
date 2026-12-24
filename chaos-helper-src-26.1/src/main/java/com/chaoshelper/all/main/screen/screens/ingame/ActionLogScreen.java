package com.chaoshelper.all.main.screen.screens.ingame;

import com.chaoshelper.Client;
import com.chaoshelper.api.configs.Configs;
import com.chaoshelper.all.main.module.modules.impl.moderation.AutoBan;
import com.chaoshelper.all.utils.other.ActionLog;
import com.chaoshelper.all.utils.other.Lang;
import com.chaoshelper.api.render.ClientRendererFacade;
import com.chaoshelper.api.render.UiTransform;
import com.chaoshelper.api.render.system.TextureUse;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.awt.Color;
import java.util.List;
import org.joml.Vector4f;

/**
 * Two-panel log: BanFriend bans (left) + ChatChecker mutes (right).
 * Keybind: configurable in Controls (default: RIGHT_ALT).
 */
public class ActionLogScreen extends Screen {
    private static final int COL_BG = 0xE6171717;
    private static final int COL_HEADER = 0xE0212124;
    private static final int COL_LINE = 0xFFFACC15;
    private static final int COL_CARD = 0x66222222;
    private static final int COL_CARD_HOVER = 0xAA333333;
    private static final int COL_BTN = 0xC03A3A3A;
    private static final int COL_BTN_HOVER = 0xE04A4A4A;
    private static final int COL_BTN2 = 0xC03A3A3A;
    private static final int COL_BTN2_HOVER = 0xE04A4A4A;
    private static final int COL_BTN3 = 0xC03A3A3A;
    private static final int COL_BTN3_HOVER = 0xE04A4A4A;
    private static final int COL_TEXT = 0xFFE4E4E7;
    private static final int COL_DIM = 0xFF8A8D93;
    private static final int COL_WHITE = 0xFFFFFFFF;
    private static final int COL_GREEN = 0xFF55D6AA;
    private static final int COL_PURPLE = 0xFFC084FC;

    private static final int PAD = 8;
    private static final int HEADER_H = 26;
    private static final int ROW_H_BAN = 42;
    private static final int ROW_H_MUTE = 48;
    private static final int BTN_W = 70;
    private static final int BTN_H = 14;

    private int scrollLeft = 0;
    private int scrollRight = 0;
    private float scrollLeftF = 0;
    private float scrollRightF = 0;
    private float anim = 0;
    private long lastTime = -1;
    private int hoveredBan = -1;
    private int hoveredMute = -1;
    private boolean hoverBanBtn = false;
    private boolean hoverMuteBtn = false;
    private boolean hoverRemuteBtn = false;

    public ActionLogScreen() {
        super(Text.literal("Action Log"));
    }

    private static int wa(int color, float alpha) {
        int a = (int) (((color >>> 24) & 0xFF) * alpha);
        return (color & 0x00FFFFFF) | (a << 24);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        if (lastTime < 0) lastTime = now;
        anim = Math.min(1.0f, anim + (now - lastTime) / 180.0f);
        lastTime = now;
        scrollLeftF += (scrollLeft - scrollLeftF) * 0.22f;
        scrollRightF += (scrollRight - scrollRightF) * 0.22f;

        float eased = 1.0f - (1.0f - anim) * (1.0f - anim);
        float fade = Math.min(1.0f, anim * 2.5f);
        int dy = (int) ((1.0f - eased) * 10.0f);

        int w = this.width;
        int h = this.height;
        int panelW = (w - PAD * 3) / 2;
        int panelH = h - PAD * 2;
        int leftX = PAD;
        int rightX = PAD * 2 + panelW;
        int y = PAD + dy;

        ctx.fill(0, 0, w, h, wa(0x88000000, fade));

        float scX = Configs.actionLogScaleX, scY = Configs.actionLogScaleY;
        double cx = w / 2.0, cy = h / 2.0;
        int lmx = (int) Math.round(GuiScale.toLocal(mouseX, cx, scX));
        int lmy = (int) Math.round(GuiScale.toLocal(mouseY, cy, scY));

        try (UiTransform uiT = new UiTransform((float) cx, (float) cy, scX, scY)) {
            renderPanel(ctx, leftX, y, panelW, panelH, Lang.t("BanFriend — запросы бана", "BanFriend — ban requests"), true, scrollLeftF, lmx, lmy, fade);
            renderPanel(ctx, rightX, y, panelW, panelH, Lang.t("Муты — ChatChecker", "Mutes — ChatChecker"), false, scrollRightF, lmx, lmy, fade);
        }
        // scaled bounding box of both panels — arrows only while hovering it
        double bw = (w - PAD * 2) * scX, bh = (h - PAD * 2) * scY;
        if (GuiScale.hoverNear(mouseX, mouseY, cx, cy, bw, bh)) {
            GuiScale.drawEdgeHandles((float) cx, (float) cy, (float) bw, (float) bh, (int) (255 * fade));
        }

        super.render(ctx, mouseX, mouseY, delta);
    }

    // ---------- msdf text helpers (same font as ClickGUI) ----------

    private void drawText(String s, float x, float y, int argb, float size) {
        Client.RENDERER.text(s, x, y, TextureUse.SFMEDIUM, size, new Color(argb, true));
    }

    private float tw(String s, float size) {
        return Client.RENDERER.textWidth(s, TextureUse.SFMEDIUM, size);
    }

    private void renderPanel(DrawContext ctx, int x, int y, int pw, int ph, String title, boolean left, float scrollF, int mx, int my, float fade) {
        ClientRendererFacade.rect(x, y, pw, ph, 10, new Color(wa(COL_BG, fade), true));
        ClientRendererFacade.rect(x, y, pw, HEADER_H, new Vector4f(10, 0, 10, 0), new Color(wa(COL_HEADER, fade), true));
        ClientRendererFacade.rect(x, y + HEADER_H, pw, 1, 0, new Color(wa(COL_LINE, fade), true));

        int tw = (int) this.tw(title, 8);
        drawText(title, x + (pw - tw) / 2f, y + 8, wa(COL_WHITE, fade), 8);

        int contentY = y + HEADER_H + 4;
        int contentH = ph - HEADER_H - 8;
        int first = (int) Math.floor(scrollF);
        float frac = scrollF - first;

        ctx.enableScissor(x + 1, contentY, x + pw - 1, y + ph - 1);
        Client.RENDERER.getCrenderSystem().push(x + 1, contentY, pw - 2, contentH);
        try {
        if (left) {
            List<ActionLog.BanEntry> bans = ActionLog.getBans();
            int rowH = ROW_H_BAN;
            int maxVisible = Math.max(1, contentH / rowH);
            hoveredBan = -1;
            hoverBanBtn = false;
            if (bans.isEmpty()) {
                drawText(Lang.t("Пока пусто", "Empty"), x + 12, contentY + 8, wa(COL_DIM, fade), 6.5f);
                return;
            }
            for (int i = 0; i <= maxVisible; i++) {
                int idx = first + i;
                if (idx < 0 || idx >= bans.size()) continue;
                ActionLog.BanEntry e = bans.get(idx);
                int ry = contentY + (int) Math.round((i - frac) * rowH);
                if (ry + rowH < contentY || ry > contentY + contentH) continue;
                boolean hover = mx >= x + 4 && mx <= x + pw - 4 && my >= ry && my <= ry + rowH - 2;
                if (hover) hoveredBan = idx;
                ClientRendererFacade.rect(x + 4, ry, pw - 8, rowH - 2, 4, new Color(wa(hover ? COL_CARD_HOVER : COL_CARD, fade), true));

                String pre = Lang.t("от ", "from ");
                drawText(pre, x + 10, ry + 4, wa(COL_PURPLE, fade), 6.5f);
                drawText(e.requester, x + 10 + tw(pre, 6.5f), ry + 4, wa(COL_WHITE, fade), 6.5f);
                String arrow = "→ ";
                drawText(arrow, x + 10, ry + 15, wa(COL_PURPLE, fade), 6.5f);
                float tx = x + 10 + tw(arrow, 6.5f);
                drawText(e.target, tx, ry + 15, wa(COL_WHITE, fade), 6.5f);
                tx += tw(e.target, 6.5f);
                drawText(" (" + e.duration + ")", tx, ry + 15, wa(COL_DIM, fade), 6.5f);

                int bx = x + pw - BTN_W - 10;
                int by = ry + (rowH - BTN_H) / 2 - 1;
                boolean btnH = mx >= bx && mx <= bx + BTN_W && my >= by && my <= by + BTN_H;
                if (btnH) {
                    hoveredBan = idx;
                    hoverBanBtn = true;
                }
                ClientRendererFacade.rect(bx, by, BTN_W, BTN_H, 5, new Color(wa(btnH ? COL_BTN_HOVER : COL_BTN, fade), true));
                String unbanLabel = Lang.t("Разбанить", "Unban");
                drawText(unbanLabel, bx + (BTN_W - tw(unbanLabel, 6.5f)) / 2f, by + 4, wa(COL_WHITE, fade), 6.5f);
            }
        } else {
            List<ActionLog.MuteEntry> mutes = ActionLog.getMutes();
            int rowH = ROW_H_MUTE;
            int maxVisible = Math.max(1, contentH / rowH);
            hoveredMute = -1;
            hoverMuteBtn = false;
            hoverRemuteBtn = false;
            if (mutes.isEmpty()) {
                drawText(Lang.t("Пока пусто", "Empty"), x + 12, contentY + 8, wa(COL_DIM, fade), 6.5f);
                return;
            }
            for (int i = 0; i <= maxVisible; i++) {
                int idx = first + i;
                if (idx < 0 || idx >= mutes.size()) continue;
                ActionLog.MuteEntry e = mutes.get(idx);
                int ry = contentY + (int) Math.round((i - frac) * rowH);
                if (ry + rowH < contentY || ry > contentY + contentH) continue;
                boolean hover = mx >= x + 4 && mx <= x + pw - 4 && my >= ry && my <= ry + rowH - 2;
                if (hover) hoveredMute = idx;
                ClientRendererFacade.rect(x + 4, ry, pw - 8, rowH - 2, 4, new Color(wa(hover ? COL_CARD_HOVER : COL_CARD, fade), true));

                String textShort = e.text.length() > 28 ? e.text.substring(0, 28) + "…" : e.text;
                drawText(e.player, x + 10, ry + 3, wa(COL_WHITE, fade), 6.5f);
                drawText(" [" + e.reason + "]", x + 10 + tw(e.player, 6.5f), ry + 3, wa(COL_DIM, fade), 6.5f);
                drawText("«" + textShort + "»", x + 10, ry + 14, wa(COL_DIM, fade), 6.5f);
                drawText(e.category, x + 10, ry + 25, wa(COL_DIM, fade), 6);

                // Two buttons stacked on the right: Размутить + Перемутить (1.1↔1.2)
                int bx = x + pw - BTN_W - 10;
                int by1 = ry + 4;
                int by2 = ry + 4 + BTN_H + 4;

                boolean btnMuteH = mx >= bx && mx <= bx + BTN_W && my >= by1 && my <= by1 + BTN_H;
                if (btnMuteH) {
                    hoveredMute = idx;
                    hoverMuteBtn = true;
                }
                ClientRendererFacade.rect(bx, by1, BTN_W, BTN_H, 5, new Color(wa(btnMuteH ? COL_BTN2_HOVER : COL_BTN2, fade), true));
                String unmuteLabel = Lang.t("Размутить", "Unmute");
                drawText(unmuteLabel, bx + (BTN_W - tw(unmuteLabel, 6.5f)) / 2f, by1 + 4, wa(COL_WHITE, fade), 6.5f);

                // Remute only for 1.1 / 1.2
                if ("1.1".equals(e.reason) || "1.2".equals(e.reason)) {
                    String remuteLabel = "1.1".equals(e.reason) ? "→ 1.2" : "→ 1.1";
                    boolean btnRemuteH = mx >= bx && mx <= bx + BTN_W && my >= by2 && my <= by2 + BTN_H;
                    if (btnRemuteH) {
                        hoveredMute = idx;
                        hoverRemuteBtn = true;
                    }
                    ClientRendererFacade.rect(bx, by2, BTN_W, BTN_H, 5, new Color(wa(btnRemuteH ? COL_BTN3_HOVER : COL_BTN3, fade), true));
                    drawText(remuteLabel, bx + (BTN_W - tw(remuteLabel, 6.5f)) / 2f, by2 + 4, wa(COL_WHITE, fade), 6.5f);
                }
            }
        }
        } finally {
            Client.RENDERER.getCrenderSystem().pop();
            ctx.disableScissor();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int er = edgeResizeAt(mouseX, mouseY);
        if (er != 0) {
            edgeResize = er;
            return true;
        }
        if (button == 0) {
            if (hoverBanBtn && hoveredBan >= 0) {
                List<ActionLog.BanEntry> bans = ActionLog.getBans();
                if (hoveredBan < bans.size()) {
                    ActionLog.BanEntry e = bans.get(hoveredBan);
                    AutoBan.sendChat("/unban " + e.target);
                    ActionLog.removeBan(e);
                    return true;
                }
            }
            if (hoverMuteBtn && hoveredMute >= 0) {
                List<ActionLog.MuteEntry> mutes = ActionLog.getMutes();
                if (hoveredMute < mutes.size()) {
                    ActionLog.MuteEntry e = mutes.get(hoveredMute);
                    AutoBan.sendChat("/unmute " + e.player);
                    ActionLog.removeMute(e);
                    return true;
                }
            }
            if (hoverRemuteBtn && hoveredMute >= 0) {
                List<ActionLog.MuteEntry> mutes = ActionLog.getMutes();
                if (hoveredMute < mutes.size()) {
                    ActionLog.MuteEntry e = mutes.get(hoveredMute);
                    remuteToggle(e);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /**
     * Toggle mute reason 1.1 ↔ 1.2: unmute then re-mute with the other rule.
     */
    private void remuteToggle(ActionLog.MuteEntry e) {
        String newReason;
        String newCategory;
        String duration;
        if ("1.1".equals(e.reason)) {
            newReason = "1.2";
            newCategory = "оск.род";
            duration = "30мин";
        } else if ("1.2".equals(e.reason)) {
            newReason = "1.1";
            newCategory = "оск";
            duration = "10мин";
        } else {
            return; // spam 1.3 — no toggle
        }

        // Strict order: unmute first, mute only after a delay so the server processes unmute.
        AutoBan.sendChat("/unmute " + e.player);
        AutoBan.sendChatDelayed(
                "/mute " + e.player + " " + duration + " " + newReason,
                1200L
        );

        ActionLog.removeMute(e);
        ActionLog.addMute(e.player, e.text, newReason, newCategory);
        Configs.mutesIssued++;
    }

    private int edgeResize = 0;

    /** 0=none, 1=right arrow (width), 2=top arrow (height). Screen coords. */
    private int edgeResizeAt(double sx, double sy) {
        double cx = this.width / 2.0, cy = this.height / 2.0;
        double bw = (this.width - PAD * 2) * Configs.actionLogScaleX;
        double bh = (this.height - PAD * 2) * Configs.actionLogScaleY;
        if (GuiScale.rightZone(sx, sy, cx, cy, bw, bh)) return 1;
        if (GuiScale.topZone(sx, sy, cx, cy, bw, bh)) return 2;
        return 0;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double offsetX, double offsetY) {
        if (edgeResize != 0) {
            if (edgeResize == 1) {
                Configs.actionLogScaleX = GuiScale.clamp((float) (2 * Math.abs(mouseX - this.width / 2.0)
                        / (this.width - PAD * 2)));
            } else {
                Configs.actionLogScaleY = GuiScale.clamp((float) (2 * Math.abs(mouseY - this.height / 2.0)
                        / (this.height - PAD * 2)));
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (edgeResize != 0) {
            edgeResize = 0;
            Configs.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (GuiScale.ctrlDown()) {
            Configs.actionLogScaleX = GuiScale.step(Configs.actionLogScaleX, verticalAmount);
            Configs.actionLogScaleY = GuiScale.step(Configs.actionLogScaleY, verticalAmount);
            Configs.save();
            return true;
        }
        double cx = this.width / 2.0;
        double lmx = GuiScale.toLocal(mouseX, cx, Configs.actionLogScaleX);
        if (lmx < cx) {
            scrollLeft = Math.max(0, scrollLeft - (int) Math.signum(verticalAmount));
        } else {
            scrollRight = Math.max(0, scrollRight - (int) Math.signum(verticalAmount));
        }
        return true;
    }

    /** Затемнение без blur — панель остаётся чёткой (иначе bluronly/ваниль размывает и UI). */
    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // NO_BLUR: не вызываем applyBlur / super.renderBackground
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
