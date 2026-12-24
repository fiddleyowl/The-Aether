package com.aetherteam.aether.inventory.menu;

import com.aetherteam.aether.accessories.api.menu.AccessoriesSlotGenerator;
import com.aetherteam.aether.inventory.AetherAccessorySlots;
import com.aetherteam.aether.mixin.mixins.common.accessor.CraftingMenuAccessor;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

public class AetherAccessoriesMenu extends AbstractCraftingMenu {
    private static final Map<EquipmentSlot, Identifier> TEXTURE_EMPTY_SLOTS = Map.of(
        EquipmentSlot.FEET,
        InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS,
        EquipmentSlot.LEGS,
        InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS,
        EquipmentSlot.CHEST,
        InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
        EquipmentSlot.HEAD,
        InventoryMenu.EMPTY_ARMOR_SLOT_HELMET
    );
    private static final EquipmentSlot[] SLOT_IDS = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private final Player owner;

    public final boolean hasButton;

    public AetherAccessoriesMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, true);
    }

    public AetherAccessoriesMenu(int containerId, Inventory playerInventory, boolean hasButton) {
        // Constructing a second InventoryMenu makes Trinkets rebuild the player's live slots.
        super(AetherMenuTypes.ACCESSORIES.get(), containerId, 2, 2);
        this.owner = playerInventory.player;

        this.addResultSlot(this.owner, 154, 28);
        this.addCraftingGridSlots(116, 18);

        int x = 77, y = 8;
        AccessoriesSlotGenerator.of(this::addSlot, x, y, this.owner, AetherAccessorySlots.getPendantSlotType(), AetherAccessorySlots.getCapeSlotType(), AetherAccessorySlots.getShieldSlotType()).column();
        AccessoriesSlotGenerator.of(this::addSlot, x + 18, y, this.owner, AetherAccessorySlots.getRingSlotType(), AetherAccessorySlots.getGlovesSlotType()).column();
        AccessoriesSlotGenerator.of(this::addSlot, x, y + (3 * 18), this.owner, AetherAccessorySlots.getAccessorySlotType()).row();

        this.hasButton = hasButton;

        for (int k = 0; k < 4; k++) {
            EquipmentSlot equipmentslot = SLOT_IDS[k];
            Identifier resourcelocation = TEXTURE_EMPTY_SLOTS.get(equipmentslot);
            this.addSlot(new Slot(playerInventory, 36 + (3 - k), 59, 8 + k * 18) {
                @Override
                public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
                    AetherAccessoriesMenu.this.owner.onEquipItem(equipmentslot, oldStack, newStack);
                    super.setByPlayer(newStack, oldStack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return AetherAccessoriesMenu.this.owner.getEquipmentSlotForItem(stack) == equipmentslot;
                }

                @Override
                public Identifier getNoItemIcon() {
                    return resourcelocation;
                }
            });
        }

        this.addStandardInventorySlots(playerInventory, 8, 84);
        this.addSlot(new Slot(playerInventory, 40, 116, 62) {
            @Override
            public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
                AetherAccessoriesMenu.this.owner.onEquipItem(EquipmentSlot.OFFHAND, oldStack, newStack);
                super.setByPlayer(newStack, oldStack);
            }

            @Override
            public Identifier getNoItemIcon() {
                return InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD;
            }
        });
    }

    @Override
    public void slotsChanged(Container container) {
        if (this.owner.level() instanceof ServerLevel level) {
            CraftingMenuAccessor.callSlotChangedCraftingGrid(this, level, this.owner, this.craftSlots, this.resultSlots, null);
        }
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.resultSlots.clearContent();
        if (!player.level().isClientSide()) {
            this.clearContainer(player, this.craftSlots);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return player == this.owner;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
        return target.container != this.resultSlots && super.canTakeItemForPickAll(carried, target);
    }

    @Override
    public Slot getResultSlot() {
        return this.slots.get(0);
    }

    @Override
    public List<Slot> getInputGridSlots() {
        return this.slots.subList(1, 5);
    }

    @Override
    public RecipeBookType getRecipeBookType() {
        return RecipeBookType.CRAFTING;
    }

    @Override
    protected Player owner() {
        return this.owner;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int offhand = this.slots.size() - 1;
        int hotbar = offhand - 9;
        int inventory = hotbar - 27;
        int armorStart = inventory - 4;

        if (index < inventory || index == offhand) {
            if (!this.moveItemStackTo(stack, inventory, offhand, index == 0)) {
                return ItemStack.EMPTY;
            }
            if (index == 0) {
                slot.onQuickCraft(stack, original);
            }
        } else {
            EquipmentSlot equipment = player.getEquipmentSlotForItem(stack);
            boolean moved = false;
            if (equipment.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
                int target = inventory - 1 - equipment.getIndex();
                moved = this.moveItemStackTo(stack, target, target + 1, false);
            }
            if (!moved && armorStart > 5) {
                // Slot.mayPlace selects the first available valid accessory slot.
                moved = this.moveItemStackTo(stack, 5, armorStart, false);
            }
            if (!moved && equipment == EquipmentSlot.OFFHAND) {
                moved = this.moveItemStackTo(stack, offhand, offhand + 1, false);
            }
            if (!moved && !this.moveItemStackTo(stack, index < hotbar ? hotbar : inventory, index < hotbar ? offhand : hotbar, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY, original);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        if (index == 0) {
            player.drop(stack, false);
        }
        return original;
    }
}
