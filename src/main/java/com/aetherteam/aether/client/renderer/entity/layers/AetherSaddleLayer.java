package com.aetherteam.aether.client.renderer.entity.layers;

import com.aetherteam.aether.client.renderer.entity.state.WingEntityRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.Identifier;

/** Saddles use the mount's body mesh, independently of vanilla equipment assets. */
public final class AetherSaddleLayer<S extends WingEntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {
    private final EntityModel<? super S> model;
    private final Identifier texture;

    public AetherSaddleLayer(RenderLayerParent<S, M> renderer, EntityModel<? super S> model, Identifier texture) {
        super(renderer);
        this.model = model;
        this.texture = texture;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, S state, float yRot, float xRot) {
        if (state.saddle && !state.isInvisible && !state.isBaby) {
            renderColoredCutoutModel(this.model, this.texture, poseStack, collector, packedLight, state, -1, 0);
        }
    }
}
