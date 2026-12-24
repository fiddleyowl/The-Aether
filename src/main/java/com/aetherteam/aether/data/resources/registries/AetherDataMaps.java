package com.aetherteam.aether.data.resources.registries;

import com.aetherteam.aether.Aether;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import net.neoforged.neoforge.registries.datamaps.builtin.FurnaceFuel;

import java.util.function.BiConsumer;

public final class AetherDataMaps {
    public static final DataMapType<Item, FurnaceFuel> ALTAR_FUEL = DataMapType.builder(Identifier.fromNamespaceAndPath(Aether.MODID, "altar_fuel"), Registries.ITEM, FurnaceFuel.CODEC).synced(FurnaceFuel.BURN_TIME_CODEC, false).build();
    public static final DataMapType<Item, FurnaceFuel> FREEZER_FUEL = DataMapType.builder(Identifier.fromNamespaceAndPath(Aether.MODID, "freezer_fuel"), Registries.ITEM, FurnaceFuel.CODEC).synced(FurnaceFuel.BURN_TIME_CODEC, false).build();
    public static final DataMapType<Item, FurnaceFuel> INCUBATOR_FUEL = DataMapType.builder(Identifier.fromNamespaceAndPath(Aether.MODID, "incubator_fuel"), Registries.ITEM, FurnaceFuel.CODEC).synced(FurnaceFuel.BURN_TIME_CODEC, false).build();

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(ALTAR_FUEL);
        event.register(FREEZER_FUEL);
        event.register(INCUBATOR_FUEL);
    }

    private AetherDataMaps() {
    }

    public static int getAltarBurnTime(ItemStack stack) {
        return getBurnTime(ALTAR_FUEL, stack);
    }

    public static int getFreezerBurnTime(ItemStack stack) {
        return getBurnTime(FREEZER_FUEL, stack);
    }

    public static int getIncubatorBurnTime(ItemStack stack) {
        return getBurnTime(INCUBATOR_FUEL, stack);
    }

    public static boolean isAltarFuel(ItemStack stack) {
        return getAltarBurnTime(stack) > 0;
    }

    public static boolean isFreezerFuel(ItemStack stack) {
        return getFreezerBurnTime(stack) > 0;
    }

    public static boolean isIncubatorFuel(ItemStack stack) {
        return getIncubatorBurnTime(stack) > 0;
    }

    public static void forEachAltarFuel(BiConsumer<Item, Integer> consumer) {
        BuiltInRegistries.ITEM.getDataMap(ALTAR_FUEL).forEach((key, fuel) -> consumer.accept(BuiltInRegistries.ITEM.getValue(key), fuel.burnTime()));
    }

    public static void forEachFreezerFuel(BiConsumer<Item, Integer> consumer) {
        BuiltInRegistries.ITEM.getDataMap(FREEZER_FUEL).forEach((key, fuel) -> consumer.accept(BuiltInRegistries.ITEM.getValue(key), fuel.burnTime()));
    }

    public static void forEachIncubatorFuel(BiConsumer<Item, Integer> consumer) {
        BuiltInRegistries.ITEM.getDataMap(INCUBATOR_FUEL).forEach((key, fuel) -> consumer.accept(BuiltInRegistries.ITEM.getValue(key), fuel.burnTime()));
    }

    private static int getBurnTime(DataMapType<Item, FurnaceFuel> type, ItemStack stack) {
        FurnaceFuel fuel = stack.getItem().builtInRegistryHolder().getData(type);
        return fuel == null || stack.isEmpty() ? 0 : fuel.burnTime();
    }
}
