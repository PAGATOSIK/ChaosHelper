package com.chaoshelper.all.main.module.settings.impl.text;

import com.google.gson.JsonObject;
import com.chaoshelper.all.main.module.settings.Setting;

public class TextSetting extends Setting.Basic<String, TextSetting> {
    public TextSetting(String name, String defaultValue) {
        super(name, defaultValue == null ? "" : defaultValue);
    }

    public String get() {
        return value;
    }

    @Override
    public String serialize() {
        return get();
    }

    @Override
    public void deserialize(String raw) {
        set(raw);
    }

    @Override
    public void save(JsonObject json) {
        json.addProperty(name, value);
    }

    @Override
    public void load(JsonObject json) {
        if (json.has(name)) {
            set(json.get(name).getAsString());
        }
    }
}
