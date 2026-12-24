package com.chaoshelper.api.events.list;

import com.chaoshelper.api.events.Event;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

public class EventHudRender extends Event {
    private final DrawContext context;
    private final RenderTickCounter tickCounter;

    public EventHudRender(DrawContext context, RenderTickCounter tickCounter) {
        this.context = context;
        this.tickCounter = tickCounter;
    }

    public DrawContext getContext() {
        return context;
    }

    public RenderTickCounter getTickCounter() {
        return tickCounter;
    }
}
