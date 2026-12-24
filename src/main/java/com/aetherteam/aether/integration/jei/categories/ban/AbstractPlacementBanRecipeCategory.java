package com.aetherteam.aether.integration.jei.categories.ban;

import com.aetherteam.aether.integration.jei.categories.BiomeTooltip;
import com.aetherteam.aether.recipe.recipes.ban.AbstractPlacementBanRecipe;
import com.aetherteam.aether.internal.integration.jei.categories.AbstractRecipeCategory;
import com.aetherteam.aether.internal.integration.jei.categories.block.AbstractBlockStateRecipeCategory;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeInput;

import java.util.function.Predicate;

public abstract class AbstractPlacementBanRecipeCategory<T, S extends Predicate<T>, F extends RecipeInput, R extends AbstractPlacementBanRecipe<T, S, F>> extends AbstractRecipeCategory<R> implements BiomeTooltip {
    protected final IPlatformFluidHelper<?> fluidHelper;
    private final IDrawable slot;

    public AbstractPlacementBanRecipeCategory(IGuiHelper guiHelper, String id, Identifier uid, IDrawable background, IDrawable icon, IRecipeType<R> recipeType, IPlatformFluidHelper<?> fluidHelper) {
        super(id, uid, background, icon, recipeType);
        this.fluidHelper = fluidHelper;
        this.slot = guiHelper.getSlotDrawable();
    }

    @Override
    public Component getTitle() {
        return Component.translatable("gui.aether.jei." + this.id);
    }

    @Override
    public int getWidth() {
        return this.background.getWidth();
    }

    @Override
    public int getHeight() {
        return this.background.getHeight();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, R recipe, IFocusGroup focusGroup) {
        recipe.getBypassBlock().filter(ingredient -> !ingredient.isEmpty()).ifPresent(ingredient ->
                AbstractBlockStateRecipeCategory.addBlocks(builder.addInputSlot(99, 1), fluidHelper, ingredient.getPairs()));
    }

    @Override
    public void draw(R recipe, IRecipeSlotsView recipeSlotsView, GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        if (recipe.getBypassBlock().isEmpty() || recipe.getBypassBlock().get().isEmpty()) {
            this.slot.draw(guiGraphics, 49, 0);
        } else {
            this.slot.draw(guiGraphics);
            this.slot.draw(guiGraphics, 98, 0);
            String text = Component.translatable("gui.aether.jei.bypass").getString();
            Font font = Minecraft.getInstance().font;
            guiGraphics.text(font, text, (getWidth() - font.width(text)) / 2, 5, 0xFF404040, false);
        }
    }

    protected void populateAdditionalInformation(R recipe, ITooltipBuilder tooltip) {
        this.populateBiomeInformation(recipe.getBiome(), tooltip, true);
    }
}
