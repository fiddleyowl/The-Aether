package com.aetherteam.aether.client.event.hooks;

import com.aetherteam.aether.AetherTags;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.RenderShape;

import java.util.HashSet;
import java.util.Set;

final class DungeonOverlayStateHooks {
    private static final Set<BlockPos> positions = new HashSet<>();
    private static final int RANGE = 32;
    private static int nextSlice;

    private DungeonOverlayStateHooks() {}

    static void clear() {
        positions.clear();
        nextSlice = 0;
    }

    static Set<BlockPos> track(BlockPos center, ClientLevel level, ItemStack stack) {
        positions.removeIf(pos -> !center.closerThan(pos, RANGE) || !stack.is(level.getBlockState(pos).getBlock().asItem()));
        // Scan one horizontal slice per frame, starting at eye level and alternating above and below.
        int offset = nextSlice % 2 == 0 ? -nextSlice / 2 : (nextSlice + 1) / 2;
        nextSlice = (nextSlice + 1) % (RANGE * 2 - 1);
        int y = center.getY() + offset;
        var pos = new BlockPos.MutableBlockPos();
        for (int x = center.getX() - RANGE; x <= center.getX() + RANGE; x++) {
            for (int z = center.getZ() - RANGE; z <= center.getZ() + RANGE; z++) {
                pos.set(x, y, z);
                if (!center.closerThan(pos, RANGE)) continue;
                var state = level.getBlockState(pos);
                if (state.getRenderShape() != RenderShape.INVISIBLE && stack.is(state.getBlock().asItem())) {
                    positions.add(pos.immutable());
                }
            }
        }
        return positions;
    }

    static int idForItem(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        if (stack.is(AetherTags.Items.LOCKED_DUNGEON_BLOCKS)) {
            return 0;
        } else if (stack.is(AetherTags.Items.TRAPPED_DUNGEON_BLOCKS)) {
            return 1;
        } else if (stack.is(AetherTags.Items.BOSS_DOORWAY_DUNGEON_BLOCKS)) {
            return 2;
        } else if (stack.is(AetherTags.Items.TREASURE_DOORWAY_DUNGEON_BLOCKS)) {
            return 3;
        } else {
            return -1;
        }
    }
}
