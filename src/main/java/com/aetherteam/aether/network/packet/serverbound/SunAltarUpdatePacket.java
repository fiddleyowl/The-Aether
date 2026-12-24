package com.aetherteam.aether.network.packet.serverbound;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.AetherConfig;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.attachment.AetherTimeAttachment;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.command.SunAltarWhitelist;
import com.aetherteam.aether.data.resources.registries.AetherDimensions;
import com.aetherteam.aether.util.LevelTimeUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import com.aetherteam.aether.network.AetherPayloadContext;

/**
 * Updates the time on the server, then updates that time for all players in the Aether.
 */
public record SunAltarUpdatePacket(long dayTime, int timeScale) implements CustomPacketPayload {
    public static final Type<SunAltarUpdatePacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Aether.MODID, "update_sun_altar"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SunAltarUpdatePacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG,
        SunAltarUpdatePacket::dayTime,
        ByteBufCodecs.INT,
        SunAltarUpdatePacket::timeScale,
        SunAltarUpdatePacket::new);

    @Override
    public Type<SunAltarUpdatePacket> type() {
        return TYPE;
    }

    public static void execute(SunAltarUpdatePacket payload, AetherPayloadContext context) {
        Player player = context.player();
        if (!(player.level() instanceof ServerLevel level) || player.isSpectator() || !player.isAlive()) {
            return;
        }
        int scale = AetherTimeAttachment.getTicksPerDay();
        if (payload.timeScale() != scale || payload.dayTime() < 0 || payload.dayTime() > scale) {
            return;
        }
        if (AetherConfig.SERVER.sun_altar_whitelist.get() && !player.permissions().hasPermission(Permissions.COMMANDS_OWNER)
                && !SunAltarWhitelist.INSTANCE.isWhiteListed(new NameAndId(player.getGameProfile()))) {
            return;
        }
        boolean syncedDimension = AetherConfig.SERVER.sync_aether_time.get()
                && (level.dimension() == Level.OVERWORLD || level.dimension() == AetherDimensions.AETHER_LEVEL);
        if (!syncedDimension && !AetherConfig.SERVER.sun_altar_dimensions.get().contains(level.dimension().identifier().toString())) {
            return;
        }
        var data = level.getExistingDataOrNull(AetherDataAttachments.AETHER_TIME);
        if (data != null && data.isEternalDay()) {
            return;
        }
        // The Sun Altar is a screen without a menu. Recheck the interaction on the server.
        if (!(player.pick(player.blockInteractionRange() + 1.0, 1.0F, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !level.getBlockState(hit.getBlockPos()).is(AetherBlocks.SUN_ALTAR.get())) {
            return;
        }
        long now = LevelTimeUtil.getTime(level);
        LevelTimeUtil.setTime(level, now - Math.floorMod(now, scale) + payload.dayTime());
    }
}
