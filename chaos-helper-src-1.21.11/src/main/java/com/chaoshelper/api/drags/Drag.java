package com.chaoshelper.api.drags;

/**
 * Draggable HUD widget anchor — Helix-style.
 * x/y = top-left position in scaled screen coords, width/height = last measured size.
 */
public class Drag {
    public float x, y, width, height, dX, dY;
    public final String name;
    public boolean dragging = false;

    public Drag(String name) {
        this.name = name;
    }

    public Drag bound(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        return this;
    }
}
