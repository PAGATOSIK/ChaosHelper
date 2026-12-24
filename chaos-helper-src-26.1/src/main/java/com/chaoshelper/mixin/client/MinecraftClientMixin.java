package com.chaoshelper.mixin.client;

import com.chaoshelper.Client;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Flushes the ClientRenderer OVERLAY layer right before the framebuffer is
 * presented to the screen (Window#swapBuffers) — after blitToScreen has
 * already drawn the frame into the default framebuffer, so the overlay
 * composites on top of it.
 */
@Mixin(net.minecraft.client.MinecraftClient.class)
public class MinecraftClientMixin {

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/util/Window;swapBuffers(Lnet/minecraft/client/util/tracy/TracyFrameCapturer;)V", shift = At.Shift.BEFORE))
    private void chaosHelper$renderOverlay(CallbackInfo ci) {
        Client.initRenderer();
        if (Client.RENDERER == null) return;
        Client.RENDERER.prepare();
        Client.RENDERER.render();
    }
}
