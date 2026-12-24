package com.chaoshelper.all.main.module.settings.impl.checkbox;

import com.google.gson.JsonObject;
import com.chaoshelper.all.main.module.settings.Setting;

public class CheckBox extends Setting.Basic<Boolean, CheckBox> {
    public CheckBox(String name, boolean defaultValue) {
        super(name, defaultValue);
    }

    public boolean get() {
        return Boolean.TRUE.equals(value);
    }

    @Override
    public String serialize() {
        return Boolean.toString(get());
    }

    @Override
    public void deserialize(String raw) {
        set(Boolean.parseBoolean(raw));
    }

    @Override
    public void save(JsonObject json) {
        json.addProperty(name, get());
    }

    @Override
    public void load(JsonObject json) {
        if (json.has(name)) {
            set(json.get(name).getAsBoolean());
        }
    }
}
