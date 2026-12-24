package com.aetherteam.aether.client.gui.screen.inventory.recipebook;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.data.resources.registries.AetherDataMaps;
import com.aetherteam.aether.inventory.menu.AbstractAetherFurnaceMenu;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.recipebook.GhostSlots;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;

import java.util.ArrayList;
import java.util.List;

public class FreezerRecipeBookComponent extends RecipeBookComponent<AbstractAetherFurnaceMenu> {
    private static final WidgetSprites FILTER_SPRITES = new WidgetSprites(
        Identifier.fromNamespaceAndPath(Aether.MODID, "recipe_book/freezer_filter_enabled"),
        Identifier.fromNamespaceAndPath(Aether.MODID, "recipe_book/freezer_filter_disabled"),
        Identifier.fromNamespaceAndPath(Aether.MODID, "recipe_book/freezer_filter_enabled_highlighted"),
        Identifier.fromNamespaceAndPath(Aether.MODID, "recipe_book/freezer_filter_disabled_highlighted")
    );
    private static final Component FILTER_NAME = Component.translatable("gui.aether.recipebook.toggleRecipes.freezable");

    public FreezerRecipeBookComponent(AbstractAetherFurnaceMenu menu, List<TabInfo> tabInfos) {
        super(menu, tabInfos);
    }

    @Override
    protected boolean isCraftingSlot(Slot slot) {
        return switch (slot.index) {
            case 0, 1, 2 -> true;
            default -> false;
        };
    }

    @Override
    protected void fillGhostRecipe(GhostSlots ghostSlots, RecipeDisplay recipe, ContextMap context) {
        ghostSlots.setResult(this.menu.getResultSlot(), context, recipe.result());
        if (recipe instanceof FurnaceRecipeDisplay furnace) {
            ghostSlots.setInput(this.menu.getSlot(0), context, furnace.ingredient());
            Slot fuel = this.menu.getSlot(1);
            if (!fuel.hasItem()) {
                List<SlotDisplay> fuels = new ArrayList<>();
                AetherDataMaps.forEachFreezerFuel((item, duration) -> fuels.add(new SlotDisplay.ItemSlotDisplay(item)));
                ghostSlots.setInput(fuel, context, new SlotDisplay.Composite(fuels));
            }
        }
    }

    @Override
    protected void selectMatchingRecipes(RecipeCollection possibleRecipes, StackedItemContents stackedItemContents) {
        possibleRecipes.selectRecipes(stackedItemContents, (display) -> display instanceof FurnaceRecipeDisplay);
    }

    @Override
    protected WidgetSprites getFilterButtonTextures() {
        return FILTER_SPRITES;
    }

    @Override
    protected Component getRecipeFilterName() {
        return FILTER_NAME;
    }
}
