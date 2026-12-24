package com.aetherteam.aether.item.accessories.miscellaneous;

import com.aetherteam.aether.item.accessories.AccessoryItem;
import com.aetherteam.aether.item.accessories.abilities.SlowFallAccessory;
import com.aetherteam.aether.accessories.api.events.extra.AllowWalkingOnSnow;
import com.aetherteam.aether.accessories.api.slot.SlotReference;
import net.minecraft.util.TriState;
import net.minecraft.world.item.ItemStack;

public class GoldenFeatherItem extends AccessoryItem implements SlowFallAccessory, AllowWalkingOnSnow {
    public GoldenFeatherItem(Properties properties) {
        super(properties);
    }

    @Override
    public void tick(ItemStack stack, SlotReference reference) {
        this.handleSlowFall(reference.entity());
    }

    @Override
    public TriState allowWalkingOnSnow(ItemStack stack, SlotReference reference) {
        return TriState.TRUE;
    }
}
