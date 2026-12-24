package com.aetherteam.aether.integration.jei;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.recipe.AetherRecipeTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeMap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import org.jspecify.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Vanilla only sends recipe book displays. Request the actual recipes, even on a
 * dedicated server where a player may have JEI installed only on their client.
 */
@EventBusSubscriber(modid = Aether.MODID)
public final class AetherJeiRecipeCollector {
    private AetherJeiRecipeCollector() {}

    @SubscribeEvent
    static void send(OnDatapackSyncEvent event) {
        AetherRecipeTypes.RECIPE_TYPES.getEntries().forEach(type -> event.sendRecipes(type.get()));
    }

    @EventBusSubscriber(modid = Aether.MODID, value = Dist.CLIENT)
    public static final class Client {
        private static RecipeMap recipes = RecipeMap.EMPTY;
        private static final Map<Recipe<?>, Identifier> ids = new IdentityHashMap<>();

        private Client() {}

        // JEI starts from this same event. Publish the new cache before it registers recipes.
        @SubscribeEvent(priority = EventPriority.HIGH)
        static void receive(RecipesReceivedEvent event) {
            recipes = event.getRecipeMap();
            ids.clear();
            var types = AetherRecipeTypes.RECIPE_TYPES.getEntries().stream().map(type -> type.get()).collect(Collectors.toSet());
            recipes.values().stream().filter(holder -> types.contains(holder.value().getType()))
                    .forEach(holder -> ids.put(holder.value(), holder.id().identifier()));
        }

        @SubscribeEvent
        static void clear(ClientPlayerNetworkEvent.LoggingOut event) {
            recipes = RecipeMap.EMPTY;
            ids.clear();
        }

        // JEI categories use the recipe value directly, but tooltips and bookmarks need the holder ID.
        public static @Nullable Identifier idOf(Object recipe) {
            return ids.get(recipe);
        }

        static RecipeMap recipes() {
            return recipes;
        }
    }
}
