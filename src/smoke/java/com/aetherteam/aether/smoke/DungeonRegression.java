package com.aetherteam.aether.smoke;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.block.dungeon.DoorwayBlock;
import com.aetherteam.aether.block.portal.AetherPortalBlock;
import com.aetherteam.aether.blockentity.TreasureChestBlockEntity;
import com.aetherteam.aether.entity.AetherBossMob;
import com.aetherteam.aether.entity.monster.dungeon.boss.Slider;
import com.aetherteam.aether.entity.monster.dungeon.boss.SunSpirit;
import com.aetherteam.aether.entity.monster.dungeon.boss.ValkyrieQueen;
import com.aetherteam.aether.item.AetherItems;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.List;
import java.util.Objects;

final class DungeonRegression {
    static void verifyPortal(ServerLevel overworld, BlockPos entrance, BlockPos destination) {
        // Place a perpendicular frame in empty sky in the disposable smoke world.
        var base = new BlockPos(entrance.getX() + 4, overworld.getMaxY() - 8, entrance.getZ());
        var frame = BlockPos.betweenClosed(base.offset(0, -1, -1), base.offset(0, 3, 2));
        for (BlockPos pos : frame) {
            if (!overworld.isEmptyBlock(pos)) throw new AssertionError("Expected empty sky at " + pos);
        }
        try {
            for (BlockPos pos : frame) {
                int z = pos.getZ() - base.getZ();
                int y = pos.getY() - base.getY();
                if (z == -1 || z == 2 || y == -1 || y == 3) overworld.setBlockAndUpdate(pos, Blocks.GLOWSTONE.defaultBlockState());
            }
            overworld.setBlockAndUpdate(base, Blocks.WATER.defaultBlockState());
            var portal = AetherBlocks.AETHER_PORTAL.get();
            var state = overworld.getBlockState(base);
            if (!state.is(portal) || state.getValue(AetherPortalBlock.AXIS) != Direction.Axis.Z) {
                throw new AssertionError("Failed to create Z-axis portal");
            }
            var item = new ItemEntity(overworld, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, new ItemStack(Items.STICK));
            item.setYRot(-90);
            item.setDeltaMovement(0.35, 0.1, 0);
            var exit = Objects.requireNonNull(portal.getPortalDestination(overworld, item, base));
            var result = PositionMoveRotation.calculateAbsolute(PositionMoveRotation.of(item), PositionMoveRotation.of(exit), exit.relatives());
            if (!destination.closerToCenterThan(result.position(), 5) || Math.abs(result.yRot()) > 1.0E-5
                    || result.deltaMovement().distanceTo(new Vec3(0, 0.1, 0.35)) > 1.0E-5) {
                throw new AssertionError("Wrong exit for perpendicular portals " + result);
            }
            overworld.setBlockAndUpdate(base.below(), Blocks.AIR.defaultBlockState());
            for (BlockPos pos : frame) {
                if (overworld.getBlockState(pos).is(portal)) throw new AssertionError("Portal survived broken frame at " + pos);
            }
            Aether.LOGGER.info("Verified X/Z portal pairing, movement and frame removal");
        } finally {
            for (BlockPos pos : frame) overworld.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
    }

    static void verifyFight(ServerLevel level, ServerPlayer player, Mob mob, BlockPos reward) {
        var boss = (AetherBossMob<?>) mob;
        var dungeon = Objects.requireNonNull(boss.getDungeon());
        var room = dungeon.roomBounds();
        var doors = BlockPos.betweenClosedStream(room)
                .filter(pos -> room.contains(pos.getCenter()) && level.getBlockState(pos).getBlock() instanceof DoorwayBlock)
                .map(BlockPos::immutable).toList();
        if (doors.isEmpty()) throw new AssertionError("No entrance to " + room);
        checkDoors(level, doors, mob, true);
        boss.trackDungeon();
        if (!dungeon.isPlayerTracked(player) || !dungeon.isPlayerWithinRoomInterior(player)) {
            throw new AssertionError("Missing player in " + room);
        }

        ItemStack previous = player.getMainHandItem();
        try {
            if (mob instanceof SunSpirit spirit) {
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                for (int i = 0; i < 10 && !spirit.isBossFight(); i++) {
                    spirit.setChatCooldown(0);
                    spirit.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
                }
            } else {
                if (mob instanceof ValkyrieQueen queen) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AetherItems.VICTORY_MEDAL.get(), 10));
                    queen.handleNpcInteraction(player, (byte) 1);
                    if (!queen.isReady() || !player.getMainHandItem().isEmpty()) throw new AssertionError("Medal payment failed");
                }
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
                mob.hurtServer(level, level.damageSources().playerAttack(player), 1);
            }
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
        }
        boss.trackDungeon();
        if (!boss.isBossFight()) throw new AssertionError("Fight did not start for " + mob);
        checkDoors(level, doors, mob, false);
        verifyBossSave(level, mob, boss);

        Vec3 inside = player.position();
        try {
            player.setPos(doors.getFirst().getCenter());
            if (dungeon.isPlayerWithinRoomInterior(player)) throw new AssertionError("Doorway counts as room interior");
            player.setPos(inside.x, room.maxY + 1, inside.z);
            boss.trackDungeon();
            if (boss.isBossFight() || dungeon.isPlayerTracked(player) || mob instanceof Slider slider && slider.isAwake()) {
                throw new AssertionError("Fight still active after leaving " + room);
            }
            checkDoors(level, doors, mob, true);
        } finally {
            player.setPos(inside);
            boss.trackDungeon();
        }

        var chest = (TreasureChestBlockEntity) level.getBlockEntity(reward);
        var hit = new BlockHitResult(reward.getCenter(), Direction.UP, reward, false);
        var droppedChest = new ItemStack(AetherBlocks.TREASURE_CHEST.get());
        droppedChest.applyComponents(chest.collectComponents());
        var wrongKey = mob instanceof Slider ? AetherItems.SILVER_DUNGEON_KEY : AetherItems.BRONZE_DUNGEON_KEY;
        for (ItemStack stack : List.of(droppedChest, wrongKey.get().getDefaultInstance())) {
            level.getBlockState(reward).useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit);
            if (!chest.getLocked() || chest.canOpen(player) || stack.isEmpty()) throw new AssertionError("Invalid unlock with " + stack);
        }
        chest.getItem(0);
        if (chest.getLootTable() == null) throw new AssertionError("Locked chest generated loot too early");
        verifyReward(level, chest);
        Aether.LOGGER.info("Verified fight, {} doors, reset and save data for {}", doors.size(), mob);
    }

    private static void checkDoors(ServerLevel level, List<BlockPos> doors, Mob boss, boolean open) {
        for (var pos : doors) {
            var state = level.getBlockState(pos);
            if (state.getValue(DoorwayBlock.INVISIBLE) != open || state.getCollisionShape(level, pos).isEmpty() != open
                    || state.getCollisionShape(level, pos, CollisionContext.of(boss)).isEmpty()) {
                throw new AssertionError("Expected open=" + open + " at " + pos);
            }
        }
    }

    private static void verifyBossSave(ServerLevel level, Mob mob, AetherBossMob<?> boss) {
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        mob.saveWithoutId(output);
        CompoundTag tag = output.buildResult();
        checkBossLoad(level, mob, boss, tag);

        // Exercise the former Nitrogen fields on a fresh entity, without using a player save.
        var data = tag.getCompound("BossData").orElseThrow();
        var room = new CompoundTag();
        for (String axis : List.of("X", "Y", "Z")) {
            room.putDouble("Origin" + axis, data.getDouble("DungeonOrigin" + axis).orElseThrow());
            for (String edge : List.of("Min", "Max")) {
                room.putDouble("RoomBounds" + edge + axis, data.getDouble("Dungeon" + edge + axis).orElseThrow());
            }
        }
        tag.remove("BossData");
        tag.put("Dungeon", room);
        tag.putBoolean("BossFight", true);
        tag.putString("BossName", ComponentSerialization.CODEC.encodeStart(JsonOps.INSTANCE, boss.getBossName()).getOrThrow().toString());
        tag.getCompound("DungeonBounds").ifPresent(bounds -> {
            bounds.entrySet().forEach(entry -> tag.put("DungeonBounds" + entry.getKey(), entry.getValue()));
            tag.remove("DungeonBounds");
        });
        checkBossLoad(level, mob, boss, tag);
    }

    private static void checkBossLoad(ServerLevel level, Mob mob, AetherBossMob<?> boss, CompoundTag tag) {
        var copy = Objects.requireNonNull(mob.getType().create(level, EntitySpawnReason.LOAD));
        copy.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        var restored = (AetherBossMob<?>) copy;
        var dungeon = Objects.requireNonNull(boss.getDungeon());
        var loaded = Objects.requireNonNull(restored.getDungeon());
        if (!restored.isBossFight() || !restored.getBossName().equals(boss.getBossName())
                || !loaded.roomBounds().equals(dungeon.roomBounds()) || !loaded.originCoordinates().equals(dungeon.originCoordinates())
                || copy instanceof Slider slider && !slider.isAwake() || copy instanceof ValkyrieQueen queen && !queen.isReady()) {
            throw new AssertionError("Boss save mismatch for " + mob);
        }
        if (mob instanceof ValkyrieQueen) {
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            copy.saveWithoutId(output);
            var bounds = output.buildResult().getCompound("DungeonBounds").orElseThrow();
            var original = tag.getCompound("DungeonBounds").orElse(tag);
            String prefix = original == tag ? "DungeonBounds" : "";
            for (var entry : bounds.entrySet()) {
                if (!entry.getValue().equals(original.get(prefix + entry.getKey()))) throw new AssertionError("Lost silver dungeon bounds");
            }
        }
    }

    static void openReward(ServerLevel level, ServerPlayer player, TreasureChestBlockEntity chest) {
        var table = level.getServer().reloadableRegistries().getLootTable(Objects.requireNonNull(chest.getLootTable()));
        var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, chest.getBlockPos().getCenter())
                .withParameter(LootContextParams.THIS_ENTITY, player).withLuck(player.getLuck()).create(LootContextParamSets.CHEST);
        var expected = table.getRandomItems(params, chest.getLootTableSeed());
        var above = new AABB(chest.getBlockPos().above());
        var before = level.getEntitiesOfClass(ItemEntity.class, above);
        var menu = chest.createMenu(1, player.getInventory(), player);
        if (!(menu instanceof ChestMenu) || chest.getLootTable() != null) throw new AssertionError("Failed to open " + chest.getKind());
        menu.removed(player);
        for (ItemStack stack : chest) {
            if (!stack.isEmpty()) accountForReward(expected, stack);
        }
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, above)) {
            if (!before.contains(entity)) accountForReward(expected, entity.getItem());
        }
        if (expected.stream().anyMatch(stack -> !stack.isEmpty())) throw new AssertionError("Lost loot from " + chest.getKind() + ": " + expected);
        Aether.LOGGER.info("Verified all {} reward stacks for {}", expected.size(), chest.getKind());
    }

    private static void accountForReward(List<ItemStack> expected, ItemStack actual) {
        int remaining = actual.getCount();
        for (ItemStack stack : expected) {
            if (ItemStack.isSameItemSameComponents(stack, actual)) {
                int amount = Math.min(remaining, stack.getCount());
                stack.shrink(amount);
                remaining -= amount;
                if (remaining == 0) return;
            }
        }
        throw new AssertionError("Unexpected reward " + actual);
    }

    static void verifyReward(ServerLevel level, TreasureChestBlockEntity chest) {
        var saved = chest.saveWithFullMetadata(level.registryAccess());
        var copy = (TreasureChestBlockEntity) BlockEntity.loadStatic(chest.getBlockPos(), chest.getBlockState(), saved, level.registryAccess());
        if (copy == null || copy.getLocked() != chest.getLocked() || !copy.getKind().equals(chest.getKind())
                || copy.getLootTable() != chest.getLootTable()
                || chest.getLootTable() != null && copy.getLootTableSeed() != chest.getLootTableSeed()) {
            throw new AssertionError("Treasure chest save mismatch at " + chest.getBlockPos());
        }
        if (!chest.getLocked()) {
            for (int i = 0; i < chest.getContainerSize(); i++) {
                if (!ItemStack.matches(copy.getItem(i), chest.getItem(i))) throw new AssertionError("Lost reward in slot " + i);
            }
        }
    }
}
