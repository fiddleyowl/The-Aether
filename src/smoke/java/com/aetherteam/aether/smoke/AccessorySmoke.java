package com.aetherteam.aether.smoke;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.accessories.api.AccessoriesCapability;
import com.aetherteam.aether.accessories.api.menu.AccessoriesBasedSlot;
import com.aetherteam.aether.attachment.AccessoryInventoryAttachment;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.inventory.AetherAccessorySlots;
import com.aetherteam.aether.inventory.menu.AetherAccessoriesMenu;
import com.aetherteam.aether.item.AetherItems;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Objects;

final class AccessorySmoke {
    private AccessorySmoke() {}

    static void equipAndReload(ServerPlayer player) {
        var inventory = player.getInventory();
        var menu = new AetherAccessoriesMenu(25, inventory);
        var rings = menu.slots.stream().filter(slot -> slot instanceof AccessoriesBasedSlot accessory
                && accessory.slotName().equals(AetherAccessorySlots.getRingSlotType().slotName())).toList();
        if (rings.size() != 2 || rings.getFirst().mayPlace(new ItemStack(Items.STONE))) {
            throw new AssertionError("Incorrect ring slots");
        }
        int start = menu.slots.size() - 37;
        for (var item : List.of(AetherItems.IRON_RING, AetherItems.GOLDEN_RING)) {
            inventory.setItem(9, item.toStack());
            if (!menu.quickMoveStack(player, start).is(item.get()) || !inventory.getItem(9).isEmpty()) {
                throw new AssertionError("Quick move failed for " + item.getId());
            }
        }
        ((AccessoriesBasedSlot) rings.getLast()).toggleRender();
        verify(player);
        var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var attachment = player.getData(AetherDataAttachments.ACCESSORY_INVENTORY);
        var saved = AccessoryInventoryAttachment.CODEC.encodeStart(ops, attachment).getOrThrow();
        player.setData(AetherDataAttachments.ACCESSORY_INVENTORY, AccessoryInventoryAttachment.CODEC.parse(ops, saved).getOrThrow());
        verify(player);
        Aether.LOGGER.info("Verified accessory quick move, two ring slots, visibility and attachment reload");
    }

    static void verify(Player player) {
        var capability = Objects.requireNonNull(AccessoriesCapability.get(player));
        var rings = capability.getContainer(AetherAccessorySlots.getRingSlotType());
        if (!rings.getAccessories().getItem(0).is(AetherItems.IRON_RING.get())
                || !rings.getAccessories().getItem(1).is(AetherItems.GOLDEN_RING.get())
                || !rings.shouldRender(0) || rings.shouldRender(1)) {
            throw new AssertionError("Accessory state lost for " + player);
        }
    }
}
