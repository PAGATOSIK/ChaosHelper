package com.chaoshelper.all.utils.client.client;

import com.chaoshelper.all.utils.math.ColorUtility;

import java.awt.Color;

/**
 * Minimal theme settings — ChaosHelper uses a fixed accent theme
 * (Helix ClientSettings is not ported; only what api/render needs).
 */
public class ClientSettings {
    public static final ClientSettings INSTANCE = new ClientSettings();

    public Color getColor(int index) {
        return ColorUtility.transfusionEffect(6, index, ClientColors.RED_L, ClientColors.RED);
    }

    public Color getColorBright(int index) {
        return ColorUtility.transfusionEffect(4, index, ClientColors.RED_L, ClientColors.RED);
    }
}
