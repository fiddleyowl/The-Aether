package com.aetherteam.aether.internal.network.packet.serverbound;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.network.AetherPayloadContext;
import com.aetherteam.aether.perk.data.ServerPerkData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Compatibility packet kept for the Moa skin refresh button path.
 */
public record TriggerUpdateInfoPacket(int playerID) implements CustomPacketPayload {
    public static final Type<TriggerUpdateInfoPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Aether.MODID, "refresh_perks"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerUpdateInfoPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT,
            TriggerUpdateInfoPacket::playerID,
            TriggerUpdateInfoPacket::new
    );

    @Override
    public Type<TriggerUpdateInfoPacket> type() {
        return TYPE;
    }

    public static void execute(TriggerUpdateInfoPacket payload, AetherPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.getId() == payload.playerID()) {
            ServerPerkData.MOA_SKIN_INSTANCE.syncFromServer(player);
            ServerPerkData.HALO_INSTANCE.syncFromServer(player);
            ServerPerkData.DEVELOPER_GLOW_INSTANCE.syncFromServer(player);
        }
    }
}
