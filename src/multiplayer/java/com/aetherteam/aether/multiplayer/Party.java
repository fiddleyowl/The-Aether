package com.aetherteam.aether.multiplayer;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.accessories.api.AccessoriesCapability;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.block.portal.AetherPortalForcer;
import com.aetherteam.aether.blockentity.TreasureChestBlockEntity;
import com.aetherteam.aether.data.resources.registries.AetherDimensions;
import com.aetherteam.aether.entity.AetherBossMob;
import com.aetherteam.aether.entity.AetherEntityTypes;
import com.aetherteam.aether.entity.passive.Aerbunny;
import com.aetherteam.aether.inventory.AetherAccessorySlots;
import com.aetherteam.aether.entity.monster.dungeon.boss.Slider;
import com.aetherteam.aether.entity.monster.dungeon.boss.SunSpirit;
import com.aetherteam.aether.entity.monster.dungeon.boss.ValkyrieQueen;
import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.world.structurepiece.bronzedungeon.BronzeBossRoom;
import com.aetherteam.aether.world.structurepiece.golddungeon.GoldBossRoom;
import com.aetherteam.aether.world.structurepiece.silverdungeon.SilverBossRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** A test mod loaded alongside the built Aether jar only by tools/run_multiplayer.py. */
@Mod("aether_mp")
@EventBusSubscriber(modid = "aether_mp")
public final class Party {
    static final Path ROOT = Path.of(System.getProperty("aether.mp.root"));
    static final String ALICE = "AetherAlice", BOB = "AetherBob";
    static final boolean CLIENT_CHECKS = Boolean.parseBoolean(System.getenv("AETHER_MP_CLIENT_CHECKS"));
    private static Aerbunny bunny;
    private static final SwetRegression swets = new SwetRegression();
    private static boolean crouchingAtMount;
    private static int bunnyWait;
    static final List<String> GRADES = List.of("bronze", "silver", "gold");
    private enum Phase { JOIN, EQUIP, ASCEND, LOCATE, TRACK, FIGHT, PICKUP, OPEN, RETURN, LEAVE, REJOIN, FINISH }
    private static Phase phase = Phase.JOIN;
    static final int FIRST = Integer.parseInt(System.getenv().getOrDefault("AETHER_MP_FIRST", "0"));
    private static int ticks;
    private static int index = FIRST;
    private static final Map<String, Float> damage = new HashMap<>();
    private static final SliderFight slider = new SliderFight();
    private static final QueenFight queen = new QueenFight();
    private static final SunFight sun = new SunFight();
    private static BlockPos entrance, exit, reward;
    private static BoundingBox room;
    private static Mob boss;
    private static UUID bobId;

    static boolean signaled(String name) {
        return Files.isRegularFile(ROOT.resolve(name));
    }

    static void signal(String name, String content) {
        try {
            var tmp = Files.createTempFile(ROOT, ".signal-", ".tmp");
            Files.writeString(tmp, content);
            Files.move(tmp, ROOT.resolve(name), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static boolean both(String name) {
        return signaled(ALICE + name) && signaled(BOB + name);
    }

    static Item ring(Player p) {
        return p.getPlainTextName().equals(ALICE) ? AetherItems.IRON_RING.get() : AetherItems.GOLDEN_RING.get();
    }

    static boolean wearing(Player p) {
        var cap = AccessoriesCapability.get(p);
        return cap != null && cap.getEquipped(ring(p)).size() == 1;
    }

    static Item key(int grade) {
        return switch (grade) {
            case 0 -> AetherItems.BRONZE_DUNGEON_KEY.get();
            case 1 -> AetherItems.SILVER_DUNGEON_KEY.get();
            default -> AetherItems.GOLD_DUNGEON_KEY.get();
        };
    }

    private static void next(Phase target) {
        Aether.LOGGER.info("[Party] {} -> {} after {} ticks", phase, target, ticks);
        phase = target;
        ticks = 0;
    }

    @SubscribeEvent
    static void damage(LivingDamageEvent.Post event) {
        if (event.getEntity() == boss && event.getSource().getEntity() instanceof ServerPlayer player && event.getHealthDamage() > 0) {
            damage.merge(player.getPlainTextName(), event.getHealthDamage(), Float::sum);
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!server.isDedicatedServer() || !server.isRunning()) return;
        try {
            run(server);
        } catch (Throwable error) {
            Aether.LOGGER.error("[Party] Failed in {} at tick {}", phase, ticks, error);
            signal("failed", phase + " tick " + ticks + ": " + error);
            server.halt(false);
        }
    }

    private static void run(MinecraftServer server) {
        if (++ticks > (phase == Phase.FIGHT ? 8000 : phase == Phase.JOIN ? 2400 : 900)) {
            throw new AssertionError("Timed out in " + phase);
        }
        if (phase == Phase.JOIN && ticks == 1) signal("listening", "");
        ServerPlayer a = server.getPlayerList().getPlayerByName(ALICE);
        ServerPlayer b = server.getPlayerList().getPlayerByName(BOB);
        if (a == null || b == null) {
            if (CLIENT_CHECKS && a == null && b != null && signaled("leave") && !signaled("reconnect")) {
                signal("reconnect", "");
            }
            if (phase == Phase.LEAVE && a != null) {
                signal("reconnect", "");
                next(Phase.REJOIN);
                return;
            }
            if (phase == Phase.JOIN || phase == Phase.REJOIN) return;
            throw new AssertionError("Player disconnected during " + phase);
        }
        var players = List.of(a, b);
        var overworld = server.overworld();
        if (CLIENT_CHECKS) {
            if (players.stream().allMatch(p -> p.connection.hasClientLoaded())) testAerbunny(server, a, b);
            return;
        }
        var level = Objects.requireNonNull(server.getLevel(AetherDimensions.AETHER_LEVEL));
        for (ServerPlayer player : players) {
            if (!player.isAlive() || player.gameMode() != GameType.SURVIVAL || player.getAbilities().invulnerable) {
                throw new AssertionError("Lost survival player " + player + " health=" + player.getHealth());
            }
        }
        if (ticks % 200 == 0) {
            Aether.LOGGER.info("[Party] {} t={} hp={}/{} boss={} positions={} {}", phase, ticks, a.getHealth(), b.getHealth(),
                    boss == null ? "-" : boss.getHealth(), a.blockPosition(), b.blockPosition());
        }
        switch (phase) {
            case JOIN -> {
                if (!players.stream().allMatch(p -> p.connection.hasClientLoaded())) return;
                server.tickRateManager().setTickRate(Integer.parseInt(System.getenv().getOrDefault("AETHER_MP_RATE", "20")));
                if (a.getUUID().equals(b.getUUID())) throw new AssertionError("Duplicate player identity");
                bobId = b.getUUID();
                Aether.LOGGER.info("[Party] Dedicated server, survival, {} difficulty, players {} and {}", level.getDifficulty(), a.getUUID(), b.getUUID());
                entrance = a.blockPosition().above(10);
                MovementRegression.verify(overworld, entrance);
                for (var pos : BlockPos.betweenClosed(entrance.offset(-4,-1,-4), entrance.offset(4,-1,4))) {
                    overworld.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                }
                for (int x = -1; x <= 2; x++) for (int y = -1; y <= 3; y++) {
                    if (x == -1 || x == 2 || y == -1 || y == 3) {
                        overworld.setBlockAndUpdate(entrance.offset(x,y,0), Blocks.GLOWSTONE.defaultBlockState());
                    }
                }
                overworld.setBlockAndUpdate(entrance, Blocks.WATER.defaultBlockState());
                if (!overworld.getBlockState(entrance).is(AetherBlocks.AETHER_PORTAL.get())) throw new AssertionError("Portal not created");
                for (var player : players) {
                    move(player, entrance.offset(player == a ? 0 : 1, 0, 2));
                    armor(player);
                    select(player, new ItemStack(ring(player)));
                }
                next(Phase.EQUIP);
            }
            case EQUIP -> {
                if (!both("-equipped") || !wearing(a) || !wearing(b)) return;
                Aether.LOGGER.info("[Party] Both clients equipped and synchronized different rings");
                move(a, entrance);
                move(b, entrance.east());
                next(Phase.ASCEND);
            }
            case ASCEND -> {
                if (!players.stream().allMatch(p -> p.level() == level && p.connection.hasClientLoaded()) || !both("-arrived")) return;
                exit = new AetherPortalForcer(level).findClosestPortalPosition(a.blockPosition(), level.getWorldBorder()).orElseThrow();
                Aether.LOGGER.info("[Party] Both players crossed {} -> {}", entrance, exit);
                next(Phase.LOCATE);
            }
            case LOCATE -> {
                locate(level);
                for (var player : players) {
                    supplies(player);
                    move(player, landing(level, room.getCenter().offset(player == a ? -3 : 3, 0, 0)));
                }
                next(Phase.TRACK);
            }
            case TRACK -> {
                if (ticks < 30) return;
                if (boss == null) {
                    var bosses = level.getEntitiesOfClass(Mob.class, AABB.of(room), m -> m instanceof AetherBossMob<?> && m.isAlive());
                    // Entity storage streams separately from the block data of a generated chunk.
                    if (bosses.isEmpty() && ticks < 300) return;
                    if (bosses.size() != 1) throw new AssertionError("Expected one boss: " + bosses);
                    boss = bosses.getFirst();
                    if (boss.getHealth() != boss.getMaxHealth()) throw new AssertionError("Damaged boss " + boss + " hp=" + boss.getHealth() + "/" + boss.getMaxHealth());
                    signal("boss-" + index, boss.getUUID().toString());
                }
                if (!both("-seen-" + index)) return;
                for (var player : players) {
                    if (!wearing(player)) throw new AssertionError("Ring lost in transit");
                }
                damage.clear();
                Aether.LOGGER.info("[Party] Fighting {} uuid={} hp={}", GRADES.get(index), boss.getUUID(), boss.getHealth());
                next(Phase.FIGHT);
            }
            case FIGHT -> {
                if (boss.isAlive()) {
                    switch (index) {
                        case 0 -> slider.tick(level, a, b, (Slider) boss, ticks - 1);
                        case 1 -> queen.tick(level, a, b, (ValkyrieQueen) boss, ticks - 1);
                        case 2 -> sun.tick(level, a, b, (SunSpirit) boss, ticks - 1);
                    }
                }
                if (boss.isAlive()) return;
                if (boss instanceof SunSpirit) sun.verifyDefeat(a, b, ticks);
                if (damage.size() != 2 || boss.getHealth() > 0) throw new AssertionError("Incomplete kill: " + damage);
                Aether.LOGGER.info("[Party] Defeated {} after {} ticks, damageEvents={} playerHp={}/{}", GRADES.get(index), ticks, damage, a.getHealth(), b.getHealth());
                next(Phase.PICKUP);
            }
            case PICKUP -> {
                var drops = level.getEntitiesOfClass(ItemEntity.class, AABB.of(room).inflate(8), e -> e.getItem().is(key(index)));
                int total = drops.stream().mapToInt(e -> e.getItem().getCount()).sum();
                for (var player : players) total += player.getInventory().countItem(key(index));
                if (total > 1) throw new AssertionError("Duplicate dungeon keys");
                if (total == 0 || ticks < 25) return;
                if (!drops.isEmpty()) {
                    var item = drops.getFirst();
                    if (ticks % 10 == 0) a.teleportTo(item.getX(), item.getY(), item.getZ());
                    return;
                }
                if (!both("-dead-" + index)) return;
                ServerPlayer holder = a.getInventory().countItem(key(index)) == 1 ? a : b;
                var inventory = holder.getInventory();
                int slot = inventory.findSlotMatchingItem(new ItemStack(key(index)));
                if (slot < 0) throw new AssertionError("No key in player inventory");
                var keyStack = inventory.getItem(slot);
                inventory.setItem(slot, holder.getMainHandItem());
                holder.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, keyStack);
                holder.inventoryMenu.sendAllDataToRemote();
                move(a, landing(level, reward.west(2)));
                move(b, landing(level, reward.east(2)));
                signal("chest-" + index, reward.getX() + " " + reward.getY() + " " + reward.getZ());
                Aether.LOGGER.info("[Party] {} picked up {} for {}", holder.getPlainTextName(), key(index), reward);
                next(Phase.OPEN);
            }
            case OPEN -> {
                if (!both("-loot-" + index) || players.stream().anyMatch(p -> p.containerMenu != p.inventoryMenu)) return;
                var chest = (TreasureChestBlockEntity) level.getBlockEntity(reward);
                if (chest == null || chest.getLocked() || chest.getLootTable() != null || chest.isEmpty()
                        || players.stream().anyMatch(p -> p.getInventory().countItem(key(index)) > 0)) {
                    throw new AssertionError("Unlocked chest, key consumption or loot did not persist");
                }
                Aether.LOGGER.info("[Party] {} chest unlocked once, both clients saw its rewards", GRADES.get(index));
                var center = ChunkPos.containing(room.getCenter());
                level.setChunkForced(center.x(), center.z(), false);
                boss = null;
                if (++index == GRADES.size()) {
                    if (level.getData(AetherDataAttachments.AETHER_TIME).isEternalDay()) throw new AssertionError("Eternal day after Sun Spirit");
                    move(a, exit);
                    move(b, exit.above());
                    next(Phase.RETURN);
                } else next(Phase.LOCATE);
            }
            case RETURN -> {
                if (!players.stream().allMatch(p -> p.level() == overworld && p.connection.hasClientLoaded()) || !both("-returned")) return;
                if (players.stream().anyMatch(p -> !entrance.closerToCenterThan(p.position(), 6))) throw new AssertionError("Bad return portal");
                move(a, entrance.south(2));
                move(b, entrance.south(2).east());
                server.saveEverything(false, true, true);
                signal("leave", "");
                next(Phase.LEAVE);
            }
            case LEAVE -> { /* Wait until Bob's connection has really closed. */ }
            case REJOIN -> {
                if (!b.connection.hasClientLoaded() || !both("-rejoined")) return;
                if (!b.getUUID().equals(bobId) || !wearing(a) || !wearing(b)) throw new AssertionError("Player data lost after rejoin");
                Aether.LOGGER.info("[Party] Reconnect retained Bob's UUID and both rings");
                signal("finish", "");
                next(Phase.FINISH);
            }
            case FINISH -> {
                if (!both("-verified")) return;
                Aether.LOGGER.info("AETHER_MP_PASS dedicated server");
                signal("complete", "");
                server.halt(false);
            }
        }
    }

    @SubscribeEvent
    static void mount(EntityMountEvent event) {
        if (CLIENT_CHECKS && MovementRegression.rejectParachute(event)) return;
        if (CLIENT_CHECKS && event.isMounting() && event.getEntityMounting() == bunny
                && event.getEntityBeingMounted() instanceof ServerPlayer owner) {
            crouchingAtMount = owner.isShiftKeyDown();
        }
    }

    private static void testAerbunny(MinecraftServer server, ServerPlayer alice, ServerPlayer bob) {
        if (bunny == null) {
            var level = server.overworld();
            var pos = alice.blockPosition().above(15);
            for (var block : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, -1, 4))) {
                level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
            }
            move(alice, pos);
            move(bob, pos.east(2));
            var worn = Objects.requireNonNull(AccessoriesCapability.get(alice));
            worn.getContainer(AetherAccessorySlots.getGlovesSlotType()).getAccessories().setItem(0, AetherItems.IRON_GLOVES.toStack());
            worn.getContainer(AetherAccessorySlots.getShieldSlotType()).getAccessories().setItem(0, AetherItems.SHIELD_OF_REPULSION.toStack());
            worn.getContainer(AetherAccessorySlots.getPendantSlotType()).getAccessories().setItem(0, AetherItems.IRON_PENDANT.toStack());
            bunny = new Aerbunny(AetherEntityTypes.AERBUNNY.get(), level);
            bunny.setNoAi(true);
            bunny.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.25);
            if (!level.addFreshEntity(bunny)) throw new AssertionError("Aerbunny spawn failed");
            signal("bunny", bunny.getUUID().toString());
        } else if (signaled("clicked") && !signaled("mounted")) {
            if (++bunnyWait < 12) return;
            if (!crouchingAtMount) throw new AssertionError("Server did not receive a crouching interaction");
            Aether.LOGGER.info("[Party] Crouching, server vehicle={}", bunny.getVehicle());
            signal("mounted", "");
        } else if (both("-mounted") && !signaled("leave")) {
            if (bunny.getVehicle() != alice || !alice.hasPassenger(bunny)
                    || alice.getData(AetherDataAttachments.AETHER_PLAYER).getMountedAerbunny() != bunny) {
                throw new AssertionError("Missing passenger on server");
            }
            signal("leave", "");
        } else if (signaled("reconnect") && !signaled("restored")) {
            if (!(server.overworld().getEntity(bunny.getUUID()) instanceof Aerbunny restored)
                    || restored == bunny || restored.getVehicle() != alice
                    || alice.getData(AetherDataAttachments.AETHER_PLAYER).getMountedAerbunny() != restored) {
                throw new AssertionError("Aerbunny did not survive owner reconnect");
            }
            bunny = restored;
            signal("restored", "");
        } else if (both("-restored") && !signaled("released")) {
            bunny.stopRiding();
            signal("released", "");
        } else if (both("-released")) {
            if (bunny.isPassenger() || alice.hasPassenger(bunny)
                    || alice.getData(AetherDataAttachments.AETHER_PLAYER).getMountedAerbunny() != null) {
                throw new AssertionError("Stale passenger on server");
            }
            if (!swets.tick(server.overworld(), bob)) return;
            MovementRegression.verifyRiding(server.overworld(), bob, alice);
            Aether.LOGGER.info("AETHER_MP_PASS Aerbunny mount and dismount verified");
            signal("complete", "");
            server.halt(false);
        }
    }

    private static void locate(ServerLevel level) {
        String grade = GRADES.get(index);
        var key = ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(Aether.MODID, grade + "_dungeon"));
        var type = level.registryAccess().getOrThrow(key);
        var found = Objects.requireNonNull(level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(type), BlockPos.ZERO, 32, false), grade);
        var start = Objects.requireNonNull(level.getChunkAt(found.getFirst()).getStartForStructure(type.value()));
        Class<?> roomType = List.of(BronzeBossRoom.class, SilverBossRoom.class, GoldBossRoom.class).get(index);
        room = start.getPieces().stream().filter(roomType::isInstance).findFirst().orElseThrow().getBoundingBox();
        var center = ChunkPos.containing(room.getCenter());
        level.setChunkForced(center.x(), center.z(), true);
        for (int x = room.minX() >> 4; x <= room.maxX() >> 4; x++) {
            for (int z = room.minZ() >> 4; z <= room.maxZ() >> 4; z++) level.getChunk(x, z);
        }
        reward = BlockPos.betweenClosedStream(room).filter(pos -> level.getBlockEntity(pos) instanceof TreasureChestBlockEntity chest
                && chest.getLocked() && grade.equals(chest.getKind().getPath())).findFirst().orElseThrow().immutable();
        Aether.LOGGER.info("[Party] Located {} boss room {} reward={}", grade, room, reward);
    }

    private static BlockPos landing(ServerLevel level, BlockPos around) {
        return BlockPos.betweenClosedStream(around.offset(-2, -7, -2), around.offset(2, 3, 2))
                .filter(p -> level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                        && level.isEmptyBlock(p) && level.isEmptyBlock(p.above()))
                .map(BlockPos::immutable).min(java.util.Comparator.comparingDouble(p -> p.distSqr(around))).orElseThrow().immutable();
    }

    private static void move(ServerPlayer player, BlockPos pos) {
        player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
    }

    private static void select(ServerPlayer player, ItemStack stack) {
        player.getInventory().setSelectedSlot(0);
        player.connection.send(new ClientboundSetHeldSlotPacket(0));
        player.getInventory().setItem(0, stack);
        player.inventoryMenu.sendAllDataToRemote();
    }

    private static void armor(ServerPlayer player) {
        var enchantments = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (var pair : Map.of(EquipmentSlot.HEAD, Items.NETHERITE_HELMET, EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE,
                EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS, EquipmentSlot.FEET, Items.NETHERITE_BOOTS).entrySet()) {
            var stack = new ItemStack(pair.getValue());
            stack.enchant(enchantments.getOrThrow(Enchantments.PROTECTION), 4);
            stack.enchant(enchantments.getOrThrow(Enchantments.UNBREAKING), 3);
            if (pair.getKey() == EquipmentSlot.FEET) stack.enchant(enchantments.getOrThrow(Enchantments.FEATHER_FALLING), 4);
            player.setItemSlot(pair.getKey(), stack);
        }
    }

    private static void supplies(ServerPlayer player) {
        var weapon = new ItemStack(index == 0 ? Items.NETHERITE_PICKAXE : index == 1 ? Items.NETHERITE_SWORD : AetherItems.ZANITE_SWORD.get());
        if (index > 0) weapon.enchant(player.registryAccess().getOrThrow(Enchantments.SHARPNESS), 5);
        player.getInventory().clearContent();
        player.getInventory().setItem(8, new ItemStack(Items.GOLDEN_APPLE, 32));
        armor(player);
        select(player, weapon);
        player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 1800, 1));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1800));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 4800));
    }
}
