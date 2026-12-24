package com.aetherteam.aether.multiplayer;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.entity.AetherEntityTypes;
import com.aetherteam.aether.entity.monster.Swet;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import static com.aetherteam.aether.multiplayer.Party.*;

/** Test normal and occupied Swets, then confirm that vanilla slime splitting still works. */
final class SwetRegression {
    private Slime target;
    private Vec3 origin;
    private int round, ticks, hits, unexpectedChildren;

    static void observe(String client, Player rider) {
        if (rider == null) return;
        for (String color : new String[]{"blue", "golden"}) {
            String prefix = client + "-" + color;
            if (signaled(prefix + "-free")) continue;
            if (rider.getVehicle() instanceof Swet swet && swet.hasPassenger(rider)
                    && swet.getType() == (color.equals("blue") ? AetherEntityTypes.BLUE_SWET.get() : AetherEntityTypes.GOLDEN_SWET.get())) {
                if (!signaled(prefix + "-captured")) signal(prefix + "-captured", swet.getUUID().toString());
            } else if (!rider.isPassenger() && signaled(prefix + "-captured")) {
                signal(prefix + "-free", "");
            }
            return;
        }
    }

    boolean tick(ServerLevel level, ServerPlayer player) {
        if (origin == null) {
            origin = player.position();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        }
        boolean captured = round == 1 || round == 3;
        if (target == null) {
            player.teleportTo(origin.x, origin.y, origin.z);
            if (round == 4) {
                target = new Slime(EntityType.SLIME, level);
                target.setSize(2, true);
            } else {
                target = new Swet(round < 2 ? AetherEntityTypes.BLUE_SWET.get() : AetherEntityTypes.GOLDEN_SWET.get(), level);
                if (target.getHealth() != 12) throw new AssertionError("Unexpected Swet HP " + target.getHealth());
            }
            target.setNoAi(true);
            target.setPos(origin.add(0, 0, 1.5));
            if (!level.addFreshEntity(target)) throw new AssertionError("Could not spawn " + target);
            ticks = hits = 0;
        }
        if (++ticks > 150) throw new AssertionError("Slime did not die: " + target);
        if (captured && ticks == 10) ((Swet) target).consumePassenger(player);
        // Sneaking cannot escape a hostile Swet, but must not prevent release when it dies.
        if (round == 3 && ticks >= 10) player.setShiftKeyDown(true);
        if (ticks >= 20 && target.isAlive() && player.getAttackStrengthScale(0) >= 1) {
            if (captured != (player.getVehicle() == target)) throw new AssertionError("Incorrect capture state");
            var sword = player.getMainHandItem();
            player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
            var pick = player.getAttackRangeWith(sword).getClosesetHit(player, 1, EntitySelector.CAN_BE_PICKED);
            if (!(pick instanceof EntityHitResult hit) || hit.getEntity() != target) {
                throw new AssertionError("Cannot target " + target + " while captured=" + captured + ": " + pick);
            }
            float hp = target.getHealth();
            player.attack(target);
            player.swing(InteractionHand.MAIN_HAND, true);
            hits++;
            Aether.LOGGER.info("[Swet] {} captured={} size={} hit={} hp={} -> {}", target.getType(), captured,
                    target.getSize(), hits, hp, target.getHealth());
        }
        if (!target.isRemoved()) return false;
        player.setShiftKeyDown(false);
        if (player.isPassenger() || target.getHealth() > 0 || hits == 0) throw new AssertionError("Incomplete slime death");
        var children = level.getEntitiesOfClass(Slime.class, target.getBoundingBox().inflate(5),
                other -> other.isAlive() && other.getType() == target.getType());
        Aether.LOGGER.info("[Swet] {} captured={} children={}", target.getType(), captured, children.size());
        if (round < 4) {
            unexpectedChildren += children.size();
        } else if (children.size() < 2 || children.size() > 4) {
            throw new AssertionError("Incorrect vanilla slime split");
        }
        children.forEach(Slime::discard);
        target = null;
        if (++round < 5) return false;
        if (unexpectedChildren != 0) throw new AssertionError("Swets split into " + unexpectedChildren + " children");
        for (String client : new String[]{ALICE, BOB}) {
            if (!signaled(client + "-blue-free") || !signaled(client + "-golden-free")) {
                throw new AssertionError("Missing Swet capture or release on " + client);
            }
        }
        Aether.LOGGER.info("[Swet] Both clients verified capture and release for both colors");
        return true;
    }
}
