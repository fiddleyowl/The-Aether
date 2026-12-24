package com.aetherteam.aether.client.renderer;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.api.registers.MoaType;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.mojang.blaze3d.platform.Window;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class AetherOverlays {
    private static final Identifier OVERLAY_ELEMENT_ID = Identifier.fromNamespaceAndPath(Aether.MODID, "overlay");

    public static void registerOverlays(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, OVERLAY_ELEMENT_ID, (guiGraphics, partialTicks) -> {
            Minecraft minecraft = Minecraft.getInstance();
            Window window = minecraft.getWindow();
            LocalPlayer player = minecraft.player;
            if (player != null) {
                AetherOverlayVignetteHooks.renderAetherPortalOverlay(guiGraphics, minecraft, player.getData(AetherDataAttachments.AETHER_PLAYER), partialTicks);
                AetherOverlayVignetteHooks.renderInebriationOverlay(guiGraphics, minecraft, window, player);
                AetherOverlayVignetteHooks.renderRemedyOverlay(guiGraphics, minecraft, window, player);
                AetherOverlayVignetteHooks.renderRepulsionOverlay(guiGraphics, minecraft, window, player);
            }
        });

        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, Identifier.fromNamespaceAndPath(Aether.MODID, "status"), (guiGraphics, partialTicks) -> {
            Minecraft minecraft = Minecraft.getInstance();
            LocalPlayer player = minecraft.player;
            Window window = minecraft.getWindow();
            if (player != null && minecraft.gameMode != null && !minecraft.options.hideGui) {
                AetherOverlayStatusHudHooks.renderHammerCooldownOverlay(guiGraphics, minecraft, window, player);
                AetherOverlayStatusHudHooks.renderMoaJumps(guiGraphics, window, player);
                AetherOverlayLifeShardHooks.renderSilverLifeShardHearts(guiGraphics, minecraft, window, minecraft.gui, player);
            }
        });
    }

    /**
     * @param type The {@link MoaType} being rendered.
     * @return The {@link Identifier} of the texture that should be rendered on top of the screen.
     * Uses the default Aether jumps texture as a fallback if no other texture has been specified inside the {@link MoaType}
     */
    public static Identifier getDefaultJumpsTexture(@Nullable MoaType type) {
        return AetherOverlayStatusHudHooks.getDefaultJumpsTexture(type);
    }
}
