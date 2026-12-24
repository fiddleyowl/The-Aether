package com.aetherteam.aether.network.packet.serverbound;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.inventory.menu.AetherAccessoriesMenu;
import com.aetherteam.aether.network.packet.clientbound.ClientGrabItemPacket;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.aetherteam.aether.network.PacketDistributor;
import com.aetherteam.aether.network.AetherPayloadContext;

public record OpenInventoryPacket() implements CustomPacketPayload {
    public static final Type<OpenInventoryPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Aether.MODID, "open_vanilla_inventory"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenInventoryPacket> STREAM_CODEC = StreamCodec.unit(new OpenInventoryPacket());

    @Override
    public Type<OpenInventoryPacket> type() {
        return TYPE;
    }

    public static void execute(OpenInventoryPacket payload, AetherPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof AetherAccessoriesMenu) {
            ItemStack carried = player.containerMenu.getCarried();
            player.containerMenu.setCarried(ItemStack.EMPTY);
            player.doCloseContainer();
            if (!carried.isEmpty() && !player.hasInfiniteMaterials()) {
                player.containerMenu.setCarried(carried);
                PacketDistributor.sendToPlayer(player, new ClientGrabItemPacket(carried));
            }
        }
    }
}
