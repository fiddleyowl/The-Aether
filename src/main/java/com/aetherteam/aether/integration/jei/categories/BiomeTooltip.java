package com.aetherteam.aether.integration.jei.categories;

import com.mojang.datafixers.util.Either;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

public interface BiomeTooltip {
    default void populateBiomeInformation(Either<ResourceKey<Biome>, TagKey<Biome>> biome, ITooltipBuilder tooltip, boolean banned) {
        tooltip.add(Component.translatable(banned ? "gui.aether.jei.biome.ban.tooltip" : "gui.aether.jei.biome.tooltip")
                .withStyle(ChatFormatting.GRAY));
        biome.ifLeft(key -> tooltip.add(Component.literal(key.identifier().toString()).withStyle(ChatFormatting.DARK_GRAY)));
        biome.ifRight(tag -> {
            tooltip.add(Component.literal("#" + tag.location()).withStyle(ChatFormatting.DARK_GRAY));
            var level = Minecraft.getInstance().level;
            if (level != null) {
                level.registryAccess().lookupOrThrow(Registries.BIOME).getTagOrEmpty(tag).forEach(holder ->
                        holder.unwrapKey().ifPresent(key ->
                                tooltip.add(Component.literal(key.identifier().toString()).withStyle(ChatFormatting.DARK_GRAY))));
            }
        });
    }
}
