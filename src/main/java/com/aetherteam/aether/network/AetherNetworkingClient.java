package com.aetherteam.aether.network;

import com.aetherteam.aether.client.gui.screen.ValkyrieQueenDialogueScreen;
import com.aetherteam.aether.entity.monster.dungeon.boss.ValkyrieQueen;
import net.minecraft.client.Minecraft;
import com.aetherteam.aether.network.packet.AetherPlayerSyncPacket;
import com.aetherteam.aether.network.packet.AetherTimeSyncPacket;
import com.aetherteam.aether.network.packet.PhoenixArrowSyncPacket;
import com.aetherteam.aether.network.packet.clientbound.AetherTravelPacket;
import com.aetherteam.aether.network.packet.clientbound.AccessorySyncPacket;
import com.aetherteam.aether.network.packet.clientbound.BossInfoPacket;
import com.aetherteam.aether.network.packet.clientbound.ClientDeveloperGlowPacket;
import com.aetherteam.aether.network.packet.clientbound.ClientGrabItemPacket;
import com.aetherteam.aether.network.packet.clientbound.ClientHaloPacket;
import com.aetherteam.aether.network.packet.clientbound.ClientMoaSkinPacket;
import com.aetherteam.aether.network.packet.clientbound.CloudMinionPacket;
import com.aetherteam.aether.network.packet.clientbound.HealthResetPacket;
import com.aetherteam.aether.network.packet.clientbound.LeavingAetherPacket;
import com.aetherteam.aether.network.packet.clientbound.MoaInteractPacket;
import com.aetherteam.aether.network.packet.clientbound.OpenSunAltarPacket;
import com.aetherteam.aether.network.packet.clientbound.PortalInteractPacket;
import com.aetherteam.aether.network.packet.clientbound.PortalTravelSoundPacket;
import com.aetherteam.aether.network.packet.clientbound.QueenDialoguePacket;
import com.aetherteam.aether.network.packet.clientbound.RegisterMoaSkinsPacket;
import com.aetherteam.aether.network.packet.clientbound.RemountAerbunnyPacket;
import com.aetherteam.aether.network.packet.clientbound.SetInvisibilityPacket;
import com.aetherteam.aether.network.packet.clientbound.ToolDebuffPacket;
import com.aetherteam.aether.network.packet.clientbound.ZephyrSnowballHitPacket;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

import java.util.function.BiConsumer;

public final class AetherNetworkingClient {
    private AetherNetworkingClient() {
    }

    static void sendToServer(CustomPacketPayload payload) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && connection.isAcceptingMessages() && connection.hasChannel(payload)) {
            connection.send(payload);
        }
    }

    private static <T extends CustomPacketPayload> IPayloadHandler<T> handler(BiConsumer<T, AetherPayloadContext> action) {
        return (payload, context) -> {
            // Queued work from a previous connection must not affect the next world.
            var minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.getConnection() == context.listener() && context.listener().isAcceptingMessages()) {
                action.accept(payload, AetherPayloadContext.of(minecraft.player));
            }
        };
    }

    public static void openQueenDialogue(ValkyrieQueen queen) {
        Minecraft.getInstance().setScreen(new ValkyrieQueenDialogueScreen(queen));
    }

    public static void registerClient(RegisterClientPayloadHandlersEvent event) {
        event.register(AetherTravelPacket.TYPE, handler(AetherTravelPacket::execute));
        event.register(AccessorySyncPacket.TYPE, handler(AccessorySyncPacket::execute));
        event.register(BossInfoPacket.Display.TYPE, handler(BossInfoPacket.Display::execute));
        event.register(BossInfoPacket.Remove.TYPE, handler(BossInfoPacket.Remove::execute));
        event.register(ClientDeveloperGlowPacket.Apply.TYPE, handler(ClientDeveloperGlowPacket.Apply::execute));
        event.register(ClientDeveloperGlowPacket.Remove.TYPE, handler(ClientDeveloperGlowPacket.Remove::execute));
        event.register(ClientDeveloperGlowPacket.Sync.TYPE, handler(ClientDeveloperGlowPacket.Sync::execute));
        event.register(ClientGrabItemPacket.TYPE, handler(ClientGrabItemPacket::execute));
        event.register(ClientHaloPacket.Apply.TYPE, handler(ClientHaloPacket.Apply::execute));
        event.register(ClientHaloPacket.Remove.TYPE, handler(ClientHaloPacket.Remove::execute));
        event.register(ClientHaloPacket.Sync.TYPE, handler(ClientHaloPacket.Sync::execute));
        event.register(ClientMoaSkinPacket.Apply.TYPE, handler(ClientMoaSkinPacket.Apply::execute));
        event.register(ClientMoaSkinPacket.Remove.TYPE, handler(ClientMoaSkinPacket.Remove::execute));
        event.register(ClientMoaSkinPacket.Sync.TYPE, handler(ClientMoaSkinPacket.Sync::execute));
        event.register(CloudMinionPacket.TYPE, handler(CloudMinionPacket::execute));
        event.register(HealthResetPacket.TYPE, handler(HealthResetPacket::execute));
        event.register(LeavingAetherPacket.TYPE, handler(LeavingAetherPacket::execute));
        event.register(MoaInteractPacket.TYPE, handler(MoaInteractPacket::execute));
        event.register(OpenSunAltarPacket.TYPE, handler(OpenSunAltarPacket::execute));
        event.register(PortalInteractPacket.TYPE, handler(PortalInteractPacket::execute));
        event.register(PortalTravelSoundPacket.TYPE, handler(PortalTravelSoundPacket::execute));
        event.register(QueenDialoguePacket.TYPE, handler(QueenDialoguePacket::execute));
        event.register(RegisterMoaSkinsPacket.TYPE, handler(RegisterMoaSkinsPacket::execute));
        event.register(RemountAerbunnyPacket.TYPE, handler(RemountAerbunnyPacket::execute));
        event.register(SetInvisibilityPacket.TYPE, handler(SetInvisibilityPacket::execute));
        event.register(ToolDebuffPacket.TYPE, handler(ToolDebuffPacket::execute));
        event.register(ZephyrSnowballHitPacket.TYPE, handler(ZephyrSnowballHitPacket::execute));
        event.register(AetherPlayerSyncPacket.TYPE, handler(AetherPlayerSyncPacket::execute));
        event.register(AetherTimeSyncPacket.TYPE, handler(AetherTimeSyncPacket::execute));
        event.register(PhoenixArrowSyncPacket.TYPE, handler(PhoenixArrowSyncPacket::execute));
    }
}
