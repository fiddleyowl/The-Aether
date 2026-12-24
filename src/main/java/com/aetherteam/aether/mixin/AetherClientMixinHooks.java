package com.aetherteam.aether.mixin;

import com.aetherteam.aether.item.accessories.gloves.GlovesItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.AtlasIds;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

public final class AetherClientMixinHooks {
    private AetherClientMixinHooks() {
    }

    public static TextureAtlasSprite getHumanoidArmorTrimSprite(ItemStack stack, GlovesItem glovesItem) {
        ArmorTrim trim = stack.get(DataComponents.TRIM);
        if (trim == null) {
            return null;
        }
        return Minecraft.getInstance()
            .getAtlasManager()
            .getAtlasOrThrow(AtlasIds.ARMOR_TRIMS)
            .getSprite(trim.layerAssetId(EquipmentClientInfo.LayerType.HUMANOID.trimAssetPrefix(), glovesItem.getMaterial().assetId()));
    }

    public static RenderType getArmorTrimRenderType(ItemStack stack) {
        ArmorTrim trim = stack.get(DataComponents.TRIM);
        return trim != null ? Sheets.armorTrimsSheet(trim.pattern().value().decal()) : null;
    }
}
