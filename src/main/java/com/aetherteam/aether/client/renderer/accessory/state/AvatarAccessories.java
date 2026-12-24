package com.aetherteam.aether.client.renderer.accessory.state;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.internal.ConstantsUtil;
import com.aetherteam.aether.item.EquipmentUtil;
import com.aetherteam.aether.item.accessories.gloves.GlovesItem;
import com.aetherteam.aether.item.accessories.miscellaneous.ShieldOfRepulsionItem;
import com.aetherteam.aether.item.accessories.pendant.PendantItem;
import com.aetherteam.aether.mixin.AetherMixinHooks;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;

/** Capture worn items and movement while the avatar is available, before deferred rendering. */
public final class AvatarAccessories extends AvatarRenderStateModifier {
    public static final ContextKey<ItemStack> GLOVES = key("gloves");
    public static final ContextKey<ItemStack> PENDANT = key("pendant");
    public static final ContextKey<ItemStack> SHIELD = key("shield");
    public static final ContextKey<ItemStack> ELYTRA = key("elytra");
    public static final ContextKey<Boolean> SHIELD_ACTIVE = key("shield_active");
    public static final ContextKey<WingPose> WINGS = key("wing_pose");

    private static <T> ContextKey<T> key(String id) {
        return new ContextKey<>(Identifier.fromNamespaceAndPath(Aether.MODID, id));
    }

    @Override
    public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
        if (!(avatar instanceof Player player)) {
            return;
        }
        var data = player.getData(AetherDataAttachments.AETHER_PLAYER);
        if (data.isWearingInvisibilityCloak()) {
            state.isInvisibleToPlayer = true;
        }
        capture(state, GLOVES, AetherMixinHooks.getVisibleAccessory(player, GlovesItem.getStaticIdentifier(), 0));
        capture(state, PENDANT, AetherMixinHooks.getVisibleAccessory(player, PendantItem.getStaticIdentifier(), 0));
        capture(state, ELYTRA, AetherMixinHooks.getVisibleWingsAccessory(player));
        ItemStack shield = AetherMixinHooks.getVisibleAccessory(player, ShieldOfRepulsionItem.getStaticIdentifier(), 0);
        if (!shield.isEmpty()) {
            capture(state, SHIELD, shield);
            state.setRenderData(SHIELD_ACTIVE, isShieldActive(player));
        }
        if (EquipmentUtil.hasFullValkyrieSet(player)) {
            boolean grounded = player.onGround() || player.isInLiquid();
            float phase = Mth.lerp(state.partialTick, data.getWingRotationO(), data.getWingRotation());
            boolean flying = !grounded && player.getVehicle() != null && !player.getVehicle().onGround();
            state.setRenderData(WINGS, new WingPose(phase * (flying ? 1.5F : 0.3F), grounded));
        }
    }

    private static void capture(AvatarRenderState state, ContextKey<ItemStack> key, ItemStack stack) {
        if (!stack.isEmpty()) {
            state.setRenderData(key, stack.copy());
        }
    }

    public static boolean isShieldActive(Player player) {
        var motion = player.getDeltaMovement();
        return !player.getData(AetherDataAttachments.AETHER_PLAYER).isMoving()
                || (motion.x() == 0.0 && (motion.y() == ConstantsUtil.DEFAULT_DELTA_MOVEMENT_Y || motion.y() == 0.0) && motion.z() == 0.0);
    }

    public record WingPose(float phase, boolean grounded) {}
}
