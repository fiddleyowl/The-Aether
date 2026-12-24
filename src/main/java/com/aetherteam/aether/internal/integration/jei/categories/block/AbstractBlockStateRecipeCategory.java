package com.aetherteam.aether.internal.integration.jei.categories.block;

import com.aetherteam.aether.internal.integration.jei.categories.AbstractRecipeCategory;
import com.aetherteam.aether.internal.recipe.BlockPropertyPair;
import com.aetherteam.aether.internal.recipe.recipes.AbstractBlockStateRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.LiquidBlock;

public abstract class AbstractBlockStateRecipeCategory<T extends AbstractBlockStateRecipe> extends AbstractRecipeCategory<T> {
    protected final IPlatformFluidHelper<?> fluidHelper;

    protected AbstractBlockStateRecipeCategory(String id, Identifier uid, IDrawable background, IDrawable icon, IRecipeType<T> recipeType, IPlatformFluidHelper<?> fluidHelper) {
        super(id, uid, background, icon, recipeType);
        this.fluidHelper = fluidHelper;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, T recipe, IFocusGroup focuses) {
        addBlocks(builder.addInputSlot(8, 6), fluidHelper, recipe.getIngredient().getPairs())
                .addRichTooltipCallback((view, tooltip) -> this.populateAdditionalInformation(recipe, tooltip));
        addBlocks(builder.addOutputSlot(60, 6), fluidHelper, recipe.getResult());
    }

    protected void populateAdditionalInformation(T recipe, ITooltipBuilder tooltip) {}

    public static IRecipeSlotBuilder addBlocks(IRecipeSlotBuilder slot, IPlatformFluidHelper<?> fluids, BlockPropertyPair... pairs) {
        for (BlockPropertyPair pair : pairs) {
            if (pair.block() instanceof LiquidBlock liquid) {
                slot.add(liquid.defaultBlockState().getFluidState().getType(), fluids.bucketVolume());
            } else {
                ItemStack stack = new ItemStack(pair.block());
                if (stack.isEmpty()) {
                    // Some world states have no item. Use a related icon and retain the actual block's name.
                    var icon = pair.block() instanceof CandleCakeBlock ? Items.CAKE
                            : pair.block() == Blocks.FIRE ? Items.FIRE_CHARGE
                            : pair.block() instanceof net.minecraft.world.level.block.FrostedIceBlock ? Items.ICE
                            : Items.BARRIER;
                    stack = new ItemStack(icon);
                    stack.set(DataComponents.ITEM_NAME, pair.block().getName());
                }
                slot.add(stack);
            }
        }

        if (pairs.length == 1) {
            pairs[0].properties().ifPresent(properties -> slot.addRichTooltipCallback((view, tooltip) -> {
                tooltip.add(Component.translatable("gui.aether.jei.properties.tooltip").withStyle(ChatFormatting.GRAY));
                properties.forEach((property, value) ->
                        tooltip.add(Component.literal(property.getName() + "=" + value).withStyle(ChatFormatting.DARK_GRAY)));
            }));
        }
        return slot;
    }
}
