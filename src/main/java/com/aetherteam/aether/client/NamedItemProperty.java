package com.aetherteam.aether.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** The two name-based item models accept the same case-insensitive names as the original mod. */
record NamedItemProperty(String name) implements ConditionalItemModelProperty {
    static final MapCodec<NamedItemProperty> CODEC = Codec.STRING.fieldOf("name")
            .xmap(NamedItemProperty::new, NamedItemProperty::name);

    @Override
    public boolean get(ItemStack stack, ClientLevel level, LivingEntity owner, int seed, ItemDisplayContext context) {
        return name.equalsIgnoreCase(stack.getHoverName().getString());
    }

    @Override
    public MapCodec<NamedItemProperty> type() {
        return CODEC;
    }
}
