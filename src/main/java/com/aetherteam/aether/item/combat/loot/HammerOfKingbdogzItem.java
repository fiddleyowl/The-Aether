package com.aetherteam.aether.item.combat.loot;

import com.aetherteam.aether.AetherConfig;
import com.aetherteam.aether.client.AetherSoundEvents;
import com.aetherteam.aether.entity.projectile.weapon.HammerProjectile;
import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.item.combat.AetherItemTiers;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import com.aetherteam.aether.item.base.SwordItem;
import net.minecraft.world.level.Level;

public class HammerOfKingbdogzItem extends SwordItem implements ProjectileItem {
    public HammerOfKingbdogzItem() {
        super(AetherItemTiers.HAMMER_OF_KINGBDOGZ, SwordItem.createAttributes(AetherItemTiers.HAMMER_OF_KINGBDOGZ, 3.0F, -2.4F), AetherItems.properties().rarity(AetherItems.AETHER_LOOT));
    }

    /**
     * Spawns a hammer projectile when right-clicking, setting a cooldown of 200 ticks for the item and taking off 1 durability.
     *
     * @param level  The {@link Level} of the user.
     * @param player The {@link Player} using this item.
     * @param hand   The {@link InteractionHand} in which the item is being used.
     * @return Success (the item is swung).
     */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack heldStack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            if (!player.getAbilities().instabuild) {
                player.getCooldowns().addCooldown(heldStack, AetherConfig.SERVER.hammer_of_kingbdogz_cooldown.get());
                heldStack.hurtAndBreak(1, player, hand);
            }
            HammerProjectile hammerProjectile = new HammerProjectile(player, level);
            hammerProjectile.shoot(player.getXRot(), player.getYRot(), 3.0F, 1.0F);
            if (heldStack.getHoverName().getString().equalsIgnoreCase("hammer of jeb")) {
                hammerProjectile.setIsJeb(true); // Handles Hammer of Jeb texture for the projectile.
            }
            level.addFreshEntity(hammerProjectile);
        }
        level.playLocalSound(player.getX(), player.getY(), player.getZ(), AetherSoundEvents.ITEM_HAMMER_OF_KINGBDOGZ_SHOOT.get(), SoundSource.PLAYERS, 1.0F, 1.0F / (player.getRandom().nextFloat() * 0.4F + 0.8F), false);
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResult.SUCCESS;
    }

    @Override
    public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
        HammerProjectile hammerProjectile = new HammerProjectile(level);
        hammerProjectile.setPos(pos.x(), pos.y(), pos.z());
        if (stack.getHoverName().getString().equalsIgnoreCase("hammer of jeb")) {
            hammerProjectile.setIsJeb(true); // Handles Hammer of Jeb texture for the projectile.
        }
        return hammerProjectile;
    }

    @Override
    public DispenseConfig createDispenseConfig() {
        return DispenseConfig.builder().uncertainty(1.0F).build();
    }
}
