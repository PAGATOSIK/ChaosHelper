package com.chaoshelper.api.configs;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

public class Configs {
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("chaos-helper.properties");
    public static boolean lowFireEnabled = false;
    public static int lowFirePercent = 50;

    public static boolean optimizerEnabled = false;
    public static int blockEntityDistance = 16;
    public static boolean hideBehind = false;

    public static boolean autoBanEnabled = false;
    public static boolean autoReportCheck = true;
    public static float reportDelay = 3.0f;
    /** How long to wait for a /report @check reply before moving on (seconds). */
    public static float reportTimeoutSeconds = 1.5f;
    public static boolean consoleReportsOnly = false;
    public static boolean autoBanHudEnabled = true;
    /** HUD element: report list — players with fewer than 3 reports. */
    public static boolean reportListHudEnabled = true;
    /** Serialized HUD element positions: "Name=x,y[,scale];Name2=x,y;" */
    public static String hudLayout = "";
    /** GUI panel scale X/Y (edge arrows + Ctrl+wheel in ClickGUI / AutoBan / ActionLog screens). */
    public static float clickGuiScaleX = 1f, clickGuiScaleY = 1f;
    public static float autoBanScreenScaleX = 1f, autoBanScreenScaleY = 1f;
    public static float actionLogScaleX = 1f, actionLogScaleY = 1f;
    /** Watermark item order/visibility: "server,fps:0,ping,time,user" ('key:0' = hidden). */
    public static String watermarkItems = "";
    public static boolean respectCommandCooldown = true;
    /** Единая очередь /mute /ban /kick с паузой. Можно выключить. */
    public static boolean commandQueueEnabled = false;
    /** Пауза между командами в очереди (мс), 200–3000. */
    public static int commandQueueGapMs = 800;
    public static boolean banModerators = true;
    /** BanFriend: whitelist players can trigger /ban nick 3дня 2.2 by writing "* nick 2.2" in chat. */
    public static boolean banFriendEnabled = false;
    /** Session counters — reset only when Minecraft is closed/restarted. */
    public static int bansFromReports = 0;
    public static int bansFromFriend = 0;
    public static int bansManual = 0;
    public static int mutesIssued = 0;

    public static void resetBanStats() {
        bansFromReports = 0;
        bansFromFriend = 0;
        bansManual = 0;
        mutesIssued = 0;
    }
    public static boolean debugEnabled = false;

    public static int hudX = -1;
    public static int hudY = -1;

    public static int resetIntervalMinutes = 15;

    public static boolean chatCheckerEnabled = true;
    public static boolean chatCheckerSpam = true;
    public static boolean chatCheckerInsult = true;
    public static boolean chatCheckerFamily = true;
    /** Hide /report @check reply lines from chat. Toggle with *check */
    public static boolean hideReportMessages = true;
    public static String lmStudioUrl = "http://localhost:1234/v1/chat/completions";

    public static final Map<String, Integer> reportCounts = new HashMap<>();
    public static final Set<String> checkedPlayers = new HashSet<>();
    /** Names are stored lower-case so membership does not depend on name casing. */
    public static final Set<String> whitelist = new HashSet<>();
    /** BanFriend whitelist (*wl2). Only these players can trigger "* nick 2.2" bans. */
    public static final Set<String> whitelist2 = new HashSet<>();
    /** Custom insult words 1.1 (оск). *bl add1 / remove1 / list1 */
    public static final Set<String> wordBlacklist = new HashSet<>();
    /** Custom family insult words/phrases 1.2 (оск.род). *bl add2 / remove2 / list2 */
    public static final Set<String> familyBlacklist = new HashSet<>();

    public static void load() {
        Properties properties = new Properties();
        if (!Files.exists(CONFIG_PATH)) return;

        try (InputStream input = Files.newInputStream(CONFIG_PATH)) {
            properties.load(input);
            lowFireEnabled = getBoolean(properties, "lowFireEnabled", lowFireEnabled);
            lowFirePercent = getInt(properties, "lowFirePercent", lowFirePercent);
            optimizerEnabled = getBoolean(properties, "optimizerEnabled", optimizerEnabled);
            blockEntityDistance = getInt(properties, "blockEntityDistance", blockEntityDistance);
            hideBehind = getBoolean(properties, "hideBehind", hideBehind);
            autoBanEnabled = getBoolean(properties, "autoBanEnabled", autoBanEnabled);
            autoReportCheck = getBoolean(properties, "autoReportCheck", autoReportCheck);
            reportDelay = getFloat(properties, "reportDelay", reportDelay);
            reportTimeoutSeconds = getFloat(properties, "reportTimeoutSeconds", reportTimeoutSeconds);
            if (reportTimeoutSeconds < 0.3f) reportTimeoutSeconds = 0.3f;
            if (reportTimeoutSeconds > 30f) reportTimeoutSeconds = 30f;
            consoleReportsOnly = getBoolean(properties, "consoleReportsOnly", consoleReportsOnly);
            autoBanHudEnabled = getBoolean(properties, "autoBanHudEnabled", autoBanHudEnabled);
            reportListHudEnabled = getBoolean(properties, "reportListHudEnabled", reportListHudEnabled);
            hudLayout = properties.getProperty("hudLayout", hudLayout);
            clickGuiScaleX = getFloat(properties, "clickGuiScaleX", getFloat(properties, "clickGuiScale", clickGuiScaleX));
            clickGuiScaleY = getFloat(properties, "clickGuiScaleY", getFloat(properties, "clickGuiScale", clickGuiScaleY));
            autoBanScreenScaleX = getFloat(properties, "autoBanScreenScaleX", getFloat(properties, "autoBanScreenScale", autoBanScreenScaleX));
            autoBanScreenScaleY = getFloat(properties, "autoBanScreenScaleY", getFloat(properties, "autoBanScreenScale", autoBanScreenScaleY));
            actionLogScaleX = getFloat(properties, "actionLogScaleX", getFloat(properties, "actionLogScale", actionLogScaleX));
            actionLogScaleY = getFloat(properties, "actionLogScaleY", getFloat(properties, "actionLogScale", actionLogScaleY));
            watermarkItems = properties.getProperty("watermarkItems", watermarkItems);
            respectCommandCooldown = getBoolean(properties, "respectCommandCooldown", respectCommandCooldown);
            commandQueueEnabled = getBoolean(properties, "commandQueueEnabled", commandQueueEnabled);
            commandQueueGapMs = getInt(properties, "commandQueueGapMs", commandQueueGapMs);
            if (commandQueueGapMs < 200) commandQueueGapMs = 200;
            if (commandQueueGapMs > 3000) commandQueueGapMs = 3000;
            banModerators = getBoolean(properties, "banModerators", banModerators);
            banFriendEnabled = getBoolean(properties, "banFriendEnabled", banFriendEnabled);
            debugEnabled = getBoolean(properties, "debugEnabled", debugEnabled);
            hudX = getInt(properties, "hudX", hudX);
            hudY = getInt(properties, "hudY", hudY);
            resetIntervalMinutes = getInt(properties, "resetIntervalMinutes", resetIntervalMinutes);
            if (resetIntervalMinutes <= 0) resetIntervalMinutes = 15;
            chatCheckerEnabled = getBoolean(properties, "chatCheckerEnabled", chatCheckerEnabled);
            chatCheckerSpam = getBoolean(properties, "chatCheckerSpam", chatCheckerSpam);
            chatCheckerInsult = getBoolean(properties, "chatCheckerInsult", chatCheckerInsult);
            chatCheckerFamily = getBoolean(properties, "chatCheckerFamily", chatCheckerFamily);
            hideReportMessages = getBoolean(properties, "hideReportMessages", hideReportMessages);
            lmStudioUrl = properties.getProperty("lmStudioUrl", lmStudioUrl);
            whitelist.clear();
            String savedWhitelist = properties.getProperty("whitelist", "");
            for (String name : savedWhitelist.split(",")) {
                String trimmed = name.trim().toLowerCase(java.util.Locale.ROOT);
                if (!trimmed.isEmpty()) whitelist.add(trimmed);
            }
            whitelist2.clear();
            String savedWhitelist2 = properties.getProperty("whitelist2", "");
            for (String name : savedWhitelist2.split(",")) {
                String trimmed = name.trim().toLowerCase(java.util.Locale.ROOT);
                if (!trimmed.isEmpty()) whitelist2.add(trimmed);
            }
            wordBlacklist.clear();
            String savedBlacklist = properties.getProperty("wordBlacklist", "");
            for (String word : savedBlacklist.split(",")) {
                String trimmed = word.trim().toLowerCase(java.util.Locale.ROOT);
                if (!trimmed.isEmpty()) wordBlacklist.add(trimmed);
            }
            familyBlacklist.clear();
            String savedFamilyBl = properties.getProperty("familyBlacklist", "");
            for (String word : savedFamilyBl.split(",")) {
                String trimmed = word.trim().toLowerCase(java.util.Locale.ROOT);
                if (!trimmed.isEmpty()) familyBlacklist.add(trimmed);
            }
        } catch (IOException | IllegalArgumentException ignored) {
            // A damaged config must not prevent Minecraft from starting.
        }
    }

    public static void save() {
        Properties properties = new Properties();
        properties.setProperty("lowFireEnabled", Boolean.toString(lowFireEnabled));
        properties.setProperty("lowFirePercent", Integer.toString(lowFirePercent));
        properties.setProperty("optimizerEnabled", Boolean.toString(optimizerEnabled));
        properties.setProperty("blockEntityDistance", Integer.toString(blockEntityDistance));
        properties.setProperty("hideBehind", Boolean.toString(hideBehind));
        properties.setProperty("autoBanEnabled", Boolean.toString(autoBanEnabled));
        properties.setProperty("autoReportCheck", Boolean.toString(autoReportCheck));
        properties.setProperty("reportDelay", Float.toString(reportDelay));
        properties.setProperty("reportTimeoutSeconds", Float.toString(reportTimeoutSeconds));
        properties.setProperty("consoleReportsOnly", Boolean.toString(consoleReportsOnly));
        properties.setProperty("autoBanHudEnabled", Boolean.toString(autoBanHudEnabled));
        properties.setProperty("reportListHudEnabled", Boolean.toString(reportListHudEnabled));
        properties.setProperty("hudLayout", hudLayout);
        properties.setProperty("clickGuiScaleX", Float.toString(clickGuiScaleX));
        properties.setProperty("clickGuiScaleY", Float.toString(clickGuiScaleY));
        properties.setProperty("autoBanScreenScaleX", Float.toString(autoBanScreenScaleX));
        properties.setProperty("autoBanScreenScaleY", Float.toString(autoBanScreenScaleY));
        properties.setProperty("actionLogScaleX", Float.toString(actionLogScaleX));
        properties.setProperty("actionLogScaleY", Float.toString(actionLogScaleY));
        properties.setProperty("watermarkItems", watermarkItems);
        properties.setProperty("respectCommandCooldown", Boolean.toString(respectCommandCooldown));
        properties.setProperty("commandQueueEnabled", Boolean.toString(commandQueueEnabled));
        properties.setProperty("commandQueueGapMs", Integer.toString(commandQueueGapMs));
        properties.setProperty("banModerators", Boolean.toString(banModerators));
        properties.setProperty("banFriendEnabled", Boolean.toString(banFriendEnabled));
        properties.setProperty("debugEnabled", Boolean.toString(debugEnabled));
        properties.setProperty("hudX", Integer.toString(hudX));
        properties.setProperty("hudY", Integer.toString(hudY));
        properties.setProperty("resetIntervalMinutes", Integer.toString(resetIntervalMinutes));
        properties.setProperty("chatCheckerEnabled", Boolean.toString(chatCheckerEnabled));
        properties.setProperty("chatCheckerSpam", Boolean.toString(chatCheckerSpam));
        properties.setProperty("chatCheckerInsult", Boolean.toString(chatCheckerInsult));
        properties.setProperty("chatCheckerFamily", Boolean.toString(chatCheckerFamily));
        properties.setProperty("hideReportMessages", Boolean.toString(hideReportMessages));
        properties.setProperty("lmStudioUrl", lmStudioUrl);
        properties.setProperty("whitelist", String.join(",", whitelist));
        properties.setProperty("whitelist2", String.join(",", whitelist2));
        properties.setProperty("wordBlacklist", String.join(",", wordBlacklist));
        properties.setProperty("familyBlacklist", String.join(",", familyBlacklist));

        if (com.chaoshelper.Client.MODULES != null) {
            for (com.chaoshelper.all.main.module.modules.Module module
                    : com.chaoshelper.Client.MODULES.getModules()) {
                properties.setProperty("module." + module.getName() + ".enabled",
                        Boolean.toString(module.isEnabled()));
                properties.setProperty("module." + module.getName() + ".key",
                        Integer.toString(module.getKey()));
                for (com.chaoshelper.all.main.module.settings.Setting<?> setting : module.allSettings()) {
                    properties.setProperty("set." + com.chaoshelper.all.main.module.settings.Setting.storageName(setting),
                            setting.serialize());
                }
            }
        }

        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (OutputStream output = Files.newOutputStream(CONFIG_PATH)) {
                properties.store(output, "ChaosHelper settings");
            }
        } catch (IOException ignored) {
            // Settings will remain active for this session if the disk is unavailable.
        }
    }

    /** Called by Client after MODULES is created — restores enabled state, binds and settings. */
    public static void loadModules() {
        if (com.chaoshelper.Client.MODULES == null || !Files.exists(CONFIG_PATH)) return;
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(CONFIG_PATH)) {
            properties.load(input);
        } catch (IOException ignored) {
            return;
        }
        for (com.chaoshelper.all.main.module.modules.Module module
                : com.chaoshelper.Client.MODULES.getModules()) {
            String enabled = properties.getProperty("module." + module.getName() + ".enabled");
            if (enabled != null) module.setEnabled(Boolean.parseBoolean(enabled), false);
            String key = properties.getProperty("module." + module.getName() + ".key");
            if (key != null) {
                try {
                    module.setKey(Integer.parseInt(key));
                } catch (NumberFormatException ignored) {
                }
            }
            for (com.chaoshelper.all.main.module.settings.Setting<?> setting : module.allSettings()) {
                String raw = properties.getProperty(
                        "set." + com.chaoshelper.all.main.module.settings.Setting.storageName(setting));
                if (raw != null) setting.deserialize(raw);
            }
        }
    }

    private static boolean getBoolean(Properties properties, String key, boolean fallback) {
        return Boolean.parseBoolean(properties.getProperty(key, Boolean.toString(fallback)));
    }

    private static int getInt(Properties properties, String key, int fallback) {
        return Integer.parseInt(properties.getProperty(key, Integer.toString(fallback)));
    }

    private static float getFloat(Properties properties, String key, float fallback) {
        return Float.parseFloat(properties.getProperty(key, Float.toString(fallback)));
    }
}
