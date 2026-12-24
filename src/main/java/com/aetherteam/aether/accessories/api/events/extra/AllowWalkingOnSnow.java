package com.aetherteam.aether.accessories.api.events.extra;

import com.aetherteam.aether.accessories.api.slot.SlotReference;
import net.minecraft.util.TriState;
import net.minecraft.world.item.ItemStack;

public interface AllowWalkingOnSnow {
    TriState allowWalkingOnSnow(ItemStack stack, SlotReference reference);
}
