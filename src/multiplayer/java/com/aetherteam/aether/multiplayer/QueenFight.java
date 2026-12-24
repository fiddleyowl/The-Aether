package com.aetherteam.aether.multiplayer;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.client.gui.component.dialogue.DialogueChoiceComponent;
import com.aetherteam.aether.client.gui.screen.ValkyrieQueenDialogueScreen;
import com.aetherteam.aether.data.resources.registries.AetherStructures;
import com.aetherteam.aether.entity.monster.dungeon.Valkyrie;
import com.aetherteam.aether.entity.monster.dungeon.boss.ValkyrieQueen;
import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.world.structurepiece.silverdungeon.SilverFloorPiece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Collect real trap drops, challenge the queen from Alice's client and take turns hitting her. */
final class QueenFight {
    private final List<BlockPos> traps = new ArrayList<>();
    private int trapTick = -60;
    private int duels;
    private int collected;
    private boolean challenged;
    private int blows;
    private float aliceDamage;
    private float bobDamage;

    void tick(ServerLevel level, ServerPlayer first, ServerPlayer second, ValkyrieQueen boss, int tick) {
        ServerPlayer alice = first.getGameProfile().name().equals("AetherAlice") ? first : second;
        ServerPlayer bob = alice == first ? second : first;
        var dungeon = Objects.requireNonNull(boss.getDungeon());
        AABB room = dungeon.roomBounds().deflate(1);
        if (tick == 0) {
            if (medals(alice) != 0 || boss.isReady()) throw new AssertionError("Expected a fresh silver dungeon");
            findTraps(level, boss);
        }
        if (!boss.isReady()) {
            if (medals(alice) != collected) {
                collected = medals(alice);
                Aether.LOGGER.info("[Queen] tick={} AetherAlice picked up medals={}/10 duels={} hp={}", tick, collected, duels, alice.getHealth());
            }
            if (collected < 10) {
                collect(level, alice, tick);
            } else if (tick % 10 == 0 && boss.getConversingPlayer() == null) {
                approach(alice, boss, room);
            }
            return;
        }
        if (!challenged) {
            if (collected - medals(alice) != 10 || duels < 10) throw new AssertionError("Queen did not take ten earned medals");
            challenged = true;
            Aether.LOGGER.info("[Queen] tick={} accepted 10 medals from AetherAlice, remaining={} ready={} hp={}",
                    tick, medals(alice), boss.isReady(), boss.getHealth());
        }
        if (blows > 0 && !boss.isBossFight()) throw new AssertionError("Queen reset during combat");
        if (!dungeon.isPlayerWithinRoomInterior(alice) || !dungeon.isPlayerWithinRoomInterior(bob)) {
            if (!dungeon.isPlayerWithinRoomInterior(alice)) approach(alice, boss, room);
            if (!dungeon.isPlayerWithinRoomInterior(bob)) approach(bob, boss, room);
            return;
        }
        if (!dungeon.isPlayerTracked(alice) || !dungeon.isPlayerTracked(bob)) return;
        ServerPlayer attacker = blows % 2 == 0 ? alice : bob;
        float before = boss.getHealth();
        int stats = attacker.getStats().getValue(Stats.CUSTOM, Stats.DAMAGE_DEALT);
        if (!strike(attacker, boss, room)) return;
        int delta = attacker.getStats().getValue(Stats.CUSTOM, Stats.DAMAGE_DEALT) - stats;
        float damage = before - boss.getHealth();
        if (blows == 0) {
            if (!boss.isBossFight() || boss.getHealth() != boss.getMaxHealth()) throw new AssertionError("Queen failed to start at full health");
        } else if (damage <= 0 || delta != Math.round(damage * 10)) {
            throw new AssertionError("Queen hit missing from damage statistics: damage=" + damage + " stat=" + delta);
        }
        if (attacker == alice) aliceDamage += damage;
        else bobDamage += damage;
        Aether.LOGGER.info("[Queen] tick={} hit={} player={} hp={} -> {} damageStatDelta={} playersHP={}/{}", tick, ++blows,
                attacker.getGameProfile().name(), before, boss.getHealth(), delta, alice.getHealth(), bob.getHealth());
        if (!boss.isAlive()) {
            if (aliceDamage <= 0 || bobDamage <= 0) throw new AssertionError("Both players must damage the queen");
            Aether.LOGGER.info("[Queen] defeated tick={} duels={} medals={} hits={} AetherAlice={} AetherBob={}",
                    tick, duels, collected, blows, aliceDamage, bobDamage);
        }
    }

    private static int medals(Player player) {
        return player.getInventory().countItem(AetherItems.VICTORY_MEDAL.get());
    }

    private static boolean isTrap(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.is(AetherBlocks.TRAPPED_ANGELIC_STONE.get()) || state.is(AetherBlocks.TRAPPED_LIGHT_ANGELIC_STONE.get());
    }

    private void findTraps(ServerLevel level, ValkyrieQueen boss) {
        var type = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(AetherStructures.SILVER_DUNGEON);
        var start = level.structureManager().getStructureAt(boss.blockPosition(), type.value());
        for (var piece : start.getPieces()) {
            if (piece instanceof SilverFloorPiece) {
                BlockPos.betweenClosedStream(piece.getBoundingBox()).filter(pos -> isTrap(level, pos)).map(BlockPos::immutable).forEach(traps::add);
            }
        }
        traps.sort(Comparator.comparingDouble(pos -> boss.distanceToSqr(pos.getCenter())));
        Aether.LOGGER.info("[Queen] dungeon={} floor traps={}", start.isValid(), traps.size());
    }

    private void collect(ServerLevel level, ServerPlayer player, int tick) {
        AABB nearby = player.getBoundingBox().inflate(10);
        for (var drop : level.getEntitiesOfClass(ItemEntity.class, nearby, item -> item.getItem().is(AetherItems.VICTORY_MEDAL.get()))) {
            if (drop.onGround() && drop.distanceToSqr(player) > 0.5) {
                // Let normal player collision collect the item once the pickup delay expires.
                Vec3 feet = drop.blockPosition().getBottomCenter();
                if (!level.noCollision(player, player.getBoundingBox().move(feet.subtract(player.position())))) feet = drop.position();
                player.teleportTo(feet.x, feet.y, feet.z);
            }
            return;
        }
        for (var enemy : level.getEntitiesOfClass(Valkyrie.class, nearby, Entity::isAlive)) {
            if (strike(player, enemy, nearby) && !enemy.isAlive()) {
                Aether.LOGGER.info("[Queen] tick={} won duel={} valkyrie={} hp={}", tick, ++duels, enemy.getId(), player.getHealth());
            }
            return;
        }
        if (tick - trapTick < 60 || player.isUsingItem()) return;
        while (!traps.isEmpty()) {
            BlockPos floor = traps.removeFirst();
            if (!isTrap(level, floor) || !level.isEmptyBlock(floor.above()) || !level.isEmptyBlock(floor.above(2))) continue;
            // Face clear space so the trap can place its Valkyrie three blocks ahead.
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                boolean clear = true;
                for (int i = 1; i <= 3; ++i) {
                    BlockPos next = floor.relative(direction, i);
                    if (!level.isEmptyBlock(next.above()) || !level.isEmptyBlock(next.above(2))
                            || !level.getBlockState(next).isFaceSturdy(level, next, Direction.UP)) clear = false;
                }
                if (!clear) continue;
                Vec3 feet = floor.above().getBottomCenter();
                player.teleportTo(level, feet.x, feet.y + 0.1, feet.z, Set.of(), direction.toYRot(), 0, false);
                trapTick = tick;
                Aether.LOGGER.info("[Queen] tick={} AetherAlice stepping on silver dungeon trap at {}", tick, floor);
                return;
            }
        }
        throw new AssertionError("Ran out of silver dungeon traps after " + duels + " duels");
    }

    private static boolean strike(ServerPlayer player, LivingEntity target, AABB area) {
        if (target.invulnerableTime > 10 || player.isUsingItem() || !player.getMainHandItem().is(Items.NETHERITE_SWORD)
                || player.getAttackStrengthScale(0.5F) < 1 || !approach(player, target, area)) return false;
        player.attack(target);
        player.swing(InteractionHand.MAIN_HAND, true);
        return true;
    }

    private static boolean approach(ServerPlayer player, LivingEntity target, AABB area) {
        ServerLevel level = player.level();
        BlockPos center = target.blockPosition();
        Vec3 aim = target.getBoundingBox().getCenter();
        Vec3 best = null;
        double bestScore = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -2, -3), center.offset(3, 1, 3))) {
            Vec3 feet = pos.getBottomCenter();
            double distance = feet.distanceToSqr(target.position());
            if (distance < 2 || distance > 9 || !area.contains(feet)) continue;
            double score = Math.abs(distance - 7) + Math.min(1.0, feet.distanceToSqr(player.position()) * 0.1);
            if (score >= bestScore) continue;
            BlockPos floor = pos.below();
            if (isTrap(level, floor) || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                    || !level.noCollision(player, player.getBoundingBox().move(feet.subtract(player.position())))) continue;
            Vec3 eyes = feet.add(0, player.getEyeHeight(), 0);
            if (level.clip(new ClipContext(eyes, aim, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
            if (level.players().stream().anyMatch(other -> other != player && (other.distanceToSqr(feet) < 1.0
                    || other.getBoundingBox().clip(eyes, aim).isPresent()))) continue;
            bestScore = score;
            best = feet;
        }
        if (best == null) return false;
        if (player.distanceToSqr(best) > 0.01) player.teleportTo(best.x, best.y, best.z);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, aim);
        if (!player.isWithinAttackRange(player.getWeaponItem(), target.getBoundingBox(), 0)) return false;
        var hit = player.getAttackRangeWith(player.getWeaponItem()).getClosesetHit(player, 1, Entity::isPickable);
        return hit instanceof EntityHitResult entityHit && entityHit.getEntity() == target;
    }

    static void clientTick() {
        Client.tick();
    }

    private static final class Client {
        private static int applesBefore;
        private static int lastApple = -100;

        static void tick() {
            Minecraft mc = Minecraft.getInstance();
            var player = mc.player;
            if (player == null || mc.level == null || mc.gameMode == null
                    || !player.getGameProfile().name().equals("AetherAlice")) return;
            var inventory = player.getInventory();
            if (applesBefore > 0) {
                if (inventory.getItem(8).getCount() < applesBefore || player.tickCount - lastApple > 80) {
                    mc.options.keyUse.setDown(false);
                    inventory.setSelectedSlot(0);
                    applesBefore = 0;
                }
                return;
            }
            if (player.getHealth() < 12 && mc.screen == null && player.tickCount - lastApple >= 100
                    && inventory.getItem(8).is(Items.GOLDEN_APPLE)
                    && !mc.level.getEntitiesOfClass(ValkyrieQueen.class, player.getBoundingBox().inflate(48)).isEmpty()) {
                Aether.LOGGER.info("[Queen] AetherAlice eating golden apple at hp={}", player.getHealth());
                applesBefore = inventory.getItem(8).getCount();
                lastApple = player.tickCount;
                inventory.setSelectedSlot(8);
                mc.options.keyUse.setDown(true);
                mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                return;
            }
            if (medals(player) < 10) return;
            if (mc.screen instanceof ValkyrieQueenDialogueScreen screen) {
                String choice = screen.children().size() == 3 ? "challenge" : "have_medals";
                var label = DialogueChoiceComponent.appendBrackets(screen.buildDialogueChoice(choice));
                for (var child : screen.children()) {
                    if (child instanceof DialogueChoiceComponent button && button.getMessage().equals(label)) {
                        Aether.LOGGER.info("[Queen] AetherAlice choosing {}", button.getMessage().getString());
                        button.keyPressed(new KeyEvent(257, 0, 0));
                        return;
                    }
                }
            } else if (mc.screen == null && player.tickCount % 5 == 0) {
                for (var boss : mc.level.getEntitiesOfClass(ValkyrieQueen.class, player.getBoundingBox().inflate(4))) {
                    if (!boss.isAlive() || boss.isReady() || !player.isWithinEntityInteractionRange(boss, 0) || !player.hasLineOfSight(boss)) continue;
                    player.lookAt(EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
                    var hit = player.getAttackRangeWith(player.getWeaponItem()).getClosesetHit(player, 1, Entity::isPickable);
                    if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() == boss) {
                        Aether.LOGGER.info("[Queen] AetherAlice interacting with queen={} medals={}", boss.getId(), medals(player));
                        mc.gameMode.interact(player, boss, entityHit, InteractionHand.MAIN_HAND);
                        return;
                    }
                }
            }
        }
    }
}
