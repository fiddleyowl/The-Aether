package com.aetherteam.aether.network.packet.serverbound;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.inventory.menu.AetherAccessoriesMenu;
import com.aetherteam.aether.network.packet.clientbound.ClientGrabItemPacket;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.aetherteam.aether.network.PacketDistributor;
import com.aetherteam.aether.network.AetherPayloadContext;

public record OpenAccessoriesPacket(ItemStack carryStack) implements CustomPacketPayload {
    public static final Type<OpenAccessoriesPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Aether.MODID, "open_accessories"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenAccessoriesPacket> STREAM_CODEC = StreamCodec.composite(
        ItemStack.validatedStreamCodec(ItemStack.OPTIONAL_UNTRUSTED_STREAM_CODEC),
        OpenAccessoriesPacket::carryStack,
        OpenAccessoriesPacket::new);

    @Override
    public Type<OpenAccessoriesPacket> type() {
        return TYPE;
    }

    public static void execute(OpenAccessoriesPacket payload, AetherPayloadContext context) {
        Player playerEntity = context.player();
        if (playerEntity instanceof ServerPlayer serverPlayer && serverPlayer.isAlive() && !serverPlayer.isSpectator()
                && serverPlayer.containerMenu == serverPlayer.inventoryMenu) {
            ItemStack itemStack = serverPlayer.hasInfiniteMaterials() ? payload.carryStack() : serverPlayer.containerMenu.getCarried();
            if (!itemStack.isEmpty() && (!itemStack.isItemEnabled(serverPlayer.level().enabledFeatures()) || ItemStack.validateStrict(itemStack).isError())) {
                return;
            }
            serverPlayer.containerMenu.setCarried(ItemStack.EMPTY);
            serverPlayer.openMenu(new SimpleMenuProvider((id, inventory, player) -> new AetherAccessoriesMenu(id, inventory), Component.translatable("container.crafting")));
            if (!itemStack.isEmpty()) {
                serverPlayer.containerMenu.setCarried(itemStack);
                PacketDistributor.sendToPlayer(serverPlayer, new ClientGrabItemPacket(itemStack));
            }
        }
    }
}
