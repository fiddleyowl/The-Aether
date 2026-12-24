package com.aetherteam.aether.multiplayer;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.blockentity.TreasureChestBlockEntity;
import com.aetherteam.aether.client.event.hooks.GuiHooks;
import com.aetherteam.aether.data.resources.registries.AetherDimensions;
import com.aetherteam.aether.entity.AetherBossMob;
import com.aetherteam.aether.entity.passive.Aerbunny;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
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
import net.minecraft.world.phys.EntityHitResult;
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
    private static int checksTick, mountWait, restoreWait, releaseWait;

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
        if (CLIENT_CHECKS) {
            if (verified) {
                SwetRegression.observe(name, name.equals(BOB) ? p : partner);
                return;
            }
            if (partner != null && signaled("bunny")) clientChecks(mc);
            return;
        }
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

    private static void clientChecks(Minecraft mc) throws IOException {
        var owner = mc.level.players().stream().filter(p -> p.getPlainTextName().equals(ALICE)).findFirst().orElseThrow();
        if (target == null) target = UUID.fromString(Files.readString(ROOT.resolve("bunny")));
        if (!(mc.level.getEntity(target) instanceof Aerbunny rabbit)) return;
        if (owner == mc.player) {
            checksTick++;
            if (checksTick == 15) KeyMapping.click(mc.options.keyInventory.getKey());
            if (checksTick >= 16 && checksTick <= 55) {
                int image = (checksTick - 16) / 10;
                // Drive only this test client's GUI cursor, never the system pointer.
                try {
                    var mouse = mc.mouseHandler;
                    var x = mouse.getClass().getDeclaredField("xpos");
                    var y = mouse.getClass().getDeclaredField("ypos");
                    x.setAccessible(true);
                    y.setAccessible(true);
                    x.setDouble(mouse, mc.getWindow().getScreenWidth() * new double[]{0.1, 0.45, 0.82, 0.53}[image]);
                    y.setDouble(mouse, mc.getWindow().getScreenHeight() * new double[]{0.15, 0.59, 0.78, 0.26}[image]);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
                if (checksTick % 10 == 4) {
                    if (!(mc.screen instanceof InventoryScreen)) throw new AssertionError("Inventory closed");
                    Screenshot.grab(ROOT.toFile(), "inventory-" + image + ".png", mc.getMainRenderTarget(), 1, ignored -> {});
                }
            }
            if (checksTick == 56) mc.player.closeContainer();
            if (checksTick >= 60) mc.options.keyShift.setDown(!signaled("mounted"));
            if (checksTick == 70) {
                if (!owner.isShiftKeyDown()) throw new AssertionError("Client did not crouch");
                mc.gameMode.interact(mc.player, rabbit, new EntityHitResult(rabbit), InteractionHand.MAIN_HAND);
                signal("clicked", "");
            }
            if (!left && signaled("leave")) {
                left = true;
                mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
                return;
            }
        }
        var tracked = owner.getData(AetherDataAttachments.AETHER_PLAYER).getMountedAerbunny();
        boolean restored = signaled("restored");
        if (restored && ++restoreWait == 12 || !restored && signaled("mounted") && ++mountWait == 12) {
            Aether.LOGGER.info("[Party] {} sees Aerbunny riding {}", name, rabbit.getVehicle());
            if (rabbit.getVehicle() != owner || !owner.hasPassenger(rabbit) || tracked != rabbit) {
                throw new AssertionError("Missing Aerbunny on " + name);
            }
            ack(restored ? "restored" : "mounted");
        }
        if (signaled("released") && !verified && ++releaseWait >= 10) {
            if (rabbit.isPassenger() || owner.hasPassenger(rabbit) || tracked != null) throw new AssertionError("Stale Aerbunny on " + name);
            if (releaseWait == 10 && owner == mc.player) {
                // The boarding cooldown must reject this without leaving a local passenger.
                mc.gameMode.interact(mc.player, rabbit, new EntityHitResult(rabbit), InteractionHand.MAIN_HAND);
            }
            if (releaseWait < 20) return;
            verified = true;
            Aether.LOGGER.info("[Party] Aerbunny mount and dismount verified");
            ack("released");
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
