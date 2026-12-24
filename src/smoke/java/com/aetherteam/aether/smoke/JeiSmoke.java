package com.aetherteam.aether.smoke;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.data.resources.registries.AetherDataMaps;
import com.aetherteam.aether.internal.integration.jei.categories.fuel.FuelRecipe;
import com.aetherteam.aether.internal.recipe.recipes.AbstractBlockStateRecipe;
import com.aetherteam.aether.inventory.menu.AltarMenu;
import com.aetherteam.aether.inventory.menu.FreezerMenu;
import com.aetherteam.aether.inventory.menu.IncubatorMenu;
import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.recipe.recipes.ban.AbstractPlacementBanRecipe;
import com.aetherteam.aether.recipe.recipes.block.AbstractBiomeParameterRecipe;
import com.aetherteam.aether.recipe.recipes.item.AbstractAetherCookingRecipe;
import com.aetherteam.aether.recipe.recipes.item.AltarRepairRecipe;
import com.aetherteam.aether.recipe.recipes.item.IncubationRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ItemLike;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/** Test-only observer. Query JEI itself, independently of the Aether plugin's registration code. */
@JeiPlugin
public final class JeiSmoke implements IModPlugin {
    private static final List<String> CATEGORIES = List.of("enchanting", "repairing", "freezing", "incubation",
            "fuel", "ambrosium_enchanting", "swet_ball_conversion", "icestone_freezable", "accessory_freezable",
            "placement_conversion", "item_placement_ban", "block_placement_ban");
    private static IJeiRuntime runtime;
    private static int tick;
    private static int runtimeVersion, versionBeforeReload, reloadWait;
    private static CompletableFuture<Void> reload;
    private static Map<Identifier, Object> beforeReload;

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(Aether.MODID, "jei_smoke");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jei) {
        runtime = jei;
        runtimeVersion++;
        tick = 0;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    static boolean verify(Minecraft mc) {
        if (reload != null) {
            if (++reloadWait > 600) throw new AssertionError("JEI did not restart after the datapack reload");
            if (!reload.isDone()) return false;
            reload.join();
            if (runtime == null || runtimeVersion == versionBeforeReload) return false;
            reload = null;
        }
        if (runtime == null) return false;
        if (tick == 0) {
            long aetherItems = verifySearch();
            var server = mc.getSingleplayerServer();
            Map<Identifier, Recipe<?>> expected = new HashMap<>();
            for (var holder : server.getRecipeManager().getRecipes()) {
                if (BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType()).getNamespace().equals(Aether.MODID)) {
                    expected.put(holder.id().identifier(), holder.value());
                }
            }
            Map<Identifier, Object> current = new HashMap<>();
            int count = 0;
            for (String path : CATEGORIES) count += verifyRecipes(type(path), expected, current);
            if (!expected.isEmpty()) throw new AssertionError("JEI omitted server recipes " + expected.keySet());
            verifyRepairAlternatives();
            Aether.LOGGER.info("JEI verified {} ingredients, {} categories and {} recipe layouts", aetherItems, CATEGORIES.size(), count);
            if (beforeReload == null) {
                // Reload just once. Both JEI versions recreate the runtime on recipe synchronization.
                beforeReload = current;
                versionBeforeReload = runtimeVersion;
                reload = server.submit(() -> server.reloadResources(server.getPackRepository().getSelectedIds()))
                        .thenCompose(future -> future);
                return false;
            }
            if (!current.keySet().equals(beforeReload.keySet())) throw new AssertionError("JEI recipe IDs changed on reload");
            current.forEach((id, recipe) -> {
                if (beforeReload.get(id) == recipe) throw new AssertionError("JEI retained stale recipe " + id);
            });
            Aether.LOGGER.info("JEI refreshed all {} server recipes after datapack reload", current.size());
        }

        // Leave the UI open for several frames so drawing errors also fail the client test.
        if (tick % 5 == 0) {
            if (tick > 0) {
                if (mc.screen != runtime.getRecipesGui()) throw new AssertionError("JEI did not open " + CATEGORIES.get(tick / 5 - 1));
                mc.screen.onClose();
            }
            if (tick / 5 == CATEGORIES.size()) {
                Aether.LOGGER.info("JEI displayed all {} Aether recipe categories", CATEGORIES.size());
                return true;
            }
            runtime.getRecipesGui().showTypes(List.of(type(CATEGORIES.get(tick / 5))));
        }
        tick++;
        return false;
    }

    private static long verifySearch() {
        var items = runtime.getIngredientManager().getAllIngredients(VanillaTypes.ITEM_STACK).stream()
                .map(ItemStack::getItem).collect(Collectors.toSet());
        var required = List.of(AetherBlocks.ALTAR.asItem(), AetherBlocks.FREEZER.asItem(), AetherBlocks.INCUBATOR.asItem(),
                AetherItems.HEALING_STONE.get(), AetherItems.GOLDEN_FEATHER.get(), AetherItems.SLIDER_SPAWN_EGG.get(),
                AetherItems.VALKYRIE_QUEEN_SPAWN_EGG.get(), AetherItems.SUN_SPIRIT_SPAWN_EGG.get(),
                AetherItems.MUSIC_DISC_CHINCHILLA.get(), AetherItems.MUSIC_DISC_HIGH.get(), AetherItems.MUSIC_DISC_KLEPTO.get());
        var filter = runtime.getIngredientFilter();
        String previous = filter.getFilterText();
        try {
            for (String query : List.of("@aether", "@天境", "天境")) {
                filter.setFilterText(query);
                var visible = filter.getFilteredIngredients(VanillaTypes.ITEM_STACK).stream()
                        .map(ItemStack::getItem).collect(Collectors.toSet());
                for (var item : required) {
                    if (!items.contains(item) || !visible.contains(item)) throw new AssertionError("JEI " + query + " omitted " + item);
                }
                if (visible.contains(AetherItems.AETHER_PORTAL_FRAME.get())) throw new AssertionError("JEI exposed hidden portal item");
            }
        } finally {
            filter.setFilterText(previous);
        }
        return items.stream().filter(i -> Aether.MODID.equals(BuiltInRegistries.ITEM.getKey(i).getNamespace())).count();
    }

    private static IRecipeType<?> type(String path) {
        var id = Identifier.fromNamespaceAndPath(Aether.MODID, path);
        return runtime.getRecipeManager().getRecipeType(id).orElseThrow(() -> new AssertionError("Missing " + id));
    }

    private static <R> int verifyRecipes(IRecipeType<R> type, Map<Identifier, Recipe<?>> expected, Map<Identifier, Object> current) {
        var manager = runtime.getRecipeManager();
        var category = manager.getRecipeCategory(type);
        var recipes = manager.createRecipeLookup(type).get().toList();
        var stations = manager.createCraftingStationLookup(type).get(VanillaTypes.ITEM_STACK).toList();
        var focus = runtime.getJeiHelpers().getFocusFactory();
        if (recipes.isEmpty()) throw new AssertionError("No recipes for " + type.getUid());
        if (stations.isEmpty()) throw new AssertionError("No visible workstations for " + type.getUid());
        ItemLike station = switch (type.getUid().getPath()) {
            case "enchanting", "repairing" -> AetherBlocks.ALTAR;
            case "freezing" -> AetherBlocks.FREEZER;
            case "incubation" -> AetherBlocks.INCUBATOR;
            default -> null;
        };
        if (station != null && stations.stream().noneMatch(stack -> stack.is(station.asItem()))) {
            throw new AssertionError("Wrong workstation for " + type.getUid());
        }
        for (R recipe : recipes) {
            var layout = manager.createRecipeLayoutDrawable(category, recipe, focus.getEmptyFocusGroup())
                    .orElseThrow(() -> new AssertionError("JEI failed to lay out " + recipe));
            var slots = layout.getRecipeSlotsView();
            var input = slots.getSlotViews(RecipeIngredientRole.INPUT).getFirst();
            var outputs = slots.getSlotViews(RecipeIngredientRole.OUTPUT);
            for (var slot : slots.getSlotViews()) {
                if (slot.isEmpty() || slot.getDisplayedIngredient().isEmpty()) throw new AssertionError("Empty slot for " + type.getUid());
                for (var value : slot.getAllIngredients().toList()) {
                    var query = focus.createFocus(slot.getRole(), value);
                    if (manager.createRecipeLookup(type).limitFocus(List.of(query)).get().noneMatch(found -> found == recipe)) {
                        throw new AssertionError("JEI lookup failed for " + value + " in " + type.getUid());
                    }
                }
            }
            if (recipe instanceof FuelRecipe fuel) {
                var stack = input.getDisplayedItemStack().orElseThrow();
                var machine = slots.getSlotViews(RecipeIngredientRole.CRAFTING_STATION).getFirst().getDisplayedItemStack().orElseThrow();
                int time = machine.is(AetherBlocks.ALTAR.asItem()) ? AetherDataMaps.getAltarBurnTime(stack)
                        : machine.is(AetherBlocks.FREEZER.asItem()) ? AetherDataMaps.getFreezerBurnTime(stack)
                        : machine.is(AetherBlocks.INCUBATOR.asItem()) ? AetherDataMaps.getIncubatorBurnTime(stack) : 0;
                if (time <= 0 || time != fuel.burnTime() || !outputs.isEmpty()) throw new AssertionError("Bad fuel " + fuel);
                continue;
            }
            Identifier id = category.getIdentifier(recipe);
            Recipe<?> reference = expected.remove(id);
            if (reference == null || reference.getClass() != recipe.getClass()) throw new AssertionError("Wrong or duplicate JEI ID " + id);
            current.put(id, recipe);
            if (reference instanceof AbstractAetherCookingRecipe cooking) {
                var result = outputs.getFirst().getDisplayedItemStack().orElseThrow();
                for (var stack : input.getItemStacks().toList()) {
                    var single = new SingleRecipeInput(stack);
                    if (!cooking.input().test(stack) || !ItemStack.matches(result, cooking.assemble(single))) {
                        throw new AssertionError("JEI input or result mismatch for " + id);
                    }
                }
            } else if (reference instanceof IncubationRecipe incubation) {
                if (!outputs.isEmpty() || !incubation.ingredient().test(input.getDisplayedItemStack().orElseThrow())) {
                    throw new AssertionError("Incorrect incubation slots for " + id);
                }
                requireTooltip(input, incubation.getEntity().getDescription().getString());
            } else if (reference instanceof AbstractPlacementBanRecipe<?, ?, ?> ban) {
                if (!outputs.isEmpty()) throw new AssertionError("Placement ban has an output " + id);
                requireTooltip(input, ban.getBiome().map(key -> key.identifier().toString(), tag -> "#" + tag.location()));
            } else if (reference instanceof AbstractBlockStateRecipe conversion) {
                var output = outputs.getFirst();
                var result = conversion.getResult();
                if (result.block().asItem() != Items.AIR && !output.getDisplayedItemStack().orElseThrow().is(result.block().asItem())) {
                    throw new AssertionError("Wrong block output for " + id);
                }
                result.properties().ifPresent(values -> values.forEach((property, value) -> requireTooltip(output, property.getName() + "=" + value)));
                if (conversion instanceof AbstractBiomeParameterRecipe restricted) {
                    restricted.getBiome().ifPresent(biome -> requireTooltip(input,
                            biome.map(key -> key.identifier().toString(), tag -> "#" + tag.location())));
                }
            }
            if (station != null) {
                verifyTransfer(layout, input.getItemStacks().findFirst().orElseThrow());
            }
        }
        Aether.LOGGER.info("JEI {} has {} recipes and {} workstations", type.getUid(), recipes.size(), stations.size());
        return recipes.size();
    }

    @SuppressWarnings("removal") // Both supported JEI versions expose this non-rendering tooltip accessor.
    private static void requireTooltip(IRecipeSlotView slot, String expected) {
        var lines = ((IRecipeSlotDrawable) slot).getTooltip().stream().map(Component::getString).toList();
        if (!lines.contains(expected)) throw new AssertionError("JEI tooltip omitted " + expected + " in " + lines);
    }

    private static void verifyRepairAlternatives() {
        var manager = runtime.getRecipeManager();
        var type = manager.getRecipeType(Identifier.fromNamespaceAndPath(Aether.MODID, "repairing"), AltarRepairRecipe.class).orElseThrow();
        var recipe = new AltarRepairRecipe("", Ingredient.of(Items.IRON_PICKAXE, Items.BOW), 500);
        var focus = runtime.getJeiHelpers().getFocusFactory();
        var bow = focus.createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, new ItemStack(Items.BOW));
        var layout = manager.createRecipeLayoutDrawable(manager.getRecipeCategory(type), recipe, focus.createFocusGroup(List.of(bow))).orElseThrow();
        var input = layout.getRecipeSlotsView().getSlotViews(RecipeIngredientRole.INPUT).getFirst();
        var output = layout.getRecipeSlotsView().getSlotViews(RecipeIngredientRole.OUTPUT).getFirst();
        ItemStack damaged = input.getDisplayedItemStack().orElseThrow();
        if (input.getItemStacks().count() != 2 || output.getItemStacks().count() != 2 || !damaged.is(Items.BOW) || !damaged.isDamaged()
                || !ItemStack.matches(output.getDisplayedItemStack().orElseThrow(), recipe.assemble(new SingleRecipeInput(damaged)))) {
            throw new AssertionError("JEI repair alternatives did not keep the focused tool paired");
        }
        verifyTransfer(layout, damaged);
    }

    @SuppressWarnings("removal") // The context overload was added after JEI 29.6.
    private static <R> void verifyTransfer(IRecipeLayoutDrawable<R> layout, ItemStack ingredient) {
        var category = layout.getRecipeCategory();
        var id = category.getRecipeType().getUid();
        var mc = Minecraft.getInstance();
        var player = new RemotePlayer(mc.level, mc.player.getGameProfile());
        var inventory = player.getInventory();
        AbstractContainerMenu menu = switch (id.getPath()) {
            case "freezing" -> new FreezerMenu(1, inventory);
            case "incubation" -> new IncubatorMenu(1, inventory);
            default -> new AltarMenu(1, inventory);
        };
        player.containerMenu = menu;
        var handler = runtime.getRecipeTransferManager().getRecipeTransferHandler(menu, category).orElseThrow();
        var missing = handler.transferRecipe(menu, layout.getRecipe(), layout.getRecipeSlotsView(), player, false, false);
        if (missing == null || missing.getType() != IRecipeTransferError.Type.USER_FACING) {
            throw new AssertionError("JEI did not report missing ingredients for " + id);
        }
        // Test the first inventory and last hotbar slots without sending inventory changes.
        for (int index : new int[] {9, 8}) {
            inventory.setItem(index, ingredient.copy());
            var error = handler.transferRecipe(menu, layout.getRecipe(), layout.getRecipeSlotsView(), player, index == 8, false);
            if (error != null || !ItemStack.matches(inventory.getItem(index), ingredient) || menu.getSlot(0).hasItem()) {
                throw new AssertionError("JEI transfer preflight failed for " + id + " slot " + index + ": " + error);
            }
            inventory.setItem(index, ItemStack.EMPTY);
        }
    }
}
