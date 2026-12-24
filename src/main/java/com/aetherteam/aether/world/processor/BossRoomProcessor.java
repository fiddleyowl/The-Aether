package com.aetherteam.aether.world.processor;

import com.aetherteam.aether.internal.entity.BossMob;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;

/** Bind each boss to its rotated room before the template entity is loaded. */
public class BossRoomProcessor extends StructureProcessor {
    public static final BossRoomProcessor INSTANCE = new BossRoomProcessor();

    public static final MapCodec<BossRoomProcessor> CODEC = MapCodec.unit(BossRoomProcessor.INSTANCE);

    @Override
    public StructureTemplate.StructureEntityInfo processEntity(LevelReader level, BlockPos origin,
            StructureTemplate.StructureEntityInfo raw, StructureTemplate.StructureEntityInfo entity,
            StructurePlaceSettings settings, StructureTemplate template) {
        // The input tag is shared with the cached template, including during parallel chunk generation.
        CompoundTag tag = entity.nbt.copy();
        // The original gold template stores 50 HP. Use the registered max health for a
        // freshly generated Sun Spirit, without touching saved entities or ongoing fights.
        if ("aether:sun_spirit".equals(tag.getStringOr("id", ""))) tag.remove("Health");
        CompoundTag data = tag.getCompoundOrEmpty("BossData");
        BossMob.writeRoom(data, entity.pos, AABB.of(template.getBoundingBox(settings, origin)));
        tag.put("BossData", data);
        return new StructureTemplate.StructureEntityInfo(entity.pos, entity.blockPos, tag);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return AetherStructureProcessors.BOSS_ROOM.get();
    }
}
