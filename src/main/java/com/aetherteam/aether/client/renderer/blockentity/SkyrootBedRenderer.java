package com.aetherteam.aether.client.renderer.blockentity;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.blockentity.SkyrootBedBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BedRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BedRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.phys.Vec3;

public class SkyrootBedRenderer implements BlockEntityRenderer<SkyrootBedBlockEntity, BedRenderState> {
    private static final SpriteId SKYROOT = Sheets.BED_MAPPER.apply(Identifier.fromNamespaceAndPath(Aether.MODID, "skyroot"));
    private final BedRenderer renderer;

    public SkyrootBedRenderer(BlockEntityRendererProvider.Context context) {
        this.renderer = new BedRenderer(context);
    }

    @Override
    public BedRenderState createRenderState() {
        return this.renderer.createRenderState();
    }

    @Override
    public void extractRenderState(SkyrootBedBlockEntity blockEntity, BedRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTick, cameraPos, crumblingOverlay);
        state.facing = blockEntity.getBlockState().getValue(BedBlock.FACING);
        state.part = blockEntity.getBlockState().getValue(BedBlock.PART);
    }

    @Override
    public void submit(BedRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraRenderState) {
        poseStack.pushPose();
        poseStack.mulPose(BedRenderer.modelTransform(state.facing));
        this.renderer.submitPiece(state.part, SKYROOT, poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.breakProgress, 0);
        poseStack.popPose();
    }
}
