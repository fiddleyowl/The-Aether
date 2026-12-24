package com.aetherteam.aether.event.hooks;

import com.aetherteam.aether.AetherConfig;
import com.aetherteam.aether.AetherTags;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.mixin.mixins.common.accessor.ServerGamePacketListenerImplAccessor;
import com.aetherteam.aether.network.PacketDistributor;
import com.aetherteam.aether.network.packet.clientbound.AetherTravelPacket;
import com.aetherteam.aether.network.packet.clientbound.LeavingAetherPacket;
import com.aetherteam.aether.world.LevelUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

final class DimensionTravelHooks {
    private DimensionTravelHooks() {
    }

    static void dimensionTravel(Entity entity, ResourceKey<Level> dimension) {
        if (!(entity instanceof ServerPlayer player)) {
            return;
        }

        var aetherPlayer = player.getData(AetherDataAttachments.AETHER_PLAYER);
        if (AetherConfig.SERVER.spawn_in_aether.get() && aetherPlayer.canSpawnInAether()) {
            return;
        }
        if (!entity.level().getBiome(entity.blockPosition()).is(AetherTags.Biomes.DISPLAY_TRAVEL_TEXT)) {
            return;
        }

        if (entity.level().dimension() == LevelUtil.destinationDimension() && dimension == LevelUtil.returnDimension()) {
            updateTravelDisplay(player, true, true);
            return;
        }
        if (entity.level().dimension() == LevelUtil.returnDimension() && dimension == LevelUtil.destinationDimension()) {
            updateTravelDisplay(player, true, false);
            return;
        }

        updateTravelDisplay(player, false, false);
    }

    static void removePlayerAerbunny(Entity entity) {
        if (entity instanceof Player player) {
            player.getData(AetherDataAttachments.AETHER_PLAYER).removeAerbunny();
        }
    }

    static void remountPlayerAerbunny(Player player) {
        player.getData(AetherDataAttachments.AETHER_PLAYER).remountAerbunny(player);
    }

    static void travelling(Player player) {
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.getData(AetherDataAttachments.AETHER_PLAYER)
                .tickReturnFlight(serverPlayer.verticalCollisionBelow)) {
            ServerGamePacketListenerImplAccessor accessor = (ServerGamePacketListenerImplAccessor) serverPlayer.connection;
            accessor.aether$setAboveGroundTickCount(0);
            accessor.aether$setAboveGroundVehicleTickCount(0);
        }
    }

    private static void updateTravelDisplay(ServerPlayer player, boolean visible, boolean leavingAether) {
        PacketDistributor.sendToPlayer(player, new AetherTravelPacket(visible));
        if (visible) {
            PacketDistributor.sendToPlayer(player, new LeavingAetherPacket(leavingAether));
        }
    }
}
