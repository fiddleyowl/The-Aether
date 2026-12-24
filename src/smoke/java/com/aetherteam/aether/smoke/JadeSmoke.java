package com.aetherteam.aether.smoke;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.block.dungeon.ChestMimicBlock;
import com.aetherteam.aether.blockentity.ChestMimicBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.JadeIds;
import snownee.jade.api.ui.JadeUI;
import snownee.jade.impl.WailaClientRegistration;

public final class JadeSmoke {
    private JadeSmoke() {}

    public static void verify(Minecraft mc) {
        // Detached players let the actual Jade callback chain inspect each mode without changing the test world.
        for (GameType mode : GameType.values()) {
            Player player = new RemotePlayer(mc.level, mc.player.getGameProfile()) {
                @Override
                public GameType gameMode() {
                    return mode;
                }
            };
            player.setPos(mc.player.position());
            verifyTarget(player, AetherBlocks.TRAPPED_CARVED_STONE.get(), AetherBlocks.CARVED_STONE.get());
            verifyTarget(player, AetherBlocks.TRAPPED_SENTRY_STONE.get(), AetherBlocks.SENTRY_STONE.get());
            verifyTarget(player, AetherBlocks.TRAPPED_ANGELIC_STONE.get(), AetherBlocks.LOCKED_ANGELIC_STONE.get());
            verifyTarget(player, AetherBlocks.TRAPPED_LIGHT_ANGELIC_STONE.get(), AetherBlocks.LOCKED_LIGHT_ANGELIC_STONE.get());
            verifyTarget(player, AetherBlocks.TRAPPED_HELLFIRE_STONE.get(), AetherBlocks.LOCKED_HELLFIRE_STONE.get());
            verifyTarget(player, AetherBlocks.TRAPPED_LIGHT_HELLFIRE_STONE.get(), AetherBlocks.LOCKED_LIGHT_HELLFIRE_STONE.get());
            verifyTarget(player, AetherBlocks.BOSS_DOORWAY_CARVED_STONE.get(), AetherBlocks.LOCKED_CARVED_STONE.get());
            verifyTarget(player, AetherBlocks.BOSS_DOORWAY_SENTRY_STONE.get(), AetherBlocks.LOCKED_SENTRY_STONE.get());
            verifyTarget(player, AetherBlocks.BOSS_DOORWAY_ANGELIC_STONE.get(), AetherBlocks.LOCKED_ANGELIC_STONE.get());
            verifyTarget(player, AetherBlocks.BOSS_DOORWAY_LIGHT_ANGELIC_STONE.get(), AetherBlocks.LOCKED_LIGHT_ANGELIC_STONE.get());
            verifyTarget(player, AetherBlocks.BOSS_DOORWAY_HELLFIRE_STONE.get(), AetherBlocks.LOCKED_HELLFIRE_STONE.get());
            verifyTarget(player, AetherBlocks.BOSS_DOORWAY_LIGHT_HELLFIRE_STONE.get(), AetherBlocks.LOCKED_LIGHT_HELLFIRE_STONE.get());
            verifyTarget(player, AetherBlocks.TREASURE_DOORWAY_CARVED_STONE.get(), AetherBlocks.LOCKED_CARVED_STONE.get());
            verifyTarget(player, AetherBlocks.TREASURE_DOORWAY_SENTRY_STONE.get(), AetherBlocks.LOCKED_SENTRY_STONE.get());
            verifyTarget(player, AetherBlocks.TREASURE_DOORWAY_ANGELIC_STONE.get(), AetherBlocks.LOCKED_ANGELIC_STONE.get());
            verifyTarget(player, AetherBlocks.TREASURE_DOORWAY_LIGHT_ANGELIC_STONE.get(), AetherBlocks.LOCKED_LIGHT_ANGELIC_STONE.get());
            verifyTarget(player, AetherBlocks.TREASURE_DOORWAY_HELLFIRE_STONE.get(), AetherBlocks.LOCKED_HELLFIRE_STONE.get());
            verifyTarget(player, AetherBlocks.TREASURE_DOORWAY_LIGHT_HELLFIRE_STONE.get(), AetherBlocks.LOCKED_LIGHT_HELLFIRE_STONE.get());
            verifyTarget(player, AetherBlocks.CHEST_MIMIC.get(), Blocks.CHEST);
            verifyTarget(player, AetherBlocks.CHEST_MIMIC.get(), Blocks.CHEST, false, false);
            verifyTarget(player, AetherBlocks.ALTAR.get(), AetherBlocks.ALTAR.get());
        }
        Aether.LOGGER.info("Jade dungeon disguises and tooltips verified in all four game modes");
    }

    private static void verifyTarget(Player player, Block block, Block facade) {
        verifyTarget(player, block, facade, true, false);
        verifyTarget(player, block, facade, true, true);
    }

    private static void verifyTarget(Player player, Block block, Block facade, boolean connected, boolean serverIcon) {
        var jade = WailaClientRegistration.instance();
        BlockPos pos = player.blockPosition().above();
        BlockHitResult hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        var builder = jade.blockAccessor().player(player).serverConnected(connected).serverData(new CompoundTag())
                .blockState(block.defaultBlockState()).hit(hit).requireVerification();
        if (serverIcon) builder.serversideRep(new ItemStack(block));
        if (block == AetherBlocks.CHEST_MIMIC.get()) {
            var state = block.defaultBlockState().setValue(ChestMimicBlock.FACING, Direction.EAST)
                    .setValue(ChestMimicBlock.WATERLOGGED, true);
            builder.blockState(state).blockEntity(new ChestMimicBlockEntity(pos, state));
        }
        BlockAccessor original = builder.build();
        Accessor<?> current = original;
        for (var callback : jade.rayTraceCallback.callbacks()) {
            current = callback.onRayTrace(hit, current, original);
            if (current == null) current = jade.emptyAccessor().hit(hit).build();
        }

        Block expected = player.isCreative() || player.isSpectator() ? block : facade;
        if (!(current instanceof BlockAccessor target) || target.getBlock() != expected || !target.getPickedResult().is(expected.asItem())) {
            throw new AssertionError("Jade target mismatch for " + block + " in " + player.gameMode() + ", expected " + expected);
        }
        if (!target.getServerData().isEmpty() && !target.verifyData(target.getServerData())) {
            throw new AssertionError("Jade rejected the server data for " + block);
        }
        var tooltip = JadeUI.tooltip();
        jade.getAccessorHandler(target.getAccessorType()).gatherComponents(target, provider -> tooltip);
        String title = tooltip.getString(JadeIds.CORE_OBJECT_NAME);
        if (!title.contains(expected.getName().getString())) {
            throw new AssertionError("Jade title mismatch for " + expected + " in " + player.gameMode() + ": " + title);
        }
        if (expected == Blocks.CHEST) {
            String storage = tooltip.getString(JadeIds.UNIVERSAL_ITEM_STORAGE);
            boolean hint = storage.contains(Component.translatable("jade.loot_not_generated").getString());
            if (target.getServerData().getBooleanOr("Loot", false) != connected || hint != connected
                    || target.getBlockState() != Blocks.CHEST.withPropertiesOf(original.getBlockState()) || target.getBlockEntity() != null) {
                throw new AssertionError("Mimic did not match an unopened chest, connected=" + connected + ", tooltip=" + storage);
            }
        }
    }
}
