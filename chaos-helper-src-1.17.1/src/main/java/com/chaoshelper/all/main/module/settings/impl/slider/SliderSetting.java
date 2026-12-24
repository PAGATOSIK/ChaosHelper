package com.chaoshelper.all.main.module.settings.impl.slider;

import com.google.gson.JsonObject;
import com.chaoshelper.all.main.module.settings.Setting;

public class SliderSetting extends Setting.Basic<Float, SliderSetting> {
    public final float min;
    public final float max;

    public SliderSetting(String name, float defaultValue, float min, float max) {
        super(name, defaultValue);
        this.min = min;
        this.max = max;
    }

    public float get() {
        return value;
    }

    public int getInt() {
        return Math.round(value);
    }

    @Override
    public String serialize() {
        return Float.toString(get());
    }

    @Override
    public void deserialize(String raw) {
        try {
            set(Float.parseFloat(raw));
        } catch (NumberFormatException ignored) {
        }
    }

    @Override
    public void save(JsonObject json) {
        json.addProperty(name, get());
    }

    @Override
    public void load(JsonObject json) {
        if (json.has(name)) {
            set(json.get(name).getAsFloat());
        }
    }
}
