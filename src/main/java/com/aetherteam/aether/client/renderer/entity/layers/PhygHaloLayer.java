package com.aetherteam.aether.client.renderer.entity.layers;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.client.renderer.entity.model.HaloModel;
import com.aetherteam.aether.client.renderer.entity.state.PhygRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.animal.pig.PigModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public class PhygHaloLayer<M extends PigModel> extends RenderLayer<PhygRenderState, M> {
    private static final Identifier HALO_LOCATION = Identifier.fromNamespaceAndPath(Aether.MODID, "textures/models/perks/halo.png");
    private final HaloModel<PhygRenderState> phygHalo;

    public PhygHaloLayer(RenderLayerParent<PhygRenderState, M> entityRenderer, HaloModel<PhygRenderState> haloModel) {
        super(entityRenderer);
        this.phygHalo = haloModel;
    }

    /**
     * If the Phyg is named "KingPhygieBoo", a Halo is rendered on top of the Phyg's head.
     *
     * @param poseStack       The rendering {@link PoseStack}.
     * @param collector       The rendering {@link SubmitNodeCollector}.
     * @param packedLight     The {@link Integer} for the packed lighting for rendering.
     * @param renderState     The {@link PhygRenderState} for the entity.
     * @param netHeadYaw      The {@link Float} for the head yaw rotation.
     * @param headPitch       The {@link Float} for the head pitch rotation.
     */
    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, PhygRenderState renderState, float netHeadYaw, float headPitch) {
        if (renderState.nameTag != null && renderState.nameTag.getString().equals("KingPhygieBoo")) {
            collector.order(0).submitModel(this.phygHalo, renderState, poseStack, RenderTypes.eyes(HALO_LOCATION), packedLight, LivingEntityRenderer.getOverlayCoords(renderState, 0.0F), 0x3FFFFFFF, null, renderState.outlineColor, null);
        }
    }
}
