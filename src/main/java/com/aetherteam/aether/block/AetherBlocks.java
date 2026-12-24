package com.aetherteam.aether.block;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.block.construction.*;
import com.aetherteam.aether.block.dungeon.*;
import com.aetherteam.aether.block.miscellaneous.AetherFrostedIceBlock;
import com.aetherteam.aether.block.miscellaneous.FacingPillarBlock;
import com.aetherteam.aether.block.miscellaneous.FloatingBlock;
import com.aetherteam.aether.block.miscellaneous.UnstableObsidianBlock;
import com.aetherteam.aether.block.natural.*;
import com.aetherteam.aether.block.portal.AetherPortalBlock;
import com.aetherteam.aether.block.utility.*;
import com.aetherteam.aether.client.particle.AetherParticleTypes;
import com.aetherteam.aether.effect.AetherEffects;
import com.aetherteam.aether.entity.AetherEntityTypes;
import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.mixin.mixins.common.accessor.FireBlockAccessor;
import com.aetherteam.aether.world.treegrower.AetherTreeGrowers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

public class AetherBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Aether.MODID);

    public static final DeferredBlock<AetherPortalBlock> AETHER_PORTAL = BLOCKS.register("aether_portal", id -> new AetherPortalBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).noCollision().randomTicks().strength(-1.0F).sound(SoundType.GLASS).lightLevel(AetherBlocks::lightLevel11).pushReaction(PushReaction.BLOCK).forceSolidOn()));

    public static final DeferredBlock<Block> AETHER_GRASS_BLOCK = register("aether_grass_block", id -> new AetherGrassBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.WARPED_WART_BLOCK).randomTicks().strength(0.2F).sound(SoundType.GRASS)));
    public static final DeferredBlock<Block> ENCHANTED_AETHER_GRASS_BLOCK = register("enchanted_aether_grass_block", id -> new EnchantedAetherGrassBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.GOLD).randomTicks().strength(0.2F).sound(SoundType.GRASS)));
    public static final DeferredBlock<Block> AETHER_DIRT = register("aether_dirt", id -> new AetherDoubleDropBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.TERRACOTTA_CYAN).strength(0.2F).sound(SoundType.GRAVEL)));
    public static final DeferredBlock<Block> QUICKSOIL = register("quicksoil", id -> new QuicksoilBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_YELLOW).instrument(NoteBlockInstrument.SNARE).strength(0.5F).friction(1.1F).sound(SoundType.SAND)));
    public static final DeferredBlock<Block> HOLYSTONE = register("holystone", id -> new AetherDoubleDropBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.WOOL).instrument(NoteBlockInstrument.BASEDRUM).strength(0.5F).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> MOSSY_HOLYSTONE = register("mossy_holystone", id -> new AetherDoubleDropBlock(Block.Properties.ofFullCopy(AetherBlocks.HOLYSTONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> AETHER_FARMLAND = register("aether_farmland", id -> new AetherFarmBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.TERRACOTTA_CYAN).randomTicks().strength(0.2F).sound(SoundType.GRAVEL).isViewBlocking(AetherBlocks::always).isSuffocating(AetherBlocks::always)));
    public static final DeferredBlock<Block> AETHER_DIRT_PATH = register("aether_dirt_path", id -> new AetherDirtPathBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.TERRACOTTA_CYAN).strength(0.2F).sound(SoundType.GRASS).isViewBlocking(AetherBlocks::always).isSuffocating(AetherBlocks::always)));

    public static final DeferredBlock<Block> COLD_AERCLOUD = register("cold_aercloud", id -> new AercloudBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.SNOW).instrument(NoteBlockInstrument.FLUTE).strength(0.3F).sound(SoundType.WOOL).noOcclusion().dynamicShape().isRedstoneConductor(AetherBlocks::never).isSuffocating(AetherBlocks::never).isViewBlocking(AetherBlocks::never)));
    public static final DeferredBlock<Block> BLUE_AERCLOUD = register("blue_aercloud", id -> new BlueAercloudBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_LIGHT_BLUE).instrument(NoteBlockInstrument.FLUTE).strength(0.3F).sound(SoundType.WOOL).noOcclusion().dynamicShape().isRedstoneConductor(AetherBlocks::never).isSuffocating(AetherBlocks::never).isViewBlocking(AetherBlocks::never)));
    public static final DeferredBlock<Block> GOLDEN_AERCLOUD = register("golden_aercloud", id -> new AercloudBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_YELLOW).instrument(NoteBlockInstrument.FLUTE).strength(0.3F).sound(SoundType.WOOL).noOcclusion().dynamicShape().isRedstoneConductor(AetherBlocks::never).isSuffocating(AetherBlocks::never).isViewBlocking(AetherBlocks::never)));

    public static final DeferredBlock<Block> ICESTONE = register("icestone", id -> new IcestoneBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.ICE).instrument(NoteBlockInstrument.CHIME).strength(0.5F).randomTicks().sound(SoundType.GLASS).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> AMBROSIUM_ORE = register("ambrosium_ore", id -> new AetherDoubleDropsOreBlock(UniformInt.of(0, 2), Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.WOOL).instrument(NoteBlockInstrument.BASEDRUM).strength(3.0F).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> ZANITE_ORE = register("zanite_ore", id -> new DropExperienceBlock(UniformInt.of(3, 5), Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.WOOL).instrument(NoteBlockInstrument.BASEDRUM).strength(3.0F).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> GRAVITITE_ORE = register("gravitite_ore", id -> new FloatingBlock(false, Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.WOOL).instrument(NoteBlockInstrument.BASEDRUM).strength(3.0F).randomTicks().requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> SKYROOT_LEAVES = register("skyroot_leaves", id -> new AetherDoubleDropsLeaves(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.GRASS).ignitedByLava().pushReaction(PushReaction.DESTROY).strength(0.2F).randomTicks().sound(SoundType.GRASS).noOcclusion().isValidSpawn(AetherBlocks::ocelotOrParrot).isRedstoneConductor(AetherBlocks::never).isSuffocating(AetherBlocks::never).isViewBlocking(AetherBlocks::never)));
    public static final DeferredBlock<Block> GOLDEN_OAK_LEAVES = register("golden_oak_leaves", id -> new LeavesWithParticlesBlock(AetherParticleTypes.GOLDEN_OAK_LEAVES, Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.GOLD).ignitedByLava().pushReaction(PushReaction.DESTROY).strength(0.2F).randomTicks().sound(SoundType.GRASS).noOcclusion().isValidSpawn(AetherBlocks::ocelotOrParrot).isRedstoneConductor(AetherBlocks::never).isSuffocating(AetherBlocks::never).isViewBlocking(AetherBlocks::never)));
    public static final DeferredBlock<Block> CRYSTAL_LEAVES = register("crystal_leaves", id -> new LeavesWithParticlesBlock(AetherParticleTypes.CRYSTAL_LEAVES, Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.DIAMOND).ignitedByLava().pushReaction(PushReaction.DESTROY).strength(0.2F).randomTicks().sound(SoundType.GRASS).noOcclusion().isValidSpawn(AetherBlocks::ocelotOrParrot).isRedstoneConductor(AetherBlocks::never).isSuffocating(AetherBlocks::never).isViewBlocking(AetherBlocks::never)));
    public static final DeferredBlock<Block> CRYSTAL_FRUIT_LEAVES = register("crystal_fruit_leaves", id -> new CrystalFruitLeavesBlock(AetherParticleTypes.CRYSTAL_LEAVES, Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.DIAMOND).ignitedByLava().pushReaction(PushReaction.DESTROY).strength(0.2F).randomTicks().sound(SoundType.GRASS).noOcclusion().isValidSpawn(AetherBlocks::ocelotOrParrot).isRedstoneConductor(AetherBlocks::never).isSuffocating(AetherBlocks::never).isViewBlocking(AetherBlocks::never)));
    public static final DeferredBlock<Block> HOLIDAY_LEAVES = register("holiday_leaves", id -> new LeavesWithParticlesBlock(AetherParticleTypes.HOLIDAY_LEAVES, Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE).ignitedByLava().pushReaction(PushReaction.DESTROY).strength(0.2F).randomTicks().sound(SoundType.GRASS).noOcclusion().isValidSpawn(AetherBlocks::ocelotOrParrot).isRedstoneConductor(AetherBlocks::never).isSuffocating(AetherBlocks::never).isViewBlocking(AetherBlocks::never)));
    public static final DeferredBlock<Block> DECORATED_HOLIDAY_LEAVES = register("decorated_holiday_leaves", id -> new LeavesWithParticlesBlock(AetherParticleTypes.HOLIDAY_LEAVES, Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE).ignitedByLava().pushReaction(PushReaction.DESTROY).strength(0.2F).randomTicks().sound(SoundType.GRASS).noOcclusion().isValidSpawn(AetherBlocks::ocelotOrParrot).isRedstoneConductor(AetherBlocks::never).isSuffocating(AetherBlocks::never).isViewBlocking(AetherBlocks::never)));

    public static final DeferredBlock<RotatedPillarBlock> SKYROOT_LOG = register("skyroot_log", id -> new AetherLogBlock(Block.Properties.ofFullCopy(Blocks.OAK_LOG).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<RotatedPillarBlock> GOLDEN_OAK_LOG = register("golden_oak_log", id -> new AetherLogBlock(Block.Properties.ofFullCopy(Blocks.OAK_LOG).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_SKYROOT_LOG = register("stripped_skyroot_log", id -> new RotatedPillarBlock(Block.Properties.ofFullCopy(Blocks.STRIPPED_OAK_LOG).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<RotatedPillarBlock> SKYROOT_WOOD = register("skyroot_wood", id -> new AetherLogBlock(Block.Properties.ofFullCopy(Blocks.OAK_WOOD).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<RotatedPillarBlock> GOLDEN_OAK_WOOD = register("golden_oak_wood", id -> new AetherLogBlock(Block.Properties.ofFullCopy(Blocks.OAK_WOOD).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_SKYROOT_WOOD = register("stripped_skyroot_wood", id -> new RotatedPillarBlock(Block.Properties.ofFullCopy(Blocks.STRIPPED_OAK_WOOD).setId(ResourceKey.create(Registries.BLOCK, id))));

    public static final DeferredBlock<Block> SKYROOT_PLANKS = register("skyroot_planks", id -> new Block(Block.Properties.ofFullCopy(Blocks.OAK_PLANKS).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> HOLYSTONE_BRICKS = register("holystone_bricks", id -> new Block(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.WOOL).instrument(NoteBlockInstrument.BASEDRUM).strength(2.0F, 6.0F).requiresCorrectToolForDrops()));
    public static final DeferredBlock<TransparentBlock> QUICKSOIL_GLASS = register("quicksoil_glass", id -> new QuicksoilGlassBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_YELLOW).instrument(NoteBlockInstrument.HAT).strength(0.2F).friction(1.1F).lightLevel(AetherBlocks::lightLevel11).sound(SoundType.GLASS).noOcclusion().isValidSpawn(AetherBlocks::never).isRedstoneConductor(AetherBlocks::never).isSuffocating(AetherBlocks::never).isViewBlocking(AetherBlocks::never)));
    public static final DeferredBlock<IronBarsBlock> QUICKSOIL_GLASS_PANE = register("quicksoil_glass_pane", id -> new QuicksoilGlassPaneBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_YELLOW).instrument(NoteBlockInstrument.HAT).strength(0.2F).friction(1.1F).lightLevel(AetherBlocks::lightLevel11).sound(SoundType.GLASS).noOcclusion()));
    public static final DeferredBlock<Block> AEROGEL = register("aerogel", id -> new AerogelBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.DIAMOND).instrument(NoteBlockInstrument.IRON_XYLOPHONE).strength(1.0F, 2000.0F).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops().isViewBlocking(AetherBlocks::never)));

    public static final DeferredBlock<Block> AMBROSIUM_BLOCK = register("ambrosium_block", id -> new Block(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_YELLOW).strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final DeferredBlock<Block> ZANITE_BLOCK = register("zanite_block", id -> new Block(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE).instrument(NoteBlockInstrument.BIT).strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final DeferredBlock<Block> ENCHANTED_GRAVITITE = register("enchanted_gravitite", id -> new FloatingBlock(true, Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PINK).instrument(NoteBlockInstrument.PLING).strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));

    public static final DeferredBlock<Block> ALTAR = register("altar", id -> new AltarBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASEDRUM).strength(2.5F)));
    public static final DeferredBlock<Block> FREEZER = register("freezer", id -> new FreezerBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASEDRUM).strength(2.0F)));
    public static final DeferredBlock<Block> INCUBATOR = register("incubator", id -> new IncubatorBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASEDRUM).strength(2.0F)));

    public static final DeferredBlock<Block> AMBROSIUM_WALL_TORCH = BLOCKS.register("ambrosium_wall_torch", id -> new WallTorchBlock(ParticleTypes.SMOKE, Block.Properties.ofFullCopy(Blocks.WALL_TORCH).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> AMBROSIUM_TORCH = register("ambrosium_torch", id -> new TorchBlock(ParticleTypes.SMOKE, Block.Properties.ofFullCopy(Blocks.TORCH).setId(ResourceKey.create(Registries.BLOCK, id))));

    public static final DeferredBlock<StandingSignBlock> SKYROOT_SIGN = register("skyroot_sign", id -> new SkyrootSignBlock(AetherWoodTypes.SKYROOT, Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.SAND).forceSolidOn().ignitedByLava().instrument(NoteBlockInstrument.BASS).noCollision().strength(1.0F).sound(SoundType.WOOD)));
    public static final DeferredBlock<WallSignBlock> SKYROOT_WALL_SIGN = BLOCKS.register("skyroot_wall_sign", id -> new SkyrootWallSignBlock(AetherWoodTypes.SKYROOT, Block.Properties.ofFullCopy(SKYROOT_SIGN.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<CeilingHangingSignBlock> SKYROOT_HANGING_SIGN = register("skyroot_hanging_sign", id -> new SkyrootCeilingHangingSignBlock(AetherWoodTypes.SKYROOT, BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(Blocks.OAK_LOG.defaultMapColor()).forceSolidOn().instrument(NoteBlockInstrument.BASS).noCollision().strength(1.0F).ignitedByLava()));
    public static final DeferredBlock<WallHangingSignBlock> SKYROOT_WALL_HANGING_SIGN = BLOCKS.register("skyroot_wall_hanging_sign", id -> new SkyrootWallHangingSignBlock(AetherWoodTypes.SKYROOT, BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(Blocks.OAK_LOG.defaultMapColor()).forceSolidOn().instrument(NoteBlockInstrument.BASS).noCollision().strength(1.0F).ignitedByLava()));

    public static final DeferredBlock<Block> BERRY_BUSH = register("berry_bush", id -> new BerryBushBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.GRASS).pushReaction(PushReaction.DESTROY).strength(0.2F).sound(SoundType.GRASS).noOcclusion().isValidSpawn(AetherBlocks::ocelotOrParrot).isRedstoneConductor(AetherBlocks::never).isSuffocating(AetherBlocks::never).isViewBlocking(AetherBlocks::never)));
    public static final DeferredBlock<Block> BERRY_BUSH_STEM = register("berry_bush_stem", id -> new BerryBushStemBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.GRASS).pushReaction(PushReaction.DESTROY).strength(0.2F).sound(SoundType.GRASS).noCollision()));
    public static final DeferredBlock<FlowerPotBlock> POTTED_BERRY_BUSH = BLOCKS.register("potted_berry_bush", id -> new FlowerPotBlock(BERRY_BUSH.get(), Block.Properties.ofFullCopy(Blocks.FLOWER_POT).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<FlowerPotBlock> POTTED_BERRY_BUSH_STEM = BLOCKS.register("potted_berry_bush_stem", id -> new FlowerPotBlock(BERRY_BUSH_STEM.get(), Block.Properties.ofFullCopy(Blocks.FLOWER_POT).setId(ResourceKey.create(Registries.BLOCK, id))));

    public static final DeferredBlock<Block> PURPLE_FLOWER = register("purple_flower", id -> new AetherFlowerBlock(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(AetherEffects.INEBRIATION.get()), 12, Block.Properties.ofFullCopy(Blocks.DANDELION).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> WHITE_FLOWER = register("white_flower", id -> new AetherFlowerBlock(MobEffects.SLOW_FALLING, 4, Block.Properties.ofFullCopy(Blocks.DANDELION).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<FlowerPotBlock> POTTED_PURPLE_FLOWER = BLOCKS.register("potted_purple_flower", id -> new FlowerPotBlock(PURPLE_FLOWER.get(), Block.Properties.ofFullCopy(Blocks.FLOWER_POT).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<FlowerPotBlock> POTTED_WHITE_FLOWER = BLOCKS.register("potted_white_flower", id -> new FlowerPotBlock(WHITE_FLOWER.get(), Block.Properties.ofFullCopy(Blocks.FLOWER_POT).setId(ResourceKey.create(Registries.BLOCK, id))));

    public static final DeferredBlock<SaplingBlock> SKYROOT_SAPLING = register("skyroot_sapling", id -> new SaplingBlock(AetherTreeGrowers.SKYROOT, Block.Properties.ofFullCopy(Blocks.OAK_SAPLING).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<SaplingBlock> GOLDEN_OAK_SAPLING = register("golden_oak_sapling", id -> new SaplingBlock(AetherTreeGrowers.GOLDEN_OAK, Block.Properties.ofFullCopy(Blocks.OAK_SAPLING).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<FlowerPotBlock> POTTED_SKYROOT_SAPLING = BLOCKS.register("potted_skyroot_sapling", id -> new FlowerPotBlock(SKYROOT_SAPLING.get(), Block.Properties.ofFullCopy(Blocks.FLOWER_POT).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<FlowerPotBlock> POTTED_GOLDEN_OAK_SAPLING = BLOCKS.register("potted_golden_oak_sapling", id -> new FlowerPotBlock(GOLDEN_OAK_SAPLING.get(), Block.Properties.ofFullCopy(Blocks.FLOWER_POT).setId(ResourceKey.create(Registries.BLOCK, id))));

    public static final DeferredBlock<Block> CARVED_STONE = register("carved_stone", id -> new Block(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).strength(0.5F, 6.0F).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> SENTRY_STONE = register("sentry_stone", id -> new Block(Block.Properties.ofFullCopy(CARVED_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).lightLevel(AetherBlocks::lightLevel11)));
    public static final DeferredBlock<Block> ANGELIC_STONE = register("angelic_stone", id -> new Block(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.SAND).instrument(NoteBlockInstrument.BASEDRUM).strength(0.5F, 6.0F).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> LIGHT_ANGELIC_STONE = register("light_angelic_stone", id -> new Block(Block.Properties.ofFullCopy(ANGELIC_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).lightLevel(AetherBlocks::lightLevel11)));
    public static final DeferredBlock<Block> HELLFIRE_STONE = register("hellfire_stone", id -> new Block(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.NETHER).instrument(NoteBlockInstrument.BASEDRUM).strength(0.5F, 6.0F).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> LIGHT_HELLFIRE_STONE = register("light_hellfire_stone", id -> new Block(Block.Properties.ofFullCopy(HELLFIRE_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).lightLevel(AetherBlocks::lightLevel11)));

    public static final DeferredBlock<Block> LOCKED_CARVED_STONE = register("locked_carved_stone", id -> new Block(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).strength(-1.0F, 3600000.0F)));
    public static final DeferredBlock<Block> LOCKED_SENTRY_STONE = register("locked_sentry_stone", id -> new Block(Block.Properties.ofFullCopy(LOCKED_CARVED_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).lightLevel(AetherBlocks::lightLevel11)));
    public static final DeferredBlock<Block> LOCKED_ANGELIC_STONE = register("locked_angelic_stone", id -> new Block(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.SAND).instrument(NoteBlockInstrument.BASEDRUM).strength(-1.0F, 3600000.0F)));
    public static final DeferredBlock<Block> LOCKED_LIGHT_ANGELIC_STONE = register("locked_light_angelic_stone", id -> new Block(Block.Properties.ofFullCopy(LOCKED_ANGELIC_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).lightLevel(AetherBlocks::lightLevel11)));
    public static final DeferredBlock<Block> LOCKED_HELLFIRE_STONE = register("locked_hellfire_stone", id -> new Block(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.NETHER).instrument(NoteBlockInstrument.BASEDRUM).strength(-1.0F, 3600000.0F)));
    public static final DeferredBlock<Block> LOCKED_LIGHT_HELLFIRE_STONE = register("locked_light_hellfire_stone", id -> new Block(Block.Properties.ofFullCopy(LOCKED_HELLFIRE_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).lightLevel(AetherBlocks::lightLevel11)));

    public static final DeferredBlock<Block> TRAPPED_CARVED_STONE = register("trapped_carved_stone", id -> new TrappedBlock(AetherEntityTypes.SENTRY::get, () -> CARVED_STONE.get().defaultBlockState(), Block.Properties.ofFullCopy(CARVED_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> TRAPPED_SENTRY_STONE = register("trapped_sentry_stone", id -> new TrappedBlock(AetherEntityTypes.SENTRY::get, () -> SENTRY_STONE.get().defaultBlockState(), Block.Properties.ofFullCopy(SENTRY_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> TRAPPED_ANGELIC_STONE = register("trapped_angelic_stone", id -> new TrappedBlock(AetherEntityTypes.VALKYRIE::get, () -> LOCKED_ANGELIC_STONE.get().defaultBlockState(), Block.Properties.ofFullCopy(LOCKED_ANGELIC_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> TRAPPED_LIGHT_ANGELIC_STONE = register("trapped_light_angelic_stone", id -> new TrappedBlock(AetherEntityTypes.VALKYRIE::get, () -> LOCKED_LIGHT_ANGELIC_STONE.get().defaultBlockState(), Block.Properties.ofFullCopy(LOCKED_LIGHT_ANGELIC_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> TRAPPED_HELLFIRE_STONE = register("trapped_hellfire_stone", id -> new TrappedBlock(AetherEntityTypes.FIRE_MINION::get, () -> LOCKED_HELLFIRE_STONE.get().defaultBlockState(), Block.Properties.ofFullCopy(LOCKED_HELLFIRE_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> TRAPPED_LIGHT_HELLFIRE_STONE = register("trapped_light_hellfire_stone", id -> new TrappedBlock(AetherEntityTypes.FIRE_MINION::get, () -> LOCKED_LIGHT_HELLFIRE_STONE.get().defaultBlockState(), Block.Properties.ofFullCopy(LOCKED_LIGHT_HELLFIRE_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));

    public static final DeferredBlock<Block> BOSS_DOORWAY_CARVED_STONE = register("boss_doorway_carved_stone", id -> new DoorwayBlock(AetherEntityTypes.SLIDER::get, BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).strength(-1.0F, 3600000.0F).forceSolidOn()));
    public static final DeferredBlock<Block> BOSS_DOORWAY_SENTRY_STONE = register("boss_doorway_sentry_stone", id -> new DoorwayBlock(AetherEntityTypes.SLIDER::get, BlockBehaviour.Properties.ofFullCopy(BOSS_DOORWAY_CARVED_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> BOSS_DOORWAY_ANGELIC_STONE = register("boss_doorway_angelic_stone", id -> new DoorwayBlock(AetherEntityTypes.VALKYRIE_QUEEN::get, BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.SAND).instrument(NoteBlockInstrument.BASEDRUM).strength(-1.0F, 3600000.0F).forceSolidOn()));
    public static final DeferredBlock<Block> BOSS_DOORWAY_LIGHT_ANGELIC_STONE = register("boss_doorway_light_angelic_stone", id -> new DoorwayBlock(AetherEntityTypes.VALKYRIE_QUEEN::get, BlockBehaviour.Properties.ofFullCopy(BOSS_DOORWAY_ANGELIC_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> BOSS_DOORWAY_HELLFIRE_STONE = register("boss_doorway_hellfire_stone", id -> new DoorwayBlock(AetherEntityTypes.SUN_SPIRIT::get, BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.NETHER).instrument(NoteBlockInstrument.BASEDRUM).strength(-1.0F, 3600000.0F).forceSolidOn()));
    public static final DeferredBlock<Block> BOSS_DOORWAY_LIGHT_HELLFIRE_STONE = register("boss_doorway_light_hellfire_stone", id -> new DoorwayBlock(AetherEntityTypes.SUN_SPIRIT::get, BlockBehaviour.Properties.ofFullCopy(BOSS_DOORWAY_HELLFIRE_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));

    public static final DeferredBlock<Block> TREASURE_DOORWAY_CARVED_STONE = register("treasure_doorway_carved_stone", id -> new TreasureDoorwayBlock(BlockBehaviour.Properties.ofFullCopy(LOCKED_CARVED_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> TREASURE_DOORWAY_SENTRY_STONE = register("treasure_doorway_sentry_stone", id -> new TreasureDoorwayBlock(BlockBehaviour.Properties.ofFullCopy(LOCKED_SENTRY_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> TREASURE_DOORWAY_ANGELIC_STONE = register("treasure_doorway_angelic_stone", id -> new TreasureDoorwayBlock(BlockBehaviour.Properties.ofFullCopy(LOCKED_ANGELIC_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> TREASURE_DOORWAY_LIGHT_ANGELIC_STONE = register("treasure_doorway_light_angelic_stone", id -> new TreasureDoorwayBlock(BlockBehaviour.Properties.ofFullCopy(LOCKED_LIGHT_ANGELIC_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> TREASURE_DOORWAY_HELLFIRE_STONE = register("treasure_doorway_hellfire_stone", id -> new TreasureDoorwayBlock(BlockBehaviour.Properties.ofFullCopy(LOCKED_HELLFIRE_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> TREASURE_DOORWAY_LIGHT_HELLFIRE_STONE = register("treasure_doorway_light_hellfire_stone", id -> new TreasureDoorwayBlock(BlockBehaviour.Properties.ofFullCopy(LOCKED_LIGHT_HELLFIRE_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));

    public static final DeferredBlock<Block> CHEST_MIMIC = register("chest_mimic", id -> new ChestMimicBlock(Block.Properties.ofFullCopy(Blocks.CHEST).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<Block> TREASURE_CHEST = register("treasure_chest", id -> new TreasureChestBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).strength(-1.0F, 3600000.0F).requiresCorrectToolForDrops()));

    public static final DeferredBlock<RotatedPillarBlock> PILLAR = register("pillar",
            id -> new RotatedPillarBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.QUARTZ).instrument(NoteBlockInstrument.BASEDRUM).strength(0.5F).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<FacingPillarBlock> PILLAR_TOP = register("pillar_top",
            id -> new FacingPillarBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.QUARTZ).instrument(NoteBlockInstrument.BASEDRUM).strength(0.5F).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> PRESENT = register("present",
            id -> new Block(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_GREEN).instrument(NoteBlockInstrument.BELL).strength(0.1F).sound(SoundType.WOOL)));

    public static final DeferredBlock<FenceBlock> SKYROOT_FENCE = register("skyroot_fence", id -> new FenceBlock(Block.Properties.ofFullCopy(Blocks.OAK_FENCE).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<FenceGateBlock> SKYROOT_FENCE_GATE = register("skyroot_fence_gate", id -> new FenceGateBlock(AetherWoodTypes.SKYROOT, Block.Properties.ofFullCopy(Blocks.OAK_FENCE_GATE).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<DoorBlock> SKYROOT_DOOR = register("skyroot_door", id -> new DoorBlock(AetherWoodTypes.SKYROOT_BLOCK_SET, Block.Properties.ofFullCopy(Blocks.OAK_DOOR).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<TrapDoorBlock> SKYROOT_TRAPDOOR = register("skyroot_trapdoor", id -> new TrapDoorBlock(AetherWoodTypes.SKYROOT_BLOCK_SET, Block.Properties.ofFullCopy(Blocks.OAK_TRAPDOOR).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<ButtonBlock> SKYROOT_BUTTON = register("skyroot_button", id -> new ButtonBlock(AetherWoodTypes.SKYROOT_BLOCK_SET, 30, Block.Properties.ofFullCopy(Blocks.OAK_BUTTON).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<PressurePlateBlock> SKYROOT_PRESSURE_PLATE = register("skyroot_pressure_plate", id -> new PressurePlateBlock(AetherWoodTypes.SKYROOT_BLOCK_SET, Block.Properties.ofFullCopy(Blocks.OAK_PRESSURE_PLATE).setId(ResourceKey.create(Registries.BLOCK, id))));

    public static final DeferredBlock<ButtonBlock> HOLYSTONE_BUTTON = register("holystone_button", id -> new ButtonBlock(BlockSetType.STONE, 20, Block.Properties.ofFullCopy(Blocks.STONE_BUTTON).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<PressurePlateBlock> HOLYSTONE_PRESSURE_PLATE = register("holystone_pressure_plate", id -> new PressurePlateBlock(BlockSetType.STONE, Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.WOOL).forceSolidOn().instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().noCollision().strength(0.5F)));

    public static final DeferredBlock<WallBlock> CARVED_WALL = register("carved_wall", id -> new WallBlock(Block.Properties.ofFullCopy(AetherBlocks.CARVED_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).forceSolidOn()));
    public static final DeferredBlock<WallBlock> ANGELIC_WALL = register("angelic_wall", id -> new WallBlock(Block.Properties.ofFullCopy(AetherBlocks.ANGELIC_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).forceSolidOn()));
    public static final DeferredBlock<WallBlock> HELLFIRE_WALL = register("hellfire_wall", id -> new WallBlock(Block.Properties.ofFullCopy(AetherBlocks.HELLFIRE_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).forceSolidOn()));
    public static final DeferredBlock<WallBlock> HOLYSTONE_WALL = register("holystone_wall", id -> new WallBlock(Block.Properties.ofFullCopy(AetherBlocks.HOLYSTONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).forceSolidOn()));
    public static final DeferredBlock<WallBlock> MOSSY_HOLYSTONE_WALL = register("mossy_holystone_wall", id -> new WallBlock(Block.Properties.ofFullCopy(AetherBlocks.MOSSY_HOLYSTONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).forceSolidOn()));
    public static final DeferredBlock<WallBlock> ICESTONE_WALL = register("icestone_wall", id -> new IcestoneWallBlock(Block.Properties.ofFullCopy(AetherBlocks.ICESTONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).forceSolidOn()));
    public static final DeferredBlock<WallBlock> HOLYSTONE_BRICK_WALL = register("holystone_brick_wall", id -> new WallBlock(Block.Properties.ofFullCopy(AetherBlocks.HOLYSTONE_BRICKS.get()).setId(ResourceKey.create(Registries.BLOCK, id)).forceSolidOn()));
    public static final DeferredBlock<WallBlock> AEROGEL_WALL = register("aerogel_wall", id -> new AerogelWallBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.DIAMOND).forceSolidOn().instrument(NoteBlockInstrument.BASEDRUM).strength(1.0F, 2000.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().isViewBlocking(AetherBlocks::never).noOcclusion()));

    public static final DeferredBlock<StairBlock> SKYROOT_STAIRS = register("skyroot_stairs",
            id -> new StairBlock(SKYROOT_PLANKS.get().defaultBlockState(), Block.Properties.ofFullCopy(AetherBlocks.SKYROOT_PLANKS.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<StairBlock> CARVED_STAIRS = register("carved_stairs",
            id -> new StairBlock(CARVED_STONE.get().defaultBlockState(), Block.Properties.ofFullCopy(AetherBlocks.CARVED_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<StairBlock> ANGELIC_STAIRS = register("angelic_stairs",
            id -> new StairBlock(ANGELIC_STONE.get().defaultBlockState(), Block.Properties.ofFullCopy(AetherBlocks.ANGELIC_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<StairBlock> HELLFIRE_STAIRS = register("hellfire_stairs",
            id -> new StairBlock(HELLFIRE_STONE.get().defaultBlockState(), Block.Properties.ofFullCopy(AetherBlocks.HELLFIRE_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<StairBlock> HOLYSTONE_STAIRS = register("holystone_stairs",
            id -> new StairBlock(HOLYSTONE.get().defaultBlockState(), Block.Properties.ofFullCopy(AetherBlocks.HOLYSTONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<StairBlock> MOSSY_HOLYSTONE_STAIRS = register("mossy_holystone_stairs",
            id -> new StairBlock(MOSSY_HOLYSTONE.get().defaultBlockState(), Block.Properties.ofFullCopy(AetherBlocks.MOSSY_HOLYSTONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<StairBlock> ICESTONE_STAIRS = register("icestone_stairs",
            id -> new IcestoneStairsBlock(ICESTONE.get().defaultBlockState(), Block.Properties.ofFullCopy(AetherBlocks.ICESTONE.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<StairBlock> HOLYSTONE_BRICK_STAIRS = register("holystone_brick_stairs",
            id -> new StairBlock(HOLYSTONE_BRICKS.get().defaultBlockState(), Block.Properties.ofFullCopy(AetherBlocks.HOLYSTONE_BRICKS.get()).setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredBlock<StairBlock> AEROGEL_STAIRS = register("aerogel_stairs",
            id -> new AerogelStairsBlock(AEROGEL.get().defaultBlockState(), Block.Properties.ofFullCopy(AetherBlocks.AEROGEL.get()).setId(ResourceKey.create(Registries.BLOCK, id)).isViewBlocking(AetherBlocks::never)));

    public static final DeferredBlock<SlabBlock> SKYROOT_SLAB = register("skyroot_slab",
            id -> new SlabBlock(Block.Properties.ofFullCopy(AetherBlocks.SKYROOT_PLANKS.get()).setId(ResourceKey.create(Registries.BLOCK, id)).strength(2.0F, 3.0F)));
    public static final DeferredBlock<SlabBlock> CARVED_SLAB = register("carved_slab",
            id -> new SlabBlock(Block.Properties.ofFullCopy(AetherBlocks.CARVED_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).strength(0.5F, 6.0F)));
    public static final DeferredBlock<SlabBlock> ANGELIC_SLAB = register("angelic_slab",
            id -> new SlabBlock(Block.Properties.ofFullCopy(AetherBlocks.ANGELIC_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).strength(0.5F, 6.0F)));
    public static final DeferredBlock<SlabBlock> HELLFIRE_SLAB = register("hellfire_slab",
            id -> new SlabBlock(Block.Properties.ofFullCopy(AetherBlocks.HELLFIRE_STONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).strength(0.5F, 6.0F)));
    public static final DeferredBlock<SlabBlock> HOLYSTONE_SLAB = register("holystone_slab",
            id -> new SlabBlock(Block.Properties.ofFullCopy(AetherBlocks.HOLYSTONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).strength(0.5F, 6.0F)));
    public static final DeferredBlock<SlabBlock> MOSSY_HOLYSTONE_SLAB = register("mossy_holystone_slab",
            id -> new SlabBlock(Block.Properties.ofFullCopy(AetherBlocks.MOSSY_HOLYSTONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).strength(0.5F, 6.0F)));
    public static final DeferredBlock<SlabBlock> ICESTONE_SLAB = register("icestone_slab",
            id -> new IcestoneSlabBlock(Block.Properties.ofFullCopy(AetherBlocks.ICESTONE.get()).setId(ResourceKey.create(Registries.BLOCK, id)).strength(0.5F, 6.0F)));
    public static final DeferredBlock<SlabBlock> HOLYSTONE_BRICK_SLAB = register("holystone_brick_slab",
            id -> new SlabBlock(Block.Properties.ofFullCopy(AetherBlocks.HOLYSTONE_BRICKS.get()).setId(ResourceKey.create(Registries.BLOCK, id)).strength(2.0F, 6.0F)));
    public static final DeferredBlock<SlabBlock> AEROGEL_SLAB = register("aerogel_slab",
            id -> new AerogelSlabBlock(Block.Properties.ofFullCopy(AetherBlocks.AEROGEL.get()).setId(ResourceKey.create(Registries.BLOCK, id)).strength(1.0F, 2000.0F).isViewBlocking(AetherBlocks::never)));

    public static final DeferredBlock<Block> SUN_ALTAR = register("sun_altar",
            id -> new SunAltarBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.NETHER).instrument(NoteBlockInstrument.BASEDRUM).strength(2.0F).sound(SoundType.METAL)));

    public static final DeferredBlock<Block> SKYROOT_BOOKSHELF = register("skyroot_bookshelf", id -> new BookshelfBlock(Block.Properties.ofFullCopy(Blocks.BOOKSHELF).setId(ResourceKey.create(Registries.BLOCK, id))));

    public static final DeferredBlock<BedBlock> SKYROOT_BED = register("skyroot_bed", id -> new SkyrootBedBlock(Block.Properties.ofFullCopy(Blocks.CYAN_BED).setId(ResourceKey.create(Registries.BLOCK, id))));

    public static final DeferredBlock<Block> FROSTED_ICE = BLOCKS.register("frosted_ice", id -> new AetherFrostedIceBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.ICE).friction(0.98F).randomTicks().strength(0.5F).sound(SoundType.GLASS).noOcclusion().isValidSpawn((state, level, pos, entityType) -> entityType == EntityType.POLAR_BEAR).isRedstoneConductor(AetherBlocks::never)));
    public static final DeferredBlock<Block> UNSTABLE_OBSIDIAN = BLOCKS.register("unstable_obsidian", id -> new UnstableObsidianBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM).randomTicks().requiresCorrectToolForDrops().strength(50.0F, 1200.0F)));

    public static void registerFlammability() {
        FireBlockAccessor fireBlockAccessor = (FireBlockAccessor) Blocks.FIRE;
        fireBlockAccessor.callSetFlammable(AetherBlocks.SKYROOT_LEAVES.get(), 30, 60);
        fireBlockAccessor.callSetFlammable(AetherBlocks.GOLDEN_OAK_LEAVES.get(), 30, 60);
        fireBlockAccessor.callSetFlammable(AetherBlocks.CRYSTAL_LEAVES.get(), 30, 60);
        fireBlockAccessor.callSetFlammable(AetherBlocks.CRYSTAL_FRUIT_LEAVES.get(), 30, 60);
        fireBlockAccessor.callSetFlammable(AetherBlocks.HOLIDAY_LEAVES.get(), 30, 60);
        fireBlockAccessor.callSetFlammable(AetherBlocks.DECORATED_HOLIDAY_LEAVES.get(), 30, 60);
        fireBlockAccessor.callSetFlammable(AetherBlocks.SKYROOT_LOG.get(), 5, 5);
        fireBlockAccessor.callSetFlammable(AetherBlocks.GOLDEN_OAK_LOG.get(), 5, 5);
        fireBlockAccessor.callSetFlammable(AetherBlocks.STRIPPED_SKYROOT_LOG.get(), 5, 5);
        fireBlockAccessor.callSetFlammable(AetherBlocks.SKYROOT_WOOD.get(), 5, 5);
        fireBlockAccessor.callSetFlammable(AetherBlocks.GOLDEN_OAK_WOOD.get(), 5, 5);
        fireBlockAccessor.callSetFlammable(AetherBlocks.STRIPPED_SKYROOT_WOOD.get(), 5, 5);
        fireBlockAccessor.callSetFlammable(AetherBlocks.SKYROOT_PLANKS.get(), 5, 20);
        fireBlockAccessor.callSetFlammable(AetherBlocks.BERRY_BUSH.get(), 30, 60);
        fireBlockAccessor.callSetFlammable(AetherBlocks.BERRY_BUSH_STEM.get(), 60, 100);
        fireBlockAccessor.callSetFlammable(AetherBlocks.PURPLE_FLOWER.get(), 60, 100);
        fireBlockAccessor.callSetFlammable(AetherBlocks.WHITE_FLOWER.get(), 60, 100);
        fireBlockAccessor.callSetFlammable(AetherBlocks.SKYROOT_FENCE_GATE.get(), 5, 20);
        fireBlockAccessor.callSetFlammable(AetherBlocks.SKYROOT_FENCE.get(), 5, 20);
        fireBlockAccessor.callSetFlammable(AetherBlocks.SKYROOT_STAIRS.get(), 5, 20);
        fireBlockAccessor.callSetFlammable(AetherBlocks.SKYROOT_SLAB.get(), 5, 20);
        fireBlockAccessor.callSetFlammable(AetherBlocks.SKYROOT_BOOKSHELF.get(), 30, 20);
    }

    public static void registerFluidInteractions() {
        FluidInteractionRegistry.addInteraction(NeoForgeMod.WATER_TYPE.value(), new FluidInteractionRegistry.InteractionInformation(
                (level, pos, neighbor, state) -> level.getBlockState(pos.below()).is(QUICKSOIL.get()) && level.getBlockState(neighbor).is(Blocks.MAGMA_BLOCK),
                HOLYSTONE.get().defaultBlockState()));
    }

    public static void registerWoodTypes() {
        net.minecraft.world.level.block.state.properties.BlockSetType.register(AetherWoodTypes.SKYROOT_BLOCK_SET);
        net.minecraft.world.level.block.state.properties.WoodType.register(AetherWoodTypes.SKYROOT);
    }

    private static <T extends Block> DeferredBlock<T> baseRegister(String name, Function<Identifier, ? extends T> block, Function<DeferredBlock<T>, Supplier<? extends Item>> item) {
        DeferredBlock<T> register = BLOCKS.register(name, block);
        AetherItems.ITEMS.register(name, item.apply(register));
        return register;
    }

    private static <B extends Block> DeferredBlock<B> register(String name, Function<Identifier, B> block) {
        return baseRegister(name, block, AetherBlocks::registerBlockItem);
    }

    private static <T extends Block> Supplier<BlockItem> registerBlockItem(final DeferredBlock<T> deferredBlock) {
        return () -> {
            DeferredBlock<T> block = Objects.requireNonNull(deferredBlock);
            if (block == ENCHANTED_AETHER_GRASS_BLOCK
                    || block == QUICKSOIL_GLASS
                    || block == QUICKSOIL_GLASS_PANE
                    || block == ENCHANTED_GRAVITITE) {
                return new BlockItem(block.get(), AetherItems.properties().useBlockDescriptionPrefix().rarity(Rarity.RARE));
            } else if (block == AEROGEL
                    || block == AEROGEL_WALL
                    || block == AEROGEL_STAIRS
                    || block == AEROGEL_SLAB) {
                return new BlockItem(block.get(), AetherItems.properties().useBlockDescriptionPrefix().rarity(AetherItems.AETHER_LOOT));
            } else if (block == AMBROSIUM_TORCH) {
                return new StandingAndWallBlockItem(AMBROSIUM_TORCH.get(), AMBROSIUM_WALL_TORCH.get(), Direction.DOWN, AetherItems.properties().useBlockDescriptionPrefix());
            } else if (block == SKYROOT_SIGN) {
                return new SignItem(SKYROOT_SIGN.get(), SKYROOT_WALL_SIGN.get(), AetherItems.properties().useBlockDescriptionPrefix().stacksTo(16));
            } else if (block == SKYROOT_HANGING_SIGN) {
                return new HangingSignItem(SKYROOT_HANGING_SIGN.get(), SKYROOT_WALL_HANGING_SIGN.get(), AetherItems.properties().useBlockDescriptionPrefix().stacksTo(16));
            } else if (block == CHEST_MIMIC) {
                return new BlockItem(block.get(), AetherItems.properties().useBlockDescriptionPrefix());
            } else if (block == TREASURE_CHEST) {
                return new BlockItem(block.get(), AetherItems.properties().useBlockDescriptionPrefix());
            } else if (block == SKYROOT_DOOR) {
                return new DoubleHighBlockItem(block.get(), AetherItems.properties().useBlockDescriptionPrefix());
            } else if (block == SUN_ALTAR) {
                return new BlockItem(block.get(), AetherItems.properties().useBlockDescriptionPrefix().fireResistant());
            } else if (block == SKYROOT_BED) {
                return new BlockItem(block.get(), AetherItems.properties().useBlockDescriptionPrefix().stacksTo(1));
            } else {
                return new BlockItem(block.get(), AetherItems.properties().useBlockDescriptionPrefix());
            }
        };
    }

    private static boolean never(BlockState state, BlockGetter getter, BlockPos pos) {
        return false;
    }

    private static boolean always(BlockState state, BlockGetter getter, BlockPos pos) {
        return true;
    }

    private static <A> boolean never(BlockState state, BlockGetter getter, BlockPos pos, A block) {
        return false;
    }

    private static boolean ocelotOrParrot(BlockState state, BlockGetter getter, BlockPos pos, EntityType<?> type) {
        return type == EntityType.OCELOT || type == EntityType.PARROT;
    }

    private static int lightLevel11(BlockState state) {
        return 11;
    }
}
