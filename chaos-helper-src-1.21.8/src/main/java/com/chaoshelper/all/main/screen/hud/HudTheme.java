package com.chaoshelper.all.main.screen.hud;

/**
 * HUD accent theme presets (Helix ThemePresets style).
 * Applied to {@link HudElement#COL_ACCENT} — every widget picks it up on next draw.
 */
public enum HudTheme {
    DEFAULT("Стандарт", 0xFFFACC15),
    PURPLE("Purple", 0xFF8A2BE2),
    BLUE("Blue", 0xFF0077B6),
    LAVANDA("Lavanda", 0xFF924CD5),
    RED("Red", 0xFFFF050E),
    GREEN("Green", 0xFF228B22);

    private final String displayName;
    private final int accent;

    HudTheme(String displayName, int accent) {
        this.displayName = displayName;
        this.accent = accent;
    }

    public int getAccent() {
        return accent;
    }

    @Override
    public String toString() {
        return displayName;
    }

    public static void apply(HudTheme theme) {
        if (theme != null) HudElement.COL_ACCENT = theme.accent;
    }
}
