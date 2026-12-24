package com.chaoshelper.all.main.module.settings;

import com.google.gson.JsonObject;
import com.chaoshelper.all.main.module.settings.impl.group.Group;

import java.util.function.Consumer;
import java.util.function.Supplier;

public abstract class Setting<T> {
    protected T value;
    public String name;
    protected final T defaultValue;
    public Group base;
    public String _desc = "";

    protected Supplier<Boolean> visible = () -> true;
    protected Consumer<T> onChanged = ignored -> {};

    protected Setting(String name, T defaultValue) {
        this.name = name;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
        onChange();
    }

    protected void onChange() {
        onChanged.accept(value);
    }

    public void resetSetting() {
        this.value = defaultValue;
        onChange();
    }

    public void set(T value) {
        this.value = value;
        onChange();
    }

    public T getDefaultValue() {
        return defaultValue;
    }

    public String getDesc() {
        return _desc;
    }

    public String getName() {
        return name;
    }

    public Supplier<Boolean> getVisible() {
        return visible;
    }

    /** GUI renderer hook — ChaosHelper draws settings itself, no widget renderer needed. */
    public Object wrap() {
        return null;
    }

    public String serialize() {
        return value == null ? "" : value.toString();
    }

    public void deserialize(String raw) {
    }

    public abstract void save(JsonObject json);

    public abstract void load(JsonObject json);

    public static String storageName(Setting<?> setting) {
        java.util.List<String> parts = new java.util.ArrayList<>();
        Setting<?> cur = setting;
        while (cur != null) {
            parts.add(0, cur.name);
            cur = cur.base;
        }
        return String.join(".", parts);
    }

    public static abstract class Basic<T, Self extends Basic<T, Self>> extends Setting<T> {
        protected Basic(String name, T defaultValue) {
            super(name, defaultValue);
        }

        @SuppressWarnings("unchecked")
        protected Self self() {
            return (Self) this;
        }

        public Self desc(String desc) {
            this._desc = desc;
            return self();
        }

        @SafeVarargs
        public final Self visible(Supplier<Boolean>... suppliers) {
            this.visible = () -> {
                for (Supplier<Boolean> s : suppliers) {
                    if (!s.get()) return false;
                }
                return true;
            };
            return self();
        }

        public Self onChanged(Consumer<T> consumer) {
            this.onChanged = consumer;
            return self();
        }
    }
}
