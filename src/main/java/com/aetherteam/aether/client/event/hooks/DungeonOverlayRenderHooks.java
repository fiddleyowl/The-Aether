package com.aetherteam.aether.client.event.hooks;

import com.aetherteam.aether.Aether;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.Set;

final class DungeonOverlayRenderHooks {
    private DungeonOverlayRenderHooks() {
    }

    static void renderOverlays(Set<BlockPos> positions, PoseStack poseStack, RenderBuffers renderBuffers, CameraRenderState camera, int type) {
        TextureAtlasSprite sprite = spriteForId(type);
        if (sprite == null) return;
        var buffers = renderBuffers.bufferSource();
        VertexConsumer builder = buffers.getBuffer(RenderTypes.cutoutMovingBlock());
        for (BlockPos pos : positions) {
            if (!camera.cullFrustum.isVisible(new AABB(pos))) continue;
            float x = (float) (pos.getX() - camera.pos.x());
            float y = (float) (pos.getY() - camera.pos.y());
            float z = (float) (pos.getZ() - camera.pos.z());
            drawSurfaces(builder, poseStack.last(), sprite,
                    x - 0.001F, z - 0.001F, x + 1.001F, z + 1.001F, y - 0.001F, y + 1.001F);
        }
        buffers.endBatch(RenderTypes.cutoutMovingBlock());
    }

    private static void drawSurfaces(VertexConsumer builder, PoseStack.Pose pose, TextureAtlasSprite sprite,
                                     float startX, float startZ, float endX, float endZ, float botY, float topY) {
        float minU = sprite.getU1();
        float maxU = sprite.getU0();
        float minV = sprite.getV1();
        float maxV = sprite.getV0();

        if (botY > 0.0F) {
            buildVertex(builder, pose, startX, botY, startZ, minU, minV, 0, -1, 0);
            buildVertex(builder, pose, endX, botY, startZ, maxU, minV, 0, -1, 0);
            buildVertex(builder, pose, endX, botY, endZ, maxU, maxV, 0, -1, 0);
            buildVertex(builder, pose, startX, botY, endZ, minU, maxV, 0, -1, 0);
        }

        if (topY < 0.0F) {
            buildVertex(builder, pose, endX, topY, startZ, minU, minV, 0, 1, 0);
            buildVertex(builder, pose, startX, topY, startZ, maxU, minV, 0, 1, 0);
            buildVertex(builder, pose, startX, topY, endZ, maxU, maxV, 0, 1, 0);
            buildVertex(builder, pose, endX, topY, endZ, minU, maxV, 0, 1, 0);
        }

        if (startZ > 0.0F) {
            buildVertex(builder, pose, startX, botY, startZ, minU, minV, 0, 0, -1);
            buildVertex(builder, pose, startX, topY, startZ, minU, maxV, 0, 0, -1);
            buildVertex(builder, pose, endX, topY, startZ, maxU, maxV, 0, 0, -1);
            buildVertex(builder, pose, endX, botY, startZ, maxU, minV, 0, 0, -1);
        }

        if (endZ < 0.0F) {
            buildVertex(builder, pose, endX, botY, endZ, minU, minV, 0, 0, 1);
            buildVertex(builder, pose, endX, topY, endZ, minU, maxV, 0, 0, 1);
            buildVertex(builder, pose, startX, topY, endZ, maxU, maxV, 0, 0, 1);
            buildVertex(builder, pose, startX, botY, endZ, maxU, minV, 0, 0, 1);
        }

        if (startX > 0.0F) {
            buildVertex(builder, pose, startX, botY, endZ, minU, minV, -1, 0, 0);
            buildVertex(builder, pose, startX, topY, endZ, minU, maxV, -1, 0, 0);
            buildVertex(builder, pose, startX, topY, startZ, maxU, maxV, -1, 0, 0);
            buildVertex(builder, pose, startX, botY, startZ, maxU, minV, -1, 0, 0);
        }

        if (endX < 0.0F) {
            buildVertex(builder, pose, endX, botY, startZ, minU, minV, 1, 0, 0);
            buildVertex(builder, pose, endX, topY, startZ, minU, maxV, 1, 0, 0);
            buildVertex(builder, pose, endX, topY, endZ, maxU, maxV, 1, 0, 0);
            buildVertex(builder, pose, endX, botY, endZ, maxU, minV, 1, 0, 0);
        }
    }

    private static void buildVertex(VertexConsumer builder, PoseStack.Pose pose, float x, float y, float z, float u, float v, float normalX, float normalY, float normalZ) {
        builder.addVertex(pose, x, y, z).setColor(0xFF, 0xFF, 0xFF, 0xAA).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, normalX, normalY, normalZ);
    }

    @Nullable
    private static TextureAtlasSprite spriteForId(int id) {
        TextureAtlas blockAtlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        return switch (id) {
            case 0 -> blockAtlas.getSprite(Identifier.fromNamespaceAndPath(Aether.MODID, "block/dungeon/lock"));
            case 1 -> blockAtlas.getSprite(Identifier.fromNamespaceAndPath(Aether.MODID, "block/dungeon/exclamation"));
            case 2 -> blockAtlas.getSprite(Identifier.fromNamespaceAndPath(Aether.MODID, "block/dungeon/door"));
            case 3 -> blockAtlas.getSprite(Identifier.fromNamespaceAndPath(Aether.MODID, "block/dungeon/treasure"));
            default -> null;
        };
    }
}
