package com.aetherteam.aether;

import com.aetherteam.aether.accessories.api.slot.UniqueSlotHandling;
import com.aetherteam.aether.advancement.AetherAdvancementTriggers;
import com.aetherteam.aether.api.registers.MoaType;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.block.AetherCauldronInteractions;
import com.aetherteam.aether.block.dispenser.AetherDispenseBehaviors;
import com.aetherteam.aether.block.dispenser.DispenseUsableItemBehavior;
import com.aetherteam.aether.block.dispenser.SkyrootBoatDispenseBehavior;
import com.aetherteam.aether.blockentity.AetherBlockEntityTypes;
import com.aetherteam.aether.client.AetherSoundEvents;
import com.aetherteam.aether.client.TriviaGenerator;
import com.aetherteam.aether.client.particle.AetherParticleTypes;
import com.aetherteam.aether.data.resources.registries.AetherDataMaps;
import com.aetherteam.aether.data.resources.registries.AetherMoaTypes;
import com.aetherteam.aether.effect.AetherEffects;
import com.aetherteam.aether.entity.AetherEntityTypes;
import com.aetherteam.aether.entity.ai.attribute.AetherAttributes;
import com.aetherteam.aether.event.AetherEvents;
import com.aetherteam.aether.inventory.AetherAccessorySlots;
import com.aetherteam.aether.inventory.menu.AetherMenuTypes;
import com.aetherteam.aether.item.AetherCreativeTabs;
import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.item.components.AetherDataComponents;
import com.aetherteam.aether.loot.conditions.AetherLootConditions;
import com.aetherteam.aether.loot.functions.AetherLootFunctions;
import com.aetherteam.aether.loot.modifiers.AetherLootModifiers;
import com.aetherteam.aether.network.AetherNetworking;
import com.aetherteam.aether.recipe.AetherRecipeSerializers;
import com.aetherteam.aether.recipe.AetherRecipeTypes;
import com.aetherteam.aether.recipe.book.AetherRecipeBookCategories;
import com.aetherteam.aether.world.AetherPoi;
import com.aetherteam.aether.world.feature.AetherFeatures;
import com.aetherteam.aether.world.foliageplacer.AetherFoliagePlacerTypes;
import com.aetherteam.aether.world.placementmodifier.AetherPlacementModifiers;
import com.aetherteam.aether.world.processor.AetherStructureProcessors;
import com.aetherteam.aether.world.structure.AetherStructureTypes;
import com.aetherteam.aether.world.structurepiece.AetherStructurePieceTypes;
import com.aetherteam.aether.world.treedecorator.AetherTreeDecoratorTypes;
import com.aetherteam.aether.world.trunkplacer.AetherTrunkPlacerTypes;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

import java.nio.file.Path;

@Mod(Aether.MODID)
public final class Aether {
    public static final String MODID = "aether";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final Path DIRECTORY = FMLPaths.CONFIGDIR.get().resolve(MODID);

    public static final TriviaGenerator TRIVIA_READER = new TriviaGenerator();

    public Aether(IEventBus bus, ModContainer container) {
        DIRECTORY.toFile().mkdirs();
        container.registerConfig(ModConfig.Type.STARTUP, AetherConfig.STARTUP_SPEC);
        container.registerConfig(ModConfig.Type.COMMON, AetherConfig.COMMON_SPEC);
        container.registerConfig(ModConfig.Type.SERVER, AetherConfig.SERVER_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, AetherConfig.CLIENT_SPEC);
        AetherDataAttachments.register(bus);
        registerContent(bus);
        bus.addListener((DataPackRegistryEvent.NewRegistry event) ->
                event.dataPackRegistry(AetherMoaTypes.MOA_TYPE_REGISTRY_KEY, MoaType.CODEC, MoaType.CODEC));
        bus.addListener(AetherDataMaps::register);
        bus.addListener(AetherPacks::register);
        bus.addListener(AetherEntityTypes::registerEntityAttributes);
        bus.addListener(AetherEntityTypes::registerSpawnPlacements);
        bus.addListener(AetherCreativeTabs::registerVanillaTabEntries);
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(Aether::setup));
        AetherNetworking.registerCommon(bus);
        AetherEvents.register();
    }

    private static void setup() {
        AetherBlocks.registerWoodTypes();
        AetherBlocks.registerFlammability();
        AetherBlocks.registerFluidInteractions();

        AetherItems.registerAccessories();
        AetherItems.setupBucketReplacements();

        registerDispenserBehaviors();
        registerCauldronInteractions();

        UniqueSlotHandling.EVENT.register(AetherAccessorySlots.INSTANCE);
    }

    private static void registerContent(IEventBus bus) {
        DeferredRegister<?>[] registers = {
                AetherEffects.EFFECTS,
                AetherBlocks.BLOCKS,
                AetherEntityTypes.ENTITY_TYPES,
                AetherSoundEvents.SOUNDS,
                AetherDataComponents.DATA_COMPONENT_TYPES,
                AetherItems.ITEMS,
                AetherAttributes.ATTRIBUTES,
                AetherBlockEntityTypes.BLOCK_ENTITY_TYPES,
                AetherMenuTypes.MENU_TYPES,
                AetherRecipeBookCategories.RECIPE_BOOK_CATEGORIES,
                AetherParticleTypes.PARTICLES,
                AetherFeatures.FEATURES,
                AetherFoliagePlacerTypes.FOLIAGE_PLACERS,
                AetherPlacementModifiers.PLACEMENT_MODIFIERS,
                AetherTrunkPlacerTypes.TRUNK_PLACERS,
                AetherTreeDecoratorTypes.TREE_DECORATORS,
                AetherPoi.POI,
                AetherStructureTypes.STRUCTURE_TYPES,
                AetherStructurePieceTypes.STRUCTURE_PIECE_TYPES,
                AetherStructureProcessors.STRUCTURE_PROCESSOR_TYPES,
                AetherRecipeTypes.RECIPE_TYPES,
                AetherRecipeSerializers.RECIPE_SERIALIZERS,
                AetherLootFunctions.LOOT_FUNCTION_TYPES,
                AetherLootModifiers.GLOBAL_LOOT_MODIFIERS,
                AetherLootConditions.LOOT_CONDITION_TYPES,
                AetherGameEvents.GAME_EVENTS,
                AetherCreativeTabs.CREATIVE_MODE_TABS,
                AetherAdvancementTriggers.TRIGGERS
        };

        for (DeferredRegister<?> register : registers) {
            register.register(bus);
        }
    }

    private static void registerDispenserBehaviors() {
        SkyrootBoatDispenseBehavior.registerDispenserBehaviors();
        AetherDispenseBehaviors.registerDispenserBehaviors();
        DispenseUsableItemBehavior.registerDispenserBehaviors();
    }

    private static void registerCauldronInteractions() {
        AetherCauldronInteractions.registerCauldronInteractions();
    }
}
