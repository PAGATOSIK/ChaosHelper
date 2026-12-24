package com.chaoshelper.all.main.module.settings.impl.enumsetting;

import com.google.gson.JsonObject;
import com.chaoshelper.all.main.module.settings.Setting;

public class EnumSetting<E extends Enum<E>> extends Setting.Basic<E, EnumSetting<E>> {
    private final E[] values;

    @SafeVarargs
    public EnumSetting(String name, E defaultValue, E... values) {
        super(name, defaultValue);
        this.values = values.length > 0 ? values : defaultValue.getDeclaringClass().getEnumConstants();
    }

    public E get() {
        return value;
    }

    public void next() {
        E[] vals = values;
        int idx = java.util.Arrays.asList(vals).indexOf(value);
        set(vals[(idx + 1) % vals.length]);
    }

    public E[] getValues() {
        return values;
    }

    @Override
    public String serialize() {
        return value == null ? "" : value.name();
    }

    @Override
    @SuppressWarnings("unchecked")
    public void deserialize(String raw) {
        try {
            set(Enum.valueOf((Class<E>) values.getClass().getComponentType(), raw));
        } catch (IllegalArgumentException ignored) {
        }
    }

    @Override
    public void save(JsonObject json) {
        json.addProperty(name, value == null ? "" : value.name());
    }

    @Override
    @SuppressWarnings("unchecked")
    public void load(JsonObject json) {
        if (json.has(name)) {
            try {
                set(Enum.valueOf((Class<E>) values.getClass().getComponentType(), json.get(name).getAsString()));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }
}
