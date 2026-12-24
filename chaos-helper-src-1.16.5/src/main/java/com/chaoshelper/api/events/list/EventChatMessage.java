package com.chaoshelper.api.events.list;

import com.chaoshelper.api.events.Event;
import net.minecraft.text.Text;

public class EventChatMessage extends Event {
    private Text message;

    public EventChatMessage(Text message) {
        this.message = message;
    }

    public Text getMessage() {
        return message;
    }

    public void setMessage(Text message) {
        this.message = message;
    }
}
