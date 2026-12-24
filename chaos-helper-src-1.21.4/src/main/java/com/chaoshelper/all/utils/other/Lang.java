package com.chaoshelper.all.utils.other;

import net.minecraft.client.MinecraftClient;

import java.util.Locale;

/**
 * GUI language auto-detection: CIS languages -> Russian, everything else -> English.
 */
public final class Lang {
    private static String lang;

    private Lang() {}

    public static String get() {
        if (lang == null) {
            String l = MinecraftClient.getInstance().options.language.toLowerCase(Locale.ROOT);
            lang = isCis(l) ? "ru" : "en";
        }
        return lang;
    }

    public static boolean isRu() {
        return "ru".equals(get());
    }

    public static String t(String ru, String en) {
        return isRu() ? ru : en;
    }

    /** English equivalents for hardcoded Russian UI strings (module settings, descriptions). */
    private static final java.util.Map<String, String> EN = java.util.Map.ofEntries(
            java.util.Map.entry("Автопроверка репортов и банов", "Auto report & ban check"),
            java.util.Map.entry("Контроль спама, оск и упом. родных", "Spam, insults & family mentions"),
            java.util.Map.entry("Автопроверка", "Auto check"),
            java.util.Map.entry("Задержка", "Delay"),
            java.util.Map.entry("Таймаут отчёта", "Report timeout"),
            java.util.Map.entry("Только консоль", "Console only"),
            java.util.Map.entry("HUD проверки", "Check HUD"),
            java.util.Map.entry("Скрывать /report", "Hide /report"),
            java.util.Map.entry("Ждать КД", "Wait cooldown"),
            java.util.Map.entry("Очередь команд", "Command queue"),
            java.util.Map.entry("Пауза очереди", "Queue gap"),
            java.util.Map.entry("Банить модеров", "Ban moderators"),
            java.util.Map.entry("Автосброс (мин)", "Auto reset (min)"),
            java.util.Map.entry("Спам", "Spam"),
            java.util.Map.entry("Оск", "Insult"),
            java.util.Map.entry("Упом-оск род", "Family insult"),
            java.util.Map.entry("HUD-элементы на экране", "HUD elements on screen"),
            java.util.Map.entry("Ватермарка", "Watermark"),
            java.util.Map.entry("Зелья", "Potions"),
            java.util.Map.entry("Координаты", "Coordinates"),
            java.util.Map.entry("Таргет худ", "Target HUD"),
            java.util.Map.entry("Проверка AutoBan", "AutoBan check"),
            java.util.Map.entry("Репорты <3", "Reports <3")
    );

    /** Display string: Russian as-is for CIS, English translation when available, otherwise original. */
    public static String disp(String ru) {
        if (isRu() || ru == null) return ru;
        return EN.getOrDefault(ru, ru);
    }

    private static boolean isCis(String l) {
        return l.startsWith("ru") || l.startsWith("uk") || l.startsWith("be")
                || l.startsWith("kk") || l.startsWith("ky") || l.startsWith("tg")
                || l.startsWith("uz") || l.startsWith("hy") || l.startsWith("ka")
                || l.startsWith("az") || l.startsWith("mk") || l.startsWith("sr")
                || l.startsWith("cnr") || l.startsWith("me_") || l.startsWith("ba")
                || l.startsWith("cv") || l.startsWith("os") || l.startsWith("ab")
                || l.startsWith("ady") || l.startsWith("ce") || l.startsWith("inh")
                || l.startsWith("kbd") || l.startsWith("ava") || l.startsWith("nog")
                || l.startsWith("tut") || l.startsWith("khk") || l.startsWith("tyv")
                || l.startsWith("sah") || l.startsWith("udm") || l.startsWith("mns")
                || l.startsWith("myv") || l.startsWith("chm") || l.startsWith("krc")
                || l.startsWith("gag") || l.startsWith("lbe") || l.startsWith("xal");
    }
}
