import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.regex.Pattern;

/** Standalone, offline Aether II alpha.4.2 -> Aether I item migration for Minecraft 26.1.2. */
public class AetherMigration {
    private static final String OLD = "aether_ii:";
    private static final String DIMENSION = OLD + "aether_holy_isles";
    private static final Path SKIP = Path.of("dimensions", "aether_ii", "aether_holy_isles");
    private static final Path SETTINGS = Path.of("data", "minecraft", "world_gen_settings.dat");
    private static final Pattern REGION = Pattern.compile("r\\.-?\\d+\\.-?\\d+\\.mca");
    // ItemStackTemplate omits the count for one item. Restrict id-only recognition to known item slots.
    private static final Pattern STACK_PATH = Pattern.compile(".*/(?:"
            + "(Inventory|EnderItems|Items|current_items|items_to_eject|minecraft:bundle_contents|minecraft:charged_projectiles)\\[\\d+\\]"
            + "|equipment/[^/]+|item|Item|Book|RecordItem|FireworksItem|weapon|SaddlebagsItem|FeedItem|minecraft:use_remainder)");
    private static final Pattern DAMAGEABLE = Pattern.compile(
            ".*_(pickaxe|axe|hoe|sword|shovel|boots|leggings|chestplate|helmet|gloves|pendant|parachute)|minecraft:(shield|shears)");
    private static final Pattern ENTITY_LIST = Pattern.compile(".*/(block_entities|Entities|entities|Passengers)\\[\\d+\\]");
    private static final Set<String> STACK_FIELDS = Set.of("id", "count", "components", "Slot");
    private static final String ARCHIVE = "aether_ii_archive";

    record Rule(String name, String kind, String target) {}
    private final Map<String, Rule> rules = new HashMap<>();
    private final boolean substitute, souvenirs;
    private int mapped, archived, blocked, warnings, obsolete;
    private String location;

    AetherMigration(boolean substitute, boolean souvenirs) throws IOException {
        this.substitute = substitute;
        this.souvenirs = souvenirs;
        List<String> lines;
        try (var bundled = AetherMigration.class.getResourceAsStream("/aether-ii-items.tsv")) {
            lines = bundled == null ? Files.readAllLines(Path.of("docs", "aether-ii-items.tsv"))
                    : new BufferedReader(new InputStreamReader(bundled, java.nio.charset.StandardCharsets.UTF_8)).lines().toList();
        }
        if (lines.size() != 822) throw new IOException("需要 alpha.4.2 的完整 821 项物品映射表");
        for (String line : lines.subList(1, lines.size())) {
            String[] cols = line.split("\t");
            if (cols.length != 4 || !cols[0].startsWith(OLD)
                    || !cols[3].matches("-|(?:aether|minecraft):[a-z0-9_]+")
                    || rules.put(cols[0], new Rule(cols[1], cols[2], cols[3])) != null)
                throw new IOException("映射表错误 " + line);
        }
    }

    public static void main(String[] args) throws IOException {
        var positional = new ArrayList<>(Arrays.asList(args));
        boolean substitute = positional.remove("--substitute"), souvenirs = positional.remove("--souvenirs");
        boolean scan = positional.size() == 2 && positional.getFirst().equals("scan");
        boolean copy = positional.size() == 3 && positional.getFirst().equals("copy");
        if (!scan && !copy) {
            System.err.println("从项目根目录运行 java tools/aether-migration/AetherMigration.java "
                    + "scan <原存档> 或 copy <原存档> <新目录> [--substitute] [--souvenirs]");
            System.exit(2);
        }
        var app = new AetherMigration(substitute, souvenirs);
        app.run(Path.of(positional.get(1)), copy ? Path.of(positional.get(2)) : null);
        if (app.blocked != 0) System.exit(1);
    }

    void run(Path source, Path output) throws IOException {
        Path world = source.toRealPath();
        Path level = world.resolve("level.dat");
        if (!Files.isRegularFile(level, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("需要包含 level.dat 的存档目录");
        Path session = world.resolve("session.lock");
        try (var channel = Files.exists(session, LinkOption.NOFOLLOW_LINKS)
                ? FileChannel.open(session, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS) : null;
             var lock = channel == null ? null : channel.tryLock(0L, Long.MAX_VALUE, true)) {
            if (channel != null && lock == null) throw new IOException("存档正在使用，请先退出游戏并停服");
            if (readDat(level).root().get("Data").get("DataVersion").number(-1) != 4790)
                throw new IOException("仅支持 Minecraft 26.1.2（DataVersion 4790）");
            Path target = null;
            if (output != null) {
                Path abs = output.toAbsolutePath();
                target = abs.getParent().toRealPath().resolve(abs.getFileName()).normalize();
                if (target.startsWith(world) || Files.exists(target, LinkOption.NOFOLLOW_LINKS))
                    throw new IOException("新目录必须在原存档之外且尚不存在");
            }
            System.out.println("处理\t物品或对象\t名称\t数量\t目标或说明\t位置");
            Path staging = target == null ? null : Files.createTempDirectory(target.getParent(), ".aether-copy-");
            try {
                var files = collect(world, staging);
                for (Path file : files) {
                    location = file.toString();
                    try {
                        process(world.resolve(file), staging == null ? null : staging.resolve(file), file);
                    } catch (IOException ex) {
                        throw new IOException(file + " " + ex.getMessage(), ex);
                    }
                }
                System.err.printf("可转换 %d 堆，纪念纸 %d 堆，需先处理 %d 处，警告 %d 处。%n", mapped, archived, blocked, warnings);
                if (obsolete > 0) {
                    System.err.printf("副本中将移除 %d 条已失效的 II 附件、属性、状态效果或配方记录。%n", obsolete);
                }
                if (staging != null && blocked == 0) {
                    Files.move(staging, target);
                    staging = null;
                    System.err.println("已生成副本 " + target + "，请仅在副本中验证。");
                } else if (staging != null) {
                    System.err.println("未生成副本，请先解决报告中的阻塞项。");
                }
            } finally {
                if (staging != null) {
                    // Only our private staging directory is eligible for cleanup.
                    try (var paths = Files.walk(staging)) {
                        for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
                    }
                }
            }
        }
    }

    private List<Path> collect(Path world, Path staging) throws IOException {
        var files = new ArrayList<Path>();
        Files.walkFileTree(world, new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Path name = world.relativize(dir);
                if (name.equals(SKIP)) {
                    System.err.println("跳过旧维度 " + name + "（其中的物品不迁移）");
                    return FileVisitResult.SKIP_SUBTREE;
                }
                if (staging != null && !dir.equals(world)) Files.createDirectory(staging.resolve(name));
                return FileVisitResult.CONTINUE;
            }

            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (!attrs.isRegularFile()) throw new IOException("拒绝符号链接或非常规文件 " + file);
                Path name = world.relativize(file);
                if (name.equals(Path.of("session.lock"))) return FileVisitResult.CONTINUE;
                if (staging != null) Files.copy(file, staging.resolve(name), LinkOption.NOFOLLOW_LINKS);
                String base = file.getFileName().toString();
                if (name.equals(Path.of("level.dat")) || name.equals(SETTINGS)
                        || base.endsWith(".dat") && (Path.of("players", "data").equals(name.getParent())
                            || Path.of("playerdata").equals(name.getParent()))
                        || REGION.matcher(base).matches() && isWorldRegion(name))
                    files.add(name);
                return FileVisitResult.CONTINUE;
            }
        });
        return files;
    }

    // Avoid rewriting unrelated mods' databases and region files in nested save backups.
    private static boolean isWorldRegion(Path file) {
        Path parent = file.getParent();
        if (parent == null || !(parent.endsWith("region") || parent.endsWith("entities"))) return false;
        return file.getNameCount() == 2
                || file.getNameCount() == 3 && (file.startsWith("DIM-1") || file.startsWith("DIM1"))
                || file.getNameCount() >= 5 && file.startsWith("dimensions");
    }

    private static Nbt readDat(Path file) throws IOException {
        try (var in = Files.newInputStream(file)) {
            return Nbt.read(Nbt.decompress(in, 1));
        }
    }

    private void process(Path source, Path copy, Path name) throws IOException {
        if (name.toString().endsWith(".mca")) {
            Anvil.visit(source, copy, (root, chunk) -> {
                location = name + chunk;
                int before = mapped + archived;
                walkChunk(root);
                int previous = obsolete;
                if (name.getParent().endsWith("entities")) {
                    root.get("Entities").elements().forEach(this::cleanEntity);
                }
                return before != mapped + archived || previous != obsolete;
            });
            return;
        }
        Nbt nbt = readDat(source);
        boolean changed;
        if (name.equals(SETTINGS)) {
            var dimensions = nbt.root().get("data").get("dimensions");
            if (dimensions.get("minecraft:overworld").type() != 10)
                throw new IOException("未知的世界生成设置格式");
            changed = dimensions.fields().remove(DIMENSION) != null;
            if (changed) report("维度", DIMENSION, 0, "从副本世界生成设置移除", "");
        } else {
            int before = mapped + archived;
            var player = name.equals(Path.of("level.dat")) ? nbt.root().get("Data").get("Player") : nbt.root();
            if (player.get("Dimension").str().startsWith(OLD) || referencesOld(player.get("respawn"))) {
                stop(DIMENSION, 0, "玩家或重生点仍在天境 II，请回主世界并重置重生点", "");
            }
            walk(player, "", false);
            int previous = obsolete;
            cleanEntity(player);
            cleanEntity(player.get("RootVehicle").get("Entity"));
            cleanEntity(player.get("ShoulderEntityLeft"));
            cleanEntity(player.get("ShoulderEntityRight"));
            player.get("ender_pearls").elements().forEach(this::cleanEntity);
            for (String key : List.of("recipes", "toBeDisplayed")) {
                removeOldEntries(player.get("recipeBook").get(key), true);
            }
            changed = before != mapped + archived || previous != obsolete;
        }
        if (!changed) return;
        if (copy == null) nbt.validateOutput();
        else Files.write(copy, nbt.compress(true), StandardOpenOption.TRUNCATE_EXISTING);
    }

    // Run only after walking inventories. Occupied II-only slots still block the entire copy.
    // Unknown attribute IDs can prevent an entity's complete attribute list from decoding.
    private void cleanEntity(Nbt.Tag entity) {
        var attachments = entity.get("neoforge:attachments");
        if (attachments.type() == 10) {
            int size = attachments.fields().size();
            attachments.fields().keySet().removeIf(key -> key.startsWith(OLD));
            obsolete += size - attachments.fields().size();
        }
        var attributes = entity.get("attributes");
        removeOldEntries(attributes, false);
        for (var attribute : attributes.elements()) removeOldEntries(attribute.get("modifiers"), false);
        removeOldEntries(entity.get("active_effects"), false);
        entity.get("Passengers").elements().forEach(this::cleanEntity);
    }

    private void removeOldEntries(Nbt.Tag list, boolean stringIds) {
        var entries = list.elements();
        if (entries.isEmpty()) return;
        int size = entries.size();
        entries.removeIf(entry -> (stringIds ? entry : entry.get("id")).str().startsWith(OLD));
        obsolete += size - entries.size();
    }

    private void walkChunk(Nbt.Tag root) throws IOException {
        for (var entry : root.fields().entrySet()) {
            if (entry.getKey().equals("minecraft:custom_data")) continue;
            if (!entry.getKey().equals("block_entities")) {
                walk(entry.getValue(), "/" + entry.getKey(), entry.getKey().startsWith(OLD));
                continue;
            }
            int index = 0;
            for (var entity : entry.getValue().elements()) {
                // II barrels and shelves reuse the vanilla block entity type, but their blocks disappear.
                String id = entity.get("id").str();
                boolean retiring = (id.equals("minecraft:barrel") || id.equals("minecraft:shelf"))
                        && Anvil.blockAt(root, entity).startsWith(OLD);
                walk(entity, "/block_entities[" + index++ + "]", retiring);
            }
        }
    }

    private void walk(Nbt.Tag node, String path, boolean retiring) {
        int index = 0;
        for (var child : node.elements()) walk(child, path + "[" + index++ + "]", retiring);
        if (node.type() != 10) return;
        String id = node.get("id").str();
        if (node.get("x").type() == 3 && node.get("y").type() == 3 && node.get("z").type() == 3)
            path += "(" + node.get("x").value() + "," + node.get("y").value() + "," + node.get("z").value() + ")";
        if (node.get("Slot").type() != 0) path += " Slot=" + node.get("Slot").value();

        boolean shape = !id.isEmpty() && STACK_FIELDS.containsAll(node.fields().keySet());
        if (shape && (node.get("count").type() != 0 || node.get("Slot").type() != 0
                || node.get("components").type() == 10 || STACK_PATH.matcher(path).matches())) {
            if (retiring) {
                stop(id, node.get("count").number(1), "从 II 容器、生物或饰品栏移到原版箱子", path);
            } else {
                stack(node, id, path);
            }
            return;
        }
        if (id.startsWith(OLD) || node.get("Name").str().startsWith(OLD)) {
            String value = id.isEmpty() ? node.get("Name").str() : id;
            if (node.get("count").type() != 0 || node.get("Count").type() != 0 || node.get("Slot").type() != 0
                    || STACK_PATH.matcher(path).matches()) {
                stop(value, 0, "无法安全识别的物品格式", path);
                return;
            }
            // Attribute modifiers and effects also have 'id' and occur on nearly every mob.
            if (id.isEmpty() || ENTITY_LIST.matcher(path).matches() || node.get("x").type() == 3 || node.get("Pos").type() == 9) {
                warnings++;
                report("警告", value, 0, "II 方块或实体不会保留", path);
            }
            retiring = true;
        }
        for (var field : node.fields().entrySet()) {
            String key = field.getKey();
            if (key.equals("minecraft:custom_data") || key.equals("last_items") && path.endsWith("/aether_ii:accessories")) continue;
            walk(field.getValue(), path + "/" + key, retiring || key.startsWith(OLD));
        }
    }

    private void stack(Nbt.Tag stack, String id, String path) {
        int count = stack.get("count").number(1);
        boolean old = id.startsWith(OLD);
        var components = stack.get("components");
        if (!old && components.fields().isEmpty()) return;
        Rule rule = rules.getOrDefault(id, new Rule(id, "未知", "-"));
        if (old && (count <= 0 || count > 64 || components.type() != 0 && components.type() != 10
                || stack.get("count").type() != 0 && stack.get("count").type() != 3)) {
            stop(id, count, "异常堆叠或组件格式", path);
            return;
        }
        if (old && (rule.target.equals("-") || !substitute && rule.kind.equals("近似"))) {
            if (!souvenirs) {
                stop(id, count, rule.kind.equals("近似") ? "可选近似 " + rule.target : "无对应，移出或转纪念纸", path);
                return;
            }
            var original = Nbt.Tag.compound();
            original.fields().putAll(stack.fields());
            var custom = Nbt.Tag.compound();
            custom.fields().put(ARCHIVE, original);
            var paper = Nbt.Tag.compound();
            paper.fields().put("minecraft:custom_data", custom);
            paper.fields().put("minecraft:custom_name", Nbt.Tag.text("天境 II · " + rule.name));
            stack.fields().put("id", Nbt.Tag.text("minecraft:paper"));
            stack.fields().put("components", paper);
            archived++;
            report("纪念纸", id, count, rule.name + "（内含物一并封存）", path);
            return;
        }
        String target = rule.target;
        if (id.equals("aether_ii:moa_egg")) {
            target = switch (components.get("aether_ii:moa_egg_type").get("feather_color").str()) {
                case "white" -> "aether:white_moa_egg";
                case "black", "classic_black" -> "aether:black_moa_egg";
                default -> "aether:blue_moa_egg";
            };
        }
        if (old && !validStackSize(id, target, count, components, path)) return;
        int before = blocked;
        var removed = Nbt.Tag.compound();
        for (String key : List.copyOf(components.fields().keySet())) {
            if (key.equals("minecraft:custom_data")) continue;
            if (key.startsWith(OLD) || key.startsWith("!" + OLD)) {
                removed.fields().put(key, components.fields().remove(key));
                continue;
            }
            Nbt.Tag component = components.get(key);
            int previous = blocked;
            walk(component, path + "/components/" + key, false);
            if (previous == blocked && referencesOld(component, key)) {
                stop(id, count, "其他组件仍引用 II，请先拆分或移出 " + key, path);
            }
        }
        if (before != blocked) return;
        if (!old && removed.fields().isEmpty()) return;
        if (!removed.fields().isEmpty()) {
            var custom = components.fields().computeIfAbsent("minecraft:custom_data", ignored -> Nbt.Tag.compound());
            if (custom.type() != 10 || custom.fields().containsKey(ARCHIVE)
                    || components.fields().containsKey("!minecraft:custom_data")) {
                stop(id, count, "自定义数据冲突", path);
                return;
            }
            custom.fields().put(ARCHIVE, removed);
        }
        if (old) {
            stack.fields().put("id", Nbt.Tag.text(target));
            adjustDamage(id, components);
        }
        mapped++;
        String note = removed.fields().isEmpty() ? "" : "（封存组件 " + removed.fields().keySet() + "）";
        report(old ? rule.kind : "组件", id, count, (old ? target : id) + note, path);
    }

    private boolean validStackSize(String id, String target, int count, Nbt.Tag patch, String path) {
        int limit = maxStack(target);
        var override = patch.get("minecraft:max_stack_size");
        boolean removed = patch.fields().containsKey("!minecraft:max_stack_size");
        // ItemInstance defaults to 1 when the component is removed. A patch can also lower a target's limit.
        int effective = removed ? 1 : override.number(limit);
        boolean damageable = patch.fields().containsKey("minecraft:max_damage")
                || DAMAGEABLE.matcher(target).matches() && !patch.fields().containsKey("!minecraft:max_damage");
        if (override.type() != 0 && (removed || override.type() != 3) || effective < 1 || effective > 99
                || damageable && effective > 1) {
            stop(id, count, "堆叠上限组件无效或与耐久组件冲突 " + target, path);
            return false;
        }
        limit = Math.min(limit, effective);
        if (count > limit) {
            stop(id, count, "请拆成每堆最多 " + limit + " 个再迁移到 " + target, path);
            return false;
        }
        return true;
    }

    private static int maxStack(String target) {
        if (target.equals("aether:skyroot_bucket") || target.endsWith("_sign")
                || target.equals("minecraft:egg") || target.equals("minecraft:snowball")) return 16;
        if (DAMAGEABLE.matcher(target).matches() || target.endsWith("_bed") || target.endsWith("_bucket")
                || target.startsWith("aether:music_disc_")
                || Set.of("minecraft:bundle", "minecraft:saddle",
                    "aether:aether_portal_frame", "aether:golden_dart_shooter").contains(target)) return 1;
        return 64;
    }

    private static void adjustDamage(String id, Nbt.Tag patch) {
        int damage = patch.get("minecraft:damage").number(-1);
        if (damage < 0 || patch.fields().containsKey("minecraft:max_damage")) return;
        // Source/target durability ratios from the two mods' tool and armor materials.
        int[] ratio = switch (id.substring(OLD.length())) {
            case "neptune_helmet", "neptune_chestplate", "neptune_leggings", "neptune_boots", "sentry_boots" -> new int[]{15, 33};
            case "zanite_gloves" -> new int[]{250, 195};
            case "neptune_gloves" -> new int[]{250, 429};
            case "gravitite_gloves" -> new int[]{1561, 429};
            case "beast_pelt_gloves" -> new int[]{59, 65};
            case "zanite_pendant" -> new int[]{98, 250};
            case "cold_aercloud_glider" -> new int[]{1, 5};
            case "golden_aercloud_glider" -> new int[]{20, 30};
            case "skyroot_shield" -> new int[]{336, 59};
            case "burrukai_plate_shield" -> new int[]{336, 131};
            case "zanite_shield" -> new int[]{336, 250};
            case "gravitite_shield", "arkenium_shield" -> new int[]{336, 1561};
            case "dart_shooter" -> null;
            default -> new int[]{1, 1};
        };
        if (ratio == null) patch.fields().remove("minecraft:damage");
        else patch.fields().put("minecraft:damage", Nbt.Tag.integer(Math.toIntExact((long) damage * ratio[0] / ratio[1])));
    }

    private static boolean referencesOld(Nbt.Tag tag) {
        return referencesOld(tag, "");
    }

    private static boolean referencesOld(Nbt.Tag tag, String key) {
        if (tag.type() == 8) {
            // Names and lore can literally contain item IDs. Still inspect structured text (e.g. hover events).
            if (key.equals("minecraft:custom_name") || key.equals("minecraft:item_name") || key.equals("minecraft:lore")
                    || key.equals("text") || key.equals("translate")) return false;
            return tag.str().startsWith(OLD) || tag.str().startsWith("#" + OLD);
        }
        for (var entry : tag.fields().entrySet()) {
            if (entry.getKey().equals("minecraft:custom_data")) continue;
            if (entry.getKey().startsWith(OLD) || referencesOld(entry.getValue(), entry.getKey())) return true;
        }
        for (var element : tag.elements()) if (referencesOld(element, key)) return true;
        return false;
    }

    private void stop(String id, int count, String reason, String path) {
        ++blocked;
        report("阻塞", id, count, reason, path);
    }

    private void report(String kind, String id, int count, String detail, String path) {
        String name = rules.containsKey(id) ? rules.get(id).name : "";
        System.out.println(String.join("\t", kind, id, name, String.valueOf(count), detail, location + path));
    }
}
