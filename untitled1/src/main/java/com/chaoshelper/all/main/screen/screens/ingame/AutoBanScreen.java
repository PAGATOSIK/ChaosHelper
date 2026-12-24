package com.chaoshelper.all.main.screen.screens.ingame;

import com.chaoshelper.Client;
import com.chaoshelper.api.configs.Configs;
import com.chaoshelper.all.main.module.modules.impl.moderation.AutoBan;
import com.chaoshelper.all.utils.other.ActionLog;
import com.chaoshelper.all.utils.other.Lang;
import com.chaoshelper.api.render.ClientRendererFacade;
import com.chaoshelper.api.render.UiTransform;
import com.chaoshelper.api.render.system.IconUse;
import com.chaoshelper.api.render.system.TextureUse;
import com.chaoshelper.all.utils.math.MathUtility;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.awt.Color;
import java.util.*;

public class AutoBanScreen extends Screen {

    public static class Punishment {
        private final String id;
        private final String name;

        public Punishment(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }
    }

    private static final String[] TAB_NAMES_RU = {"Мут", "Бан", "Кик"};
    private static final String[] TAB_NAMES_EN = {"Mute", "Ban", "Kick"};
    private static final String[] TAB_CMDS = {"/mute", "/ban", "/kick"};
    private static final String[] TAB_TIMES = {"", "3дня", "&c"};

    private static String tabName(int i) {
        return Lang.isRu() ? TAB_NAMES_RU[i] : TAB_NAMES_EN[i];
    }

    private static final String[][] REASON_IDS = {
            {"1.1", "1.2", "1.3", "1.5", "1.6"},
            {"2.1", "2.2", "2.3", "5.2.1"},
            {"2.10"}
    };
    private static final String[][] REASON_NAMES_RU = {
            {"Оск", "Оск.род", "Спам", "Попрошайка", "Политика"},
            {"Помеха кик", "Читы", "Баги", "Моды"},
            {"Задержка"}
    };
    private static final String[][] REASON_NAMES_EN = {
            {"Insult", "Fam.insult", "Spam", "Begging", "Politics"},
            {"Kick.troll", "Cheats", "Bugs", "Mods"},
            {"Lag"}
    };
    private static final String[][] REASON_TIMES = {
            {"10мин", "30мин", "10мин", "10мин", "3дня"},
            {"30мин", "3дня", "3дня", "3дня"},
            {""}
    };
    private static final boolean[][] REASON_DUAL = {
            {false, false, false, false, false},
            {true, false, false, false},
            {false}
    };

    private static String reasonName(int tab, int i) {
        return Lang.isRu() ? REASON_NAMES_RU[tab][i] : REASON_NAMES_EN[tab][i];
    }

    private static String timeEn(String ru) {
        return switch (ru) {
            case "10мин" -> "10m";
            case "30мин" -> "30m";
            case "3дня" -> "3d";
            case "3часа" -> "3h";
            default -> ru;
        };
    }

    private String reasonTime(int tab, int i) {
        String t = REASON_TIMES[tab][i];
        if (t.isEmpty()) return "";
        if (tab == 1 && t.equals("3дня")) {
            t = isPlayerModerator(selectedPlayer) ? "3дня" : "3часа";
        }
        return Lang.t(t, timeEn(t));
    }

    private static final int PANEL_W = 560;
    private static final int PANEL_H = 360;
    private static final int TITLE_H = 30;
    private static final int TAB_H = 20;
    private static final int SEARCH_H = 24;
    private static final int HEAD_SIZE = 24;
    private static final int R = 10;
    private static final int GRID_COLS = 4;
    private static final int GRID_COL_GAP = 8;
    private static final int GRID_ROW_GAP = 4;
    private static final int CELL_H = HEAD_SIZE + 4 + 18;
    private static final int ROW_H = 28;
    private static final int ROW_GAP = 4;

    private static final int COL_BG = 0xE6171717;
    private static final int COL_HEADER = 0xE0212124;
    private static final int COL_HEADER_LINE = 0xFFFACC15;
    private static final int COL_CARD = 0x66222222;
    private static final int COL_CARD_HOVER = 0xAA333333;
    private static final int COL_RED = 0xFFFACC15;
    private static final int COL_GREEN = 0xFF55D6AA;
    /** BanFriend / *wl2 players */
    private static final int COL_WL2 = 0xFFC084FC;
    private static final int COL_YELLOW = 0xFFFFD37A;
    private static final int COL_TEXT_WHITE = 0xFFFFFFFF;
    private static final int COL_TEXT = 0xFFE4E4E7;
    private static final int COL_TEXT_DIM = 0xFF8A8D93;
    private static final int COL_SEARCH_BG = 0x80202020;
    private static final int COL_TAB_ACTIVE = 0xCC2B2B2B;
    private static final int COL_TAB_INACTIVE = 0x662B2B2B;

    public static final Map<String, String> lastPlayerMessages = new HashMap<>();
    public static final Map<String, String> previousCheckMessages = new HashMap<>();

    // Резервная очередь: используется только если в момент клика нет соединения с сервером.
    private static final Queue<String> commandQueue = new LinkedList<>();

    private enum State { PLAYERS, REASONS, ACTION_CHOICE }

    private State state = State.PLAYERS;
    private String selectedPlayer = null;
    private int selectedTab = 0;
    private String searchText = "";
    private boolean searchFocused = false;
    private int searchCursorPos = 0;
    private float scrollOffset = 0;
    private float targetScroll = 0;
    private int hoveredIndex = -1;
    private int hoveredReason = -1;
    private int hoveredTab = -1;
    private int hoveredAction = -1;
    private boolean hoveredRecheckBtn = false;
    private Punishment dualActionPending = null;
    private float anim = 0;
    private long lastTime = -1;

    // reset button: hover morph + spin + spark-to-timer animation
    private float recheckAnim = 0;
    private long spinStart = -1;
    private final List<Spark> sparks = new ArrayList<>();

    private static final class Spark {
        final float x0, y0, x1, y1;
        final long start;
        Spark(float x0, float y0, float x1, float y1, long start) {
            this.x0 = x0; this.y0 = y0; this.x1 = x1; this.y1 = y1; this.start = start;
        }
    }

    Identifier FONT_ID = Identifier.of("chaos-helper", "default");

    public AutoBanScreen() {
        super(Text.literal("AutoBan"));
    }

    public AutoBanScreen(String preselectedPlayer) {
        this();
        this.selectedPlayer = preselectedPlayer;
        this.state = State.REASONS;
    }

    /** Отправляет наказание немедленно: без очереди, без задержки и без ожидания серверного КД. */
    private static void sendPunishment(String cmd) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (cmd != null && cmd.startsWith("/ban ")) {
            Configs.bansManual++;
            Configs.save();
        }
        if (mc.player != null && mc.getNetworkHandler() != null) {
            AutoBan.sendChat(cmd);
        } else {
            commandQueue.add(cmd);
        }
    }

    /** Досылает команды, оставшиеся в резервной очереди (без каких-либо задержек). */
    public static void updateQueue() {
        if (commandQueue.isEmpty()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.getNetworkHandler() == null) return;
        String cmd;
        while ((cmd = commandQueue.poll()) != null) {
            AutoBan.sendChat(cmd);
        }
    }

    private int getTabColor(int tab) {
        switch (tab) {
            case 0: return COL_GREEN;
            case 1: return COL_RED;
            case 2: return COL_YELLOW;
            default: return COL_TEXT;
        }
    }

    private void sendClientNotification(String message) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal("§8[§cAutoBan§8] §7" + message), false);
        }
    }

    private boolean isPlayerModerator(String playerName) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null) return false;
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(playerName);
        if (entry != null && entry.getDisplayName() != null) {
            String displayNameStr = entry.getDisplayName().getString();
            String lowerDisplay = displayNameStr.toLowerCase();
            if (lowerDisplay.contains("ᴍᴏᴅᴇʀ") || lowerDisplay.contains("модер") || lowerDisplay.contains("moder") || lowerDisplay.contains("мгрд") || isBoldStyled(entry.getDisplayName())) {
                return true;
            }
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

    private int playerGroupRank(String name) {
        if (Configs.whitelist.contains(name.toLowerCase(java.util.Locale.ROOT))) return 0;
        if (isPlayerModerator(name)) return 1;
        return 2;
    }

    private List<PlayerListEntry> getFilteredPlayerEntries() {
        MinecraftClient mc = MinecraftClient.getInstance();
        List<PlayerListEntry> filtered = new ArrayList<>();
        if (mc.getNetworkHandler() == null) return filtered;
        for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
            String name = entry.getProfile().getName();
            if (searchText.isEmpty() || name.toLowerCase().contains(searchText.toLowerCase())) {
                filtered.add(entry);
            }
        }
        filtered.sort((a, b) -> {
            String na = a.getProfile().getName();
            String nb = b.getProfile().getName();
            int reportCompare = Integer.compare(Configs.reportCounts.getOrDefault(nb, 0), Configs.reportCounts.getOrDefault(na, 0));
            if (reportCompare != 0) return reportCompare;
            int checkCompare = Boolean.compare(Configs.checkedPlayers.contains(nb), Configs.checkedPlayers.contains(na));
            if (checkCompare != 0) return checkCompare;
            int groupCompare = Integer.compare(playerGroupRank(na), playerGroupRank(nb));
            if (groupCompare != 0) return groupCompare;
            return na.compareToIgnoreCase(nb);
        });
        return filtered;
    }

    private void resetAndRecheck() {
        AutoBan.resetCheckedPlayers();
        sendClientNotification("§eСтатусы проверок сброшены. Запущена повторная проверка игроков.");
    }

    private long getResetTimeRemaining() {
        return AutoBan.getResetTimeRemaining();
    }

    private String formatResetTimer(long remainingMs) {
        long totalSeconds = remainingMs / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    // ---------- msdf text helpers (same font as ClickGUI) ----------

    private void drawText(String s, float x, float y, int argb, float size) {
        Client.RENDERER.text(s, x, y, TextureUse.SFMEDIUM, size, new Color(argb, true));
    }

    private void drawTextC(String s, float cx, float y, int argb, float size) {
        drawText(s, cx - Client.RENDERER.textWidth(s, TextureUse.SFMEDIUM, size) / 2f, y, argb, size);
    }

    private float tw(String s, float size) {
        return Client.RENDERER.textWidth(s, TextureUse.SFMEDIUM, size);
    }

    /** Draws an ICONS-glyph centered in (x,y,size,size), optionally rotated around its center. */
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

    private float spinAngle() {
        if (spinStart < 0) return 0;
        float t = (System.currentTimeMillis() - spinStart) / 550f;
        if (t >= 1f) {
            spinStart = -1;
            return 0;
        }
        return 720f * easeOutQuad(t);
    }

    private void updateSparks(int px, int py, int pw, int ph) {
        if (sparks.isEmpty()) return;
        long now = System.currentTimeMillis();
        Iterator<Spark> it = sparks.iterator();
        while (it.hasNext()) {
            Spark s = it.next();
            float t = (now - s.start) / 480f;
            if (t >= 1f) {
                it.remove();
                resetAndRecheck();
            }
        }
    }

    private void renderSparks() {
        if (sparks.isEmpty()) return;
        long now = System.currentTimeMillis();
        Color accent = new Color(250, 204, 21);
        for (Spark s : sparks) {
            float t = Math.min(1f, (now - s.start) / 480f);
            float e = t * t * (3f - 2f * t);
            float sx = s.x0 + (s.x1 - s.x0) * e;
            float sy = s.y0 + (s.y1 - s.y0) * e - (float) Math.sin(Math.PI * e) * 34f;
            ClientRendererFacade.rect(sx - 4, sy - 4, 8, 8, 4, new Color(250, 204, 21, (int) (90 * (1 - t))));
            ClientRendererFacade.rect(sx - 2, sy - 2, 4, 4, 2, accent);
        }
    }

    private void renderResetTimer(DrawContext m, int px, int py, int pw, int ph, float alpha) {
        String timerText = Lang.t("Сброс: ", "Reset: ") + formatResetTimer(getResetTimeRemaining());
        drawText(timerText, px + pw - tw(timerText, 7) - 10, py + ph - 14, withAlpha(COL_TEXT_DIM, alpha), 7);
    }

    @Override
    public void render(DrawContext matrices, int mouseX, int mouseY, float delta) {
        updateQueue();

        long now = System.currentTimeMillis();
        if (lastTime < 0) lastTime = now;
        long elapsed = now - lastTime;
        lastTime = now;
        anim = Math.min(1.0f, anim + elapsed / 180.0f);
        scrollOffset += (targetScroll - scrollOffset) * 0.2f;

        float eased = easeOutQuad(anim);
        float fadeIn = Math.min(1.0f, anim * 2.5f);

        this.renderBackground(matrices, mouseX, mouseY, delta);

        float guiScaleX = Configs.autoBanScreenScaleX, guiScaleY = Configs.autoBanScreenScaleY;
        mouseX = (int) Math.round(GuiScale.toLocal(mouseX, this.width / 2.0, guiScaleX));
        mouseY = (int) Math.round(GuiScale.toLocal(mouseY, this.height / 2.0, guiScaleY));

        try (UiTransform uiT = new UiTransform(this.width / 2f, this.height / 2f, guiScaleX, guiScaleY)) {
        int pw = (int)(PANEL_W * eased);
        int ph = (int)(PANEL_H * eased);
        int px = this.width / 2 - pw / 2;
        int py = this.height / 2 - ph / 2;

        int currentR = Math.max(2, (int)(R * eased));

        ClientRendererFacade.rect(px, py, pw, ph, currentR, new Color(withAlpha(COL_BG, fadeIn), true));
        ClientRendererFacade.outline(px, py, pw, ph, 1, currentR, new Color(withAlpha(0xFF2F2F2F, fadeIn * 0.65f), true));

        ClientRendererFacade.rect(px, py, pw, TITLE_H, new Vector4f(currentR, 0, currentR, 0), new Color(withAlpha(COL_HEADER, fadeIn), true));
        ClientRendererFacade.rect(px, py + TITLE_H - currentR, pw, currentR, 0, new Color(withAlpha(COL_HEADER, fadeIn), true));
        ClientRendererFacade.rect(px + 1, py + TITLE_H, pw - 2, 1, 0, new Color(withAlpha(COL_HEADER_LINE, fadeIn), true));

        if (fadeIn > 0.3f) {
            float ta = Math.min(1.0f, (fadeIn - 0.3f) / 0.7f);

            if (state == State.PLAYERS) {
                String title = Lang.t("Выбор игрока", "Player selection");
                drawTextC(title, px + pw / 2f, py + (TITLE_H - 8) / 2f, withAlpha(COL_TEXT_WHITE, ta), 8);

                if (!commandQueue.isEmpty()) {
                    String queueInfo = Lang.t("[Очередь: ", "[Queue: ") + commandQueue.size() + "]";
                    drawText(queueInfo, px + 10, py + (TITLE_H - 8) / 2f, withAlpha(COL_YELLOW, ta), 7);
                }

                // reset button: icon + label; hover hides label and centers the icon
                float rbx = px + pw - 78, rby = py + (TITLE_H - 18) / 2f;
                float rbw = 66, rbh = 18;
                hoveredRecheckBtn = mouseX >= rbx - 4 && mouseX <= rbx + rbw + 4 && mouseY >= rby - 2 && mouseY <= rby + rbh + 2;
                recheckAnim += ((hoveredRecheckBtn ? 1f : 0f) - recheckAnim) * 0.22f;
                ClientRendererFacade.rect(rbx, rby, rbw, rbh, 5, new Color(withAlpha(COL_CARD, ta), true));
                ClientRendererFacade.outline(rbx, rby, rbw, rbh, 1, 5, new Color(withAlpha(0xFF2F2F2F, ta * 0.65f), true));

                float ha = Math.min(1f, recheckAnim);
                boolean spinActive = spinStart >= 0;
                float isz = 10;
                float iconLeftX = rbx + 7;
                float iconCenterX = rbx + rbw / 2f - isz / 2f;
                float ix = iconLeftX + (iconCenterX - iconLeftX) * ha;
                float iy = rby + rbh / 2f - isz / 2f;
                drawIconRot(IconUse.REFRESH, ix, iy, isz, spinAngle(),
                        withAlpha(hoveredRecheckBtn || spinActive ? COL_YELLOW : COL_TEXT_DIM, ta));
                if (ha < 0.98f) {
                    String recheckLabel = Lang.t("Сбросить", "Reset");
                    drawText(recheckLabel, ix + isz + 5, rby + (rbh - 7) / 2f,
                            withAlpha(COL_TEXT_WHITE, ta * (1f - ha)), 7);
                }

                renderResetTimer(matrices, px, py, pw, ph, ta);

                int contentX = px + 15;
                int contentW = pw - 30;
                int contentY = py + TITLE_H + 8;
                drawSearchBar(matrices, contentX, contentY, contentW, ta, mouseX, mouseY);
                int listY = contentY + SEARCH_H + 6;

                // Исправлено: теперь список строго ограничено помещается внутри окна, не вылезая за нижний край
                int listH = ph - (listY - py) - 12;

                renderPlayerGrid(matrices, contentX, listY, contentW, listH, ta, mouseX, mouseY);
            } else if (state == State.ACTION_CHOICE) {
                String title = selectedPlayer != null ? selectedPlayer : "?";
                drawTextC(title, px + pw / 2f, py + (TITLE_H - 8) / 2f, withAlpha(COL_RED, ta), 8);
                int contentX = px + 15;
                int contentW = pw - 30;
                int contentY = py + TITLE_H + 20;
                renderActionChoice(matrices, contentX, contentY, contentW, ta, mouseX, mouseY);
            } else {
                String title = selectedPlayer != null ? selectedPlayer : "?";
                drawTextC(title, px + pw / 2f, py + (TITLE_H - 8) / 2f, withAlpha(COL_RED, ta), 8);
                int contentX = px + 15;
                int contentW = pw - 30;
                int tabY = py + TITLE_H + 6;
                renderTabs(matrices, contentX, tabY, contentW, ta, mouseX, mouseY);
                int backY = tabY + TAB_H + 4;
                boolean backHover = mouseX >= contentX && mouseX <= contentX + 60 && mouseY >= backY && mouseY <= backY + 18;
                ClientRendererFacade.rect(contentX, backY, 60, 18, 4, new Color(withAlpha(backHover ? COL_CARD_HOVER : COL_CARD, ta), true));
                drawText("←", contentX + 4, backY + 5, withAlpha(COL_TEXT_WHITE, ta), 7);
                int reasonsY = backY + 24;
                int reasonsH = ph - (reasonsY - py) - 12;
                renderReasons(matrices, contentX, reasonsY, contentW, reasonsH, ta, mouseX, mouseY);
            }
        }

        updateSparks(px, py, pw, ph);
        renderSparks();
        }
        double hcx = this.width / 2.0, hcy = this.height / 2.0;
        double hw = Math.min(PANEL_W, this.width - 16) * guiScaleX;
        double hh = Math.min(PANEL_H, this.height - 16) * guiScaleY;
        if (GuiScale.hoverNear(mouseX, mouseY, hcx, hcy, hw, hh)) {
            GuiScale.drawEdgeHandles((float) hcx, (float) hcy, (float) hw, (float) hh, (int) (255 * fadeIn));
        }

        super.render(matrices, mouseX, mouseY, delta);
    }

    private void drawSearchBar(DrawContext m, int x, int y, int w, float alpha, int mx, int my) {
        ClientRendererFacade.rect(x, y, w, SEARCH_H, 5, new Color(withAlpha(COL_SEARCH_BG, alpha), true));
        String displayText = searchText.isEmpty() && !searchFocused ? Lang.t("Поиск игрока...", "Search player...") : searchText + (searchFocused && (System.currentTimeMillis() / 500 % 2 == 0) ? "_" : "");
        int textColor = searchText.isEmpty() && !searchFocused ? COL_TEXT_DIM : COL_TEXT_WHITE;
        drawText(displayText, x + 8, y + (SEARCH_H - 8) / 2f, withAlpha(textColor, alpha), 7);
    }

    private void renderPlayerGrid(DrawContext m, int x, int y, int w, int h, float alpha, int mx, int my) {
        hoveredIndex = -1;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null) return;

        List<PlayerListEntry> filtered = getFilteredPlayerEntries();

        int cellW = (w - (GRID_COLS - 1) * GRID_COL_GAP) / GRID_COLS;
        int totalRows = (int) Math.ceil((double) filtered.size() / GRID_COLS);
        int contentH = totalRows * (CELL_H + GRID_ROW_GAP);
        int maxScroll = Math.max(0, contentH - h);
        targetScroll = MathHelper.clamp(targetScroll, 0, maxScroll);
        scrollOffset = MathHelper.clamp(scrollOffset, 0, maxScroll);

        for (int i = 0; i < filtered.size(); i++) {
            int col = i % GRID_COLS;
            int row = i / GRID_COLS;
            int cx = x + col * (cellW + GRID_COL_GAP);
            int cy = y + row * (CELL_H + GRID_ROW_GAP) - (int)scrollOffset;

            // Do not draw a partial card at the edge of the scroll area: its skin and text
            // would otherwise appear outside of the glass panel.
            if (cy < y || cy + CELL_H > y + h) continue;

            boolean hover = mx >= cx && mx <= cx + cellW && my >= cy && my <= cy + CELL_H;
            if (hover) hoveredIndex = i;

            ClientRendererFacade.rect(cx, cy, cellW, CELL_H, 5, new Color(withAlpha(hover ? COL_CARD_HOVER : COL_CARD, alpha), true));

            PlayerListEntry entry = filtered.get(i);
            String name = entry.getProfile().getName();
            String nameLower = name.toLowerCase(java.util.Locale.ROOT);
            boolean isWhitelisted = Configs.whitelist.contains(nameLower);
            boolean isWl2 = Configs.whitelist2.contains(nameLower);
            if (isWl2) {
                ClientRendererFacade.rect(cx, cy, cellW, CELL_H, 5, new Color(withAlpha(COL_WL2, alpha * 0.28f), true));
            } else if (isWhitelisted) {
                ClientRendererFacade.rect(cx, cy, cellW, CELL_H, 5, new Color(withAlpha(COL_GREEN, alpha * 0.25f), true));
            }

                    int headX = cx + (cellW - HEAD_SIZE) / 2;
            int headY = cy + 3;
            try {
                var skinId = entry.getSkinTextures().texture();
                Color headColor = new Color(withAlpha(0xFFFFFFFF, alpha), true);
                // face (8,8)-(16,16) + hat (40,8)-(48,16) of the 64x64 skin, normalized UVs
                Client.RENDERER.texture(skinId, headX, headY, HEAD_SIZE, HEAD_SIZE, 1f,
                        new Vector4f(0.125f, 0.125f, 0.25f, 0.25f), new Vector4f(2),
                        headColor, headColor, headColor, headColor);
                Client.RENDERER.texture(skinId, headX, headY, HEAD_SIZE, HEAD_SIZE, 1f,
                        new Vector4f(0.625f, 0.125f, 0.75f, 0.25f), new Vector4f(2),
                        headColor, headColor, headColor, headColor);
            } catch (Throwable ignored) {
                ClientRendererFacade.rect(headX, headY, HEAD_SIZE, HEAD_SIZE, 5, new Color(withAlpha(0xFF333333, alpha), true));
            }
        
            // Имя: мод=синий, wl2=фиолетовый, wl=зелёный, обычный=белый
            int nameColor = COL_TEXT_WHITE;
            if (isPlayerModerator(name)) nameColor = COL_RED;
            else if (isWl2) nameColor = COL_WL2;
            else if (isWhitelisted) nameColor = COL_GREEN;
            int nameWidth = (int) tw(name, 7);
            float nameX = cx + (cellW - nameWidth) / 2.0f;
            drawText(name, nameX, cy + HEAD_SIZE + 4, withAlpha(nameColor, alpha), 7);

            // Отображение репортов из Configs (количество или галочка)
            int reports = Configs.reportCounts.getOrDefault(name, 0);
            boolean isChecked = Configs.checkedPlayers.contains(name);
            String reportText;
            int reportColor;

            if (AutoBan.isAutoBanned(name)) {
                reportText = Lang.t("Забанен", "Banned");
                reportColor = COL_RED;
            } else if (isChecked && reports == 0) {
                reportText = Lang.t("Проверен", "Checked");
                reportColor = COL_GREEN;
            } else if (reports > 0) {
                reportText = "! " + reports;
                reportColor = COL_YELLOW;
            } else {
                reportText = "! 0";
                reportColor = COL_TEXT_DIM;
            }

            int repWidth = (int) tw(reportText, 6.5f);
            drawText(reportText, cx + (cellW - repWidth) / 2f, cy + HEAD_SIZE + 13, withAlpha(reportColor, alpha), 6.5f);
        }
    }

    private void renderActionChoice(DrawContext m, int x, int y, int w, float alpha, int mx, int my) {
        hoveredAction = -1;
        String punishLabel = dualActionPending != null ? dualActionPending.getId() + " " + dualActionPending.getName() : "";
        int plw = (int) tw(punishLabel, 7);
        drawText(punishLabel, x + (w - plw) / 2f, y, withAlpha(COL_TEXT, alpha), 7);
        int btnW = 160;
        int btnH = 28;
        int btnGap = 16;
        int totalW = btnW * 2 + btnGap;
        int btnX = x + (w - totalW) / 2;
        int btnY = y + 20;
        boolean kickHover = mx >= btnX && mx <= btnX + btnW && my >= btnY && my <= btnY + btnH;
        if (kickHover) hoveredAction = 0;
        ClientRendererFacade.rect(btnX, btnY, btnW, btnH, 6, new Color(withAlpha(kickHover ? COL_CARD_HOVER : COL_CARD, alpha), true));
        String kickText = Lang.t("Кикнуть", "Kick");
        int ktW = (int) tw(kickText, 7);
        drawText(kickText, btnX + (btnW - ktW) / 2f, btnY + (btnH - 8) / 2f, withAlpha(COL_YELLOW, alpha), 7);
        int banX = btnX + btnW + btnGap;
        boolean banHover = mx >= banX && mx <= banX + btnW && my >= btnY && my <= btnY + btnH;
        if (banHover) hoveredAction = 1;
        ClientRendererFacade.rect(banX, btnY, btnW, btnH, 6, new Color(withAlpha(banHover ? COL_CARD_HOVER : COL_CARD, alpha), true));
        String banText = Lang.t("Забанить", "Ban");
        int btW = (int) tw(banText, 7);
        drawText(banText, banX + (btnW - btW) / 2f, btnY + (btnH - 8) / 2f, withAlpha(COL_RED, alpha), 7);
    }

    private void renderTabs(DrawContext m, int x, int y, int w, float alpha, int mx, int my) {
        int tabW = w / 3;
        hoveredTab = -1;
        for (int i = 0; i < 3; i++) {
            int tx = x + i * tabW;
            boolean active = selectedTab == i;
            boolean hover = mx >= tx && mx <= tx + tabW && my >= y && my <= y + TAB_H;
            if (hover) hoveredTab = i;
            int bg = active ? COL_TAB_ACTIVE : (hover ? COL_CARD_HOVER : COL_TAB_INACTIVE);
            ClientRendererFacade.rect(tx, y, tabW, TAB_H, 0, new Color(withAlpha(bg, alpha), true));
            int color = active ? getTabColor(i) : COL_TEXT_DIM;
            int lw = (int) tw(tabName(i), 7);
            drawText(tabName(i), tx + (tabW - lw) / 2f, y + (TAB_H - 8) / 2f, withAlpha(color, alpha), 7);
        }
    }

    private void renderReasons(DrawContext m, int x, int y, int w, int h, float alpha, int mx, int my) {
        hoveredReason = -1;
        String[] ids = REASON_IDS[selectedTab];
        boolean[] dual = REASON_DUAL[selectedTab];

        int cardH = ROW_H;
        int cardGap = ROW_GAP;
        int contentH = ids.length * (cardH + cardGap);
        int maxScroll = Math.max(0, contentH - h);
        targetScroll = MathHelper.clamp(targetScroll, 0, maxScroll);
        scrollOffset = MathHelper.clamp(scrollOffset, 0, maxScroll);

        for (int i = 0; i < ids.length; i++) {
            int cardY = y + i * (cardH + cardGap) - (int) scrollOffset;
            // Keep reason cards inside the same scroll viewport as well.
            if (cardY < y || cardY + cardH > y + h) continue;
            boolean hover = mx >= x && mx <= x + w && my >= cardY && my <= cardY + cardH;
            if (hover) hoveredReason = i;
            int bg = hover ? COL_CARD_HOVER : COL_CARD;
            ClientRendererFacade.rect(x, cardY, w, cardH, 5, new Color(withAlpha(bg, alpha), true));
            int color = getTabColor(selectedTab);
            drawText(ids[i], x + 8, cardY + (cardH - 8) / 2f, withAlpha(color, alpha), 7);
            drawText(reasonName(selectedTab, i), x + 50, cardY + (cardH - 8) / 2f, withAlpha(COL_TEXT_WHITE, alpha), 7);
            if (dual[i]) {
                String arrow = Lang.t("▶ Выбор", "▶ Choose");
                int aw = (int) tw(arrow, 7);
                drawText(arrow, x + w - aw - 8, cardY + (cardH - 8) / 2f, withAlpha(COL_TEXT_DIM, alpha), 7);
            } else {
                String displayTime = reasonTime(selectedTab, i);
                if (!displayTime.isEmpty()) {
                    int tw2 = (int) tw(displayTime, 7);
                    drawText(displayTime, x + w - tw2 - 8, cardY + (cardH - 8) / 2f, withAlpha(color, alpha), 7);
                }
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (edgeResizeAt(mouseX, mouseY) != 0) {
            edgeResize = edgeResizeAt(mouseX, mouseY);
            return true;
        }
        mouseX = GuiScale.toLocal(mouseX, this.width / 2.0, Configs.autoBanScreenScaleX);
        mouseY = GuiScale.toLocal(mouseY, this.height / 2.0, Configs.autoBanScreenScaleY);
        if (button == 0) {
            int pw = PANEL_W;
            int ph = PANEL_H;
            int px = this.width / 2 - pw / 2;
            int py = this.height / 2 - ph / 2;

            if (state == State.PLAYERS) {
                int contentX = px + 15;
                int contentW = pw - 30;
                int contentY = py + TITLE_H + 8;
                if (mouseX >= contentX && mouseX <= contentX + contentW && mouseY >= contentY && mouseY <= contentY + SEARCH_H) {
                    searchFocused = true;
                    return true;
                }
                searchFocused = false;
                if (hoveredRecheckBtn && spinStart < 0) {
                    spinStart = System.currentTimeMillis();
                    sparks.add(new Spark(px + pw - 45, py + TITLE_H / 2f, px + pw - 55, py + ph - 13, spinStart));
                    return true;
                }
                if (hoveredIndex != -1) {
                    List<PlayerListEntry> filtered = getFilteredPlayerEntries();
                    if (hoveredIndex < filtered.size()) {
                        selectedPlayer = filtered.get(hoveredIndex).getProfile().getName();
                        // Ручное наказание доступно всегда, даже если игрок уже проверен автопроверкой
                        state = State.REASONS;
                        return true;
                    }
                }
            } else if (state == State.ACTION_CHOICE) {
                if (hoveredAction == 0) {
                    if (selectedPlayer != null && dualActionPending != null) {
                        sendPunishment("/kick " + selectedPlayer + " " + dualActionPending.getId());
                        sendClientNotification("Кик игрока §e" + selectedPlayer);
                    }
                    state = State.PLAYERS;
                    selectedPlayer = null;
                    dualActionPending = null;
                    return true;
                } else if (hoveredAction == 1) {
                    if (selectedPlayer != null && dualActionPending != null) {
                        String duration = isPlayerModerator(selectedPlayer) ? "3дня" : "3часа";
                        sendPunishment("/ban " + selectedPlayer + " " + duration + " " + dualActionPending.getId());
                        sendClientNotification("Бан игрока §e" + selectedPlayer + " на " + duration);
                    }
                    state = State.PLAYERS;
                    selectedPlayer = null;
                    dualActionPending = null;
                    return true;
                }
            } else {
                int contentX = px + 15;
                int tabY = py + TITLE_H + 6;
                if (hoveredTab != -1) {
                    selectedTab = hoveredTab;
                    return true;
                }
                int backY = tabY + TAB_H + 4;
                if (mouseX >= contentX && mouseX <= contentX + 60 && mouseY >= backY && mouseY <= backY + 18) {
                    state = State.PLAYERS;
                    selectedPlayer = null;
                    return true;
                }
                if (hoveredReason != -1) {
                    String id = REASON_IDS[selectedTab][hoveredReason];
                    String name = reasonName(selectedTab, hoveredReason);
                    boolean dual = REASON_DUAL[selectedTab][hoveredReason];
                    if (dual) {
                        dualActionPending = new Punishment(id, name);
                        state = State.ACTION_CHOICE;
                    } else {
                        String time = REASON_TIMES[selectedTab][hoveredReason];
                        if (selectedTab == 1 && !time.isEmpty()) {
                            time = isPlayerModerator(selectedPlayer) ? "3дня" : "3часа";
                        }
                        String cmd = TAB_CMDS[selectedTab] + " " + selectedPlayer + (time.isEmpty() ? "" : " " + time) + " " + id;
                        sendPunishment(cmd);
                        sendClientNotification("Наказание §e" + selectedPlayer + " §7выполнено.");
                        state = State.PLAYERS;
                        selectedPlayer = null;
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private int edgeResize = 0;

    /** 0=none, 1=right arrow (width), 2=top arrow (height). Screen coords. */
    private int edgeResizeAt(double sx, double sy) {
        double cx = this.width / 2.0, cy = this.height / 2.0;
        double pw = Math.min(PANEL_W, this.width - 16) * Configs.autoBanScreenScaleX;
        double ph = Math.min(PANEL_H, this.height - 16) * Configs.autoBanScreenScaleY;
        if (GuiScale.rightZone(sx, sy, cx, cy, pw, ph)) return 1;
        if (GuiScale.topZone(sx, sy, cx, cy, pw, ph)) return 2;
        return 0;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double offsetX, double offsetY) {
        if (edgeResize != 0) {
            if (edgeResize == 1) {
                Configs.autoBanScreenScaleX = GuiScale.clamp((float) (2 * Math.abs(mouseX - this.width / 2.0)
                        / Math.min(PANEL_W, this.width - 16)));
            } else {
                Configs.autoBanScreenScaleY = GuiScale.clamp((float) (2 * Math.abs(mouseY - this.height / 2.0)
                        / Math.min(PANEL_H, this.height - 16)));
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
            Configs.autoBanScreenScaleX = GuiScale.step(Configs.autoBanScreenScaleX, verticalAmount);
            Configs.autoBanScreenScaleY = GuiScale.step(Configs.autoBanScreenScaleY, verticalAmount);
            Configs.save();
            return true;
        }
        targetScroll -= verticalAmount * 20;
        return true;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (state == State.PLAYERS && searchFocused) {
            searchText += chr;
            return true;
        }
        return super.charTyped(chr, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (state == State.PLAYERS && searchFocused) {
            if (keyCode == 259 && !searchText.isEmpty()) {
                searchText = searchText.substring(0, searchText.length() - 1);
                return true;
            }
        }
        if (keyCode == 256) {
            if (state == State.REASONS) {
                state = State.PLAYERS;
                selectedPlayer = null;
                return true;
            } else if (state == State.ACTION_CHOICE) {
                state = State.REASONS;
                dualActionPending = null;
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private float easeOutQuad(float t) {
        return 1.0f - (1.0f - t) * (1.0f - t);
    }

    private int withAlpha(int color, float alpha) {
        int a = (int) (Math.min(1.0f, Math.max(0.0f, alpha)) * 255);
        return (a << 24) | (color & 0x00FFFFFF);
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