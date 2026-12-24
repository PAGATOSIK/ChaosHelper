package com.chaoshelper.mixin.screen;

import com.chaoshelper.Client;
import com.chaoshelper.api.events.list.EventChatMessage;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatHud.class)
public class ChatHudMixin {

    @Inject(method = "addMessage(Lnet/minecraft/text/Text;)V", at = @At("HEAD"), cancellable = true)
    private void chaosHelper$onChatMessage(Text message, CallbackInfo ci) {
        if (shouldHide(message)) {
            ci.cancel();
        }
    }

    @Inject(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V", at = @At("HEAD"), cancellable = true)
    private void chaosHelper$onChatMessageSigned(Text message, MessageSignatureData signature, MessageIndicator indicator, CallbackInfo ci) {
        if (shouldHide(message)) {
            ci.cancel();
        }
    }

    private static boolean shouldHide(Text message) {
        if (message == null) return false;
        String content = message.getString();
        if (content.trim().isEmpty()) return true;
        if (Client.EVENTS == null) return false;
        EventChatMessage event = new EventChatMessage(message);
        Client.EVENTS.post(event);
        return event.isCancelled();
    }
}
