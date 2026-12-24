package com.aetherteam.aether.event.hooks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;

import javax.annotation.Nullable;

/**
 * Adapts shared Aether hooks to NeoForge event signatures.
 */
public final class EventHooks {
    private EventHooks() {
    }

    public static boolean onProjectileImpact(Projectile projectile, HitResult hitResult) {
        return net.neoforged.neoforge.event.EventHooks.onProjectileImpact(projectile, hitResult);
    }

    public static boolean canEntityGrief(Level level, Entity entity) {
        return !(level instanceof ServerLevel serverLevel) || net.neoforged.neoforge.event.EventHooks.canEntityGrief(serverLevel, entity);
    }

    public static boolean doPlayerHarvestCheck(@Nullable Player player, BlockState state, Level level, BlockPos pos) {
        return player != null && net.neoforged.neoforge.event.EventHooks.doPlayerHarvestCheck(player, state, level, pos);
    }

    @Nullable
    public static InteractionResult onArrowNock(ItemStack stack, Level level, Player player, InteractionHand hand, boolean hasAmmo) {
        return net.neoforged.neoforge.event.EventHooks.onArrowNock(stack, level, player, hand, hasAmmo);
    }

    public static int onArrowLoose(ItemStack stack, Level level, Player player, int charge, boolean hasAmmo) {
        return net.neoforged.neoforge.event.EventHooks.onArrowLoose(stack, level, player, charge, hasAmmo);
    }
}
