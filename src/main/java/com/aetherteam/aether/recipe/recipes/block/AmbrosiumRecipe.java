package com.aetherteam.aether.recipe.recipes.block;

import com.aetherteam.aether.recipe.AetherRecipeSerializers;
import com.aetherteam.aether.recipe.AetherRecipeTypes;
import com.aetherteam.aether.internal.recipe.BlockPropertyPair;
import com.aetherteam.aether.internal.recipe.BlockStateIngredient;
import com.aetherteam.aether.internal.recipe.input.BlockStateRecipeInput;
import com.aetherteam.aether.internal.recipe.recipes.AbstractBlockStateRecipe;
import com.aetherteam.aether.internal.recipe.serializer.BlockStateRecipeSerializer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.Optional;

public class AmbrosiumRecipe extends AbstractBlockStateRecipe implements MatchEventRecipe {
    public AmbrosiumRecipe(BlockStateIngredient ingredient, BlockPropertyPair result, Optional<Identifier> function) {
        super(AetherRecipeTypes.AMBROSIUM_ENCHANTING.get(), ingredient, result, function);
    }

    @Override
    public boolean matches(@Nullable Player player, Level level, BlockPos pos, @Nullable ItemStack stack, BlockState oldState, BlockState newState, RecipeType<?> recipeType) {
        return this.matches(level, pos, oldState) && MatchEventRecipe.super.matches(player, level, pos, stack, oldState, newState, recipeType);
    }

    @Override
    public RecipeSerializer<AmbrosiumRecipe> getSerializer() {
        return AetherRecipeSerializers.AMBROSIUM_ENCHANTING.get();
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    @SuppressWarnings("unchecked")
    public RecipeType<? extends Recipe<BlockStateRecipeInput>> getType() {
        return (RecipeType<? extends Recipe<BlockStateRecipeInput>>) super.getType();
    }

    public static final class Serializer {
        private Serializer() {
        }

        public static RecipeSerializer<AmbrosiumRecipe> create() {
            return BlockStateRecipeSerializer.create(AmbrosiumRecipe::new);
        }
    }
}
