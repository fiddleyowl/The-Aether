package com.aetherteam.aether.multiplayer;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.entity.AetherEntityTypes;
import com.aetherteam.aether.entity.monster.PassiveWhirlwind;
import com.aetherteam.aether.entity.passive.Moa;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

final class MovementRegression {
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
}
