package com.aetherteam.aether.event;

import com.aetherteam.aether.AetherTags;
import com.aetherteam.aether.accessories.impl.AccessoryRuntime;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.command.AetherCommands;
import com.aetherteam.aether.event.hooks.AbilityHooks;
import com.aetherteam.aether.event.hooks.CapabilityHooks;
import com.aetherteam.aether.event.hooks.DimensionHooks;
import com.aetherteam.aether.event.hooks.EntityHooks;
import com.aetherteam.aether.event.hooks.PerkHooks;
import com.aetherteam.aether.event.hooks.RecipeHooks;
import com.aetherteam.aether.internal.attachment.INBTSynchable;
import com.aetherteam.aether.network.packet.clientbound.RegisterMoaSkinsPacket;
import com.aetherteam.aether.perk.types.MoaSkins;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.MobSplitEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.AlterGroundEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.aetherteam.aether.network.PacketDistributor;

public final class AetherEvents {
    private AetherEvents() {
    }

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((RegisterCommandsEvent event) -> AetherCommands.registerCommands(event.getDispatcher()));
        bus.addListener((ServerStoppedEvent event) -> AbilityHooks.ToolHooks.resetDebuffToolsState());
        bus.addListener(AetherEvents::onLogin);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            Player player = event.getEntity();
            CapabilityHooks.AetherPlayerHooks.logout(player);
            var runtime = player.getExistingDataOrNull(AetherDataAttachments.ACCESSORY_RUNTIME);
            if (runtime != null) {
                runtime.persistToAttachment();
            }
        });
        // Run after NeoForge has copied persistent attachments from the old player.
        bus.addListener(EventPriority.LOWEST, (PlayerEvent.Clone event) ->
                CapabilityHooks.AetherPlayerHooks.clone(event.getEntity(), event.isWasDeath()));
        bus.addListener((PlayerEvent.PlayerRespawnEvent event) -> {
            CapabilityHooks.AetherTimeHooks.respawn(event.getEntity());
            AccessoryRuntime.forceSync(event.getEntity());
        });
        bus.addListener(EventPriority.LOWEST, (EntityTravelToDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.level().dimension() != event.getDimension()) {
                DimensionHooks.dimensionTravel(player, event.getDimension());
                DimensionHooks.removePlayerAerbunny(player);
            }
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            Player player = event.getEntity();
            DimensionHooks.remountPlayerAerbunny(player);
            CapabilityHooks.AetherPlayerHooks.changeDimension(player);
            CapabilityHooks.AetherTimeHooks.changeDimension(player);
            AccessoryRuntime.forceSync(player);
        });
        bus.addListener((CanPlayerSleepEvent event) -> {
            if (DimensionHooks.isEternalDay(event.getEntity())) {
                event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
            }
        });
        bus.addListener((EntityJoinLevelEvent event) -> {
            if (!event.getLevel().isClientSide()) {
                EntityHooks.addGoals(event.getEntity());
            }
            CapabilityHooks.AetherPlayerHooks.joinLevel(event.getEntity());
        });
        bus.addListener((EntityLeaveLevelEvent event) -> AccessoryRuntime.clear(event.getEntity()));
        bus.addListener((LivingDropsEvent event) -> EntityHooks.trackDrops(event.getEntity(), event.getDrops()));
        // A Swet reports size 2 while carrying prey. It must never produce vanilla slime children.
        bus.addListener((MobSplitEvent event) -> {
            if (EntityHooks.preventSplit(event.getParent())) event.setCanceled(true);
        });
        bus.addListener((MobEffectEvent.Applicable event) -> {
            if (EntityHooks.preventInebriation(event.getEntity(), event.getEffectInstance())) {
                event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            }
        });
        bus.addListener((LevelEvent.Load event) -> DimensionHooks.initializeLevelData(event.getLevel()));
        bus.addListener((LevelTickEvent.Post event) -> {
            if (!event.getLevel().isClientSide()) {
                DimensionHooks.checkEternalDayConfig(event.getLevel());
                DimensionHooks.tickTime(event.getLevel());
            }
        });
        bus.addListener(AetherEvents::onStartTracking);
        bus.addListener((AlterGroundEvent event) -> {
            var provider = event.getStateProvider();
            event.setStateProvider((level, random, pos) -> {
                var replacement = provider.getState(level, random, pos);
                if (replacement == null || !replacement.is(Blocks.PODZOL)) return replacement;
                var ground = level.getBlockState(pos);
                return ground.is(AetherTags.Blocks.AETHER_DIRT) ? ground : replacement;
            });
        });
        bus.addListener(AetherEvents::onUseBlock);
        bus.addListener(AetherEvents::onNeighborNotify);
        bus.addListener(AetherEvents::onUseEntity);
        bus.addListener((FreezeEvent.FreezeFromBlock event) -> {
            if (RecipeHooks.preventBlockFreezing(event.getLevel(), event.getSourcePos(), event.getPos())) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.LOWEST, (PlacementConvertEvent event) -> RecipeHooks.banOrConvert(event.getLevel(), event.getPos()));
        bus.addListener(EventPriority.LOWEST, (PlacementBanEvent.SpawnParticles event) -> RecipeHooks.banOrConvert(event.getLevel(), event.getPos()));
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            EntityHooks.loadLegacyCuriosData(player);
            CapabilityHooks.AetherPlayerHooks.login(player);
            CapabilityHooks.AetherTimeHooks.login(player);
            PerkHooks.refreshPerks(player);
            AbilityHooks.ToolHooks.setDebuffToolsState(player);
            MoaSkins.registerMoaSkins(player.level());
            PacketDistributor.sendToPlayer(player, new RegisterMoaSkinsPacket());
            DimensionHooks.startInAether(player);
            AccessoryRuntime.forceSync(player);
        }
    }

    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer) {
            AccessoryRuntime.syncToPlayer(event.getTarget(), observer);
            var arrowData = event.getTarget().getExistingDataOrNull(AetherDataAttachments.PHOENIX_ARROW);
            if (arrowData != null) {
                arrowData.forceSync(event.getTarget().getId(), INBTSynchable.Direction.PLAYER, observer);
            }
            if (event.getTarget() instanceof Player other) {
                other.getData(AetherDataAttachments.AETHER_PLAYER).forceSync(other.getId(), INBTSynchable.Direction.PLAYER, observer);
            }
        }
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (player.isSpectator()) {
            return;
        }
        ItemStack inHand = event.getItemStack();
        InteractionHand other = event.getHand() == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        var level = event.getLevel();
        var pos = event.getPos();
        var face = event.getHitVec().getDirection();
        if (RecipeHooks.checkInteractionBanned(player, level, pos, face, inHand.isEmpty() ? player.getItemInHand(other) : inHand,
                level.getBlockState(pos), !inHand.isEmpty())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        } else if (DimensionHooks.createPortal(player, level, pos, face, inHand, event.getHand())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    private static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getState().isAir()) {
            return;
        }
        var pos = event.getPos();
        var state = event.getState();
        if (DimensionHooks.detectWaterInFrame(level, pos, state, state.getFluidState())) {
            event.setCanceled(true);
            return;
        }
        RecipeHooks.checkExistenceBanned(level, pos);
        RecipeHooks.sendIcestoneFreezableUpdateEvent(level, pos);
    }

    private static void onUseEntity(PlayerInteractEvent.EntityInteractSpecific event) {
        Player player = event.getEntity();
        if (event.getLevel().isClientSide() || player.isSpectator()) {
            return;
        }
        var target = event.getTarget();
        var hand = event.getHand();
        if (EntityHooks.skyrootBucketMilking(target, player, hand)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
        EntityHooks.pickupBucketable(target, player, hand)
                .or(() -> EntityHooks.interactWithArmorStand(target, player, event.getItemStack(), event.getLocalPos(), hand))
                .ifPresent(result -> {
                    event.setCancellationResult(result);
                    event.setCanceled(true);
                });
    }
}
