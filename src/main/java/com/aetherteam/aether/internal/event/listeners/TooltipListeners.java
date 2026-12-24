package com.aetherteam.aether.internal.event.listeners;

import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TooltipListeners {
    private static final String NITROGEN_MOD_ID = "nitrogen_internals";

    public static final Map<Holder.Reference<Item>, TooltipPredicate> PREDICATES = new HashMap<>();

    public static void onTooltipCreationLowPriority(ItemTooltipEvent event) {
        addAbilityTooltips(event.getEntity(), event.getItemStack(), event.getToolTip(), event.getContext());
    }

    public static void addAbilityTooltips(Player player, ItemStack stack, List<Component> components, Item.TooltipContext context) {
        for (int i = 1; i <= 5; i++) {
            String key = stack.getItem().getDescriptionId() + "." + NITROGEN_MOD_ID + ".ability.tooltip." + i;
            if (I18n.exists(key)) {
                Component component = Component.translatable(key);
                TooltipPredicate predicate = PREDICATES.get(stack.getItem().builtInRegistryHolder());
                if (predicate != null) {
                    component = predicate.override(player, stack, components, context, component);
                }
                components.add(Math.min(i, components.size()), component);
            }
        }
    }

    @FunctionalInterface
    public interface TooltipPredicate {
        Component override(Player player, ItemStack stack, List<Component> components, Item.TooltipContext context, Component component);
    }
}
