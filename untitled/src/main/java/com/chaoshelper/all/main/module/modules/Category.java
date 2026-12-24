package com.chaoshelper.all.main.module.modules;

public enum Category {
    MODERATION("Moderation", "!"),
    CHAT("Chat", "#"),
    MISC("Misc", "*");

    private final String name;
    private final String icon;
    public float animation;

    Category(String name, String icon) {
        this.name = name;
        this.icon = icon;
    }

    public String getName() {
        return name;
    }

    public String getIcon() {
        return icon;
    }
}
