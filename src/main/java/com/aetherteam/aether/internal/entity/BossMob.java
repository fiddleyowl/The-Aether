package com.aetherteam.aether.internal.entity;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public interface BossMob<T extends Mob & BossMob<T>> {
    TargetingConditions NON_COMBAT = TargetingConditions.forNonCombat().ignoreInvisibilityTesting();

    @Nullable
    BossRoomTracker<T> getDungeon();

    void setDungeon(@Nullable BossRoomTracker<T> dungeon);

    boolean isBossFight();

    void setBossFight(boolean fighting);

    Component getBossName();

    void setBossName(Component component);

    int getDeathScore();

    default void reset() {
        this.setBossFight(false);
    }

    @Nullable
    BlockState convertBlock(BlockState state);

    void onDungeonPlayerAdded(@Nullable Player player);

    void onDungeonPlayerRemoved(@Nullable Player player);

    @SuppressWarnings("unchecked")
    default void trackDungeon() {
        if (!(this instanceof Mob mob) || mob.level().isClientSide()) {
            return;
        }
        BossRoomTracker<T> dungeon = this.getDungeon();
        if (dungeon == null) {
            dungeon = BossRoomTracker.createFallback((T) this);
            this.setDungeon(dungeon);
        }
        dungeon.updateTrackedPlayers(this::onDungeonPlayerAdded, this::onDungeonPlayerRemoved);
        if (this.isBossFight() && dungeon.shouldResetFight()) {
            this.reset();
        }
    }

    default void tearDownRoom() {
        BossRoomTracker<T> dungeon = this.getDungeon();
        if (dungeon != null) {
            dungeon.modifyRoom(this::convertBlock);
        }
    }

    default void displayTooFarMessage(Player player) {
        com.aetherteam.aether.util.MessageUtil.sendPlayerMessage(player, Component.literal("I am too far away to damage this boss."), true);
    }

    static void writeRoom(CompoundTag tag, Vec3 origin, AABB bounds) {
        tag.putDouble("DungeonOriginX", origin.x);
        tag.putDouble("DungeonOriginY", origin.y);
        tag.putDouble("DungeonOriginZ", origin.z);
        tag.putDouble("DungeonMinX", bounds.minX);
        tag.putDouble("DungeonMinY", bounds.minY);
        tag.putDouble("DungeonMinZ", bounds.minZ);
        tag.putDouble("DungeonMaxX", bounds.maxX);
        tag.putDouble("DungeonMaxY", bounds.maxY);
        tag.putDouble("DungeonMaxZ", bounds.maxZ);
    }

    default void addBossSaveData(CompoundTag tag, HolderLookup.Provider provider) {
        BossRoomTracker<T> dungeon = this.getDungeon();
        if (dungeon != null) {
            writeRoom(tag, dungeon.originCoordinates(), dungeon.roomBounds());
        }
        tag.store("BossName", ComponentSerialization.CODEC, provider.createSerializationContext(NbtOps.INSTANCE), this.getBossName());
        tag.putBoolean("BossFight", this.isBossFight());
    }

    default void readBossSaveData(CompoundTag tag, HolderLookup.Provider provider) {
        this.readBossData(TagValueInput.create(ProblemReporter.DISCARDING, provider, tag));
    }

    default void readBossSaveData(ValueInput input) {
        var data = input.child("BossData");
        if (data.isPresent()) {
            this.readBossData(data.get());
            return;
        }
        // Nitrogen stored the fight and JSON name on the entity and the room in a separate compound.
        input.child("Dungeon").ifPresent(room -> this.readRoom(room, "", "RoomBounds"));
        this.setBossFight(input.getBooleanOr("BossFight", false));
        input.getString("BossName").ifPresent(json -> {
            try {
                ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                        .result().ifPresent(this::setBossName);
            } catch (JsonParseException ignored) {
                // Keep the default name if the old JSON is malformed.
            }
        });
    }

    private void readBossData(ValueInput data) {
        this.readRoom(data, "Dungeon", "Dungeon");
        data.read("BossName", ComponentSerialization.CODEC).ifPresent(this::setBossName);
        this.setBossFight(data.getBooleanOr("BossFight", false));
    }

    @SuppressWarnings("unchecked")
    private void readRoom(ValueInput data, String originPrefix, String boundsPrefix) {
        Vec3 origin = new Vec3(data.getDoubleOr(originPrefix + "OriginX", Double.NaN),
                data.getDoubleOr(originPrefix + "OriginY", Double.NaN),
                data.getDoubleOr(originPrefix + "OriginZ", Double.NaN));
        if (origin.isFinite()) {
            BossRoomTracker.readBounds(data, boundsPrefix).filter(bounds -> bounds.contains(origin))
                    .ifPresent(bounds -> this.setDungeon(new BossRoomTracker<>((T) this, origin, bounds)));
        }
    }

    default void addBossSaveData(CompoundTag tag) {
        if (this instanceof Mob mob) {
            this.addBossSaveData(tag, mob.registryAccess());
        }
    }

    default void readBossSaveData(CompoundTag tag) {
        if (this instanceof Mob mob) {
            this.readBossSaveData(tag, mob.registryAccess());
        }
    }
}
