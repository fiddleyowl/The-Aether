package com.aetherteam.aether.integration.jade;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.block.dungeon.DoorwayBlock;
import com.aetherteam.aether.block.dungeon.TrappedBlock;
import com.aetherteam.aether.block.dungeon.TreasureDoorwayBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public final class AetherJadePlugin implements IWailaPlugin {
    private static final Identifier LOOTR_CHEST = Identifier.fromNamespaceAndPath("lootr", "lootr_chest");

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addRayTraceCallback((hit, accessor, original) -> disguise(registration, accessor));
    }

    private static Accessor<?> disguise(IWailaClientRegistration client, Accessor<?> accessor) {
        if (!(accessor instanceof BlockAccessor target) || target.getPlayer().isCreative() || target.getPlayer().isSpectator()) {
            return accessor;
        }

        Block block = target.getBlock();
        if (block instanceof TrappedBlock trap) {
            return facadeBuilder(client, target).blockState(trap.getFacadeBlock()).build();
        }
        if (block instanceof DoorwayBlock || block instanceof TreasureDoorwayBlock) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            String prefix = block instanceof DoorwayBlock ? "boss_doorway_" : "treasure_doorway_";
            if (id.getNamespace().equals(Aether.MODID) && id.getPath().startsWith(prefix)) {
                Identifier locked = id.withPath("locked_" + id.getPath().substring(prefix.length()));
                Block facade = BuiltInRegistries.BLOCK.getOptional(locked).orElse(block);
                return facadeBuilder(client, target).blockState(facade.defaultBlockState()).build();
            }
        }
        if (block == AetherBlocks.CHEST_MIMIC.get()) {
            Block chest = BuiltInRegistries.BLOCK.getOptional(LOOTR_CHEST).orElse(Blocks.CHEST);
            return facadeBuilder(client, target)
                    .blockState(chest.withPropertiesOf(target.getBlockState()))
                    .blockEntity(() -> null)
                    .serverData(chestData(target))
                    .build();
        }
        return accessor;
    }

    private static BlockAccessor.Builder facadeBuilder(IWailaClientRegistration client, BlockAccessor target) {
        // Jade gives a server-supplied item precedence over the picked block, even after changing its state.
        return client.blockAccessor().from(target).serversideRep(ItemStack.EMPTY);
    }

    private static CompoundTag chestData(BlockAccessor target) {
        CompoundTag data = new CompoundTag();
        if (target.isServerConnected()) {
            // Jade checks the position after ray-trace callbacks, before displaying the unopened chest hint.
            BlockPos pos = target.getPosition();
            data.putInt("x", pos.getX());
            data.putInt("y", pos.getY());
            data.putInt("z", pos.getZ());
            data.putBoolean("Loot", true);
        }
        return data;
    }
}
