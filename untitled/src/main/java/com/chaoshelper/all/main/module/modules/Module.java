package com.chaoshelper.all.main.module.modules;

import com.google.gson.JsonObject;
import com.chaoshelper.Client;
import com.chaoshelper.all.main.module.settings.Setting;
import com.chaoshelper.all.main.module.settings.impl.group.Group;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;

public abstract class Module extends Group {
    protected static final MinecraftClient mc = MinecraftClient.getInstance();

    private String description;
    private Category category;
    private boolean enabled;
    private int key = -1;
    private BindType bindType = BindType.PRESS;

    public Module(String name, Category category, String description) {
        super(name.trim());
        this.category = category;
        this.description = description;
        this._desc = description;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public boolean isEnabled() {
        return enabled && !Client.IS_PANIC;
    }

    public boolean isDisabled() {
        return !isEnabled();
    }

    public int getKey() {
        return key;
    }

    public void setKey(int key) {
        this.key = key;
    }

    public String getKeyText() {
        return key == -1 ? "None" : "Key " + key;
    }

    public BindType getBindType() {
        return bindType;
    }

    public void setBindType(BindType bindType) {
        this.bindType = bindType;
    }

    public boolean isActivatable() {
        return true;
    }

    public static boolean nullCheck() {
        return mc.player == null || mc.world == null || mc.getNetworkHandler() == null;
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    public void setEnabled(boolean enabled) {
        setEnabled(enabled, true);
    }

    public void setEnabled(boolean enabled, boolean notification) {
        if (!isActivatable() || this.enabled == enabled) return;
        this.enabled = enabled;
        if (enabled) {
            onEnable();
            Client.EVENTS.register(this);
        } else {
            onDisable();
            Client.EVENTS.unregister(this);
        }
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }

    public void save(JsonObject json) {
        JsonObject me = new JsonObject();
        me.addProperty("state", enabled);
        me.addProperty("bind", key);
        me.addProperty("bindType", bindType.ordinal());
        JsonObject s = new JsonObject();
        me.add("settings", s);
        super.save(s);
        json.add(name, me);
    }

    public void load(JsonObject json) {
        if (json.has(name)) {
            JsonObject me = json.get(name).getAsJsonObject();
            if (me.has("bind")) key = me.get("bind").getAsInt();
            if (me.has("bindType")) bindType = BindType.values()[me.get("bindType").getAsInt()];
            if (me.has("settings")) super.load(me.get("settings").getAsJsonObject());
            if (me.has("state")) setEnabled(me.get("state").getAsBoolean(), false);
        }
    }

    public List<Setting<?>> allSettings() {
        List<Setting<?>> out = new ArrayList<>();
        collectSettings(this, out);
        return out;
    }

    private static void collectSettings(Group group, List<Setting<?>> out) {
        for (Setting<?> s : group.getSettings()) {
            if (s instanceof Group g) {
                collectSettings(g, out);
            } else {
                out.add(s);
            }
        }
    }

    public enum BindType {
        PRESS, HOLD;
    }
}
