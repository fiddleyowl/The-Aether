package com.aetherteam.aether.integration.jei.categories.block;

import com.aetherteam.aether.integration.jei.categories.BiomeTooltip;
import com.aetherteam.aether.recipe.recipes.block.AbstractBiomeParameterRecipe;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import net.minecraft.resources.Identifier;

public abstract class AbstractBiomeParameterRecipeCategory<T extends AbstractBiomeParameterRecipe> extends AbstractAetherBlockStateRecipeCategory<T> implements BiomeTooltip {
    public AbstractBiomeParameterRecipeCategory(String id, Identifier uid, IDrawable background, IDrawable icon, IRecipeType<T> recipeType, IPlatformFluidHelper<?> fluidHelper) {
        super(id, uid, background, icon, recipeType, fluidHelper);
    }

    @Override
    protected void populateAdditionalInformation(T recipe, ITooltipBuilder tooltip) {
        recipe.getBiome().ifPresent(biome -> populateBiomeInformation(biome, tooltip, false));
    }
}
