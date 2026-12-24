package com.aetherteam.aether.multiplayer;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.block.dungeon.DoorwayBlock;
import com.aetherteam.aether.entity.monster.dungeon.boss.Slider;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Objects;

final class SliderFight {
    private boolean checkedTool;
    private boolean awake;
    private boolean critical;
    private boolean moved;
    private int firstHits;
    private int secondHits;
    private int awaySince = -1;
    private float healthAtExit;
    private float initialAcceleration;

    void tick(ServerLevel level, ServerPlayer first, ServerPlayer second, Slider boss, int tick) {
        var dungeon = Objects.requireNonNull(boss.getDungeon());
        if (!checkedTool) {
            if (tick == 0) select(first, 1);
            if (tick < 10 || !dungeon.isPlayerTracked(first) || !dungeon.isPlayerTracked(second)) return;
            if (!first.getMainHandItem().isEmpty()) throw new AssertionError("Expected empty hand for Slider probe");
            float before = boss.getHealth();
            if (!attack(first, second, boss)) return;
            if (boss.getHealth() != before || boss.isAwake() || boss.isBossFight() || boss.getChatCooldown() <= 0) {
                throw new AssertionError("Slider failed to reject an empty hand");
            }
            Aether.LOGGER.info("[Slider] tick={} rejected empty hand, still asleep at {} HP", tick, before);
            select(first, 0);
            checkedTool = true;
            return;
        }
        if (!first.getMainHandItem().is(Items.NETHERITE_PICKAXE) || !second.getMainHandItem().is(Items.NETHERITE_PICKAXE)) {
            throw new AssertionError("Both players need netherite pickaxes");
        }
        if (!awake) {
            if (!attack(second, first, boss)) return;
            if (!boss.isAwake() || !boss.isBossFight() || boss.getHealth() != boss.getMaxHealth()) {
                throw new AssertionError("Pickaxe failed to wake Slider at full health");
            }
            initialAcceleration = boss.getVelocityIncrease();
            Aether.LOGGER.info("[Slider] tick={} {} woke Slider at {} HP, acceleration={}", tick,
                    second.getPlainTextName(), boss.getHealth(), initialAcceleration);
            awake = true;
            return;
        }

        if (!boss.isAwake() || !boss.isBossFight() || !dungeon.isPlayerTracked(first)) {
            throw new AssertionError("Slider reset while the first player was present");
        }
        moved |= boss.getTarget() != null && boss.getDeltaMovement().lengthSqr() > 0;
        if (awaySince == -1 && boss.getHealth() <= boss.getMaxHealth() * 0.75F) {
            healthAtExit = boss.getHealth();
            awaySince = tick;
            stepOutside(level, second, dungeon.roomBounds());
            Aether.LOGGER.info("[Slider] tick={} {} left the room at {} HP", tick, second.getPlainTextName(), healthAtExit);
            return;
        }
        boolean solo = awaySince >= 0 && tick - awaySince <= 25;
        if (dungeon.isPlayerTracked(second) == solo) {
            throw new AssertionError("Unexpected Slider participant list at t=" + tick + " solo=" + solo);
        }
        if (solo && tick - awaySince == 25) {
            if (boss.getHealth() >= healthAtExit) throw new AssertionError("Slider took no damage while the second player was outside");
            reposition(second, first, boss);
            return;
        }
        if (awaySince >= 0 && tick - awaySince == 26) {
            Aether.LOGGER.info("[Slider] tick={} {} tracked again, fight continued from {} to {} HP", tick,
                    second.getPlainTextName(), healthAtExit, boss.getHealth());
        }

        // Step aside when the Slider is about to run into a player.
        if (boss.getBoundingBox().inflate(0.5).intersects(first.getBoundingBox())) reposition(first, second, boss);
        if (!solo && boss.getBoundingBox().inflate(0.5).intersects(second.getBoundingBox())) reposition(second, first, boss);
        if (boss.invulnerableTime > 10) return;
        boolean firstTurn = solo || firstHits <= secondHits;
        var player = firstTurn ? first : second;
        float before = boss.getHealth();
        int stat = player.getStats().getValue(Stats.CUSTOM, Stats.DAMAGE_DEALT);
        if (!attack(player, firstTurn ? second : first, boss)) return;
        float damage = before - boss.getHealth();
        int credited = player.getStats().getValue(Stats.CUSTOM, Stats.DAMAGE_DEALT) - stat;
        if (damage <= 0 || credited != Math.round(damage * 10)) {
            throw new AssertionError("Uncredited Slider hit: damage=" + damage + " stat=" + credited);
        }
        if (firstTurn) firstHits++;
        else secondHits++;
        Aether.LOGGER.info("[Slider] tick={} hit={} player={} hp={} -> {} damageStatDelta={} playersHP={}/{}", tick,
                firstHits + secondHits, player.getPlainTextName(), before, boss.getHealth(), credited, first.getHealth(), second.getHealth());
        if (!critical && boss.getHealth() <= boss.getMaxHealth() / 4) {
            if (!boss.isCritical() || boss.getVelocityIncrease() <= initialAcceleration) {
                throw new AssertionError("Slider did not accelerate at quarter health");
            }
            critical = true;
            Aether.LOGGER.info("[Slider] tick={} critical at {} HP, acceleration={}", tick, boss.getHealth(), boss.getVelocityIncrease());
        }
        if (!boss.isAlive()) {
            if (!critical || !moved || firstHits == 0 || secondHits == 0 || awaySince < 0 || solo) {
                throw new AssertionError("Incomplete two-player Slider fight");
            }
            Aether.LOGGER.info("[Slider] defeated tick={} {} hits={}, {} hits={}", tick,
                    first.getPlainTextName(), firstHits, second.getPlainTextName(), secondHits);
        }
    }

    private static void select(ServerPlayer player, int slot) {
        player.getInventory().setSelectedSlot(slot);
        player.connection.send(new ClientboundSetHeldSlotPacket(slot));
    }

    private static boolean attack(ServerPlayer player, ServerPlayer other, Slider boss) {
        if (player.getAttackStrengthScale(0) < 1 || player.isUsingItem()) return false;
        var tool = player.getMainHandItem();
        player.lookAt(EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
        var range = player.getAttackRangeWith(tool);
        if (!Objects.requireNonNull(boss.getDungeon()).isPlayerWithinRoomInterior(player)
                || !player.isWithinAttackRange(tool, boss.getBoundingBox(), 0)
                || !(range.getClosesetHit(player, 1, EntitySelector.CAN_BE_PICKED) instanceof EntityHitResult hit)
                || hit.getEntity() != boss || !range.isInRange(player, hit.getLocation())) {
            reposition(player, other, boss);
            return false;
        }
        player.attack(boss);
        player.swing(InteractionHand.MAIN_HAND, true);
        return true;
    }

    private static void reposition(ServerPlayer player, ServerPlayer other, Slider boss) {
        // The pedestal is one block higher than the surrounding floor. Stay on solid ground even during vertical charges.
        var dungeon = Objects.requireNonNull(boss.getDungeon());
        var center = BlockPos.containing(boss.getX(), dungeon.originCoordinates().y, boss.getZ());
        var interior = dungeon.roomBounds().deflate(1);
        var target = boss.getBoundingBox().getCenter();
        var destination = BlockPos.betweenClosedStream(center.offset(-3, -1, -3), center.offset(3, 0, 3))
                .map(BlockPos::getBottomCenter)
                .filter(pos -> {
                    var offset = pos.subtract(target);
                    if (!interior.contains(pos) || Math.max(Math.abs(offset.x), Math.abs(offset.z)) < 2
                            || offset.horizontalDistanceSqr() > 11 || other.distanceToSqr(pos) <= 2) return false;
                    Vec3 eyes = pos.add(0, player.getEyeHeight(), 0);
                    Vec3 surface = boss.getBoundingBox().clip(eyes, target).orElseThrow();
                    return other.getBoundingBox().clip(eyes, surface).isEmpty() && canStand(player, pos);
                })
                .min(Comparator.comparingDouble(player::distanceToSqr))
                .orElseThrow(() -> new AssertionError("No clear ground near Slider at " + target));
        player.teleportTo(destination.x, destination.y, destination.z);
    }

    private static void stepOutside(ServerLevel level, ServerPlayer player, AABB room) {
        for (BlockPos door : BlockPos.betweenClosed(room)) {
            var state = level.getBlockState(door);
            if (!(state.getBlock() instanceof DoorwayBlock) || state.getValue(DoorwayBlock.INVISIBLE)) continue;
            for (var direction : Direction.Plane.HORIZONTAL) {
                var outside = door.relative(direction).getBottomCenter();
                if (!room.contains(outside) && canStand(player, outside)) {
                    player.teleportTo(outside.x, outside.y, outside.z);
                    return;
                }
            }
        }
        throw new AssertionError("Missing closed Slider doorway or adjacent tunnel");
    }

    private static boolean canStand(ServerPlayer player, Vec3 pos) {
        BlockPos floor = BlockPos.containing(pos).below();
        return player.level().getBlockState(floor).isFaceSturdy(player.level(), floor, Direction.UP)
                && player.level().noCollision(player, player.getBoundingBox().move(pos.subtract(player.position())));
    }
}
