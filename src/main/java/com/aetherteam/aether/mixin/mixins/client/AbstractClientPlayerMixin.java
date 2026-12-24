package com.aetherteam.aether.mixin.mixins.client;

import com.aetherteam.aether.mixin.AetherMixinHooks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AbstractClientPlayer.class)
public class AbstractClientPlayerMixin {
    @Unique
    private static final FileToIdConverter aether$capeTextures = new FileToIdConverter("textures", ".png");

    /**
     * Sets the cape texture to use when a cape accessory is equipped and visible. This is also used by Elytra.
     *
     * @param original The original {@link PlayerSkin} data.
     * @return {@link PlayerSkin} data with the texture of a cape if equipped and visible, otherwise uses the original cape texture.
     */
    @WrapMethod(method = "getSkin()Lnet/minecraft/world/entity/player/PlayerSkin;")
    private PlayerSkin getSkin(Operation<PlayerSkin> original) {
        AbstractClientPlayer abstractClientPlayer = (AbstractClientPlayer) (Object) this;
        PlayerSkin skin = original.call();
        ItemStack stack = AetherMixinHooks.isCapeVisible(abstractClientPlayer);
        if (!stack.isEmpty()) {
            Identifier texture = AetherMixinHooks.getCapeTexture(stack);
            if (texture != null) {
                // CapeItem and the armor stand renderer share a file path. PlayerSkin also needs its asset ID.
                var renderedTexture = new ClientAsset.ResourceTexture(aether$capeTextures.fileToId(texture), texture);
                return new PlayerSkin(skin.body(), renderedTexture, renderedTexture, skin.model(), skin.secure());
            }
        }
        return skin;
    }
}
