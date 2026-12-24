package com.chaoshelper.api.network;

import com.chaoshelper.Client;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.UUID;

/**
 * Server-assisted ChaosHelper user detection.
 *
 * C2S `chaos-helper:hello` (empty) is sent on every play join. A proxy/plugin
 * that understands the channel replies S2C `chaos-helper:users` with a
 * comma-separated list of UUIDs of known ChaosHelper users; those UUIDs are
 * merged into {@link Client#CHAOS_USERS} so tab/nametag icons appear without
 * waiting for the target to chat.
 */
public final class ChaosPayloads {

    private ChaosPayloads() {
    }

    public record Hello() implements CustomPayload {
        public static final Id<Hello> ID = new Id<>(Identifier.of("chaos-helper", "hello"));
        public static final PacketCodec<RegistryByteBuf, Hello> CODEC = PacketCodec.unit(new Hello());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record Users(String data) implements CustomPayload {
        public static final Id<Users> ID = new Id<>(Identifier.of("chaos-helper", "users"));
        public static final PacketCodec<RegistryByteBuf, Users> CODEC = PacketCodec.of(
                (payload, buf) -> buf.writeString(payload.data()),
                buf -> new Users(buf.readString(32767)));

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(Hello.ID, Hello.CODEC);
        PayloadTypeRegistry.playS2C().register(Users.ID, Users.CODEC);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                ClientPlayNetworking.send(new Hello()));

        ClientPlayNetworking.registerGlobalReceiver(Users.ID, (payload, context) ->
                onUsersPayload(payload.data()));
    }

    public static void onUsersPayload(String data) {
        if (data == null || data.isEmpty()) return;
        for (String part : data.split(",")) {
            try {
                Client.CHAOS_USERS.add(UUID.fromString(part.trim()));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }
}
