package com.aetherteam.aether.integration.jei.categories.ban;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.recipe.recipes.ban.BlockBanRecipe;
import com.aetherteam.aether.internal.integration.jei.categories.block.AbstractBlockStateRecipeCategory;
import com.aetherteam.aether.internal.recipe.BlockStateIngredient;
import com.aetherteam.aether.internal.recipe.input.BlockStateRecipeInput;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class BlockBanRecipeCategory extends AbstractPlacementBanRecipeCategory<BlockState, BlockStateIngredient, BlockStateRecipeInput, BlockBanRecipe> {
    public static final Identifier UID = Identifier.fromNamespaceAndPath(Aether.MODID, "block_placement_ban");
    public static final IRecipeType<BlockBanRecipe> RECIPE_TYPE = IRecipeType.create(Aether.MODID, "block_placement_ban", BlockBanRecipe.class);

    public BlockBanRecipeCategory(IGuiHelper guiHelper, IPlatformFluidHelper<?> fluidHelper) {
        super(guiHelper, "block_placement_ban", UID,
            guiHelper.createBlankDrawable(116, 18),
            guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(Blocks.TORCH)),
            RECIPE_TYPE, fluidHelper);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, BlockBanRecipe recipe, IFocusGroup focusGroup) {
        int left = recipe.getBypassBlock().filter(ingredient -> !ingredient.isEmpty()).isPresent() ? 1 : 50;
        AbstractBlockStateRecipeCategory.addBlocks(builder.addInputSlot(left, 1), fluidHelper, recipe.getIngredient().getPairs())
                .addRichTooltipCallback((view, tooltip) -> this.populateAdditionalInformation(recipe, tooltip));
        super.setRecipe(builder, recipe, focusGroup);
    }
}
