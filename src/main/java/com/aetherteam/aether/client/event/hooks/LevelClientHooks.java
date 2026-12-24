package com.aetherteam.aether.client.event.hooks;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.item.ItemStack;

public final class LevelClientHooks {
    private LevelClientHooks() {}

    public static void renderDungeonBlockOverlays(PoseStack poseStack, CameraRenderState camera, Minecraft minecraft) {
        var player = minecraft.player;
        ItemStack held = player != null && player.isCreative() ? player.getMainHandItem() : ItemStack.EMPTY;
        int type = DungeonOverlayStateHooks.idForItem(held);
        if (type == -1 || minecraft.level == null) {
            DungeonOverlayStateHooks.clear();
            return;
        }

        var positions = DungeonOverlayStateHooks.track(player.blockPosition(), minecraft.level, held);
        if (!positions.isEmpty()) {
            DungeonOverlayRenderHooks.renderOverlays(positions, poseStack, minecraft.renderBuffers(), camera, type);
        }
    }
}
