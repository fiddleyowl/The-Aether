package com.aetherteam.aether.client.renderer.player.layer;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.client.renderer.accessory.state.AvatarAccessories;
import com.aetherteam.aether.client.renderer.entity.model.ValkyrieWingsModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

public class PlayerWingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier VALKYRIE_TEXTURE = Identifier.fromNamespaceAndPath(Aether.MODID, "textures/entity/mobs/valkyrie/valkyrie.png");

    private final ValkyrieWingsModel<AvatarRenderState> wingsModel;

    public PlayerWingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer, ValkyrieWingsModel<AvatarRenderState> wingsModel) {
        super(renderer);
        this.wingsModel = wingsModel;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, AvatarRenderState renderState, float netHeadYaw, float headPitch) {
        if (renderState.getRenderData(AvatarAccessories.WINGS) != null) {
            coloredCutoutModelCopyLayerRender(this.wingsModel, VALKYRIE_TEXTURE, poseStack, collector, packedLight, renderState, -1, 0);
        }
    }
}
