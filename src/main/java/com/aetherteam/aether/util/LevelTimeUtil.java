package com.aetherteam.aether.util;

import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.attachment.AetherTimeAttachment;
import com.aetherteam.aether.data.resources.registries.AetherDimensions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;

/** Converts between the Aether's display ticks and native world clock units. */
public final class LevelTimeUtil {
    private LevelTimeUtil() {
    }

    public static long getTime(Level level) {
        if (!level.dimension().equals(AetherDimensions.AETHER_LEVEL)) {
            return level.getDefaultClockTime();
        }
        var clock = level.registryAccess().getOrThrow(AetherDimensions.AETHER_CLOCK);
        int multiplier = AetherTimeAttachment.getTicksPerDayMultiplier();
        return level.clockManager().getTotalTicks(clock) * multiplier
                + Math.round(level.clockManager().getPartialTick(clock) * multiplier);
    }

    public static void setTime(ServerLevel level, long time) {
        if (!level.dimension().equals(AetherDimensions.AETHER_LEVEL)) {
            level.dimensionType().defaultClock().ifPresent(clock -> level.clockManager().setTotalTicks(clock, time));
            return;
        }
        var manager = level.clockManager();
        long ticks = Math.floorDiv(time, AetherTimeAttachment.getTicksPerDayMultiplier());
        var data = level.getData(AetherDataAttachments.AETHER_TIME);
        if (data.isTimeSynced()) {
            manager.setTotalTicks(level.registryAccess().getOrThrow(WorldClocks.OVERWORLD), ticks);
        }
        manager.setTotalTicks(level.registryAccess().getOrThrow(AetherDimensions.AETHER_CLOCK), ticks);
    }
}
