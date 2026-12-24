import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.regex.Pattern;

/** Standalone, offline Aether II alpha.4.2 -> Aether I item migration for Minecraft 26.1.2. */
public class AetherMigration {
    private static final String USAGE = """
            Aether II -> Aether I item migration for Minecraft 26.1.2
            Usage:
              java -jar aether-migration-26.1.2.jar scan <world> [--substitute] [--souvenirs]
              java -jar aether-migration-26.1.2.jar copy <world> <new-directory> [--substitute] [--souvenirs]

            Close the world and back it up first. Scan never writes to the world.
            Copy creates a new world without the Aether II dimension or its contents.
            AE2 item cell contents and partition filters are processed automatically.
              --substitute  Allow approximate item replacements.
              --souvenirs   Archive remaining unmatched stacks as named paper.
            Redirect stdout to a TSV file for the report. Status messages go to stderr.
            Exit codes: 0 success, 1 blocked or failed, 2 invalid arguments.
            """;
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
    private static final String CELL_INV = "ae2:storage_cell_inv";
    private static final String CELL_CONFIG = "ae2:storage_cell_config_inv";
    private static final Set<String> CELL_FIELDS = Set.of("#t", "#", "id", "components");
    private static final Set<String> BEE_ATTACHMENTS = Set.of(
            OLD + "accessories", OLD + "damage_system", OLD + "effects_system");
    private static final String ARCHIVE = "aether_ii_archive";

    record Rule(String name, String kind, String target) {}
    private enum Source { STACK, CELL, FILTER }
    private final Map<String, Rule> rules = new HashMap<>();
    private final boolean substitute, souvenirs;
    private int mapped, archived, blocked, warnings, obsolete;
    private int cellEntries, mergedEntries, filters;
    private String location;

    AetherMigration(boolean substitute, boolean souvenirs) throws IOException {
        this.substitute = substitute;
        this.souvenirs = souvenirs;
        List<String> lines;
        try (var bundled = AetherMigration.class.getResourceAsStream("/aether-ii-items.tsv")) {
            lines = bundled == null ? Files.readAllLines(Path.of("docs", "aether-ii-items.tsv"))
                    : new BufferedReader(new InputStreamReader(bundled, java.nio.charset.StandardCharsets.UTF_8)).lines().toList();
        }
        if (lines.size() != 822) throw new IOException("Expected 821 item mappings for Aether II alpha.4.2.");
        for (String line : lines.subList(1, lines.size())) {
            String[] cols = line.split("\t");
            if (cols.length != 4 || !cols[0].startsWith(OLD) || cols[1].isBlank()
                    || !Set.of("Exact", "Equivalent", "Substitute", "Unmapped").contains(cols[2])
                    || cols[2].equals("Unmapped") != cols[3].equals("-")
                    || !cols[3].matches("-|(?:aether|minecraft):[a-z0-9_]+")
                    || rules.put(cols[0], new Rule(cols[1], cols[2], cols[3])) != null)
                throw new IOException("Invalid item mapping: " + line);
        }
    }

    public static void main(String[] args) {
        if (args.length == 1 && (args[0].equals("--help") || args[0].equals("-h"))) {
            System.out.print(USAGE);
            return;
        }
        var positional = new ArrayList<>(Arrays.asList(args));
        boolean substitute = positional.remove("--substitute"), souvenirs = positional.remove("--souvenirs");
        boolean scan = positional.size() == 2 && positional.getFirst().equals("scan");
        boolean copy = positional.size() == 3 && positional.getFirst().equals("copy");
        if ((!scan && !copy) || positional.stream().anyMatch(arg -> arg.startsWith("--"))) {
            System.err.print(USAGE);
            System.exit(2);
        }
        try {
            var app = new AetherMigration(substitute, souvenirs);
            app.run(Path.of(positional.get(1)), copy ? Path.of(positional.get(2)) : null);
            if (app.blocked != 0) System.exit(1);
        } catch (IOException | IllegalArgumentException ex) {
            System.err.println("Error: " + printable(errorMessage(ex)));
            System.exit(1);
        }
    }

    private static String errorMessage(Exception ex) {
        return switch (ex) {
            case NoSuchFileException e -> "File or directory not found: " + e.getFile();
            case AccessDeniedException e -> "Access denied: " + e.getFile();
            case FileAlreadyExistsException e -> "Path already exists: " + e.getFile();
            case InvalidPathException e -> "Invalid path: " + e.getInput();
            case EOFException e -> "Unexpected end of file.";
            default -> Objects.toString(ex.getMessage(), ex.getClass().getSimpleName());
        };
    }

    // Escape only displayed data. Keep original Unicode paths and NBT values intact.
    private static String printable(String text) {
        var result = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= ' ' && c <= '~') result.append(c);
            else result.append("\\u").append(HexFormat.of().withUpperCase().toHexDigits(c));
        }
        return result.toString();
    }

    void run(Path source, Path output) throws IOException {
        Path world = source.toRealPath();
        Path level = world.resolve("level.dat");
        if (!Files.isRegularFile(level, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Select a world directory containing level.dat.");
        Path session = world.resolve("session.lock");
        try (var channel = Files.exists(session, LinkOption.NOFOLLOW_LINKS)
                ? FileChannel.open(session, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS) : null;
             var lock = channel == null ? null : channel.tryLock(0L, Long.MAX_VALUE, true)) {
            if (channel != null && lock == null) throw new IOException("World is in use. Quit Minecraft and stop the server first.");
            if (readDat(level).root().get("Data").get("DataVersion").number(-1) != 4790)
                throw new IOException("Only Minecraft 26.1.2 (DataVersion 4790) is supported.");
            Path target = null;
            if (output != null) {
                Path abs = output.toAbsolutePath();
                if (abs.getParent() == null) throw new IOException("The output directory cannot be a filesystem root.");
                target = abs.getParent().toRealPath().resolve(abs.getFileName()).normalize();
                if (target.startsWith(world) || Files.exists(target, LinkOption.NOFOLLOW_LINKS))
                    throw new IOException("Choose a new directory outside the source world. It must not already exist.");
            }
            System.out.println("Action\tID\tName\tCount\tTarget or reason\tLocation");
            Path staging = target == null ? null : Files.createTempDirectory(target.getParent(), ".aether-copy-");
            try {
                var files = collect(world, staging);
                for (Path file : files) {
                    location = file.toString();
                    try {
                        process(world.resolve(file), staging == null ? null : staging.resolve(file), file);
                    } catch (IOException ex) {
                        throw new IOException(file + ": " + errorMessage(ex), ex);
                    }
                }
                System.err.printf(Locale.ROOT, "Mapped stacks: %d, souvenir stacks: %d, blockers: %d, warnings: %d%n",
                        mapped, archived, blocked, warnings);
                if (cellEntries != 0 || filters != 0) {
                    System.err.printf(Locale.ROOT, "AE2 entries included above: %d, merged entries: %d, partition filters updated: %d%n",
                            cellEntries, mergedEntries, filters);
                }
                if (obsolete > 0) {
                    System.err.printf(Locale.ROOT, "Obsolete Aether II records to remove from the copy: %d (attachments, attributes, effects or recipes).%n", obsolete);
                }
                if (staging != null && blocked == 0) {
                    Files.move(staging, target);
                    staging = null;
                    System.err.println("Created copy at " + printable(target.toString()) + ". Verify the copy only.");
                } else if (staging != null) {
                    System.err.println("No copy created. Resolve the entries marked Blocked and try again.");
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
                    System.err.println("Skipping the old dimension " + name + ". Items there will not be migrated.");
                    return FileVisitResult.SKIP_SUBTREE;
                }
                if (staging != null && !dir.equals(world)) Files.createDirectory(staging.resolve(name));
                return FileVisitResult.CONTINUE;
            }

            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (!attrs.isRegularFile()) throw new IOException("Refusing to follow a symbolic link or special file: " + file);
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
                int before = mapped + archived + filters;
                walkChunk(root);
                int previous = obsolete;
                if (name.getParent().endsWith("entities")) {
                    root.get("Entities").elements().forEach(this::cleanEntity);
                }
                return before != mapped + archived + filters || previous != obsolete;
            });
            return;
        }
        Nbt nbt = readDat(source);
        boolean changed;
        if (name.equals(SETTINGS)) {
            var dimensions = nbt.root().get("data").get("dimensions");
            if (dimensions.get("minecraft:overworld").type() != 10)
                throw new IOException("Unrecognized world generation settings.");
            changed = dimensions.fields().remove(DIMENSION) != null;
            if (changed) report("Dimension", DIMENSION, 0, "Remove from the copy's world generation settings", "");
        } else {
            int before = mapped + archived + filters;
            var player = name.equals(Path.of("level.dat")) ? nbt.root().get("Data").get("Player") : nbt.root();
            if (player.get("Dimension").str().startsWith(OLD) || referencesOld(player.get("respawn"))) {
                stop(DIMENSION, 0, "Player or respawn point is still in Aether II. Return to the Overworld and reset the respawn point.", "");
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
            changed = before != mapped + archived + filters || previous != obsolete;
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

    // A hive item stores actual entities in minecraft:bees. Only clean vanilla bees after
    // walk() has checked their inventories. Leave unfamiliar data for the reference check.
    private int cleanStoredBees(Nbt.Tag bees) {
        int cleaned = 0;
        for (var occupant : bees.elements()) {
            var bee = occupant.get("entity_data");
            if (!bee.get("id").str().equals("minecraft:bee")) continue;
            var attachments = bee.get("neoforge:attachments").fields();
            if (attachments.keySet().stream().anyMatch(k -> k.startsWith(OLD) && !BEE_ATTACHMENTS.contains(k))) continue;
            int previous = obsolete;
            cleanEntity(bee);
            if (obsolete != previous) cleaned++;
        }
        return cleaned;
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
                stop(id, node.get("count").number(1), "Move this item from the Aether II container, mob or accessory slot to a vanilla chest.", path);
            } else {
                stack(node, id, path, Source.STACK, node.get("count").number(1));
            }
            return;
        }
        if (id.startsWith(OLD) || node.get("Name").str().startsWith(OLD)) {
            String value = id.isEmpty() ? node.get("Name").str() : id;
            if (node.get("count").type() != 0 || node.get("Count").type() != 0 || node.get("Slot").type() != 0
                    || STACK_PATH.matcher(path).matches()) {
                stop(value, 0, "Unrecognized item format. Cannot migrate safely.", path);
                return;
            }
            // Attribute modifiers and effects also have 'id' and occur on nearly every mob.
            if (id.isEmpty() || ENTITY_LIST.matcher(path).matches() || node.get("x").type() == 3 || node.get("Pos").type() == 9) {
                warnings++;
                report("Warning", value, 0, "This Aether II block or entity will not be preserved.", path);
            }
            retiring = true;
        }
        for (var field : node.fields().entrySet()) {
            String key = field.getKey();
            if (key.equals("minecraft:custom_data") || key.equals("last_items") && path.endsWith("/aether_ii:accessories")) continue;
            walk(field.getValue(), path + "/" + key, retiring || key.startsWith(OLD));
        }
    }

    private record CellKey(String id, Map<String, Nbt.Tag> components) {
        static CellKey of(Nbt.Tag entry) {
            String id = entry.get("id").str();
            var patch = entry.get("components").fields();
            // Scaling damage can turn a small value into the target's default of zero.
            if (DAMAGEABLE.matcher(id).matches() && patch.containsKey("minecraft:damage")
                    && patch.get("minecraft:damage").equals(Nbt.Tag.integer(0))) {
                patch = new HashMap<>(patch);
                patch.remove("minecraft:damage");
            }
            return new CellKey(id, patch);
        }
    }

    // AE2 26.1 GenericStack stores a single item key with a separate long quantity (#).
    // Its nullable partition list uses the same format, but the slots must never be compacted.
    private void migrateCell(String cellId, Nbt.Tag inventory, String path, boolean filter) {
        if (inventory.type() != 9 || ((Nbt.Sequence) inventory.value()).type() != 10) {
            stop(cellId, 0, "Unsupported AE2 cell inventory format.", path);
            return;
        }
        Map<CellKey, Nbt.Tag> byKey = new HashMap<>();
        long total = 0;
        int index = 0;
        var iterator = inventory.elements().listIterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            String slot = path + "[" + index++ + "]";
            if (filter && entry.fields().isEmpty()) continue;
            if (!entry.get("#t").str().equals("ae2:i")) {
                if (referencesOld(entry)) stop(cellId, 0, "Unsupported AE2 key type referencing Aether II.", slot);
                continue;
            }
            String id = entry.get("id").str();
            var components = entry.get("components");
            if (id.isEmpty() || !CELL_FIELDS.containsAll(entry.fields().keySet()) || entry.get("#").type() != 4
                    || components.type() != 0 && components.type() != 10) {
                stop(cellId, 0, "Invalid AE2 item key or quantity.", slot);
                continue;
            }
            long amount = (long) entry.get("#").value();
            if (amount < 0 || !filter && (amount == 0 || amount > Long.MAX_VALUE - total)) {
                stop(id, amount, "Invalid or overflowing AE2 item quantity.", slot);
                return;
            }
            if (referencesOld(entry)) {
                // Keep AE2 metadata outside the ItemStack and any souvenir's archived data.
                var item = Nbt.Tag.compound();
                item.fields().put("id", entry.get("id"));
                item.fields().put("count", Nbt.Tag.integer(1));
                if (components.type() != 0) item.fields().put("components", components);
                int before = blocked;
                stack(item, id, slot, filter ? Source.FILTER : Source.CELL, filter ? 0 : amount);
                if (blocked != before) continue;
                entry.fields().put("id", item.get("id"));
                if (item.get("components").type() != 0) entry.fields().put("components", item.get("components"));
            }
            if (filter) continue;
            total += amount;
            // BasicCellInventory loads keys with put(), so duplicate keys would overwrite one another.
            // Include existing vanilla items even when they precede the item being migrated.
            var first = byKey.putIfAbsent(CellKey.of(entry), entry);
            if (first != null) {
                long sum = Math.addExact((long) first.get("#").value(), amount);
                first.fields().put("#", Nbt.Tag.longTag(sum));
                iterator.remove();
                mergedEntries++;
            }
        }
    }

    private void stack(Nbt.Tag stack, String id, String path, Source source, long count) {
        boolean old = id.startsWith(OLD);
        var components = stack.get("components");
        if (!old && components.fields().isEmpty()) return;
        Rule rule = rules.getOrDefault(id, new Rule(id, "Unknown", "-"));
        if (old && (source == Source.STACK && (count <= 0 || count > 64) || components.type() != 0 && components.type() != 10
                || stack.get("count").type() != 0 && stack.get("count").type() != 3)) {
            stop(id, count, "Invalid stack count or component format.", path);
            return;
        }
        if (old && (rule.target.equals("-") || !substitute && rule.kind.equals("Substitute"))) {
            if (!souvenirs) {
                stop(id, count, rule.kind.equals("Substitute") ? "Use --substitute to convert to " + rule.target : "No equivalent. Remove the item or use --souvenirs.", path);
                return;
            }
            var original = Nbt.Tag.compound();
            original.fields().putAll(stack.fields());
            var custom = Nbt.Tag.compound();
            custom.fields().put(ARCHIVE, original);
            var paper = Nbt.Tag.compound();
            paper.fields().put("minecraft:custom_data", custom);
            paper.fields().put("minecraft:custom_name", Nbt.Tag.text("Aether II - " + rule.name));
            stack.fields().put("id", Nbt.Tag.text("minecraft:paper"));
            stack.fields().put("components", paper);
            converted(source, true, "Souvenir", id, count, "minecraft:paper (item and contents archived)", path);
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
        if (old && !validStackSize(id, target, count, source, components, path)) return;
        int before = blocked;
        int cleanedBees = 0;
        var removed = Nbt.Tag.compound();
        for (String key : List.copyOf(components.fields().keySet())) {
            if (key.equals("minecraft:custom_data")) continue;
            if (key.startsWith(OLD) || key.startsWith("!" + OLD)) {
                removed.fields().put(key, components.fields().remove(key));
                continue;
            }
            Nbt.Tag component = components.get(key);
            int previous = blocked;
            String componentPath = path + "/components/" + key;
            if (key.equals(CELL_INV) || key.equals(CELL_CONFIG)) {
                if (!referencesOld(component)) continue;
                migrateCell(id, component, componentPath, key.equals(CELL_CONFIG));
            } else {
                walk(component, componentPath, false);
                if (previous == blocked && key.equals("minecraft:bees")) {
                    cleanedBees = cleanStoredBees(component);
                }
            }
            if (previous == blocked && referencesOld(component, key)) {
                stop(id, count, "Remove or separate this component that still references Aether II: " + key, path);
            }
        }
        if (before != blocked) return;
        if (!old && removed.fields().isEmpty() && cleanedBees == 0) return;
        if (!removed.fields().isEmpty()) {
            var custom = components.fields().computeIfAbsent("minecraft:custom_data", ignored -> Nbt.Tag.compound());
            if (custom.type() != 10 || custom.fields().containsKey(ARCHIVE)
                    || components.fields().containsKey("!minecraft:custom_data")) {
                stop(id, count, "Custom data conflict. Cannot safely archive components.", path);
                return;
            }
            custom.fields().put(ARCHIVE, removed);
        }
        if (old) {
            stack.fields().put("id", Nbt.Tag.text(target));
            adjustDamage(id, components);
        }
        String note = removed.fields().isEmpty() ? "" : " (archived components: " + removed.fields().keySet() + ")";
        if (cleanedBees != 0) note += " (cleared obsolete Aether II data from " + cleanedBees
                + (cleanedBees == 1 ? " stored bee)" : " stored bees)");
        converted(source, false, old ? rule.kind : "Components", id, count, (old ? target : id) + note, path);
    }

    private void converted(Source source, boolean souvenir, String action, String id, long count, String detail, String path) {
        if (source == Source.FILTER) {
            filters++;
            report("Filter", id, 0, detail, path);
            return;
        }
        if (source == Source.CELL) cellEntries++;
        if (souvenir) archived++;
        else mapped++;
        report(action, id, count, detail, path);
    }

    private boolean validStackSize(String id, String target, long count, Source source, Nbt.Tag patch, String path) {
        int limit = maxStack(target);
        var override = patch.get("minecraft:max_stack_size");
        boolean removed = patch.fields().containsKey("!minecraft:max_stack_size");
        // ItemInstance defaults to 1 when the component is removed. A patch can also lower a target's limit.
        int effective = removed ? 1 : override.number(limit);
        boolean damageable = patch.fields().containsKey("minecraft:max_damage")
                || DAMAGEABLE.matcher(target).matches() && !patch.fields().containsKey("!minecraft:max_damage");
        if (override.type() != 0 && (removed || override.type() != 3) || effective < 1 || effective > 99
                || damageable && effective > 1) {
            stop(id, count, "Invalid stack limit or conflict with durability for " + target, path);
            return false;
        }
        limit = Math.min(limit, effective);
        if (source == Source.STACK && count > limit) {
            stop(id, count, "Split into stacks of at most " + limit + " before converting to " + target, path);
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

    private void stop(String id, long count, String reason, String path) {
        ++blocked;
        report("Blocked", id, count, reason, path);
    }

    private void report(String kind, String id, long count, String detail, String path) {
        String name = rules.containsKey(id) ? rules.get(id).name : "";
        System.out.println(String.join("\t", kind, printable(id), printable(name), String.valueOf(count),
                printable(detail), printable(location + path)));
    }
}
