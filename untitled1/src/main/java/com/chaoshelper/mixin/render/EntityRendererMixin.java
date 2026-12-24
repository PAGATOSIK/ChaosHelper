package com.chaoshelper.mixin.render;

import com.chaoshelper.Client;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the ChaosHelper icon right after the nametag of detected
 * ChaosHelper users. Replicates the exact billboard transform vanilla uses
 * for labels (translate -> camera orientation -> 0.025 scale) and emits a
 * textured quad through the entity vertex consumer provider.
 */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    private static final float ICON_PX = 8f;
    private static final float ICON_GAP = 2f;

    @Shadow protected EntityRenderDispatcher dispatcher;

    @Inject(method = "renderLabelIfPresent", at = @At("TAIL"))
    private void chaosHelper$nametagIcon(EntityRenderState state, Text text, MatrixStack matrices,
                                          VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || !(state instanceof PlayerEntityRenderState playerState)
                || state.nameLabelPos == null) {
            return;
        }

        Entity entity = mc.world.getEntityById(playerState.id);
        if (!(entity instanceof PlayerEntity player) || !Client.isChaosUser(player)) {
            return;
        }

        Identifier icon = Client.chaosIcon(Client.isChaosStaff(player));
        float halfWidth = mc.textRenderer.getWidth(text) / 2f;
        float iconX = halfWidth + ICON_GAP;

        matrices.push();
        matrices.translate(state.nameLabelPos.x, state.nameLabelPos.y + 0.5, state.nameLabelPos.z);
        matrices.multiply(dispatcher.getRotation());
        matrices.scale(0.025f, -0.025f, 0.025f);

        RenderLayer layer = state.sneaking
                ? RenderLayer.getTextSeeThrough(icon)
                : RenderLayer.getText(icon);
        VertexConsumer consumer = vertexConsumers.getBuffer(layer);
        var matrix = matrices.peek().getPositionMatrix();
        consumer.vertex(matrix, iconX, 0f, 0f).texture(0f, 0f).color(255, 255, 255, 255);
        consumer.vertex(matrix, iconX + ICON_PX, 0f, 0f).texture(1f, 0f).color(255, 255, 255, 255);
        consumer.vertex(matrix, iconX + ICON_PX, ICON_PX, 0f).texture(1f, 1f).color(255, 255, 255, 255);
        consumer.vertex(matrix, iconX, ICON_PX, 0f).texture(0f, 1f).color(255, 255, 255, 255);

        matrices.pop();
    }
}
