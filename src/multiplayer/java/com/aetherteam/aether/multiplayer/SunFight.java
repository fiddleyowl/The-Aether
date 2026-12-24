package com.aetherteam.aether.multiplayer;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.entity.monster.dungeon.FireMinion;
import com.aetherteam.aether.entity.monster.dungeon.boss.SunSpirit;
import com.aetherteam.aether.entity.projectile.crystal.IceCrystal;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/** Two survival players taking turns talking, returning ice crystals and striking during the freeze. */
final class SunFight {
    private int dialogue;
    private int returns;
    private int freezes;
    private int blows;
    private final Set<FireMinion> summoned = new HashSet<>();
    private boolean frozen;
    private boolean checkedImmunity;
    private IceCrystal reflected;

    void tick(ServerLevel level, ServerPlayer first, ServerPlayer second, SunSpirit boss, int tick) {
        var dungeon = Objects.requireNonNull(boss.getDungeon());
        AABB room = dungeon.roomBounds();
        if (!boss.isBossFight()) {
            if (returns > 0 || dialogue >= 10) throw new AssertionError("Sun Spirit fight failed to start or reset");
            if (boss.getChatCooldown() > 0 || !dungeon.isPlayerTracked(first) || !dungeon.isPlayerTracked(second)) return;
            ServerPlayer speaker = dialogue % 2 == 0 ? first : second;
            var hit = approach(speaker, boss, room, speaker == first);
            if (hit == null || !dungeon.isPlayerWithinRoomInterior(speaker)) return;
            speaker.interactOn(boss, InteractionHand.MAIN_HAND, hit.getLocation().subtract(boss.position()));
            if (boss.getChatCooldown() <= 0) throw new AssertionError("Sun Spirit ignored interaction");
            Aether.LOGGER.info("[Sun] tick={} dialogue={} player={} active={} hp={}", tick, ++dialogue,
                    speaker.getPlainTextName(), boss.isBossFight(), boss.getHealth());
            if (boss.isBossFight() && boss.getHealth() != boss.getMaxHealth()) {
                throw new AssertionError("Sun Spirit started below full health");
            }
            return;
        }

        if (!checkedImmunity && !boss.isFrozen() && ready(first) && approach(first, boss, room, true) != null) {
            float health = boss.getHealth();
            strike(first, boss);
            if (boss.getHealth() != health || boss.isFrozen()) throw new AssertionError("Unfrozen Sun Spirit took sword damage");
            checkedImmunity = true;
            Aether.LOGGER.info("[Sun] tick={} resisted melee before first freeze hp={}", tick, health);
        }

        if (frozen != boss.isFrozen()) {
            frozen = boss.isFrozen();
            if (frozen) {
                var source = boss.getLastDamageSource();
                ServerPlayer expected = freezes % 2 == 0 ? first : second;
                if (reflected == null || source == null || source.getDirectEntity() != reflected
                        || source.getEntity() != expected || boss.getFrozenDuration() <= 0) {
                    throw new AssertionError("Freeze did not come from the returned crystal");
                }
                if (!summoned.addAll(level.getEntitiesOfClass(FireMinion.class, room, Entity::isAlive))) {
                    throw new AssertionError("Freeze did not summon a Fire Minion");
                }
                Aether.LOGGER.info("[Sun] tick={} freeze={} crystal={} player={} hp={} duration={} summoned={}", tick, ++freezes,
                        reflected.getId(), expected.getPlainTextName(), boss.getHealth(), boss.getFrozenDuration(), summoned.size());
            } else {
                Aether.LOGGER.info("[Sun] tick={} thaw hp={} meleeHits={}", tick, boss.getHealth(), blows);
                stand(first, room, dungeon.originCoordinates().add(5, 0, 0));
                stand(second, room, dungeon.originCoordinates().add(-5, 0, 0));
            }
        }

        if (!frozen) {
            for (var ice : level.getEntitiesOfClass(IceCrystal.class, room, ice -> ice.getOwner() == boss)) {
                if (ice.tickCount == 0) Aether.LOGGER.info("[Sun] tick={} launched ice={} hp={}", tick, ice.getId(), boss.getHealth());
                if (ice.tickCount >= 5 && ice.distanceTo(boss) >= 2.5F) {
                    reflect(freezes % 2 == 0 ? first : second, boss, ice, room, tick);
                    return;
                }
            }
        }

        ServerPlayer attacker = blows % 2 == 0 ? first : second;
        if (!ready(attacker)) return;
        LivingEntity target = boss;
        if (!frozen || boss.invulnerableTime > 10) {
            var minions = level.getEntitiesOfClass(FireMinion.class, room, m -> m.isAlive() && m.invulnerableTime <= 10);
            if (minions.isEmpty()) return;
            target = minions.getFirst();
        }
        if (approach(attacker, target, room, attacker == first) == null) return;
        float before = target.getHealth();
        strike(attacker, target);
        if (target.getHealth() >= before) throw new AssertionError("Charged attack failed against " + target);
        Aether.LOGGER.info("[Sun] tick={} melee={} player={} target={} hp={} -> {}", tick, ++blows,
                attacker.getPlainTextName(), target.getType(), before, target.getHealth());
    }

    // A returned crystal can deal the killing blow during the entity tick, before our next turn.
    void verifyDefeat(ServerPlayer first, ServerPlayer second, int tick) {
        if (!checkedImmunity || dialogue != 10 || freezes < 2 || returns < freezes || blows == 0) {
            throw new AssertionError("Incomplete Sun Spirit fight");
        }
        long minionsKilled = summoned.stream().filter(LivingEntity::isDeadOrDying).count();
        if (minionsKilled == 0) throw new AssertionError("No fire minion defeated");
        Aether.LOGGER.info("[Sun] defeated tick={} dialogue={} returned={} freezes={} meleeHits={} minionsKilled={} playersHP={}/{}",
                tick, dialogue, returns, freezes, blows, minionsKilled, first.getHealth(), second.getHealth());
    }

    private void reflect(ServerPlayer player, SunSpirit boss, IceCrystal ice, AABB room, int tick) {
        if (!ready(player)) return;
        // The crystal keeps its altitude and takes the attacker's yaw. Line up behind it,
        // leading the moving boss by the estimated flight time at 2.5 blocks per tick.
        Vec3 intercept = boss.position().add(boss.getDeltaMovement().scale(ice.distanceTo(boss) / 2.5));
        Vec3 behind = ice.position().subtract(intercept).horizontal().normalize();
        for (double distance : new double[]{2.2, 1.2}) {
            if (!stand(player, room, ice.position().add(behind.scale(distance))) || aim(player, ice) == null) continue;
            strike(player, ice);
            if (ice.getOwner() != player) throw new AssertionError("Ice crystal did not change owner");
            reflected = ice;
            Aether.LOGGER.info("[Sun] tick={} return={} crystal={} age={} player={} distance={}", tick, ++returns,
                    ice.getId(), ice.tickCount, player.getPlainTextName(), ice.distanceTo(boss));
            return;
        }
    }

    private static EntityHitResult approach(ServerPlayer player, LivingEntity target, AABB room, boolean left) {
        Vec3 offset = new Vec3(left ? -2.8 : 2.8, 0, 0);
        for (int side = 0; side < 4; side++) {
            if (stand(player, room, target.position().add(offset))) {
                var hit = aim(player, target);
                if (hit != null) return hit;
            }
            offset = offset.yRot((float) (Math.PI / 2));
        }
        return null;
    }

    private static boolean stand(ServerPlayer player, AABB room, Vec3 position) {
        Vec3 feet = new Vec3(position.x, room.minY + 1, position.z);
        BlockPos floor = BlockPos.containing(feet).below();
        if (!room.deflate(1).contains(feet) || !player.level().getBlockState(floor).isFaceSturdy(player.level(), floor, Direction.UP)
                || !player.level().noCollision(player, player.getBoundingBox().move(feet.subtract(player.position())))) return false;
        if (player.distanceToSqr(feet) > 0.01) player.teleportTo(feet.x, feet.y, feet.z);
        return true;
    }

    private static EntityHitResult aim(ServerPlayer player, Entity target) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
        if (!player.isWithinAttackRange(player.getWeaponItem(), target.getBoundingBox(), 0)) return null;
        var hit = player.getAttackRangeWith(player.getWeaponItem()).getClosesetHit(player, 1.0F, EntitySelector.CAN_BE_PICKED);
        return hit instanceof EntityHitResult entityHit && entityHit.getEntity() == target ? entityHit : null;
    }

    private static boolean ready(ServerPlayer player) {
        return player.getAttackStrengthScale(0.5F) == 1.0F && !player.isUsingItem();
    }

    private static void strike(ServerPlayer player, Entity target) {
        player.attack(target);
        player.swing(InteractionHand.MAIN_HAND, true);
    }
}
