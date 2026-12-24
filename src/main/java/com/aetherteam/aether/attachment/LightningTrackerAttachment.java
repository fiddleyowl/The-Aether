package com.aetherteam.aether.attachment;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * Capability class used to track {@link LightningBolt}s created by entities and weapons.
 *
 * @see com.aetherteam.aether.event.hooks.AbilityHooks.WeaponHooks#lightningTracking(Entity, LightningBolt)
 */
public class LightningTrackerAttachment {
    private Optional<UUID> ownerId;

    public static final Codec<LightningTrackerAttachment> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.optionalFieldOf("owner_uuid").forGetter(o -> o.ownerId)
    ).apply(instance, LightningTrackerAttachment::new));

    protected LightningTrackerAttachment() {
        this(Optional.empty());
    }

    private LightningTrackerAttachment(Optional<UUID> ownerId) {
        this.ownerId = ownerId;
    }

    public void setOwner(@Nullable Entity owner) {
        this.ownerId = Optional.ofNullable(owner).map(Entity::getUUID);
    }

    @Nullable
    public Entity getOwner(Level level) {
        return this.ownerId.map(level::getEntity).orElse(null);
    }
}
