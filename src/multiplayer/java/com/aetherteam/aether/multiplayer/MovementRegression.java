package com.aetherteam.aether.multiplayer;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.entity.AetherEntityTypes;
import com.aetherteam.aether.entity.miscellaneous.Parachute;
import com.aetherteam.aether.entity.monster.PassiveWhirlwind;
import com.aetherteam.aether.entity.passive.Moa;
import com.aetherteam.aether.entity.passive.Phyg;
import com.aetherteam.aether.item.AetherItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityMountEvent;

final class MovementRegression {
    private static ServerPlayer rejectNextDeployment;

    static boolean rejectParachute(EntityMountEvent event) {
        if (event.getEntityMounting() == rejectNextDeployment && event.isMounting()
                && event.getEntityBeingMounted() instanceof Parachute) {
            event.setCanceled(true);
            rejectNextDeployment = null;
            return true;
        }
        return false;
    }

    static void verify(ServerLevel level, BlockPos origin) {
        Vec3 center = origin.atY(level.getMaxY() - 8).getBottomCenter();
        var whirlwind = new PassiveWhirlwind(AetherEntityTypes.WHIRLWIND.get(), level);
        whirlwind.setNoAi(true);
        whirlwind.setPos(center);
        var moa = new Moa(AetherEntityTypes.MOA.get(), level);
        moa.setPos(center.add(2, 0, 0));
        moa.setDeltaMovement(0, -0.1, 0);
        if (!level.addFreshEntity(moa)) throw new AssertionError("Could not create a Moa for the movement check");
        try {
            // A loaded entity outside the simulation boundary can receive impulses without ticking itself.
            for (int i = 0; i < 80; i++) whirlwind.aiStep();
            Vec3 drift = moa.getDeltaMovement();
            if (!drift.isFinite() || drift.y != -0.1 || drift.x >= 0) {
                throw new AssertionError("Whirlwind outer pull changed vertical speed or failed to attract Moa: " + drift);
            }
            moa.setPos(center.add(0.25, 0, 0));
            whirlwind.aiStep();
            if (moa.getDeltaMovement().y != 0.125) {
                throw new AssertionError("Whirlwind did not lift Moa at altitude " + center.y);
            }
            Aether.LOGGER.info("[Movement] Moa after 80 outer pulls={}, inner lift={} at y={}", drift, moa.getDeltaMovement().y, center.y);
        } finally {
            moa.discard();
        }
    }

    static void verifyRiding(ServerLevel level, ServerPlayer player, ServerPlayer jumper) {
        var mount = new Phyg(AetherEntityTypes.PHYG.get(), level);
        mount.setPos(player.position().add(0, 2, 0));
        mount.setNoAi(true);
        if (!level.addFreshEntity(mount)) throw new AssertionError("Could not spawn Phyg");
        mount.setSaddled(true);
        if (!player.startRiding(mount, true, true)) throw new AssertionError("Could not ride Phyg");
        player.setShiftKeyDown(true);
        player.rideTick();
        if (!mount.hasPassenger(player)) throw new AssertionError("Voluntary midair dismount");
        mount.ejectPassengers();
        if (player.isPassenger()) throw new AssertionError("Forced midair dismount failed");

        player.setShiftKeyDown(false);
        mount.discard();
        jumper.teleportTo(jumper.getX(), jumper.getY() + 4, jumper.getZ());
        jumper.setOnGround(false);
        var stack = AetherItems.GOLDEN_PARACHUTE.toStack();
        jumper.setItemInHand(InteractionHand.MAIN_HAND, stack);
        for (int use = 1; use <= 2; use++) {
            var previous = jumper.getVehicle();
            stack.use(level, jumper, InteractionHand.MAIN_HAND);
            if (!(jumper.getVehicle() instanceof Parachute) || jumper.getVehicle() == previous || stack.getDamageValue() != use) {
                throw new AssertionError("Failed to deploy parachute " + use);
            }
            if (previous != null) previous.discard();
        }
        var previous = jumper.getVehicle();
        rejectNextDeployment = jumper;
        stack.use(level, jumper, InteractionHand.MAIN_HAND);
        if (rejectNextDeployment != null || jumper.getVehicle() != previous || stack.getDamageValue() != 2) {
            throw new AssertionError("Canceled parachute switch changed vehicle or durability");
        }
        previous.discard();
        Aether.LOGGER.info("[Movement] Verified airborne dismount, parachute replacement and failed boarding");
    }
}
