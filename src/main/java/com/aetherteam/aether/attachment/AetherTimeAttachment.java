package com.aetherteam.aether.attachment;

import com.aetherteam.aether.AetherConfig;
import com.aetherteam.aether.network.packet.AetherTimeSyncPacket;
import com.aetherteam.aether.data.resources.registries.AetherDimensions;
import com.aetherteam.aether.internal.attachment.INBTSynchable;
import com.aetherteam.aether.internal.network.packet.SyncPacket;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;
import org.apache.commons.lang3.tuple.Triple;

import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Capability class to store data for the Aether's custom day/night cycle.
 * This capability only has an effect on levels where the dimension type's effects are set to the Aether's.
 *
 * @see com.aetherteam.aether.event.hooks.CapabilityHooks.AetherTimeHooks
 */
public class AetherTimeAttachment implements INBTSynchable {
    // Clock position and rate are saved and synchronized by ServerClockManager.
    private Boolean paused;
    private boolean isEternalDay = true;
    private boolean shouldWait = false;

    /**
     * Stores the following methods as able to be synced between client and server and vice-versa.
     */
    private final Map<String, Triple<Type, Consumer<Object>, Supplier<Object>>> synchableFunctions = Map.ofEntries(
            Map.entry("setEternalDay", Triple.of(Type.BOOLEAN, (object) -> this.setEternalDay((boolean) object), this::isEternalDay)),
            Map.entry("setShouldWait", Triple.of(Type.BOOLEAN, (object) -> this.setShouldWait((boolean) object), this::getShouldWait))
    );

    public static final Codec<AetherTimeAttachment> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("eternal_day").forGetter(AetherTimeAttachment::isEternalDay),
            Codec.BOOL.fieldOf("should_wait").forGetter(AetherTimeAttachment::getShouldWait)
    ).apply(instance, AetherTimeAttachment::new));

    protected AetherTimeAttachment() {

    }

    private AetherTimeAttachment(boolean eternalDay, boolean shouldWait) {
        this.setEternalDay(eternalDay);
        this.setShouldWait(shouldWait);
    }

    @Override
    public Map<String, Triple<Type, Consumer<Object>, Supplier<Object>>> getSynchableFunctions() {
        return this.synchableFunctions;
    }

    /**
     * Aether uses its own 24,000-unit world clock. A rate of 1/3 gives a 72,000-tick day.
     * Never change level game time, which is also used by scheduled ticks and entity AI.
     */
    public void updateClock(ServerLevel level) {
        var clock = level.registryAccess().getOrThrow(AetherDimensions.AETHER_CLOCK);
        var manager = level.clockManager();
        boolean sync = AetherConfig.SERVER.sync_aether_time.get();
        long overworld = level.getOverworldClockTime();
        if (this.shouldWait && (!sync || (!this.isEternalDay && overworld % 24000L == 6000L))) {
            this.setSynched(-1, Direction.DIMENSION, "setShouldWait", false, level);
        }
        boolean freeze = this.isEternalDay || this.shouldWait;
        if (this.paused == null || this.paused != freeze) {
            manager.setPaused(clock, freeze);
            this.paused = freeze;
        }
        float rate = sync ? manager.getRate(level.registryAccess().getOrThrow(WorldClocks.OVERWORLD)) : 1.0F / getTicksPerDayMultiplier();
        if (manager.getRate(clock) != rate) {
            manager.setRate(clock, rate);
        }
        long now = manager.getTotalTicks(clock);
        if (freeze && now % 24000L != 6000L) {
            manager.setTotalTicks(clock, now - Math.floorMod(now, 24000L) + 6000L);
        } else if (!freeze && sync && now != overworld) {
            manager.setTotalTicks(clock, overworld);
        }
    }

    /**
     * Sends the eternal day value to the client dimension.
     */
    public void updateEternalDay(Level level) {
        this.setSynched(-1, Direction.DIMENSION, "setEternalDay", this.isEternalDay, level);
    }

    /**
     * Sends the eternal day value to the client player.
     */
    public void updateEternalDay(ServerPlayer player) {
        this.setSynched(player.getId(), Direction.PLAYER, "setEternalDay", this.isEternalDay, player);
    }

    public void setEternalDay(boolean isEternalDay) {
        this.isEternalDay = isEternalDay;
    }

    /**
     * @return Whether eternal day is active, as a {@link Boolean}.
     */
    public boolean isEternalDay() {
        return this.isEternalDay;
    }

    public void setShouldWait(boolean shouldWait) {
        this.shouldWait = shouldWait;
    }

    /**
     * @return Whether there should be a wait to disable eternal day, as a {@link Boolean}.
     */
    public boolean getShouldWait() {
        return this.shouldWait;
    }

    public boolean isTimeSynced() {
        return AetherConfig.SERVER.sync_aether_time.get() && !this.isEternalDay() && !this.getShouldWait();
    }

    @Override
    public SyncPacket getSyncPacket(int entityID, String key, Type type, Object value) {
        return new AetherTimeSyncPacket(key, type, value);
    }

    public static int getTicksPerDayMultiplier() {
        return AetherConfig.SERVER.normal_length_aether_time.get() || AetherConfig.SERVER.sync_aether_time.get() ? 1 : 3;
    }

    public static int getTicksPerDay() {
        return 24000 * getTicksPerDayMultiplier();
    }
}
