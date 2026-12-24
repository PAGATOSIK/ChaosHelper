package com.chaoshelper.all.main.module.settings.impl.button;

import com.google.gson.JsonObject;
import com.chaoshelper.all.main.module.settings.Setting;

public class ButtonSetting extends Setting.Basic<Runnable, ButtonSetting> {
    public ButtonSetting(String name, Runnable action) {
        super(name, action);
    }

    public void press() {
        if (value != null) value.run();
    }

    @Override
    public void save(JsonObject json) {
    }

    @Override
    public void load(JsonObject json) {
    }
}
