package com.chaoshelper.api.render.msdf;

import lombok.Getter;
import com.chaoshelper.api.render.system.TextureUse;

import java.util.HashMap;
import java.util.Map;

public class Fonts {
    @Getter
    private final Map<String, MsdfFont> fonts = new HashMap<>();
    private final Map<String, Boolean> loadingInProgress = new HashMap<>();
    
    private static final Map<TextureUse, String> FONT_FILE_MAPPING = new HashMap<>();
    static {
        FONT_FILE_MAPPING.put(TextureUse.SFMEDIUM, "sfmedium");
        FONT_FILE_MAPPING.put(TextureUse.ICONS, "icons");
        FONT_FILE_MAPPING.put(TextureUse.EMOJIS, "emojis");
        FONT_FILE_MAPPING.put(TextureUse.ICONS_NURIK, "icons_nurik");
    }
    
    public Fonts() {}
    public MsdfFont get(TextureUse textureUse) {
        String name = textureUse.name();
        if (fonts.containsKey(name)) {
            return fonts.get(name);
        }
        if (loadingInProgress.getOrDefault(name, false)) {
            return null;
        }
        loadingInProgress.put(name, true);
        try {
            String fontFile = FONT_FILE_MAPPING.getOrDefault(textureUse, name.toLowerCase());
            MsdfFont font = MsdfFont.builder()
                    .atlas(fontFile)
                    .data(fontFile)
                    .build(textureUse);
            fonts.put(name, font);
            return font;
        } catch (Exception e) {
            System.err.println("Failed to load font: " + name + " - " + e.getMessage());
            return null;
        } finally {
            loadingInProgress.put(name, false);
        }
    }
    public void clearFonts() {
        fonts.clear();
    }
    
    public void preloadAll() {
        for (TextureUse textureUse : TextureUse.values()) {
            try {
                get(textureUse);
            } catch (Exception e) {
                System.err.println("Failed to preload font: " + textureUse.name() + " - " + e.getMessage());
            }
        }
    }
}
