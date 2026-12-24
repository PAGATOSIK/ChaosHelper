package com.chaoshelper.api.events.list;

import com.chaoshelper.api.events.Event;

public class EventKey extends Event {
    private final int key;
    private final int action;

    public EventKey(int key, int action) {
        this.key = key;
        this.action = action;
    }

    public int getKey() {
        return key;
    }

    public int getAction() {
        return action;
    }
}
