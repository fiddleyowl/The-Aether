package com.aetherteam.aether.accessories.impl;

import com.aetherteam.aether.accessories.api.AccessoriesCapability;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.network.PacketDistributor;
import com.aetherteam.aether.network.packet.clientbound.AccessorySyncPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Central accessory runtime loop for lifecycle diffing, ticking, modifier closure and state sync.
 */
public final class AccessoryRuntime {
    private AccessoryRuntime() {
    }

    public static void tick(LivingEntity entity) {
        AccessoriesCapability capability = AccessoriesCapability.get(entity);
        if (capability == null) {
            return;
        }

        capability.process(shouldRunAccessoryTicks(entity));

        if (!entity.level().isClientSide() && capability.consumeSyncDirty()) {
            syncEntity(entity, capability.createSyncPacket());
        }
    }

    public static void forceSync(LivingEntity entity) {
        if (entity.level().isClientSide()) {
            return;
        }

        AccessoriesCapability capability = AccessoriesCapability.get(entity);
        if (capability == null) {
            return;
        }

        syncEntity(entity, capability.createSyncPacket());
    }

    public static void syncToPlayer(Entity trackedEntity, ServerPlayer player) {
        if (!(trackedEntity instanceof LivingEntity livingEntity)) {
            return;
        }

        AccessoriesCapability capability = AccessoriesCapability.get(livingEntity);
        if (capability != null) {
            PacketDistributor.sendToPlayer(player, capability.createSyncPacket());
        }
    }

    public static void clear(Entity entity) {
        if (!(entity instanceof LivingEntity livingEntity)) {
            return;
        }

        // ServerPlayer is reused across dimensions, including its current menu and slot containers.
        if (entity instanceof ServerPlayer && entity.getRemovalReason() == Entity.RemovalReason.CHANGED_DIMENSION) {
            return;
        }
        AccessoriesCapability capability = livingEntity.removeData(AetherDataAttachments.ACCESSORY_RUNTIME);
        if (capability != null) {
            // Unloading is not an unequip. Running item callbacks here can send packets after disconnect.
            capability.clearRuntimeState(false);
        }
    }

    private static void syncEntity(LivingEntity entity, AccessorySyncPacket packet) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, packet);
    }

    private static boolean shouldRunAccessoryTicks(LivingEntity entity) {
        if (!entity.level().isClientSide()) {
            return true;
        }
        if (!(entity instanceof Player player)) {
            return false;
        }
        return player.isLocalPlayer();
    }
}
