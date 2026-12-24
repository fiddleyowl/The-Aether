package com.aetherteam.aether.network.packet.serverbound;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.perk.data.ServerPerkData;
import com.aetherteam.aether.perk.types.DeveloperGlow;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import com.aetherteam.aether.network.AetherPayloadContext;

import java.util.UUID;

public class ServerDeveloperGlowPacket {
    /**
     * Applies the Developer Glow perk to a player on the server.
     */
    public record Apply(UUID playerUUID, DeveloperGlow developerGlow) implements CustomPacketPayload {
        public static final Type<ServerDeveloperGlowPacket.Apply> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Aether.MODID, "apply_developer_glow_server"));

        public static final StreamCodec<RegistryFriendlyByteBuf, ServerDeveloperGlowPacket.Apply> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC,
            ServerDeveloperGlowPacket.Apply::playerUUID,
            DeveloperGlow.STREAM_CODEC,
            ServerDeveloperGlowPacket.Apply::developerGlow,
            ServerDeveloperGlowPacket.Apply::new);

        @Override
        public Type<ServerDeveloperGlowPacket.Apply> type() {
            return TYPE;
        }

        public static void execute(ServerDeveloperGlowPacket.Apply payload, AetherPayloadContext context) {
            Player playerEntity = context.player();
            if (playerEntity.level().getServer() != null && playerEntity.getUUID().equals(payload.playerUUID()) && payload.developerGlow() != null) {
                ServerPerkData.DEVELOPER_GLOW_INSTANCE.applyPerkWithVerification(playerEntity.level().getServer(), payload.playerUUID(), payload.developerGlow());
            }
        }
    }

    /**
     * Removes the Developer Glow perk from a player on the server.
     */
    public record Remove(UUID playerUUID) implements CustomPacketPayload {
        public static final Type<ServerDeveloperGlowPacket.Remove> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Aether.MODID, "remove_developer_glow_server"));

        public static final StreamCodec<RegistryFriendlyByteBuf, ServerDeveloperGlowPacket.Remove> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC,
            ServerDeveloperGlowPacket.Remove::playerUUID,
            ServerDeveloperGlowPacket.Remove::new);

        @Override
        public Type<ServerDeveloperGlowPacket.Remove> type() {
            return TYPE;
        }

        public static void execute(ServerDeveloperGlowPacket.Remove payload, AetherPayloadContext context) {
            Player playerEntity = context.player();
            if (playerEntity.level().getServer() != null && playerEntity.getUUID().equals(payload.playerUUID())) {
                ServerPerkData.DEVELOPER_GLOW_INSTANCE.removePerk(playerEntity.level().getServer(), payload.playerUUID());
            }
        }
    }
}
