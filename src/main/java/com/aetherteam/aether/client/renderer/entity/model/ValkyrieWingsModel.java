package com.aetherteam.aether.client.renderer.entity.model;

import com.aetherteam.aether.client.renderer.accessory.state.AvatarAccessories;
import com.aetherteam.aether.client.renderer.entity.state.ValkyrieRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;

public class ValkyrieWingsModel<T extends HumanoidRenderState> extends EntityModel<T> {
    public final ModelPart rightWing;
    public final ModelPart leftWing;

    public ValkyrieWingsModel(ModelPart root) {
        super(root);
        this.rightWing = root.getChild("right_wing");
        this.leftWing = root.getChild("left_wing");
    }

    public static LayerDefinition createMainLayer(float offsetY, float offsetZ) {
        MeshDefinition meshDefinition = new MeshDefinition();
        PartDefinition partDefinition = meshDefinition.getRoot();
        partDefinition.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(24, 31).mirror().addBox(-19.0F, -4.5F, 0.0F, 19.0F, 8.0F, 1.0F), PartPose.offsetAndRotation(-0.5F, offsetY, offsetZ, 0.0F, 0.2F, 0.125F));
        partDefinition.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(24, 31).addBox(0.0F, -4.5F, 0.0F, 19.0F, 8.0F, 1.0F), PartPose.offsetAndRotation(0.5F, offsetY, offsetZ, 0.0F, -0.2F, -0.125F));
        return LayerDefinition.create(meshDefinition, 64, 32);
    }

    @Override
    public void setupAnim(T state) {
        super.setupAnim(state);
        float phase;
        float baseYaw;
        boolean grounded;
        if (state instanceof ValkyrieRenderState valkyrie) {
            grounded = valkyrie.onGround;
            phase = state.ageInTicks * (grounded ? 0.15F : 0.75F);
            baseYaw = 0.2F;
        } else {
            var pose = state.getRenderData(AvatarAccessories.WINGS);
            if (pose == null) {
                return;
            }
            phase = pose.phase();
            grounded = pose.grounded();
            baseYaw = 0.4F;
            if (state.isCrouching) {
                this.rightWing.xRot = this.leftWing.xRot = 0.45F;
                this.rightWing.y = this.leftWing.y = 3.33F;
                this.rightWing.z = this.leftWing.z = 3.388F;
            }
        }
        this.leftWing.yRot = Mth.sin(phase) / 6.0F - baseYaw;
        this.leftWing.zRot = Mth.cos(phase) / (grounded ? 8.0F : 3.0F) - 0.125F;
        this.rightWing.yRot = -this.leftWing.yRot;
        this.rightWing.zRot = -this.leftWing.zRot;
    }
}
