package com.aetherteam.aether.smoke;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.accessories.api.AccessoriesCapability;
import com.aetherteam.aether.accessories.api.menu.AccessoriesBasedSlot;
import com.aetherteam.aether.accessories.client.gui.ToggleButton;
import com.aetherteam.aether.attachment.AccessoryInventoryAttachment;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.client.gui.component.inventory.AccessoryButton;
import com.aetherteam.aether.client.gui.screen.inventory.AetherAccessoriesScreen;
import com.aetherteam.aether.inventory.AetherAccessorySlots;
import com.aetherteam.aether.inventory.menu.AetherAccessoriesMenu;
import com.aetherteam.aether.item.AetherItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.data.AtlasIds;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Objects;

final class AccessorySmoke {
    private AccessorySmoke() {}

    static void verifyScreen(Minecraft mc) {
        if (!(mc.screen instanceof AetherAccessoriesScreen screen)) throw new AssertionError("No accessory screen");
        var gui = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.GUI);
        var blocks = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        int slots = 0, toggles = 0;
        for (var slot : screen.getMenu().slots) {
            if (!(slot instanceof AccessoriesBasedSlot accessory)) continue;
            slots++;
            if (!I18n.exists(accessory.slotType().translation())
                    || gui.getSprite(accessory.getNoItemIcon()).contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
                throw new AssertionError("Missing accessory label or icon for " + accessory.slotName());
            }
            if (!blocks.getSprite(accessory.getNoItemIcon()).contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
                throw new AssertionError("Accessory icon duplicated in block atlas for " + accessory.slotName());
            }
        }
        for (var widget : screen.children()) {
            if (widget instanceof ToggleButton button) {
                toggles++;
                if (button.visible != button.slot().hasItem() || button.active != button.visible) {
                    throw new AssertionError("Incorrect visibility toggle for " + button.slot().slotName());
                }
            }
            if (widget instanceof AccessoryButton button && !button.getMessage().getString().equals(I18n.get("gui.aether.accessories.back"))) {
                throw new AssertionError("Incorrect accessory return button label");
            }
        }
        if (slots != 8 || toggles != slots) throw new AssertionError("Unexpected accessory controls " + slots + "/" + toggles);
        for (String action : List.of("open", "back", "show", "hide")) {
            if (!I18n.exists("gui.aether.accessories." + action)) throw new AssertionError("Missing accessory label " + action);
        }
        Aether.LOGGER.info("Verified eight accessory slot icons, labels and visibility controls");
    }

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
        verifyCrafting(player, menu);
        var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var attachment = player.getData(AetherDataAttachments.ACCESSORY_INVENTORY);
        var saved = AccessoryInventoryAttachment.CODEC.encodeStart(ops, attachment).getOrThrow();
        player.setData(AetherDataAttachments.ACCESSORY_INVENTORY, AccessoryInventoryAttachment.CODEC.parse(ops, saved).getOrThrow());
        verify(player);
        Aether.LOGGER.info("Verified accessory quick move, two ring slots, visibility and attachment reload");
    }

    private static void verifyCrafting(ServerPlayer player, AetherAccessoriesMenu menu) {
        // Trinkets hooks InventoryMenu construction and invalidates the original player's slots.
        if (InventoryMenu.class.isInstance(menu) || menu.getGridWidth() != 2 || menu.getGridHeight() != 2
                || menu.getInputGridSlots().size() != 4 || menu.getResultSlot() != menu.getSlot(0)) {
            throw new AssertionError("Expected an independent 2x2 accessory crafting menu");
        }
        var inventory = player.getInventory();
        var inputs = menu.getInputGridSlots();
        int planks = inventory.countItem(Items.OAK_PLANKS);
        int logs = inventory.countItem(Items.OAK_LOG);
        inputs.getFirst().set(new ItemStack(Items.OAK_LOG));
        if (!menu.getResultSlot().getItem().is(Items.OAK_PLANKS) || menu.quickMoveStack(player, 0).getCount() != 4
                || inventory.countItem(Items.OAK_PLANKS) != planks + 4 || inputs.getFirst().hasItem()) {
            throw new AssertionError("Accessory crafting result or ingredient consumption failed");
        }
        inputs.getLast().set(new ItemStack(Items.OAK_LOG));
        menu.removed(player);
        if (inputs.getLast().hasItem() || menu.getResultSlot().hasItem() || inventory.countItem(Items.OAK_LOG) != logs + 1) {
            throw new AssertionError("Closing the accessory menu did not return the remaining ingredient");
        }
        Aether.LOGGER.info("Verified independent accessory crafting, quick move and ingredient return");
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
