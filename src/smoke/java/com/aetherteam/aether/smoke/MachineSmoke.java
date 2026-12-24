package com.aetherteam.aether.smoke;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.blockentity.AbstractAetherFurnaceBlockEntity;
import com.aetherteam.aether.blockentity.IncubatorBlockEntity;
import com.aetherteam.aether.data.resources.registries.AetherMoaTypes;
import com.aetherteam.aether.entity.passive.Moa;
import com.aetherteam.aether.item.AetherItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;
import java.util.Objects;

/** Drive the registered server tickers on real blocks without waiting for several minutes of game time. */
final class MachineSmoke {
    private MachineSmoke() {}

    static void verify(ServerLevel level, BlockPos pos, ServerPlayer player) {
        try {
            var altar = place(level, pos, AetherBlocks.ALTAR.get(), AbstractAetherFurnaceBlockEntity.class);
            altar.setItem(0, AetherBlocks.HOLYSTONE.toStack());
            altar.setItem(1, AetherItems.AMBROSIUM_SHARD.toStack(2));
            altar.setItem(2, new ItemStack(Items.COBBLESTONE));
            advance(level, altar, 10);
            if (altar.getItem(1).getCount() != 2) throw new AssertionError("Blocked output consumed fuel");
            altar.setItem(2, ItemStack.EMPTY);
            advance(level, altar, 500);
            if (!altar.getItem(0).isEmpty() || !altar.getItem(1).isEmpty() || !altar.getItem(2).is(AetherItems.HEALING_STONE.get())) {
                throw new AssertionError("Altar did not produce a healing stone");
            }
            altar.setItem(2, ItemStack.EMPTY);
            var bow = new ItemStack(Items.BOW);
            var name = Component.literal("Repaired bow");
            bow.set(DataComponents.CUSTOM_NAME, name);
            bow.setDamageValue(51);
            altar.setItem(0, bow);
            altar.setItem(1, AetherBlocks.AMBROSIUM_BLOCK.toStack());
            advance(level, altar, 600);
            var repaired = altar.getItem(2);
            if (!repaired.is(Items.BOW) || repaired.getDamageValue() != 0 || !name.equals(repaired.get(DataComponents.CUSTOM_NAME))) {
                throw new AssertionError("Altar repair lost the item name or failed to reset damage");
            }

            altar.setItem(2, ItemStack.EMPTY);
            altar.setItem(0, AetherItems.SKYROOT_POISON_BUCKET.toStack());
            advance(level, altar, 500);
            if (!altar.getItem(0).isEmpty() || !altar.getItem(2).is(AetherItems.SKYROOT_REMEDY_BUCKET.get())) {
                throw new AssertionError("Bucket conversion lost contents or duplicated the container");
            }

            var freezer = place(level, pos, AetherBlocks.FREEZER.get(), AbstractAetherFurnaceBlockEntity.class);
            freezer.setItem(0, new ItemStack(Items.WATER_BUCKET));
            freezer.setItem(1, AetherBlocks.ICESTONE.toStack());
            if (freezer.canTakeItemThroughFace(0, freezer.getItem(0), Direction.DOWN)) {
                throw new AssertionError("Hopper could extract the freezer input early");
            }
            advance(level, freezer, 200);
            freezer = reload(level, freezer, AbstractAetherFurnaceBlockEntity.class);
            if (!freezer.getItem(2).is(Blocks.ICE.asItem()) || !freezer.getItem(0).is(Items.BUCKET)
                    || !freezer.canTakeItemThroughFace(0, freezer.getItem(0), Direction.DOWN)) {
                throw new AssertionError("Freezer did not return extractable ice and an empty bucket");
            }

            // NeoForge automation commonly simulates an extraction before committing it.
            var extraction = new WorldlyContainerWrapper(freezer, Direction.DOWN);
            for (boolean commit : List.of(false, true)) {
                try (var transaction = Transaction.openRoot()) {
                    if (extraction.extract(1, ItemResource.of(Items.BUCKET), 1, transaction) != 1) {
                        throw new AssertionError("Freezer bucket extraction failed, commit=" + commit);
                    }
                    if (commit) transaction.commit();
                }
            }
            if (!freezer.getItem(0).isEmpty()) throw new AssertionError("Bucket not extracted");
            freezer.setItem(0, AetherItems.SKYROOT_WATER_BUCKET.toStack());
            advance(level, freezer, 200);
            if (freezer.getItem(2).getCount() != 2 || !freezer.getItem(0).is(AetherItems.SKYROOT_BUCKET.get())) {
                throw new AssertionError("Wrong bucket returned when freezing skyroot water");
            }

            var incubator = place(level, pos, AetherBlocks.INCUBATOR.get(), IncubatorBlockEntity.class);
            var egg = AetherItems.BLUE_MOA_EGG.toStack();
            var petName = Component.literal("Nimbus");
            egg.set(DataComponents.CUSTOM_NAME, petName);
            var insertion = new WorldlyContainerWrapper(incubator, Direction.NORTH);
            try (var transaction = Transaction.openRoot()) {
                if (insertion.insert(0, ItemResource.of(egg), 1, transaction) != 1) throw new AssertionError("Egg rejected");
                transaction.commit();
            }
            incubator.setItem(1, AetherBlocks.AMBROSIUM_TORCH.toStack(2));
            advance(level, incubator, 731);
            incubator = reload(level, incubator, IncubatorBlockEntity.class);
            advance(level, incubator, 268);
            if (incubator.getItem(0).isEmpty()) throw new AssertionError("Incubation ended too early");
            advance(level, incubator, 1);
            var chicks = level.getEntitiesOfClass(Moa.class, new AABB(pos.above()).inflate(2));
            if (chicks.size() != 1 || !incubator.isEmpty()) throw new AssertionError("Expected one hatchling above incubator, found " + chicks);
            var chick = chicks.getFirst();
            if (!petName.equals(chick.getCustomName()) || !chick.isBaby() || !chick.isPlayerGrown() || chick.getMoaTypeKey() != AetherMoaTypes.BLUE) {
                throw new AssertionError("Wrong Moa type, age, name or player-grown status");
            }
            chick.discard();

            // Inserting through the actual menu must also preserve the player who placed the egg.
            var menu = Objects.requireNonNull(incubator.createMenu(26, player.getInventory(), player));
            menu.getSlot(0).set(AetherItems.WHITE_MOA_EGG.toStack());
            menu.getSlot(1).set(AetherBlocks.AMBROSIUM_TORCH.toStack(2));
            advance(level, incubator, 400);
            incubator = reload(level, incubator, IncubatorBlockEntity.class);
            var data = incubator.saveWithFullMetadata(level.registryAccess());
            if (!player.getUUID().equals(data.read("IncubatingPlayer", net.minecraft.core.UUIDUtil.CODEC).orElseThrow())) {
                throw new AssertionError("Missing incubation owner");
            }
            advance(level, incubator, 600);
            var white = level.getEntitiesOfClass(Moa.class, new AABB(pos.above()).inflate(2),
                    moa -> moa.isAlive() && moa.getMoaTypeKey() == AetherMoaTypes.WHITE);
            if (white.size() != 1 || !incubator.isEmpty()) throw new AssertionError("Manual incubation failed");
            white.getFirst().discard();
            Aether.LOGGER.info("Verified altar cooking and repair, freezer bucket recovery and incubator reload");
        } finally {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
    }

    private static <T extends BlockEntity> T place(ServerLevel level, BlockPos pos, Block block, Class<T> type) {
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        return type.cast(Objects.requireNonNull(level.getBlockEntity(pos)));
    }

    private static <T extends BlockEntity> T reload(ServerLevel level, T entity, Class<T> type) {
        var pos = entity.getBlockPos();
        var data = entity.saveWithFullMetadata(level.registryAccess());
        level.removeBlockEntity(pos);
        T loaded = type.cast(Objects.requireNonNull(BlockEntity.loadStatic(pos, level.getBlockState(pos), data, level.registryAccess())));
        level.setBlockEntity(loaded);
        return loaded;
    }

    private static void advance(ServerLevel level, BlockEntity entity, int ticks) {
        advance(level, entity.getBlockPos(), entity.getType(), ticks);
    }

    private static <T extends BlockEntity> void advance(ServerLevel level, BlockPos pos, BlockEntityType<T> type, int ticks) {
        var entity = level.getBlockEntity(pos, type).orElseThrow();
        var ticker = Objects.requireNonNull(level.getBlockState(pos).getTicker(level, type));
        for (int i = 0; i < ticks; i++) ticker.tick(level, pos, level.getBlockState(pos), entity);
    }
}
