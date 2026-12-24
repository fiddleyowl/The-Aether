package com.aetherteam.aether.attachment;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.accessories.api.AccessoriesCapability;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class AetherDataAttachments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Aether.MODID);

    public static final Supplier<AttachmentType<AetherPlayerAttachment>> AETHER_PLAYER = ATTACHMENTS.register("aether_player",
            () -> AttachmentType.builder(AetherPlayerAttachment::new).serialize(AetherPlayerAttachment.CODEC.fieldOf("data")).copyOnDeath().build());
    public static final Supplier<AttachmentType<MobAccessoryAttachment>> MOB_ACCESSORY = ATTACHMENTS.register("mob_accessory",
            () -> AttachmentType.builder(MobAccessoryAttachment::new).serialize(MobAccessoryAttachment.CODEC.fieldOf("data")).copyOnDeath().build());
    // Keep the live slot containers on their owner, separate from the serialized copy.
    public static final Supplier<AttachmentType<AccessoriesCapability>> ACCESSORY_RUNTIME = ATTACHMENTS.register("accessory_runtime",
            () -> AttachmentType.builder(holder -> new AccessoriesCapability((LivingEntity) holder)).build());
    public static final Supplier<AttachmentType<AccessoryInventoryAttachment>> ACCESSORY_INVENTORY = ATTACHMENTS.register("accessory_inventory",
            () -> AttachmentType.builder(AccessoryInventoryAttachment::new).serialize(AccessoryInventoryAttachment.CODEC.fieldOf("data"), AccessoryInventoryAttachment::hasContents).copyOnDeath().build());
    public static final Supplier<AttachmentType<PhoenixArrowAttachment>> PHOENIX_ARROW = ATTACHMENTS.register("phoenix_arrow",
            () -> AttachmentType.builder(PhoenixArrowAttachment::new).serialize(PhoenixArrowAttachment.CODEC.fieldOf("data")).build());
    public static final Supplier<AttachmentType<LightningTrackerAttachment>> LIGHTNING_TRACKER = ATTACHMENTS.register("lightning_tracker",
            () -> AttachmentType.builder(LightningTrackerAttachment::new).serialize(LightningTrackerAttachment.CODEC.fieldOf("data")).build());
    public static final Supplier<AttachmentType<DroppedItemAttachment>> DROPPED_ITEM = ATTACHMENTS.register("dropped_item",
            () -> AttachmentType.builder(DroppedItemAttachment::new).serialize(DroppedItemAttachment.CODEC.fieldOf("data")).build());
    public static final Supplier<AttachmentType<AetherTimeAttachment>> AETHER_TIME = ATTACHMENTS.register("aether_time",
            () -> AttachmentType.builder(AetherTimeAttachment::new).serialize(AetherTimeAttachment.CODEC.fieldOf("data")).build());

    private AetherDataAttachments() {
    }

    public static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
    }
}
