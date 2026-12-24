package com.aetherteam.aether.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/** Common Aether send helpers. NeoForge owns the connection and server lifecycle. */
public final class PacketDistributor {
    private PacketDistributor() {
    }

    public static void sendToServer(CustomPacketPayload payload) {
        AetherNetworkingClient.sendToServer(payload);
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection != null && player.connection.isAcceptingMessages() && player.connection.hasChannel(payload)) {
            player.connection.send(payload);
        }
    }

    public static void sendToAllPlayers(CustomPacketPayload payload) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            server.getPlayerList().getPlayers().forEach(player -> sendToPlayer(player, payload));
        }
    }

    public static void sendToPlayersTrackingEntityAndSelf(Entity entity, CustomPacketPayload payload) {
        if (entity.level() instanceof ServerLevel level) {
            for (var observer : level.getChunkSource().chunkMap.getPlayersWatching(entity)) {
                sendToPlayer(observer, payload);
            }
            if (entity instanceof ServerPlayer player) {
                sendToPlayer(player, payload);
            }
        }
    }

    public static void sendToPlayersNear(Level level, @Nullable Player excludedPlayer, double x, double y, double z, double radius, CustomPacketPayload payload) {
        if (level instanceof ServerLevel serverLevel) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(serverLevel,
                    excludedPlayer instanceof ServerPlayer excluded ? excluded : null, x, y, z, radius, payload);
        }
    }
}
