package com.chaoshelper.all.main.module.settings.impl.group;

import com.google.gson.JsonObject;
import com.chaoshelper.all.main.module.settings.Setting;
import com.chaoshelper.all.main.module.settings.impl.button.ButtonSetting;
import com.chaoshelper.all.main.module.settings.impl.checkbox.CheckBox;
import com.chaoshelper.all.main.module.settings.impl.enumsetting.EnumSetting;
import com.chaoshelper.all.main.module.settings.impl.slider.SliderSetting;
import com.chaoshelper.all.main.module.settings.impl.text.TextSetting;

import java.util.ArrayList;
import java.util.List;

public class Group extends Setting.Basic<List<Setting<?>>, Group> {
    public CheckBox enabled;

    public Group(String name) {
        super(name, new ArrayList<>());
    }

    public boolean isExpandable() {
        return !isEmpty();
    }

    public Group toggleable(boolean enabled) {
        if (this.enabled == null) {
            this.enabled = checkbox("Enabled", enabled);
        }
        return this;
    }

    public CheckBox checkbox(String name, boolean defaultValue) {
        return add(new CheckBox(name, defaultValue));
    }

    public TextSetting text(String name, String text) {
        return add(new TextSetting(name, text));
    }

    public ButtonSetting button(String name, Runnable action) {
        return add(new ButtonSetting(name, action));
    }

    public SliderSetting slider(String name, float defaultValue, float min, float max) {
        return add(new SliderSetting(name, defaultValue, min, max));
    }

    public <E extends Enum<E>> EnumSetting<E> enumSetting(String name, E defaultValue) {
        return add(new EnumSetting<>(name, defaultValue));
    }

    public <S extends Setting<?>> S add(S setting) {
        if (value == null) value = new ArrayList<>();
        setting.base = this;
        value.add(setting);
        return setting;
    }

    @Override
    public void resetSetting() {
        for (Setting<?> setting : value) {
            setting.resetSetting();
        }
    }

    public final List<Setting<?>> getSettings() {
        return value;
    }

    public boolean isEnabled() {
        return enabled == null || enabled.get();
    }

    public boolean isEmpty() {
        return value == null || value.isEmpty();
    }

    public Group group(String name) {
        return add(new Group(name));
    }

    @Override
    public void save(JsonObject json) {
        String name = this.name.concat(":group");
        JsonObject groupJson = new JsonObject();
        json.add(name, groupJson);
        for (Setting<?> setting : value) {
            setting.save(groupJson);
        }
    }

    @Override
    public void load(JsonObject json) {
        String name = this.name.concat(":group");
        if (json.has(name) && json.get(name).isJsonObject()) {
            JsonObject groupJson = json.getAsJsonObject(name);
            for (Setting<?> setting : value) {
                setting.load(groupJson);
            }
        }
    }
}
