package com.chaoshelper.mixin.render;

import com.chaoshelper.Client;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the ChaosHelper icon right after the nametag of detected
 * ChaosHelper users. Injects inside renderLabelIfPresent while the label
 * billboard transform is still on the matrix stack and emits a textured
 * quad through the entity vertex consumer provider.
 */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    private static final float ICON_PX = 8f;
    private static final float ICON_GAP = 2f;

    @Inject(method = "renderLabelIfPresent",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/font/TextRenderer;draw(Lnet/minecraft/text/Text;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/client/font/TextRenderer$TextLayerType;II)I",
                    ordinal = 0, shift = At.Shift.AFTER))
    private void chaosHelper$nametagIcon(Entity entity, Text text, MatrixStack matrices,
                                          VertexConsumerProvider vertexConsumers, int light,
                                          float tickDelta, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || !(entity instanceof PlayerEntity player)
                || !Client.isChaosUser(player)) {
            return;
        }

        Identifier icon = Client.chaosIcon(Client.isChaosStaff(player));
        float halfWidth = mc.textRenderer.getWidth(text) / 2f;
        float iconX = halfWidth + ICON_GAP;

        RenderLayer layer = entity.isSneaky()
                ? RenderLayer.getTextSeeThrough(icon)
                : RenderLayer.getText(icon);
        VertexConsumer consumer = vertexConsumers.getBuffer(layer);
        var matrix = matrices.peek().getPositionMatrix();
        consumer.vertex(matrix, iconX, 0f, 0f).texture(0f, 0f).color(255, 255, 255, 255);
        consumer.vertex(matrix, iconX + ICON_PX, 0f, 0f).texture(1f, 0f).color(255, 255, 255, 255);
        consumer.vertex(matrix, iconX + ICON_PX, ICON_PX, 0f).texture(1f, 1f).color(255, 255, 255, 255);
        consumer.vertex(matrix, iconX, ICON_PX, 0f).texture(0f, 1f).color(255, 255, 255, 255);
    }
}
