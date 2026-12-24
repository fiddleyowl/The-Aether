package com.aetherteam.aether.mixin.mixins.common;

import com.aetherteam.aether.recipe.recipes.set.AetherRecipePropertySets;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipePropertySet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(RecipeManager.class)
public abstract class RecipeManagerMixin {
    // Include our input filters in the vanilla rebuild and sync on every data pack reload.
    @ModifyExpressionValue(method = "finalizeRecipeLoading",
            at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/crafting/RecipeManager;RECIPE_PROPERTY_SETS:Ljava/util/Map;"), require = 1)
    private Map<ResourceKey<RecipePropertySet>, RecipeManager.IngredientExtractor> aether$includePropertySets(
            Map<ResourceKey<RecipePropertySet>, RecipeManager.IngredientExtractor> original) {
        return AetherRecipePropertySets.withAetherInputs(original);
    }
}
