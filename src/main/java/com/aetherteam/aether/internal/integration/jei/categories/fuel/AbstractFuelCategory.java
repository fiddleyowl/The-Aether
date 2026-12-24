package com.aetherteam.aether.internal.integration.jei.categories.fuel;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public abstract class AbstractFuelCategory implements IRecipeCategory<FuelRecipe> {
    private final IDrawable icon;

    protected AbstractFuelCategory(IGuiHelper helper, Identifier iconTexture) {
        this.icon = helper.drawableBuilder(iconTexture, 0, 0, 14, 14).setTextureSize(14, 14).build();
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, FuelRecipe recipe, IFocusGroup focuses) {
        builder.addInputSlot(1, 1).setStandardSlotBackground().addItemStacks(recipe.ingredients());
        builder.addSlot(RecipeIngredientRole.CRAFTING_STATION, getWidth() - 17, 1)
                .setStandardSlotBackground().add(recipe.station());
    }

    @Override
    public void draw(FuelRecipe recipe, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        var font = Minecraft.getInstance().font;
        String seconds = recipe.burnTime() % 20 == 0 ? Integer.toString(recipe.burnTime() / 20) : Double.toString(recipe.burnTime() / 20.0);
        Component time = Component.translatable("gui.jei.category.smelting.time.seconds", seconds);
        this.icon.draw(graphics, 23, 2);
        graphics.text(font, time, 41, 5, 0xFF404040, false);
    }
}
