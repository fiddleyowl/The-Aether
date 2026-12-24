package com.aetherteam.aether.multiplayer;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.blockentity.TreasureChestBlockEntity;
import com.aetherteam.aether.client.event.hooks.GuiHooks;
import com.aetherteam.aether.data.resources.registries.AetherDimensions;
import com.aetherteam.aether.entity.AetherBossMob;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.util.UUID;

import static com.aetherteam.aether.multiplayer.Party.*;

@EventBusSubscriber(modid = "aether_mp", value = Dist.CLIENT)
public final class PartyClient {
    private static int tick;
    private static int grade = FIRST;
    private static boolean equipped, entered, left, reconnecting, rejoined, verified;
    private static boolean observed, tookDamage, dead, bossBar;
    private static String name;
    private static UUID target;
    private static BlockPos chestPos;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        try {
            run(Minecraft.getInstance());
        } catch (Throwable failure) {
            Aether.LOGGER.error("[Party] Client failed", failure);
            signal("failed", name + " " + failure);
            Minecraft.getInstance().stop();
        }
    }

    private static void ack(String step) {
        Aether.LOGGER.info("[Party] {} confirmed {}", name, step);
        signal(name + "-" + step, "");
    }

    private static void run(Minecraft mc) throws IOException {
        if (signaled("complete")) {
            if (!verified) throw new AssertionError("Incomplete client " + name);
            Aether.LOGGER.info("AETHER_MP_PASS {}", name);
            mc.stop();
            return;
        }
        if (left && !reconnecting && mc.screen instanceof JoinMultiplayerScreen && signaled("reconnect")) {
            reconnecting = true;
            var address = "127.0.0.1:" + ROOT.getFileName();
            ConnectScreen.startConnecting(mc.screen, mc, ServerAddress.parseString(address),
                    new ServerData("Aether regression", address, ServerData.Type.OTHER), false, null);
            return;
        }
        var p = mc.player;
        var level = mc.level;
        if (++tick % 200 == 0) Aether.LOGGER.info("[Party] screen={} player={} grade={}", mc.screen, p, grade);
        if (p == null || level == null || mc.gameMode == null || mc.getOverlay() != null) return;
        name = p.getPlainTextName();
        if (p.gameMode() != GameType.SURVIVAL || !p.isAlive()) throw new AssertionError("Not alive in survival: " + p);
        var partner = level.players().stream().filter(other -> other != p).findFirst().orElse(null);
        if (!equipped) {
            if (p.getMainHandItem().is(ring(p)) && tick % 10 == 0) mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
            if (wearing(p) && partner != null && wearing(partner)) {
                equipped = true;
                ack("equipped");
            }
            return;
        }
        if (level.dimension() == AetherDimensions.AETHER_LEVEL) {
            if (!entered && wearing(p) && partner != null && wearing(partner)) {
                entered = true;
                ack("arrived");
            }
            if (entered && grade < GRADES.size()) {
                if (grade == 1) QueenFight.clientTick();
                observe(mc, level);
            }
        } else if (level.dimension() == Level.OVERWORLD && entered && grade == GRADES.size()) {
            if (!signaled(name + "-returned") && wearing(p)) ack("returned");
            if (name.equals(BOB) && signaled("leave") && !left) {
                left = true;
                mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
                return;
            }
            if (signaled("reconnect") && !rejoined && tick % 60 == 0) {
                Aether.LOGGER.info("[Party] {} reconnect sync ownRing={} peerRing={}", name,
                        wearing(p), partner != null && wearing(partner));
            }
            if (signaled("reconnect") && !rejoined && wearing(p) && partner != null && wearing(partner)) {
                rejoined = true;
                ack("rejoined");
            }
            if (signaled("finish") && rejoined && !verified) {
                verified = true;
                ack("verified");
            }
        }
    }

    private static void observe(Minecraft mc, ClientLevel level) throws IOException {
        if (target == null && signaled("boss-" + grade)) {
            target = UUID.fromString(Files.readString(ROOT.resolve("boss-" + grade)));
        }
        if (target == null) return;
        if (!dead) {
            var entity = level.getEntity(target);
            if (!(entity instanceof Mob mob) || !(entity instanceof AetherBossMob<?>)) return;
            if (!observed && mob.getHealth() == mob.getMaxHealth()) {
                observed = true;
                ack("seen-" + grade);
            }
            if (mob.getHealth() > 0 && mob.getHealth() < mob.getMaxHealth()) tookDamage = true;
            bossBar |= GuiHooks.BOSS_EVENTS.containsValue(mob.getId());
            if (mob.isDeadOrDying()) {
                if (!observed || !tookDamage || !bossBar) throw new AssertionError("Incomplete boss sync " + target + " hp=" + tookDamage + " bar=" + bossBar);
                dead = true;
                Aether.LOGGER.info("[Party] {} confirmed death {}", name, target);
                ack("dead-" + grade);
            }
            return;
        }
        if (chestPos == null && signaled("chest-" + grade)) {
            String[] xyz = Files.readString(ROOT.resolve("chest-" + grade)).split(" ");
            chestPos = new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
        }
        if (chestPos == null) return;
        var player = mc.player;
        if (player.containerMenu instanceof ChestMenu menu) {
            if (menu.getContainer().isEmpty()) return;
            player.closeContainer();
            ack("loot-" + grade);
            grade++;
            target = null;
            chestPos = null;
            observed = tookDamage = dead = bossBar = false;
        } else if (tick % 10 == 0 && player.isWithinBlockInteractionRange(chestPos, 0)
                && level.getBlockEntity(chestPos) instanceof TreasureChestBlockEntity chest
                && (!chest.getLocked() || player.getMainHandItem().is(key(grade)))) {
            var hit = new BlockHitResult(chestPos.getCenter(), Direction.UP, chestPos, false);
            mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
        }
    }
}
