package com.aetherteam.aether.item.miscellaneous;

import com.aetherteam.aether.entity.miscellaneous.Parachute;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;

public class ParachuteItem extends Item {
    /**
     * The {@link Parachute} that this item can spawn in.
     */
    protected final Supplier<? extends EntityType<? extends Parachute>> parachuteEntity;

    public ParachuteItem(Supplier<? extends EntityType<? extends Parachute>> parachuteEntity, Properties properties) {
        super(properties);
        this.parachuteEntity = parachuteEntity;
    }

    /**
     * Spawns in a {@link Parachute} when used dependent on various conditions.
     *
     * @param level  The {@link Level} of the user.
     * @param player The {@link Player} using this item.
     * @param hand   The {@link InteractionHand} in which the item is being used.
     * @return A success on client and consume on server if the Parachute is successfully spawned. Otherwise, return a pass.
     */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.onGround() || player.isInLiquid() || player.isShiftKeyDown()
                || player.isPassenger() && !(player.getVehicle() instanceof Parachute)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!deploy(player, player.getItemInHand(hand), hand)) return InteractionResult.PASS;
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResult.CONSUME;
    }

    /** Keep the previous ride and the item intact if spawning or boarding fails. */
    public boolean deploy(Player player, ItemStack stack, InteractionHand hand) {
        Level level = player.level();
        if (level.isClientSide()) return false;
        Parachute parachute = this.getParachuteEntity().get().create(level, EntitySpawnReason.TRIGGERED);
        if (parachute == null) return false;
        parachute.setPos(player.getX(), player.getY() - 1.0, player.getZ());
        parachute.setDeltaMovement(player.getDeltaMovement());
        if (!level.addFreshEntity(parachute)) return false;
        // startRiding checks the new mount before releasing the previous parachute.
        if (!player.startRiding(parachute)) {
            parachute.discard();
            return false;
        }
        stack.hurtAndBreak(1, player, hand);
        parachute.spawnExplosionParticle();
        return true;
    }

    public Supplier<? extends EntityType<? extends Parachute>> getParachuteEntity() {
        return this.parachuteEntity;
    }
}
