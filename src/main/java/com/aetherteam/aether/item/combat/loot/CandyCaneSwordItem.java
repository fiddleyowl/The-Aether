package com.aetherteam.aether.item.combat.loot;

import com.aetherteam.aether.AetherTags;
import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.item.EquipmentUtil;
import com.aetherteam.aether.item.combat.AetherItemTiers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.aetherteam.aether.item.base.SwordItem;

public class CandyCaneSwordItem extends SwordItem {
    public CandyCaneSwordItem() {
        super(AetherItemTiers.CANDY_CANE, SwordItem.createAttributes(AetherItemTiers.CANDY_CANE, 3.0F, -2.4F), AetherItems.properties());
    }

    /**
     * Drops Candy Canes if the target can drop them and if the attacker attacked with full strength as determined by {@link EquipmentUtil#isFullStrength(LivingEntity)}, with a 1/2 chance.
     *
     * @param stack    The {@link ItemStack} used to hurt the target
     * @param target   The hurt {@link LivingEntity}.
     * @param attacker The attacking {@link LivingEntity}.
     * @return Whether the enemy was hurt or not, as a {@link Boolean}.
     */
    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (EquipmentUtil.isFullStrength(attacker) && target.level() instanceof ServerLevel serverLevel) {
            if (!target.getType().builtInRegistryHolder().is(AetherTags.Entities.NO_CANDY_CANE_DROPS) && target.level().getRandom().nextBoolean()) {
                target.spawnAtLocation(serverLevel, AetherItems.CANDY_CANE.get());
            }
        }
        super.hurtEnemy(stack, target, attacker);
    }
}
