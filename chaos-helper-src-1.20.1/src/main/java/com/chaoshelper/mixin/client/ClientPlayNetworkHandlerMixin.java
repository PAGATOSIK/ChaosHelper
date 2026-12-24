package com.chaoshelper.mixin.client;

import com.chaoshelper.all.main.module.modules.impl.moderation.AutoDetect;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityAnimationS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionSyncS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Feeds AutoDetect with raw entity movement data:
 * - relative move packets (server-accepted deltas, 1/4096 block units)
 * - position-sync packets (server corrections/teleports = desync evidence)
 */
@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {

    @Inject(method = "onEntity", at = @At("HEAD"))
    private void chaosHelper$onEntityMove(EntityS2CPacket packet, CallbackInfo ci) {
        if (!packet.isPositionChanged()) return;
        var world = MinecraftClient.getInstance().world;
        if (world == null) return;
        var entity = packet.getEntity(world);
        if (entity == null) return;
        // deltas are fixed-point 1/4096 blocks
        AutoDetect.onEntityMovePacket(entity.getId(),
                packet.getDeltaX() / 4096.0, packet.getDeltaY() / 4096.0, packet.getDeltaZ() / 4096.0);
    }

    @Inject(method = "onEntityPositionSync", at = @At("HEAD"))
    private void chaosHelper$onEntityPositionSync(EntityPositionSyncS2CPacket packet, CallbackInfo ci) {
        AutoDetect.onEntityPositionSync(packet.id());
    }

    // absolute entity teleport — legit teleports (ender pearl etc.) arrive here,
    // so it counts as sync evidence for the teleport-no-sync check
    @Inject(method = "onEntityPosition", at = @At("HEAD"))
    private void chaosHelper$onEntityPosition(EntityPositionS2CPacket packet, CallbackInfo ci) {
        AutoDetect.onEntityPositionSync(packet.entityId());
    }

    // knockback velocity — compared against actual movement next tick
    @Inject(method = "onEntityVelocityUpdate", at = @At("HEAD"))
    private void chaosHelper$onEntityVelocityUpdate(EntityVelocityUpdateS2CPacket packet, CallbackInfo ci) {
        AutoDetect.onEntityVelocity(packet.getEntityId(),
                packet.getVelocityX(), packet.getVelocityY(), packet.getVelocityZ());
    }

    // arm swing = attack wind-up; used by the reach check
    @Inject(method = "onEntityAnimation", at = @At("HEAD"))
    private void chaosHelper$onEntityAnimation(EntityAnimationS2CPacket packet, CallbackInfo ci) {
        int id = packet.getAnimationId();
        if (id == EntityAnimationS2CPacket.SWING_MAIN_HAND
                || id == EntityAnimationS2CPacket.SWING_OFF_HAND) {
            AutoDetect.onEntitySwing(packet.getEntityId());
        }
    }

    // damage packet carries attacker ids — reach/combat checks compare swing vs hit distance
    @Inject(method = "onEntityDamage", at = @At("HEAD"))
    private void chaosHelper$onEntityDamage(EntityDamageS2CPacket packet, CallbackInfo ci) {
        AutoDetect.onEntityDamage(packet.entityId(), packet.sourceDirectId(), packet.sourceCauseId());
    }

}
