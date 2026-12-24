package com.aetherteam.aether.event.hooks;

import com.aetherteam.aether.AetherConfig;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.data.resources.registries.AetherDimensions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;

final class DimensionTimeHooks {
    private DimensionTimeHooks() {
    }

    static void tickTime(Level level) {
        if (level.dimension().equals(AetherDimensions.AETHER_LEVEL) && level instanceof ServerLevel serverLevel) {
            serverLevel.getData(AetherDataAttachments.AETHER_TIME).updateClock(serverLevel);
            EntityHooks.tickAetherSkySpawns(serverLevel);
        }
    }

    static void checkEternalDayConfig(Level level) {
        if (!level.isClientSide() && level.hasData(AetherDataAttachments.AETHER_TIME)) {
            var aetherTime = level.getData(AetherDataAttachments.AETHER_TIME);
            boolean eternalDay = aetherTime.isEternalDay();
            if (AetherConfig.SERVER.disable_eternal_day.get() && eternalDay) {
                aetherTime.setEternalDay(false);
                aetherTime.updateEternalDay(level);
            }
        }
    }

    static void initializeLevelData(LevelAccessor level) {
        if (level instanceof ServerLevel serverLevel && serverLevel.dimension().equals(AetherDimensions.AETHER_LEVEL)) {
            checkEternalDayConfig(serverLevel);
            serverLevel.getData(AetherDataAttachments.AETHER_TIME).updateClock(serverLevel);
        }
    }

    static boolean isEternalDay(Player player) {
        return player.level().dimension().equals(AetherDimensions.AETHER_LEVEL)
                && player.level().getData(AetherDataAttachments.AETHER_TIME).isEternalDay();
    }
}
