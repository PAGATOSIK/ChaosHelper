package com.chaoshelper.all.main.screen.hud;

import com.chaoshelper.Client;
import com.chaoshelper.api.configs.Configs;
import com.chaoshelper.api.render.system.TextureUse;
import com.chaoshelper.all.utils.other.Lang;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.joml.Vector4f;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Watermark: logo + configurable info items in one pill.
 * Chat-only interactions: scroll wheel toggles item visibility,
 * right-drag reorders items. Persisted in {@link Configs#watermarkItems}.
 */
public class WatermarkElement extends HudElement {
    private static final float H = 16, TEXT = 6.5f, PAD = 7, GAP = 5;
    private static final float LOGO = 11;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] DEFAULT_KEYS = {"server", "fps", "ping", "time", "user"};

    // logo.png is an 11x8 sprite sheet — the "video" (88 frames @100ms)
    private static final Identifier LOGO_TEX = Identifier.of("chaos-helper", "images/logo.png");
    private static final int LOGO_COLS = 11, LOGO_ROWS = 8, LOGO_FRAMES = 88;
    private static final long LOGO_FRAME_MS = 100;
    private static final int ANIM_FPS_THRESHOLD = 60;
    private static boolean logoTexTried;

    private final List<String> order = new ArrayList<>();
    private final Set<String> hidden = new HashSet<>();
    /** Last drawn item rects: parallel key/x/w lists for hit-testing. */
    private final List<String> rectKeys = new ArrayList<>();
    private final List<Float> rectX = new ArrayList<>();
    private final List<Float> rectW = new ArrayList<>();
    private String reorderKey;

    private record Item(String key, String text, boolean visible) {}

    public WatermarkElement() {
        super("Watermark", 8, 8);
        width = 120;
        height = H;
        loadItems();
    }

    // ---------- item model ----------

    private void loadItems() {
        order.clear();
        hidden.clear();
        String cfg = Configs.watermarkItems;
        if (cfg != null && !cfg.isEmpty()) {
            for (String part : cfg.split(",")) {
                String[] kv = part.trim().split(":");
                if (kv.length == 0 || kv[0].isEmpty()) continue;
                order.add(kv[0]);
                if (kv.length > 1 && "0".equals(kv[1])) hidden.add(kv[0]);
            }
        }
        for (String k : DEFAULT_KEYS) if (!order.contains(k)) order.add(k);
    }

    private void saveItems() {
        StringBuilder sb = new StringBuilder();
        for (String k : order) {
            if (sb.length() > 0) sb.append(',');
            sb.append(k);
            if (hidden.contains(k)) sb.append(":0");
        }
        Configs.watermarkItems = sb.toString();
        Configs.save();
    }

    private String itemText(String key) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return switch (key) {
            case "server" -> {
                ServerInfo s = mc.getCurrentServerEntry();
                yield s != null ? s.address : Lang.t("Оффлайн", "Offline");
            }
            case "fps" -> mc.getCurrentFps() + " fps";
            case "ping" -> {
                var self = mc.getNetworkHandler() != null
                        ? mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid()) : null;
                yield self != null ? self.getLatency() + "ms" : "—ms";
            }
            case "time" -> LocalTime.now().format(TIME_FMT);
            case "user" -> mc.getSession().getUsername();
            default -> key;
        };
    }

    // ---------- interactions (chat only) ----------

    @Override
    public boolean scroll(double mouseX, double mouseY, double vertical) {
        int idx = hitItem(toLocalX((float) mouseX), toLocalY((float) mouseY));
        if (idx < 0) return false;
        String key = rectKeys.get(idx);
        if (!hidden.add(key)) hidden.remove(key); // toggle
        saveItems();
        return true;
    }

    /** LMB directly on an item starts an item-reorder drag instead of moving the element. */
    @Override
    protected boolean primaryAction(float localX, float localY) {
        int idx = hitItem(localX, localY);
        if (idx < 0) return false;
        reorderKey = rectKeys.get(idx);
        return true;
    }

    @Override
    protected String hintText() {
        return "Зажми ПКМ чтоб передвинуть, или СКМ чтобы скрыть";
    }

    private int hitItem(float mx, float my) {
        if (my < drag.y || my > drag.y + height) return -1;
        for (int i = 0; i < rectKeys.size(); i++) {
            float x = rectX.get(i), w = rectW.get(i);
            if (mx >= x && mx <= x + w) return i;
        }
        return -1;
    }

    private void updateReorder(float mouseX) {
        if (reorderKey == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        long handle = mc.getWindow().getHandle();
        boolean lmb = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (!lmb) {
            reorderKey = null;
            saveItems();
            return;
        }
        // rank = how many drawn items start left of the cursor
        int rank = 0;
        for (int i = 0; i < rectX.size(); i++) {
            if (rectX.get(i) + rectW.get(i) / 2f < mouseX) rank++;
        }
        order.remove(reorderKey);
        order.add(Math.min(rank, order.size()), reorderKey);
    }

    // ---------- render ----------

    @Override
    protected void draw(int mouseX, int mouseY) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) { width = height = 0; return; }

        updateReorder(toLocalX(mouseX));

        // in chat every item is drawn (hidden ones dimmed) so they stay editable;
        // in game only visible items take space
        List<Item> items = new ArrayList<>();
        for (String key : order) {
            boolean vis = !hidden.contains(key);
            if (!vis && !previewMode) continue;
            items.add(new Item(key, itemText(key), vis));
        }

        float sepW = tw(" | ", TEXT);
        float w = PAD + LOGO + 4;
        for (Item it : items) {
            w += tw(it.text(), TEXT);
            if (it != items.get(items.size() - 1)) w += sepW;
        }
        w += PAD;

        float vis = approachVis(true);
        float x = drag.x, y = drag.y + (1f - vis) * 6f;
        width = w;
        height = H;

        drawPanel(x, y, w, H, 5, vis);

        // logo: animated sprite when fps >= 60, static first frame below
        boolean animated = mc.getCurrentFps() >= ANIM_FPS_THRESHOLD;
        drawLogo(x + PAD, y + (H - LOGO) / 2f, LOGO, vis, animated);

        rectKeys.clear();
        rectX.clear();
        rectW.clear();

        float tx = x + PAD + LOGO + 4;
        float ty = y + (H - TEXT) / 2f - 0.5f;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            float iw = tw(it.text(), TEXT);
            float alpha = vis * (it.visible() ? 1f : 0.18f);
            int col = it.key().equals("server") ? COL_ACCENT : COL_TEXT;
            drawText(it.text(), tx, ty, withAlpha(col, alpha), TEXT);
            rectKeys.add(it.key());
            rectX.add(tx);
            rectW.add(iw);
            tx += iw;
            if (i < items.size() - 1) {
                drawText(" | ", tx, ty, withAlpha(COL_TEXT_DIM, alpha * 0.6f), TEXT);
                tx += sepW;
            }
        }
    }

    private void ensureLogoTexture() {
        if (logoTexTried) return;
        logoTexTried = true;
        try {
            var res = MinecraftClient.getInstance().getResourceManager().getResource(LOGO_TEX);
            if (res.isEmpty()) return;
            try (var in = res.get().getInputStream()) {
                NativeImage img = NativeImage.read(in);
                var tex = new NativeImageBackedTexture(() -> "chaos_helper_logo", img);
                MinecraftClient.getInstance().getTextureManager().registerTexture(LOGO_TEX, tex);
                tex.upload();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void drawLogo(float x, float y, float size, float alpha, boolean animated) {
        ensureLogoTexture();
        int frame = animated
                ? (int) (System.currentTimeMillis() / LOGO_FRAME_MS) % LOGO_FRAMES
                : 0;
        int col = frame % LOGO_COLS, row = frame / LOGO_COLS;
        Vector4f uv = new Vector4f(col / (float) LOGO_COLS, row / (float) LOGO_ROWS,
                (col + 1) / (float) LOGO_COLS, (row + 1) / (float) LOGO_ROWS);
        Color c = argb(withAlpha(0xFFFFFFFF, alpha));
        Client.RENDERER.texture(LOGO_TEX, x, y, size, size, 0f, uv,
                new Vector4f(3), c, c, c, c);
    }
}
