package com.aetherteam.aether.smoke;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.accessories.api.AccessoriesCapability;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.client.renderer.entity.state.SwetRenderState;
import com.aetherteam.aether.entity.AetherEntityTypes;
import com.aetherteam.aether.entity.monster.Swet;
import com.aetherteam.aether.inventory.AetherAccessorySlots;
import com.aetherteam.aether.item.AetherItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;

import java.util.List;
import java.util.Set;
import java.util.UUID;

final class MovementSmoke {
    private MovementSmoke() {}

    static void verifySwetRendering(Minecraft mc) {
        for (var type : List.of(AetherEntityTypes.BLUE_SWET, AetherEntityTypes.GOLDEN_SWET)) {
            var swet = new Swet(type.get(), mc.level);
            var renderer = mc.getEntityRenderDispatcher().getRenderer(swet);
            float width = swet.getBbWidth();
            swet.setWaterDamageScale(0.5F);
            var state = (SwetRenderState) renderer.createRenderState(swet, 1.0F);
            if (state.scale != 0.5F || swet.getBbWidth() != width * 0.5F) {
                throw new AssertionError("Swet render state and collision box did not shrink together");
            }
        }
    }

    private static FakePlayer rider(ServerLevel level, BlockPos pos) {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AetherTest"));
        player.setPos(pos.getBottomCenter());
        return player;
    }

    static void verify(ServerLevel level, BlockPos pos) {
        var previous = level.getBlockState(pos);
        try {
            verifySoil(level, pos);
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
            var swet = new Swet(AetherEntityTypes.BLUE_SWET.get(), level);
            swet.setNoAi(true);
            swet.setNoGravity(true);
            swet.setPos(pos.getBottomCenter());
            for (int i = 0; i < 50 && !swet.isRemoved(); i++) swet.tick();
            if (!swet.isRemoved() || swet.getWaterDamageScale() < 0.9F) throw new AssertionError("Swet did not dissolve");
            level.setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState());
            verifyLava(level, pos);
        } finally {
            level.setBlockAndUpdate(pos, previous);
        }
        Aether.LOGGER.info("Verified Swet dissolving, Phoenix armor and Aether soil");
    }

    private static void verifySoil(ServerLevel level, BlockPos pos) {
        var context = new TreeDecorator.Context(level, (p, state) -> {}, level.getRandom(), Set.of(pos.above()), Set.of(), Set.of());
        var provider = EventHooks.alterGround(context, List.of(pos.above()), (world, random, at) -> Blocks.PODZOL.defaultBlockState());
        for (var ground : List.of(AetherBlocks.AETHER_DIRT.get(), Blocks.DIRT)) {
            level.setBlockAndUpdate(pos, ground.defaultBlockState());
            var result = provider.getState(level, level.getRandom(), pos);
            if (result == null || !result.is(ground == Blocks.DIRT ? Blocks.PODZOL : ground)) {
                throw new AssertionError("Unexpected replacement for " + ground + ": " + result);
            }
        }
    }

    private static void verifyLava(ServerLevel level, BlockPos pos) {
        var player = rider(level, pos);
        player.setItemSlot(EquipmentSlot.HEAD, AetherItems.PHOENIX_HELMET.toStack());
        player.setItemSlot(EquipmentSlot.CHEST, AetherItems.PHOENIX_CHESTPLATE.toStack());
        player.setItemSlot(EquipmentSlot.LEGS, AetherItems.PHOENIX_LEGGINGS.toStack());
        player.setItemSlot(EquipmentSlot.FEET, AetherItems.PHOENIX_BOOTS.toStack());
        AccessoriesCapability.get(player).getContainer(AetherAccessorySlots.getGlovesSlotType())
                .getAccessories().setItem(0, AetherItems.PHOENIX_GLOVES.toStack());
        player.baseTick();
        if (!player.isInLava()) throw new AssertionError("Lava setup failed");
        player.setDeltaMovement(0, 0.1, 0);
        player.travel(Vec3.ZERO);
        if (player.getData(AetherDataAttachments.AETHER_PLAYER).getPhoenixSubmergeLength() <= 0) {
            throw new AssertionError("Phoenix lava movement was not applied");
        }
    }
}
