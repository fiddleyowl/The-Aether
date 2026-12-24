package com.aetherteam.aether.client.renderer.accessory.layer;

import com.aetherteam.aether.client.renderer.accessory.state.AvatarAccessories;
import com.aetherteam.aether.item.accessories.miscellaneous.ShieldOfRepulsionItem;
import com.aetherteam.aether.mixin.mixins.client.accessor.PlayerModelAccessor;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public class PlayerShieldOfRepulsionLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private final PlayerModel shieldModel;
    private final PlayerModel shieldSlimModel;

    public PlayerShieldOfRepulsionLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer, PlayerModel shieldModel, PlayerModel shieldSlimModel) {
        super(renderer);
        this.shieldModel = shieldModel;
        this.shieldSlimModel = shieldSlimModel;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, AvatarRenderState renderState, float netHeadYaw, float headPitch) {
        if (renderState.isInvisible) {
            return;
        }

        ItemStack stack = renderState.getRenderDataOrDefault(AvatarAccessories.SHIELD, ItemStack.EMPTY);
        if (!(stack.getItem() instanceof ShieldOfRepulsionItem shieldItem)) {
            return;
        }

        boolean slim = ((PlayerModelAccessor) this.getParentModel()).aether$getSlim();
        PlayerModel model = slim ? this.shieldSlimModel : this.shieldModel;
        Identifier texture = renderState.getRenderDataOrDefault(AvatarAccessories.SHIELD_ACTIVE, false)
            ? (slim ? shieldItem.getShieldOfRepulsionSlimTexture() : shieldItem.getShieldOfRepulsionTexture())
            : (slim ? shieldItem.getShieldOfRepulsionSlimInactiveTexture() : shieldItem.getShieldOfRepulsionInactiveTexture());
        int overlay = LivingEntityRenderer.getOverlayCoords(renderState, 0.0F);

        collector.order(1).submitModel(model, renderState, poseStack, RenderTypes.entityTranslucent(texture), packedLight, overlay, -1, null, renderState.outlineColor, null);

        if (stack.hasFoil()) {
            collector.order(2).submitModel(model, renderState, poseStack, RenderTypes.entityGlint(), packedLight, overlay, -1, null, renderState.outlineColor, null);
        }
    }
}
