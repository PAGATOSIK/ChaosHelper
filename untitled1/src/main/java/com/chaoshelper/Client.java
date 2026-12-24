package com.chaoshelper;

import com.chaoshelper.all.main.module.modules.Module;
import com.chaoshelper.all.main.module.modules.Modules;
import com.chaoshelper.all.main.screen.hud.Hud;
import com.chaoshelper.all.main.screen.screens.ingame.ActionLogScreen;
import com.chaoshelper.all.main.screen.screens.ingame.AutoBanScreen;
import com.chaoshelper.all.main.screen.screens.ingame.ClickGuiScreen;
import com.chaoshelper.api.configs.Configs;
import com.chaoshelper.api.events.Events;
import com.chaoshelper.api.network.ChaosPayloads;
import com.chaoshelper.api.events.list.EventGameTick;
import com.chaoshelper.api.events.list.EventHudRender;
import com.chaoshelper.api.render.ClientRenderer;
import com.chaoshelper.api.render.msdf.Fonts;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.glfw.GLFW;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class Client implements ClientModInitializer {
    public static Client INSTANCE;

    public static final String NAME = "ChaosHelper";
    public static final String VER = "1.2.3-RC";
    public static final String TYPE = "DEV";
    public static final Logger LOGGER = LogManager.getLogger("chaos-helper");

    public static Events EVENTS;
    public static Modules MODULES;
    public static Hud HUD;
    public static Fonts FONTS;
    public static ClientRenderer RENDERER;

    public static boolean INITIALIZED = false;
    public static boolean FONTS_PRELOADED = false;
    public static boolean IS_PANIC = false;
    public static boolean IS_DEBUG = false;
    public static boolean IS_WINDOW_FOCUSED = true;

    private static KeyBinding openGuiKey;
    private static KeyBinding openAutoBanKey;
    private static KeyBinding openActionLogKey;

    private static final Map<Module, Boolean> keyStates = new HashMap<>();

    // ---- ChaosHelper user detection ----
    // Users are synced through the chaos.pagatosik.top worker registry.
    public static final Set<UUID> CHAOS_USERS = ConcurrentHashMap.newKeySet();
    private static final Set<String> CHAOS_STAFF = Set.of("pagatosik", "chaosf1iiiep", "cursed_q_q");
    public static final Identifier CH_ICON = Identifier.of("chaos-helper", "images/tab/default.png");
    public static final Identifier CH_ICON_GOLD = Identifier.of("chaos-helper", "images/tab/verifed.png");

    public static boolean isChaosUser(UUID uuid) {
        return uuid != null && CHAOS_USERS.contains(uuid);
    }

    public static boolean isChaosUser(PlayerListEntry entry) {
        return entry != null && isChaosUser(entry.getProfile().getId());
    }

    public static boolean isChaosUser(PlayerEntity player) {
        return player != null && isChaosUser(player.getUuid());
    }

    public static boolean isChaosStaff(String name) {
        return name != null && CHAOS_STAFF.contains(name.toLowerCase(Locale.ROOT));
    }

    public static boolean isChaosStaff(PlayerListEntry entry) {
        return entry != null && isChaosStaff(entry.getProfile().getName());
    }

    public static boolean isChaosStaff(PlayerEntity player) {
        if (player instanceof AbstractClientPlayerEntity acp) {
            return isChaosStaff(acp.getGameProfile().getName());
        }
        return isChaosStaff(player.getName().getString());
    }

    public static Identifier chaosIcon(boolean staff) {
        return staff ? CH_ICON_GOLD : CH_ICON;
    }

    // ---- HTTP sync via chaos.pagatosik.top worker ----
    private static final String CH_API = "https://chaos.pagatosik.top";
    // заполнить тем же значением, что env.MOD_SECRET в воркере (если задан)
    private static final String CH_MOD_KEY = "";
    private static final HttpClient CH_HTTP = HttpClient.newHttpClient();
    private static UUID lastChaosUuid;
    private static int chJoinDelay = -1;
    private static int chSyncTimer;

    private static void scheduleChaosSync() {
        if (chJoinDelay < 0) chJoinDelay = 40; // ~2s after joining a world
    }

    private static void chaosApiRequest(String path, String body, boolean post) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(CH_API + path))
                    .timeout(java.time.Duration.ofSeconds(8));
            if (!CH_MOD_KEY.isEmpty()) {
                b.header("X-Mod-Key", CH_MOD_KEY);
            }
            if (post) {
                b.header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body));
            } else {
                b.GET();
            }
            CH_HTTP.sendAsync(b.build(), HttpResponse.BodyHandlers.ofString())
                    .thenAccept(r -> {
                        if (r.statusCode() == 200) mergeChaosUsersJson(r.body());
                    });
        } catch (Exception ignored) {
        }
    }

    private static void mergeChaosUsersJson(String body) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            JsonArray arr = root.has("users") ? root.getAsJsonArray("users") : null;
            if (arr == null) return;
            for (JsonElement el : arr) {
                String id = null;
                if (el.isJsonObject()) {
                    JsonObject o = el.getAsJsonObject();
                    if (o.has("uuid")) id = o.get("uuid").getAsString();
                } else if (el.isJsonPrimitive()) {
                    id = el.getAsString();
                }
                if (id == null) continue;
                try {
                    CHAOS_USERS.add(UUID.fromString(id));
                } catch (IllegalArgumentException ignored) {
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void chaosRegister() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        chaosPost("/join", chaosJson("join"));
    }

    private static void chaosLeave() {
        if (lastChaosUuid == null) return;
        chaosPost("/leave", "{\"uuid\":\"" + lastChaosUuid + "\"}");
    }

    private static void chaosHeartbeat() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        chaosPost("/packet", chaosJson("heartbeat"));
    }

    private static String chaosJson(String type) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return "{}";
        String name = mc.player.getGameProfile().getName();
        return "{\"type\":\"" + type + "\",\"uuid\":\"" + mc.player.getUuid()
                + "\",\"name\":\"" + name.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}";
    }

    private static void chaosPost(String path, String body) {
        chaosApiRequest(path, body, true);
    }

    @Override
    public void onInitializeClient() {
        INSTANCE = this;

        Configs.load();
        Configs.resetBanStats();

        EVENTS = new Events();
        HUD = new Hud();
        MODULES = new Modules();
        FONTS = new Fonts();
        EVENTS.register(HUD);
        Configs.loadModules();
        ChaosPayloads.init();

        String category = "key.chaos-helper.category";
        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.chaos-helper.open_gui", GLFW.GLFW_KEY_RIGHT_CONTROL, category));
        openAutoBanKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.chaos-helper.open_autoban", GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        openActionLogKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.chaos-helper.open_actionlog", GLFW.GLFW_KEY_RIGHT_ALT, category));

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
        HudRenderCallback.EVENT.register(this::onHudRender);

        INITIALIZED = true;
    }

    /** GL-touching init — must run once the GL context is current (first frame). */
    public static void initRenderer() {
        if (RENDERER == null) {
            RENDERER = new ClientRenderer();
        }
    }

    private void onClientTick(MinecraftClient mc) {
        if (mc.player == null) {
            if (lastChaosUuid != null) {
                chaosLeave();
                lastChaosUuid = null;
            }
            chJoinDelay = -1;
            chSyncTimer = 0;
            return;
        }

        CHAOS_USERS.add(mc.player.getUuid());
        lastChaosUuid = mc.player.getUuid();
        scheduleChaosSync();

        if (chJoinDelay > 0 && --chJoinDelay == 0) {
            chaosRegister();
        }
        if (++chSyncTimer >= 1200) { // every ~60s
            chSyncTimer = 0;
            chaosHeartbeat();
            chaosApiRequest("/users", null, false);
        }

        if (!FONTS_PRELOADED && mc.world != null) {
            FONTS.preloadAll();
            FONTS_PRELOADED = true;
        }

        EVENTS.post(new EventGameTick());
        pollModuleKeys(mc);

        if (mc.currentScreen == null) {
            if (openGuiKey.wasPressed()) {
                mc.setScreen(new ClickGuiScreen());
            } else if (openAutoBanKey.wasPressed()) {
                mc.setScreen(new AutoBanScreen());
            } else if (openActionLogKey.wasPressed()) {
                mc.setScreen(new ActionLogScreen());
            }
        }
    }

    private void onHudRender(net.minecraft.client.gui.DrawContext context,
                             net.minecraft.client.render.RenderTickCounter tickCounter) {
        EVENTS.post(new EventHudRender(context, tickCounter));
        if (RENDERER != null) {
            RENDERER.runTasks();
        }
    }

    private void pollModuleKeys(MinecraftClient mc) {
        if (mc.currentScreen != null) return;
        long handle = mc.getWindow().getHandle();
        for (Module module : MODULES.getModules()) {
            int key = module.getKey();
            if (key == -1) continue;
            boolean down = GLFW.glfwGetKey(handle, key) == GLFW.GLFW_PRESS;
            boolean wasDown = keyStates.getOrDefault(module, false);
            keyStates.put(module, down);
            if (module.getBindType() == Module.BindType.HOLD) {
                if (down != wasDown) {
                    module.setEnabled(down);
                }
            } else if (down && !wasDown) {
                module.toggle();
            }
        }
    }
}
