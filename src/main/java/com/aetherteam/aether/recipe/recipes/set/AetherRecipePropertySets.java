package com.aetherteam.aether.recipe.recipes.set;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.recipe.AetherRecipeTypes;
import com.aetherteam.aether.recipe.recipes.item.IncubationRecipe;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipePropertySet;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class AetherRecipePropertySets {
    public static final ResourceKey<RecipePropertySet> ALTAR_INPUT = register("altar_input");
    public static final ResourceKey<RecipePropertySet> FREEZER_INPUT = register("freezer_input");
    public static final ResourceKey<RecipePropertySet> INCUBATOR_INPUT = register("incubator_recipe");

    public static Map<ResourceKey<RecipePropertySet>, RecipeManager.IngredientExtractor> withAetherInputs(
            Map<ResourceKey<RecipePropertySet>, RecipeManager.IngredientExtractor> original) {
        var sets = new LinkedHashMap<>(original);
        sets.put(ALTAR_INPUT, recipe -> recipe instanceof SingleItemRecipe single && recipe.getType() == AetherRecipeTypes.ENCHANTING.get()
                ? Optional.of(single.input()) : Optional.empty());
        sets.put(FREEZER_INPUT, recipe -> recipe instanceof SingleItemRecipe single && recipe.getType() == AetherRecipeTypes.FREEZING.get()
                ? Optional.of(single.input()) : Optional.empty());
        sets.put(INCUBATOR_INPUT, recipe -> recipe instanceof IncubationRecipe incubation
                ? Optional.of(incubation.ingredient()) : Optional.empty());
        return sets;
    }

    private static ResourceKey<RecipePropertySet> register(String id) {
        return ResourceKey.create(RecipePropertySet.TYPE_KEY, Identifier.fromNamespaceAndPath(Aether.MODID, id));
    }
}
