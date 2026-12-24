package com.aetherteam.aether.smoke;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.attachment.AetherDataAttachments;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.block.portal.AetherPortalForcer;
import com.aetherteam.aether.blockentity.TreasureChestBlockEntity;
import com.aetherteam.aether.data.resources.registries.AetherDataMaps;
import com.aetherteam.aether.data.resources.registries.AetherDimensions;
import com.aetherteam.aether.entity.AetherBossMob;
import com.aetherteam.aether.inventory.menu.AetherAccessoriesMenu;
import com.aetherteam.aether.inventory.menu.LoreBookMenu;
import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.network.PacketDistributor;
import com.aetherteam.aether.network.packet.serverbound.OpenAccessoriesPacket;
import com.aetherteam.aether.recipe.recipes.set.AetherRecipePropertySets;
import com.aetherteam.aether.world.structurepiece.bronzedungeon.BronzeBossRoom;
import com.aetherteam.aether.world.structurepiece.golddungeon.GoldBossRoom;
import com.aetherteam.aether.world.structurepiece.silverdungeon.SilverBossRoom;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Mod(value = Aether.MODID, dist = Dist.CLIENT)
public final class AetherSmoke {
    private boolean started, menuRequested, checking;
    private int ticks;
    private final List<BoundingBox> rooms = new ArrayList<>();
    private final List<BlockPos> rewards = new ArrayList<>();
    private BlockPos returnPortal;
    private BlockPos entrance;
    private int stage = -1;
    private int wait;
    private long initialTime;
    private volatile boolean done;
    private int totalTicks;
    private final String worldId = "aether-smoke-" + java.util.UUID.randomUUID();
    private boolean reopening, opened, backupRequested, verifyingSave;

    public AetherSmoke() {
        for (String mod : List.of("jade", "jei")) {
            String option = mod.equals("jade") ? "aether.expectJade" : "aether.expectJei";
            if (ModList.get().isLoaded(mod) != Boolean.getBoolean(option)) {
                throw new AssertionError("Unexpected mod selection for " + mod);
            }
        }
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::visitRooms);
    }

    private void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (++totalTicks > 1800) {
            Aether.LOGGER.error("Aether integration test timed out at {}, {}", mc.screen, mc.level == null ? null : mc.level.dimension());
            mc.stop();
        } else if (reopening) {
            verifyReopenedWorld(mc);
        } else if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            long seed = Long.getLong("aether.smokeSeed", 12345L);
            Aether.LOGGER.info("Starting Aether integration test with seed {}", seed);
            var settings = new LevelSettings("Aether regression", GameType.CREATIVE,
                    LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(worldId, settings,
                    new WorldOptions(seed, true, false), WorldPresets::createNormalWorldDimensions, title);
        } else if (started && !menuRequested && mc.player != null && ++ticks >= 25) {
            if (ticks == 25) {
                verifyLanguage(mc);
                TextureSmoke.verify(mc);
                MovementSmoke.verifySwetRendering(mc);
            }
            if (ticks == 25 && ModList.get().isLoaded("jade")) JadeSmoke.verify(mc);
            if (ModList.get().isLoaded("jei") && !JeiSmoke.verify(mc)) return;
            menuRequested = true;
            ticks = 0;
            PacketDistributor.sendToServer(new OpenAccessoriesPacket(ItemStack.EMPTY));
        } else if (menuRequested && !checking && mc.player != null && ++ticks >= 20 && mc.player.containerMenu instanceof AetherAccessoriesMenu) {
            AccessorySmoke.verifyScreen(mc);
            mc.player.closeContainer();
            Aether.LOGGER.info("Accessory menu synchronized");

            checking = true;
            var server = Objects.requireNonNull(mc.getSingleplayerServer());
            server.execute(() -> {
                try {
                    var aether = Objects.requireNonNull(server.getLevel(AetherDimensions.AETHER_LEVEL), "No Aether dimension");
                    verifyItems(aether);
                    verifyRecipeSync(aether);
                    initialTime = aether.getGameTime();
                    ServerLevel overworld = server.overworld();
                    var player = server.getPlayerList().getPlayers().getFirst();
                    MovementSmoke.verify(overworld, player.blockPosition().above(24));
                    MachineSmoke.verify(overworld, player.blockPosition().above(16), player);
                    AccessorySmoke.equipAndReload(player);
                    BlockPos pos = player.blockPosition().above(10);
                    for (int x = -1; x <= 2; x++) {
                        for (int y = -1; y <= 3; y++) {
                            boolean edge = x == -1 || y == -1 || x == 2 || y == 3;
                            overworld.setBlockAndUpdate(pos.offset(x, y, 0), (edge ? Blocks.GLOWSTONE : Blocks.AIR).defaultBlockState());
                        }
                    }
                    overworld.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
                    if (!overworld.getBlockState(pos).is(AetherBlocks.AETHER_PORTAL.get())) {
                        throw new AssertionError("Water did not activate the glowstone frame");
                    }
                    entrance = pos;
                    Aether.LOGGER.info("Portal created at {}", pos);
                    checkDungeon(aether, "bronze", BronzeBossRoom.class);
                    checkDungeon(aether, "silver", SilverBossRoom.class);
                    checkDungeon(aether, "gold", GoldBossRoom.class);
                    var exit = Objects.requireNonNull(AetherBlocks.AETHER_PORTAL.get().getPortalDestination(overworld, player, pos));
                    if (exit.newLevel() != aether) throw new AssertionError("Wrong dimension");
                    returnPortal = new AetherPortalForcer(aether).findClosestPortalPosition(BlockPos.containing(exit.position()), aether.getWorldBorder()).orElseThrow();
                    DungeonRegression.verifyPortal(overworld, pos, returnPortal);
                    player.setPortalCooldown();
                    player.teleport(exit);
                    stage = 0;
                } catch (Throwable failure) {
                    Aether.LOGGER.error("Aether integration test failed", failure);
                    mc.execute(mc::stop);
                }
            });
        } else if (done && mc.level != null && mc.level.dimension() == Level.OVERWORLD && ++ticks > 100) {
            AccessorySmoke.verify(mc.player);
            verifyAdvancementBackground(mc);
            reopening = true;
            ticks = 0;
            mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
        }
    }

    private static void verifyAdvancementBackground(Minecraft mc) {
        var advancements = Objects.requireNonNull(mc.getConnection()).getAdvancements();
        var root = Objects.requireNonNull(advancements.get(Identifier.fromNamespaceAndPath(Aether.MODID, "the_aether")),
                "Missing Aether advancement tab after entering the dimension");
        // Resolve the client asset exactly as AdvancementTab does, including the texture prefix and suffix.
        var texture = root.value().display().orElseThrow().getBackground().orElseThrow().texturePath();
        if (mc.getResourceManager().getResource(texture).isEmpty()) {
            throw new AssertionError("Missing Aether advancement background " + texture);
        }
        Aether.LOGGER.info("Verified Aether advancement background {}", texture);
    }

    private void verifyReopenedWorld(Minecraft mc) {
        if (!opened && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            opened = true;
            mc.createWorldOpenFlows().openWorld(worldId, mc::stop);
        } else if (opened && !backupRequested && mc.screen instanceof BackupConfirmScreen screen) {
            // This confirmation can only refer to the disposable world just created by this run.
            backupRequested = true;
            Button backup = screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(button -> button.getMessage().equals(BackupConfirmScreen.BACKUP_AND_JOIN)).findFirst().orElseThrow();
            backup.onPress(new KeyEvent(257, 0, 0));
        } else if (opened && !verifyingSave && mc.player != null && ++ticks >= 40) {
            verifyingSave = true;
            AccessorySmoke.verify(mc.player);
            var server = Objects.requireNonNull(mc.getSingleplayerServer());
            server.execute(() -> {
                try {
                    AccessorySmoke.verify(server.getPlayerList().getPlayers().getFirst());
                    ServerLevel level = Objects.requireNonNull(server.getLevel(AetherDimensions.AETHER_LEVEL));
                    if (level.getData(AetherDataAttachments.AETHER_TIME).isEternalDay()) {
                        throw new AssertionError("Sun Spirit defeat was lost after reload");
                    }
                    for (var pos : rewards) {
                        if (!(level.getBlockEntity(pos) instanceof TreasureChestBlockEntity chest)
                                || chest.getLocked() || chest.getLootTable() != null || chest.isEmpty()) {
                            throw new AssertionError("Missing or reset dungeon rewards after reload at " + pos);
                        }
                    }
                    if (!server.overworld().getBlockState(entrance).is(AetherBlocks.AETHER_PORTAL.get())
                            || !level.getBlockState(returnPortal).is(AetherBlocks.AETHER_PORTAL.get())) {
                        throw new AssertionError("Missing saved portal");
                    }
                    Aether.LOGGER.info("Verified world reload with accessories, dungeon rewards, day cycle and both portals");
                    Aether.LOGGER.info("Aether integration test passed");
                } catch (Throwable failure) {
                    Aether.LOGGER.error("Aether world reload test failed", failure);
                } finally {
                    mc.execute(mc::stop);
                }
            });
        }
    }

    private void visitRooms(ServerTickEvent.Post event) {
        if (stage < 0 || ++wait < 45) return;
        wait = 0;
        try {
            var server = event.getServer();
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = Objects.requireNonNull(server.getLevel(AetherDimensions.AETHER_LEVEL));
            AccessorySmoke.verify(player);
            if (player.level() != level) throw new AssertionError("Failed to remain in the Aether");
            if (level.getGameTime() <= initialTime || level.clockManager().getTotalTicks(level.registryAccess().getOrThrow(AetherDimensions.AETHER_CLOCK)) % 24000 != 6000) {
                throw new AssertionError("Eternal daytime or scheduled tick clock failed");
            }
            if (stage > 0) {
                var box = rooms.get(stage - 1);
                var mobs = level.getEntitiesOfClass(Mob.class, AABB.of(box), m -> m instanceof AetherBossMob<?>);
                if (mobs.size() != 1) throw new AssertionError("Expected one boss in " + box + ", got " + mobs);
                var boss = (AetherBossMob<?>) mobs.getFirst();
                if (boss.getDungeon() == null || !AABB.of(box).equals(boss.getDungeon().roomBounds())) {
                    throw new AssertionError("Wrong room bounds for " + mobs.getFirst() + " " + (boss.getDungeon() == null ? null : boss.getDungeon().roomBounds()));
                }
                DungeonRegression.verifyFight(level, player, mobs.getFirst(), rewards.get(stage - 1));
                var mob = mobs.getFirst();
                mob.setHealth(0);
                mob.die(level.damageSources().playerAttack(player));
                var key = switch (stage) {
                    case 1 -> AetherItems.BRONZE_DUNGEON_KEY;
                    case 2 -> AetherItems.SILVER_DUNGEON_KEY;
                    default -> AetherItems.GOLD_DUNGEON_KEY;
                };
                var drop = level.getEntitiesOfClass(ItemEntity.class, AABB.of(box), entity -> entity.getItem().is(key.get()));
                if (drop.isEmpty()) throw new AssertionError("No dungeon key dropped by " + mob);
                BlockPos pos = rewards.get(stage - 1);
                var chest = (TreasureChestBlockEntity) level.getBlockEntity(pos);
                var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
                var previousMode = player.gameMode();
                try {
                    player.setGameMode(GameType.SURVIVAL);
                    var keyStack = drop.getFirst().getItem();
                    level.getBlockState(pos).useItemOn(keyStack, level, player, InteractionHand.MAIN_HAND, hit);
                    if (chest.getLocked() || !keyStack.isEmpty()) throw new AssertionError("Survival unlock failed at " + pos);
                } finally {
                    player.setGameMode(previousMode);
                }
                DungeonRegression.openReward(level, player, chest);
                DungeonRegression.verifyReward(level, chest);
                if (chest.isEmpty()) throw new AssertionError("Missing reward for " + mob);
                Aether.LOGGER.info("Verified boss {} and dungeon reward in room {}", mob, box);
            }
            if (stage == rooms.size()) {
                player.teleportTo(returnPortal.getX() + 0.5, returnPortal.getY(), returnPortal.getZ() + 0.5);
                var back = Objects.requireNonNull(AetherBlocks.AETHER_PORTAL.get().getPortalDestination(level, player, returnPortal));
                if (back.newLevel() != server.overworld() || !entrance.closerToCenterThan(back.position(), 5.0)) {
                    throw new AssertionError("Incorrect return portal " + back.position());
                }
                player.setPortalCooldown();
                player.teleport(back);
                done = true;
                stage = -1;
            } else {
                var center = rooms.get(stage++).getCenter();
                player.teleportTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
            }
        } catch (Throwable failure) {
            stage = -1;
            Aether.LOGGER.error("Aether integration test failed", failure);
            Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
        }
    }

    // The integrated server normally bypasses the wire codec for local connections.
    private static void verifyLanguage(Minecraft mc) {
        String language = mc.getLanguageManager().getSelected();
        if (!language.equals(System.getProperty("aether.smokeLanguage"))) {
            throw new AssertionError("Unexpected client language " + language);
        }
        boolean chinese = language.equals("zh_cn");
        verifyPackKey(mc, "tooltips", "item.aether.skyroot_axe.nitrogen_internals.ability.tooltip.1");
        verifyPackKey(mc, "classic_b173", "lore.aether.blue_berry");
        var book = new LoreBookMenu(0, mc.player.getInventory());
        var stone = new ItemStack(AetherBlocks.HOLYSTONE.get());
        var gloves = new ItemStack(AetherItems.VALKYRIE_GLOVES.get());
        if (!stone.getHoverName().getString().equals(chinese ? "圣石" : "Holystone")
                || !book.resolveLoreEntryText(book.getLoreEntryKey(stone)).contains(chinese ? "天境本土的岩石" : "native rock")
                || !book.resolveLoreEntryText(book.getLoreEntryKey(gloves)).contains(chinese ? "武神套装" : "temporary flight")
                || !I18n.get("entity.aether.floating_block_type", stone.getHoverName().getString()).equals(chinese ? "飘浮的圣石" : "Floating Holystone")
                || !I18n.get("gui.aether.sun_spirit.message.attack.weakened").contains(chinese ? "烈阳巨灵" : "Sun Spirit")
                || !I18n.get("subtitles.aether.entity.sentry.ambient").equals("Sentry idles")) {
            throw new AssertionError("Item, lore, format, boss or fallback translation failed for " + language);
        }
        var tips = Aether.TRIVIA_READER.getTrivia();
        if (tips.stream().noneMatch(tip -> tip.getString().contains(chinese ? "气凝胶" : "Aerogel"))) {
            throw new AssertionError("Missing localized loading tips for " + language);
        }
        Aether.LOGGER.info("Aether language test passed for {} with {} loading tips", language, tips.size());
    }

    private static void verifyPackKey(Minecraft mc, String pack, String key) {
        var packs = mc.getResourcePackRepository();
        String id = "mod/aether:packs/" + pack;
        boolean selected = packs.getSelectedIds().contains(id);
        if (!packs.getAvailableIds().contains(id) || selected != Boolean.getBoolean("aether.smokePacks")
                || I18n.exists(key) != selected) {
            throw new AssertionError("Unexpected pack state for " + id + ", selected=" + selected
                    + ", " + key + " present=" + I18n.exists(key));
        }
        Aether.LOGGER.info("Verified language entry for {} (selected={})", id, selected);
    }

    private static void verifyRecipeSync(ServerLevel level) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
        int count = 0;
        try {
            for (var recipe : level.getServer().getRecipeManager().getRecipes()) {
                var type = recipe.value().getType();
                if (!Aether.MODID.equals(BuiltInRegistries.RECIPE_TYPE.getKey(type).getNamespace())) continue;
                buffer.clear();
                RecipeHolder.STREAM_CODEC.encode(buffer, recipe);
                var decoded = RecipeHolder.STREAM_CODEC.decode(buffer);
                if (buffer.isReadable() || decoded.id() != recipe.id() || decoded.value().getType() != type
                        || decoded.value().getSerializer() != recipe.value().getSerializer()) {
                    throw new AssertionError("Recipe synchronization failed for " + recipe.id());
                }
                count++;
            }
        } finally {
            buffer.release();
        }
        if (count == 0) throw new AssertionError("Missing Aether recipes");
        Aether.LOGGER.info("Verified network codecs for {} Aether recipes", count);
    }

    private static void verifyItems(ServerLevel level) throws Exception {
        if (AetherDataMaps.getAltarBurnTime(AetherItems.AMBROSIUM_SHARD.get().getDefaultInstance()) != 250) {
            throw new AssertionError("Altar fuel data map missing");
        }
        if (!level.getServer().getRecipeManager().propertySet(AetherRecipePropertySets.INCUBATOR_INPUT).test(AetherItems.BLUE_MOA_EGG.get().getDefaultInstance())) {
            throw new AssertionError("Incubator does not accept blue moa eggs");
        }
        String fixture = System.getProperty("aether.migrationFixture");
        if (fixture == null) return;
        var data = NbtIo.readCompressed(Path.of(fixture), NbtAccounter.create(16777216));
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var items = data.getList("Items").orElseThrow();
        if (items.isEmpty()) throw new AssertionError("Empty fixture");
        for (var tag : items) {
            var stack = ItemStack.CODEC.parse(ops, tag).getOrThrow();
            if (stack.isEmpty()) throw new AssertionError("Lost " + tag);
        }
        Aether.LOGGER.info("Decoded {} migrated stacks", items.size());
    }

    private void checkDungeon(ServerLevel level, String name, Class<? extends StructurePiece> room) {
        var key = ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(Aether.MODID, name + "_dungeon"));
        var type = level.registryAccess().getOrThrow(key);
        var found = Objects.requireNonNull(level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(type), BlockPos.ZERO, 32, false), name);
        BlockPos pos = found.getFirst();
        StructureStart start = Objects.requireNonNull(level.getChunkAt(pos).getStartForStructure(type.value()), name);
        StructurePiece boss = start.getPieces().stream().filter(room::isInstance).findFirst().orElseThrow();
        var box = boss.getBoundingBox();
        rooms.add(box);
        int chests = 0;
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                for (var entry : level.getChunk(x, z).getBlockEntities().entrySet()) {
                    if (box.isInside(entry.getKey()) && entry.getValue() instanceof TreasureChestBlockEntity chest) {
                        if (!chest.getLocked() || !chest.getKind().getPath().equals(name) || chest.getLootTable() == null) {
                            throw new AssertionError("Invalid treasure chest in " + name + " " + entry.getKey() + " " + chest.getKind() + " " + chest.getLootTable());
                        }
                        if (chests++ == 0) rewards.add(entry.getKey().immutable());
                    }
                }
            }
        }
        if (chests == 0) throw new AssertionError("No reward chest in " + name);
        Aether.LOGGER.info("Generated {} dungeon at {}, {} pieces, boss room {}", name, pos, start.getPieces().size(), boss.getBoundingBox());
    }
}
