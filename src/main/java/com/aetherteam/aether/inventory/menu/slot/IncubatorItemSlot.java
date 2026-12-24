package com.aetherteam.aether.inventory.menu.slot;

import com.aetherteam.aether.blockentity.IncubatorBlockEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class IncubatorItemSlot extends Slot {
    private final Player player;

    public IncubatorItemSlot(Container container, int slot, int x, int y, Player player) {
        super(container, slot, x, y);
        this.player = player;
    }

    /**
     * Stores the player who deposits an item to this slot to a value within the Incubator.
     *
     * @param stack The {@link ItemStack} being put in the slot.
     */
    @Override
    public void set(ItemStack stack) {
        boolean changedEgg = !stack.isEmpty() && !ItemStack.isSameItemSameComponents(this.getItem(), stack);
        super.set(stack);
        if (changedEgg && this.player instanceof ServerPlayer serverPlayer && this.container instanceof IncubatorBlockEntity incubator) {
            incubator.setPlayer(serverPlayer);
        }
    }
}
