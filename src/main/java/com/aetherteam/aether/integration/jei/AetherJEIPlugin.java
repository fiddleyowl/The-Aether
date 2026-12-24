package com.aetherteam.aether.integration.jei;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.client.gui.screen.inventory.AltarScreen;
import com.aetherteam.aether.client.gui.screen.inventory.FreezerScreen;
import com.aetherteam.aether.client.gui.screen.inventory.IncubatorScreen;
import com.aetherteam.aether.integration.jei.categories.ban.BlockBanRecipeCategory;
import com.aetherteam.aether.integration.jei.categories.ban.ItemBanRecipeCategory;
import com.aetherteam.aether.integration.jei.categories.block.*;
import com.aetherteam.aether.integration.jei.categories.fuel.AetherFuelCategory;
import com.aetherteam.aether.integration.jei.categories.fuel.AetherFuelRecipeMaker;
import com.aetherteam.aether.integration.jei.categories.item.AltarRepairRecipeCategory;
import com.aetherteam.aether.integration.jei.categories.item.EnchantingRecipeCategory;
import com.aetherteam.aether.integration.jei.categories.item.FreezingRecipeCategory;
import com.aetherteam.aether.integration.jei.categories.item.IncubationRecipeCategory;
import com.aetherteam.aether.inventory.menu.AetherMenuTypes;
import com.aetherteam.aether.inventory.menu.AltarMenu;
import com.aetherteam.aether.inventory.menu.FreezerMenu;
import com.aetherteam.aether.inventory.menu.IncubatorMenu;
import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.recipe.AetherRecipeTypes;
import com.aetherteam.aether.recipe.recipes.item.AltarRepairRecipe;
import com.aetherteam.aether.recipe.recipes.item.EnchantingRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

@JeiPlugin
public class AetherJEIPlugin implements IModPlugin {
    private static final List<String> AETHER_SEARCH_ALIASES = List.of("aether", "the aether", "天境");

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(Aether.MODID, "jei");
    }

    @Override
    public void registerIngredientAliases(IIngredientAliasRegistration registration) {
        List<ItemStack> items = BuiltInRegistries.ITEM.stream()
                .filter(item -> Aether.MODID.equals(BuiltInRegistries.ITEM.getKey(item).getNamespace()))
                .map(ItemStack::new)
                .toList();
        registration.addAliases(VanillaTypes.ITEM_STACK, items, AETHER_SEARCH_ALIASES);
    }

    @Override
    public void registerModInfo(IModInfoRegistration registration) {
        registration.addModAliases(Aether.MODID, AETHER_SEARCH_ALIASES);
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        var fluids = registration.getJeiHelpers().getPlatformFluidHelper();
        registration.addRecipeCategories(
                new EnchantingRecipeCategory(gui),
                new AltarRepairRecipeCategory(gui),
                new FreezingRecipeCategory(gui),
                new IncubationRecipeCategory(gui),
                new AetherFuelCategory(gui),
                new AmbrosiumRecipeCategory(gui, fluids),
                new SwetBallRecipeCategory(gui, fluids),
                new IcestoneFreezableRecipeCategory(gui, fluids),
                new AccessoryFreezableRecipeCategory(gui, fluids),
                new PlacementConversionRecipeCategory(gui, fluids),
                new ItemBanRecipeCategory(gui, fluids),
                new BlockBanRecipeCategory(gui, fluids));
    }

    @Override
    public void registerExtraIngredients(IExtraIngredientRegistration registration) {
        registration.addExtraItemStacks(List.of(
                AetherItems.GOLDEN_FEATHER.toStack(),
                AetherItems.MUSIC_DISC_CHINCHILLA.toStack(),
                AetherItems.MUSIC_DISC_HIGH.toStack(),
                AetherItems.MUSIC_DISC_KLEPTO.toStack(),
                AetherItems.VALKYRIE_QUEEN_SPAWN_EGG.toStack(),
                AetherItems.SLIDER_SPAWN_EGG.toStack(),
                AetherItems.SUN_SPIRIT_SPAWN_EGG.toStack()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        RecipeMap recipes = AetherJeiRecipeCollector.Client.recipes();
        // The altar uses one Minecraft recipe type for two different JEI layouts.
        var altar = recipes.byType(AetherRecipeTypes.ENCHANTING.get());
        registration.addRecipes(EnchantingRecipeCategory.RECIPE_TYPE, altar.stream().map(RecipeHolder::value)
                .filter(EnchantingRecipe.class::isInstance).map(EnchantingRecipe.class::cast).toList());
        registration.addRecipes(AltarRepairRecipeCategory.RECIPE_TYPE, altar.stream().map(RecipeHolder::value)
                .filter(AltarRepairRecipe.class::isInstance).map(AltarRepairRecipe.class::cast).toList());
        registration.addRecipes(FreezingRecipeCategory.RECIPE_TYPE, recipes.byType(AetherRecipeTypes.FREEZING.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(IncubationRecipeCategory.RECIPE_TYPE, recipes.byType(AetherRecipeTypes.INCUBATION.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(AetherFuelCategory.RECIPE_TYPE, AetherFuelRecipeMaker.getFuelRecipes());
        registration.addRecipes(AmbrosiumRecipeCategory.RECIPE_TYPE, recipes.byType(AetherRecipeTypes.AMBROSIUM_ENCHANTING.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(SwetBallRecipeCategory.RECIPE_TYPE, recipes.byType(AetherRecipeTypes.SWET_BALL_CONVERSION.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(IcestoneFreezableRecipeCategory.RECIPE_TYPE, recipes.byType(AetherRecipeTypes.ICESTONE_FREEZABLE.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(AccessoryFreezableRecipeCategory.RECIPE_TYPE, recipes.byType(AetherRecipeTypes.ACCESSORY_FREEZABLE.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(PlacementConversionRecipeCategory.RECIPE_TYPE, recipes.byType(AetherRecipeTypes.PLACEMENT_CONVERSION.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(ItemBanRecipeCategory.RECIPE_TYPE, recipes.byType(AetherRecipeTypes.ITEM_PLACEMENT_BAN.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(BlockBanRecipeCategory.RECIPE_TYPE, recipes.byType(AetherRecipeTypes.BLOCK_PLACEMENT_BAN.get()).stream().map(RecipeHolder::value).toList());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(EnchantingRecipeCategory.RECIPE_TYPE, AetherBlocks.ALTAR);
        registration.addCraftingStation(AltarRepairRecipeCategory.RECIPE_TYPE, AetherBlocks.ALTAR);
        registration.addCraftingStation(FreezingRecipeCategory.RECIPE_TYPE, AetherBlocks.FREEZER);
        registration.addCraftingStation(IncubationRecipeCategory.RECIPE_TYPE, AetherBlocks.INCUBATOR);
        registration.addCraftingStation(AetherFuelCategory.RECIPE_TYPE, AetherBlocks.ALTAR, AetherBlocks.FREEZER, AetherBlocks.INCUBATOR);
        registration.addCraftingStation(AmbrosiumRecipeCategory.RECIPE_TYPE, AetherItems.AMBROSIUM_SHARD);
        registration.addCraftingStation(SwetBallRecipeCategory.RECIPE_TYPE, AetherItems.SWET_BALL);
        registration.addCraftingStation(IcestoneFreezableRecipeCategory.RECIPE_TYPE,
                AetherBlocks.ICESTONE, AetherBlocks.ICESTONE_SLAB, AetherBlocks.ICESTONE_STAIRS, AetherBlocks.ICESTONE_WALL);
        registration.addCraftingStation(AccessoryFreezableRecipeCategory.RECIPE_TYPE, AetherItems.ICE_RING, AetherItems.ICE_PENDANT);
        // The creative portal item is hidden from recipe viewers. Keep placement rules
        // discoverable through the glowstone used to build a portal in survival.
        registration.addCraftingStation(PlacementConversionRecipeCategory.RECIPE_TYPE, Blocks.GLOWSTONE);
        registration.addCraftingStation(ItemBanRecipeCategory.RECIPE_TYPE, Items.FLINT_AND_STEEL);
        registration.addCraftingStation(BlockBanRecipeCategory.RECIPE_TYPE, Blocks.TORCH);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addRecipeClickArea(AltarScreen.class, 79, 34, 24, 16,
                EnchantingRecipeCategory.RECIPE_TYPE, AltarRepairRecipeCategory.RECIPE_TYPE, AetherFuelCategory.RECIPE_TYPE);
        registration.addRecipeClickArea(FreezerScreen.class, 79, 34, 24, 16,
                FreezingRecipeCategory.RECIPE_TYPE, AetherFuelCategory.RECIPE_TYPE);
        registration.addRecipeClickArea(IncubatorScreen.class, 103, 16, 10, 54,
                IncubationRecipeCategory.RECIPE_TYPE, AetherFuelCategory.RECIPE_TYPE);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(AltarMenu.class, AetherMenuTypes.ALTAR.get(), EnchantingRecipeCategory.RECIPE_TYPE, 0, 1, 3, 36);
        registration.addRecipeTransferHandler(AltarMenu.class, AetherMenuTypes.ALTAR.get(), AltarRepairRecipeCategory.RECIPE_TYPE, 0, 1, 3, 36);
        registration.addRecipeTransferHandler(FreezerMenu.class, AetherMenuTypes.FREEZER.get(), FreezingRecipeCategory.RECIPE_TYPE, 0, 1, 3, 36);
        registration.addRecipeTransferHandler(IncubatorMenu.class, AetherMenuTypes.INCUBATOR.get(), IncubationRecipeCategory.RECIPE_TYPE, 0, 1, 2, 36);
    }
}
