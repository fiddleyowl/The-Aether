package com.aetherteam.aether.loot.modifiers;

import com.aetherteam.aether.blockentity.TreasureChestBlockEntity;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.LootModifier;

/** Prevent nested dungeon reward pools from losing items when vanilla shuffles more stacks than fit. */
public class DungeonRewardModifier extends LootModifier {
    public static final MapCodec<DungeonRewardModifier> CODEC = RecordCodecBuilder.mapCodec(
            instance -> codecStart(instance).apply(instance, DungeonRewardModifier::new));

    public DungeonRewardModifier(LootItemCondition[] conditions, int priority) {
        super(conditions, priority);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        var origin = context.getOptionalParameter(LootContextParams.ORIGIN);
        if (origin == null || !(context.getLevel().getBlockEntity(BlockPos.containing(origin)) instanceof TreasureChestBlockEntity chest)
                || !chest.isUnpackingReward() || loot.size() <= chest.getContainerSize()) {
            return loot;
        }

        // Only an actual chest fill can produce overflow drops. Loot previews and commands stay side-effect free.
        SimpleContainer packed = new SimpleContainer(chest.getContainerSize());
        for (ItemStack stack : loot) {
            ItemStack remainder = packed.addItem(stack);
            if (!remainder.isEmpty()) {
                Containers.dropItemStack(context.getLevel(), origin.x, origin.y + 1, origin.z, remainder);
            }
        }
        return new ObjectArrayList<>(packed.removeAllItems());
    }

    @Override
    public MapCodec<DungeonRewardModifier> codec() {
        return CODEC;
    }
}
