package com.chaoshelper.all.main.module.modules.impl.misc;

import com.chaoshelper.Client;
import com.chaoshelper.all.main.module.modules.Category;
import com.chaoshelper.all.main.module.modules.Module;
import com.chaoshelper.all.main.module.settings.impl.checkbox.CheckBox;
import com.chaoshelper.all.main.module.settings.impl.enumsetting.EnumSetting;
import com.chaoshelper.all.main.screen.hud.HudElement;
import com.chaoshelper.all.main.screen.hud.HudTheme;
import com.chaoshelper.api.configs.Configs;

/**
 * HUD module — gates and configures all on-screen widgets (Helix "Interface").
 * Dragging is done from ChatScreen; positions persist in Configs.hudLayout.
 */
public class Interface extends Module {
    public static final Interface INSTANCE = new Interface();

    private final CheckBox watermark;
    private final CheckBox potions;
    private final CheckBox coords;
    private final CheckBox bps;
    private final CheckBox targetHud;
    private final CheckBox checkHud;
    private final CheckBox reportList;
    private final EnumSetting<HudTheme> theme;

    private Interface() {
        super("Interface", Category.MISC, "HUD-элементы на экране");

        watermark = checkbox("Ватермарка", true);
        potions = checkbox("Зелья", true);
        coords = checkbox("Координаты", true);
        bps = checkbox("BPS", true);
        targetHud = checkbox("Таргет худ", true);
        checkHud = checkbox("Проверка AutoBan", Configs.autoBanHudEnabled);
        reportList = checkbox("Репорты <3", Configs.reportListHudEnabled);
        theme = enumSetting("Тема", HudTheme.DEFAULT);

        watermark.onChanged(v -> setElement("Watermark", v));
        potions.onChanged(v -> setElement("Potions", v));
        coords.onChanged(v -> setElement("Cord", v));
        bps.onChanged(v -> setElement("Bps", v));
        targetHud.onChanged(v -> setElement("TargetHud", v));
        checkHud.onChanged(v -> Configs.autoBanHudEnabled = v);
        reportList.onChanged(v -> Configs.reportListHudEnabled = v);
        theme.onChanged(v -> HudTheme.apply(v));

        // HUD must stay visible by default — modules default to disabled.
        setEnabled(true);
    }

    private void setElement(String name, boolean enabled) {
        if (Client.HUD == null) return;
        HudElement e = Client.HUD.getElement(name);
        if (e != null) e.enabled = enabled;
    }

    @Override
    protected void onEnable() {
        apply();
    }

    private void apply() {
        HudTheme.apply(theme.get());
        setElement("Watermark", watermark.get());
        setElement("Potions", potions.get());
        setElement("Cord", coords.get());
        setElement("Bps", bps.get());
        setElement("TargetHud", targetHud.get());
    }
}
