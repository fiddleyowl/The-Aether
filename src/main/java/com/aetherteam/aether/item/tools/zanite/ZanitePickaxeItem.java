package com.aetherteam.aether.item.tools.zanite;

import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.item.combat.AetherItemTiers;
import com.aetherteam.aether.item.tools.abilities.ZaniteTool;
import net.minecraft.world.item.Item;
import com.aetherteam.aether.item.base.PickaxeItem;

/**
 * Zanite mining speed boost behavior is called by {@link com.aetherteam.aether.event.listeners.abilities.ToolAbilityListener#modifyBreakSpeed(PlayerEvent.BreakSpeed)}.
 */
public class ZanitePickaxeItem extends PickaxeItem implements ZaniteTool {
    public ZanitePickaxeItem() {
        super(AetherItemTiers.ZANITE, PickaxeItem.createAttributes(AetherItemTiers.ZANITE, 1.0F, -2.8F), AetherItems.properties());
    }
}
