package com.chaoshelper.mixin.screen;

import com.chaoshelper.Client;
import com.chaoshelper.all.main.module.modules.impl.moderation.AutoBan;
import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public class ChatScreenMixin {

    @Inject(method = "sendMessage", at = @At("HEAD"), cancellable = true)
    private void chaosHelper$handleLocalCommand(String chatText, boolean addToHistory, CallbackInfo ci) {
        if (chatText != null && AutoBan.handleLocalCommand(chatText)) {
            ci.cancel();
        }
    }

    // HUD drag — Helix-style: widgets are moved by clicking them while chat is open
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void chaosHelper$hudClick(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (Client.HUD != null && Client.HUD.click((int) mouseX, (int) mouseY, button)) {
            cir.setReturnValue(true);
        }
    }

    // HUD scroll — watermark item hide/show while chat is open
    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void chaosHelper$hudScroll(double mouseX, double mouseY, double horizontal, double vertical,
                                       CallbackInfoReturnable<Boolean> cir) {
        if (Client.HUD != null && Client.HUD.scroll(mouseX, mouseY, vertical)) {
            cir.setReturnValue(true);
        }
    }
}
