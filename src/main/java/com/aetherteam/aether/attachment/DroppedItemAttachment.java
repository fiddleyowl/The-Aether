package com.aetherteam.aether.attachment;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Capability class used to track {@link ItemEntity}s dropped by player death.
 *
 * @see com.aetherteam.aether.event.hooks.EntityHooks#trackDrops(LivingEntity, Collection)
 */
public class DroppedItemAttachment {
    private Optional<UUID> ownerId;

    public static final Codec<DroppedItemAttachment> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.optionalFieldOf("owner_uuid").forGetter(o -> o.ownerId)
    ).apply(instance, DroppedItemAttachment::new));

    protected DroppedItemAttachment() {
        this(Optional.empty());
    }

    private DroppedItemAttachment(Optional<UUID> ownerId) {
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
