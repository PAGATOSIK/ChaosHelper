package com.chaoshelper.api.events;

@FunctionalInterface
public interface EventBus<T extends Event> {
    void onEvent(T event);
}
