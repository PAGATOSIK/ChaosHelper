package com.chaoshelper.api.render;

import com.chaoshelper.Client;
import org.joml.Vector2f;
import org.joml.Vector4f;

import java.awt.Color;

/** Convenience facade over {@link ClientRenderer} — single-color helpers. */
public final class ClientRendererFacade {

    private ClientRendererFacade() {}

    public static void rect(float x, float y, float w, float h, float round, Color color) {
        Client.RENDERER.rect(x, y, w, h, new Vector4f(round), 1f, color, color, color, color);
    }

    public static void rect(float x, float y, float w, float h, Vector4f round, Color color) {
        Client.RENDERER.rect(x, y, w, h, round, 1f, color, color, color, color);
    }

    public static void outline(float x, float y, float w, float h, float thickness, float round, Color color) {
        Client.RENDERER.outline(x, y, w, h, thickness, new Vector4f(round), new Vector2f(1), color, color, color, color);
    }

    public static void outline(float x, float y, float w, float h, float thickness, Vector4f round, Color color) {
        Client.RENDERER.outline(x, y, w, h, thickness, round, new Vector2f(1), color, color, color, color);
    }

    public static void line(float x1, float y1, float x2, float y2, Color color) {
        Client.RENDERER.line(x1, y1, x2, y2, 1f, 1f, 0f, color, color);
    }
}
