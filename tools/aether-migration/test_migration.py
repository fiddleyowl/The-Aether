"""End-to-end tests using synthetic saves. Requires a JDK 25 and Python 3.9+."""
import argparse
import csv
import gzip
import hashlib
import os
from pathlib import Path
import struct
import subprocess
import tempfile
import unittest
import zlib

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OLD = "aether_ii:"
DIM = OLD + "aether_holy_isles"
CELL = "ae2:item_storage_cell_4k"
CELL_INV = "ae2:storage_cell_inv"
CELL_CONFIG = "ae2:storage_cell_config_inv"
fixture = None


def integer(value):
    return struct.pack(">i", value)


def text(value):
    data = value.encode("utf-8")
    return struct.pack(">H", len(data)) + data


def tag(kind, name, value):
    return bytes([kind]) + text(name) + value


def string(name, value):
    return tag(8, name, text(value))


def compound(name, data):
    return tag(10, name, data + b"\0")


def contents(name, *entries):
    return tag(9, name, b"\x0a" + integer(len(entries)) + b"".join(e + b"\0" for e in entries))


def stack(item_id, count=1, *, slot=None, components=b""):
    fields = string("id", item_id) + tag(3, "count", integer(count))
    if slot is not None:
        fields += tag(1, "Slot", bytes([slot]))
    if components:
        fields += compound("components", components)
    return fields


def ae_key(item_id, amount, components=b"", key_type="ae2:i"):
    # AE2 26.1 GenericStack in an ME Drive. The quantity is independent of the item key.
    data = string("#t", key_type) + tag(4, "#", struct.pack(">q", amount)) + string("id", item_id)
    return data + (compound("components", components) if components else b"")


def dat(path, payload):
    path.parent.mkdir(exist_ok=True, parents=True)
    path.write_bytes(gzip.compress(compound("", payload)))


def region(path, chunks):
    path.parent.mkdir(exist_ok=True, parents=True)
    header = bytearray(8192)
    data = b""
    for index, (kind, nbt) in enumerate(chunks):
        payload = {1: gzip.compress, 2: zlib.compress, 3: bytes}[kind & 127](compound("", nbt))
        if kind & 128:
            # Region r.-1.1, first row.
            (path.parent / f"c.{index - 32}.32.mcc").write_bytes(payload)
            payload = b""
        header[4 * index:4 * index + 4] = integer((index + 2) * 256 + 1)
        record = integer(1 + len(payload)) + bytes([kind]) + payload
        assert len(record) <= 4096
        data += record.ljust(4096, b"\0")
    path.write_bytes(header + data)


def read_chunk(path, index):
    data = path.read_bytes()
    start = int.from_bytes(data[4 * index:4 * index + 3], "big") * 4096
    size, kind = struct.unpack_from(">IB", data, start)
    assert kind & 127 == 2
    payload = ((path.parent / f"c.{index - 32}.32.mcc").read_bytes()
               if kind & 128 else data[start + 5:start + 4 + size])
    return zlib.decompress(payload)


def digest(world):
    return {p.relative_to(world): hashlib.sha256(p.read_bytes()).digest()
            for p in world.rglob("*") if p.is_file()}


class MigrationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.classes = tempfile.TemporaryDirectory()
        subprocess.run(["javac", "-d", cls.classes.name, *HERE.glob("*.java")], check=True)

    @classmethod
    def tearDownClass(cls):
        cls.classes.cleanup()

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.world = Path(directory.name) / "原件"
        self.new = self.world.with_name("副本")
        self.player = Path("players/data/00000000-0000-0000-0000-000000000001.dat")
        self.region = Path("dimensions/minecraft/overworld/region/r.-1.1.mca")
        self.settings = Path("data/minecraft/world_gen_settings.dat")
        dat(self.world / "level.dat", compound("Data", tag(3, "DataVersion", integer(4790))))
        (self.world / "session.lock").write_bytes(b"lock")

    def invoke(self, *args):
        # Strict decoding covers both the TSV and diagnostics, even with a non-English locale.
        return subprocess.run(["java", "-Duser.language=zh", "-Duser.country=CN", "-cp",
                               self.classes.name, "AetherMigration", *args],
                              cwd=ROOT, capture_output=True, encoding="ascii")

    def cli(self, *args, success=True):
        before = digest(self.world)
        result = self.invoke(*args)
        self.assertEqual(result.returncode, 0 if success else 1, result.stdout + result.stderr)
        for line in result.stdout.splitlines():
            self.assertEqual(len(line.split("\t")), 6, line)
        self.assertEqual(before, digest(self.world))
        self.assertFalse(list(self.world.parent.glob(".aether-copy-*")))
        return result.stdout + result.stderr

    def test_help_and_errors(self):
        help_text = self.invoke("--help")
        self.assertEqual(help_text.returncode, 0)
        self.assertIn("scan <world>", help_text.stdout)
        self.assertIn("--souvenirs", help_text.stdout)
        self.assertFalse(help_text.stderr)
        invalid = self.invoke("copy", self.world, "--unknown")
        self.assertEqual(invalid.returncode, 2)
        self.assertEqual(invalid.stderr, help_text.stdout)
        self.assertFalse(invalid.stdout)
        missing = self.invoke("scan", self.new)
        self.assertEqual(missing.returncode, 1)
        self.assertFalse(missing.stdout)
        self.assertIn("File or directory not found", missing.stderr)
        self.assertIn(r"\u526F\u672C", missing.stderr)

    def test_ascii_report_and_unicode_data(self):
        key = "箱\t1\n"
        original = string("minecraft:custom_name", "我的方块")
        dat(self.world / self.player, contents(key, stack(OLD + "holystone", 5, components=original)))
        result = self.invoke("copy", self.world, self.new)
        self.assertEqual(result.returncode, 0, result.stderr)
        header, row = result.stdout.splitlines()
        self.assertEqual(header, "Action\tID\tName\tCount\tTarget or reason\tLocation")
        self.assertEqual(row.split("\t")[:5], ["Exact", OLD + "holystone", "Holystone", "5", "aether:holystone"])
        self.assertIn(r"\u7BB1\u00091\u000A", row)
        self.assertIn(r"\u526F\u672C", result.stderr)
        self.assertIn(original, gzip.decompress((self.new / self.player).read_bytes()))

    def test_inventory_equipment_ender_bundle_settings(self):
        original = tag(3, "minecraft:damage", integer(220))
        vanilla = string("minecraft:custom_name", "甲") + compound("minecraft:custom_data", string("id", OLD + "unknown"))
        armor = stack(OLD + "neptune_helmet", components=original + vanilla)
        bundle = stack(OLD + "beast_pelt_bundle", slot=4, components=contents(
            "minecraft:bundle_contents", stack(OLD + "blueberry", 12)))
        data = (compound("equipment", compound("head", armor)) + contents("Inventory", bundle)
                + contents("EnderItems", stack(OLD + "skyroot_log", 32, slot=5)))
        dat(self.world / self.player, data)
        dimensions = compound("minecraft:overworld", b"") + compound("other:keep", b"")
        dat(self.world / self.settings, compound("data", compound("dimensions", dimensions + compound(DIM, b""))))
        dat(self.world / "dimensions/aether_ii/aether_holy_isles/data/dummy.dat", b"")
        report = self.cli("scan", self.world)
        self.assertIn("Mapped stacks: 4", report)
        self.cli("copy", self.world, self.new)
        actual = gzip.decompress((self.new / self.player).read_bytes())
        self.assertIn(compound("head", stack("aether:neptune_helmet",
                                             components=tag(3, "minecraft:damage", integer(100)) + vanilla)), actual)
        self.assertIn(contents("minecraft:bundle_contents", stack("aether:blue_berry", 12)), actual)
        self.assertIn(string("id", "minecraft:bundle"), actual)
        self.assertIn(stack("aether:skyroot_log", 32, slot=5), actual)
        self.assertEqual(gzip.decompress((self.new / self.settings).read_bytes()),
                         compound("", compound("data", compound("dimensions", dimensions))))
        self.assertFalse((self.new / "dimensions/aether_ii/aether_holy_isles").exists())
        self.assertFalse((self.new / "session.lock").exists())
        self.assertIn("Mapped stacks: 0", self.cli("scan", self.new))

    def test_regions_chests_entities_external_and_nested(self):
        inside = compound("item", stack(OLD + "zanite_gemstone", 42))
        box = stack("minecraft:shulker_box", components=contents("minecraft:container", inside))
        chest = (string("id", "minecraft:chest") + tag(3, "x", integer(-5)) + tag(3, "y", integer(73))
                 + tag(3, "z", integer(520)) + contents("Items", box))
        raw = (contents("block_entities", chest)
               + tag(7, "bytes", integer(2) + b"\x01\x02")
               + tag(11, "ints", integer(1) + integer(189))
               + tag(12, "longs", integer(1) + b"\xff" * 8)
               + tag(9, "empty", b"\x03" + integer(0))
               + tag(5, "float", bytes.fromhex("7fc000ff")))
        unchanged = string("unrelated", "unchanged")
        region(self.world / self.region, [(1, raw), (2, unchanged), (3, raw), (130, raw)])
        entity_path = Path("dimensions/minecraft/the_nether/entities/r.-1.1.mca")
        entity = contents("Entities", string("id", "minecraft:item") + compound("Item", stack(OLD + "holystone")))
        region(self.world / entity_path, [(2, entity)])
        report = self.cli("copy", self.world, self.new)
        self.assertIn("Mapped stacks: 4", report)
        self.assertIn("(-5,73,520)", report)
        self.assertIn("chunk(-29,32)", report)
        for i in (0, 2, 3):
            expected = raw.replace(text(OLD + "zanite_gemstone"), text("aether:zanite_gemstone"))
            self.assertEqual(read_chunk(self.new / self.region, i), compound("", expected))
        self.assertEqual(read_chunk(self.new / self.region, 1), compound("", unchanged))
        self.assertIn(stack("aether:holystone"), read_chunk(self.new / entity_path, 0))

    def test_unsupported_components_and_explicit_options(self):
        charm = stack(OLD + "arkenium_core", 3, slot=2, components=string("aether_ii:special", "abc"))
        moa = stack(OLD + "moa_egg", components=compound("aether_ii:moa_egg_type", string("feather_color", "white")))
        vanilla = stack("minecraft:stone", components=tag(3, "aether_ii:healing_stone_charges", integer(1)))
        dat(self.world / self.player, contents("Inventory", charm, moa, vanilla))
        self.assertIn("blockers: 2", self.cli("copy", self.world, self.new, success=False))
        self.assertFalse(self.new.exists())
        self.cli("copy", self.world, self.new, "--souvenirs", "--substitute")
        actual = gzip.decompress((self.new / self.player).read_bytes())
        self.assertIn(compound("minecraft:custom_data", compound("aether_ii_archive", charm)), actual)
        self.assertIn(string("minecraft:custom_name", "Aether II - Arkenium Core"), actual)
        self.assertIn(stack("minecraft:paper", 3, slot=2), actual)
        self.assertIn(stack("aether:white_moa_egg"), actual)
        self.assertIn(compound("aether_ii_archive", tag(3, "aether_ii:healing_stone_charges", integer(1))), actual)
        self.assertIn("blockers: 0", self.cli("scan", self.new))

    def test_nested_templates_default_one_and_display_text(self):
        # ItemStackTemplate omits count for a single item, unlike an ordinary saved ItemStack.
        arrows = contents("minecraft:charged_projectiles", string("id", OLD + "amber_darts"))
        remainder = compound("minecraft:use_remainder", string("id", OLD + "skyroot_bucket"))
        name = string("minecraft:custom_name", OLD + "skyroot_bucket")
        lore = contents("minecraft:lore", string("text", OLD + "blueberry"))
        contents_list = contents("minecraft:bundle_contents",
                                 stack("minecraft:crossbow", components=arrows + name + lore),
                                 stack(OLD + "skyroot_milk_bucket", components=remainder))
        dat(self.world / self.player, contents("Inventory", stack("minecraft:bundle", components=contents_list)))
        report = self.cli("copy", self.world, self.new, "--substitute")
        self.assertIn("Mapped stacks: 3", report)
        actual = gzip.decompress((self.new / self.player).read_bytes())
        self.assertIn(name + lore, actual)
        self.assertIn(contents("minecraft:charged_projectiles", string("id", "aether:golden_dart")), actual)
        self.assertIn(compound("minecraft:use_remainder", string("id", "aether:skyroot_bucket")), actual)
        self.assertIn("blockers: 0", self.cli("scan", self.new))

    def test_component_stack_limits_and_nested_blockers(self):
        low = tag(3, "minecraft:max_stack_size", integer(2))
        no_limit_component = compound("!minecraft:max_stack_size", b"")
        stackable_damage = tag(3, "minecraft:max_damage", integer(100))
        nested = contents("minecraft:bundle_contents", stack(OLD + "skyroot_sign", 17))
        dat(self.world / self.player, contents("Inventory",
            stack(OLD + "holystone", 3, components=low),
            stack(OLD + "blueberry", 2, components=no_limit_component),
            stack(OLD + "skyroot_log", components=stackable_damage),
            stack("minecraft:bundle", components=nested)))
        report = self.cli("copy", self.world, self.new, "--souvenirs", success=False)
        self.assertIn("blockers: 4", report)
        self.assertIn("Split into stacks of at most 2 before", report)
        self.assertIn("Split into stacks of at most 1 before", report)
        self.assertIn("Split into stacks of at most 16 before", report)
        self.assertFalse(self.new.exists())
        dat(self.world / self.player, contents("Inventory",
            stack(OLD + "holystone", 2, components=low),
            stack(OLD + "skyroot_sign", 16), stack(OLD + "skyroot_bucket", 16)))
        self.assertIn("Mapped stacks: 3", self.cli("copy", self.world, self.new))

    def test_accessories_dimension_containers_mixed_components_are_blockers(self):
        attachment = compound("aether_ii:accessories", contents("current_items", stack(OLD + "zanite_gloves")))
        mixed = stack("minecraft:stick", components=string("minecraft:item_model", OLD + "retired"))
        dat(self.world / self.player, string("Dimension", DIM) + attachment + contents("Inventory", mixed))
        storage = string("id", OLD + "skyroot_chest") + contents("Items", stack("minecraft:diamond", 10))
        region(self.world / self.region, [(2, contents("block_entities", storage))])
        report = self.cli("copy", self.world, self.new, "--souvenirs", success=False)
        self.assertIn("blockers: 4", report)
        self.assertIn("minecraft:diamond", report)
        self.assertFalse(self.new.exists())

    def test_retired_registries_without_items(self):
        attachment = compound("neoforge:attachments", compound(OLD + "accessories", contents("current_items"))
                              + string("other:saved", "keep"))
        modifiers = contents("modifiers", string("id", OLD + "haste"), string("id", "other:speed"))
        attrs = contents("attributes", string("id", OLD + "maximum_endurance"),
                         string("id", "minecraft:movement_speed") + modifiers)
        recipes = tag(9, "recipes", bytes([8]) + integer(2) + text(OLD + "blueberry") + text("minecraft:stick"))
        dat(self.world / self.player, attrs + attachment + compound("recipeBook", recipes))
        entities = Path("dimensions/minecraft/overworld/entities/r.-1.1.mca")
        region(self.world / entities, [(2, contents("Entities", string("id", "minecraft:cow") + attachment + attrs))])
        self.cli("copy", self.world, self.new)
        player = gzip.decompress((self.new / self.player).read_bytes())
        self.assertIn(text("minecraft:stick"), player)
        for data in (player, read_chunk(self.new / entities, 0)):
            self.assertNotIn(OLD.encode(), data)
            self.assertIn(string("id", "minecraft:movement_speed"), data)
            self.assertIn(string("id", "other:speed"), data)
            self.assertIn(string("other:saved", "keep"), data)

    def test_barrel_and_shelf_use_block_state_at_entity_position(self):
        # II registers extra blocks on the vanilla barrel and shelf block entity types.
        # Seventeen states force 5 bits per index, with 4 unused bits at the end of each long.
        palette = ["minecraft:air", "minecraft:barrel", "minecraft:oak_shelf",
                   OLD + "skyroot_barrel"] + ["minecraft:stone"] * 12 + [OLD + "greatroot_shelf"]
        words = [0] * ((4096 + 11) // 12)

        def entity(x, state, item):
            index = (15 * 16 + 3) * 16 + (x & 15)
            words[index // 12] |= state << (index % 12 * 5)
            kind = "minecraft:barrel" if state in (1, 3) else "minecraft:shelf"
            return (string("id", kind) + tag(3, "x", integer(x)) + tag(3, "y", integer(-1))
                    + tag(3, "z", integer(515)) + contents("Items", *([stack(item, slot=0)] if item else [])))

        def chunk(barrel, shelf):
            entities = contents("block_entities", entity(-512, 1, OLD + "holystone"),
                                entity(-511, 2, OLD + "blueberry"), entity(-510, 3, barrel), entity(-509, 16, shelf))
            states = (contents("palette", *(string("Name", p) for p in palette))
                      + tag(12, "data", integer(len(words)) + b"".join(struct.pack(">Q", w) for w in words)))
            return entities + contents("sections", tag(1, "Y", b"\xff") + compound("block_states", states))

        region(self.world / self.region, [(2, chunk("minecraft:diamond", OLD + "skyroot_log"))])
        report = self.cli("copy", self.world, self.new, "--souvenirs", success=False)
        self.assertIn("blockers: 2", report)
        self.assertIn("Blocked\tminecraft:diamond", report)
        self.assertIn("(-509,-1,515)", report)
        self.assertFalse(self.new.exists())
        region(self.world / self.region, [(2, chunk(None, None))])
        report = self.cli("copy", self.world, self.new)
        self.assertIn("Mapped stacks: 2", report)
        actual = read_chunk(self.new / self.region, 0)
        self.assertIn(stack("aether:holystone", slot=0), actual)
        self.assertIn(stack("aether:blue_berry", slot=0), actual)

    def test_invalid_version_destination_symlink_chunk_and_stack_limit(self):
        self.cli("copy", self.world, self.world, success=False)
        self.cli("copy", self.world, self.world / "bad", success=False)
        link = self.world / "link"
        link.symlink_to(self.world / "level.dat")
        self.cli("copy", self.world, self.new, success=False)
        link.unlink()
        dat(self.world / self.player, contents("Inventory", stack(OLD + "engraved_disc_high", 2)))
        self.assertIn("Split into stacks of at most", self.cli("copy", self.world, self.new, success=False))
        (self.world / self.region).parent.mkdir(parents=True)
        (self.world / self.region).write_bytes(b"broken")
        self.assertIn("region file header", self.cli("copy", self.world, self.new, success=False))
        dat(self.world / "level.dat", compound("Data", tag(3, "DataVersion", integer(4000))))
        self.assertIn("DataVersion 4790", self.cli("copy", self.world, self.new, success=False))
        self.assertFalse(self.new.exists())

    def test_only_current_region_and_player_files_are_converted(self):
        old = contents("Items", stack(OLD + "holystone", 20))
        backup = Path("backups/old/region/r.-1.1.mca")
        old_player = Path("playerdata/00000000-0000-0000-0000-000000000001.dat")
        legacy = Path("DIM-1/entities/r.-1.1.mca")
        nested = Path("dimensions/other/nested/path/region/r.-1.1.mca")
        dat(self.world / old_player, old)
        dat(self.world / "level.dat", compound("Data", tag(3, "DataVersion", integer(4790))
                                               + compound("Player", old)))
        for relative in (legacy, nested, backup):
            region(self.world / relative, [(2, old)])
        self.assertIn("Mapped stacks: 4", self.cli("copy", self.world, self.new))
        self.assertEqual((self.new / backup).read_bytes(), (self.world / backup).read_bytes())
        for relative in (legacy, nested):
            self.assertIn(stack("aether:holystone", 20), read_chunk(self.new / relative, 0))
        for relative in (old_player, "level.dat"):
            self.assertIn(stack("aether:holystone", 20), gzip.decompress((self.new / relative).read_bytes()))
        self.assertIn("Mapped stacks: 0", self.cli("scan", self.new))

    def test_player_vehicle_and_shoulder_entity_cleanup(self):
        attachment = compound("neoforge:attachments", compound(OLD + "accessories", contents("current_items")))
        attrs = contents("attributes", string("id", OLD + "maximum_endurance"), string("id", "minecraft:scale"))
        horse = string("id", "minecraft:horse") + attrs + attachment
        parrot = string("id", "minecraft:parrot") + attrs
        dat(self.world / self.player, compound("RootVehicle", compound("Entity", horse))
            + compound("ShoulderEntityLeft", parrot) + contents("ender_pearls", attachment))
        self.cli("copy", self.world, self.new)
        actual = gzip.decompress((self.new / self.player).read_bytes())
        self.assertNotIn(OLD.encode(), actual)
        self.assertEqual(actual.count(text("minecraft:scale")), 2)

    @unittest.skipUnless(os.name == "posix", "POSIX file lock")
    def test_active_session_lock(self):
        import fcntl
        before = digest(self.world)
        with (self.world / "session.lock").open("r+b") as lock:
            fcntl.lockf(lock, fcntl.LOCK_EX)
            result = self.invoke("copy", self.world, self.new)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("World is in use", result.stderr)
        self.assertFalse(self.new.exists())
        self.assertEqual(before, digest(self.world))

    def test_region_sector_bounds_and_missing_external_chunk(self):
        path = self.world / self.region
        updated = contents("Items", stack(OLD + "holystone"))
        region(path, [(2, updated), (130, updated)])
        path.with_name("c.-31.32.mcc").unlink()
        self.assertIn("Missing external chunk", self.cli("copy", self.world, self.new, success=False))
        self.assertFalse(self.new.exists())
        region(path, [(2, updated)])
        # The one valid chunk falsely claims an extra sector, where appending a new chunk would overlap.
        data = bytearray(path.read_bytes())
        data[3] = 2
        path.write_bytes(data)
        self.assertIn("Region sector", self.cli("copy", self.world, self.new, success=False))
        self.assertFalse(self.new.exists())

    def test_archive_cannot_exceed_nbt_depth_limit(self):
        # This is readable until the souvenir adds its three levels of archive wrappers.
        nested = b""
        for _ in range(506):
            nested = compound("key", nested)
        item = stack(OLD + "arkenium_core", components=compound("minecraft:custom_data", nested))
        dat(self.world / self.player, contents("Inventory", item))
        self.assertIn("No equivalent", self.cli("scan", self.world, success=False))
        self.assertIn("NBT nesting exceeds", self.cli("scan", self.world, "--souvenirs", success=False))
        self.assertIn("NBT nesting exceeds", self.cli("copy", self.world, self.new, "--souvenirs", success=False))
        self.assertFalse(self.new.exists())

    @staticmethod
    def bee(extra, name="Honey", mob="minecraft:bee"):
        data = (string("id", mob) + string("CustomName", name) + tag(5, "Health", struct.pack(">f", 6))
                + tag(1, "HasNectar", b"\1") + tag(3, "Age", integer(-37)) + extra)
        return (compound("entity_data", data) + tag(3, "ticks_in_hive", integer(123))
                + tag(3, "min_ticks_in_hive", integer(2400)))

    def test_ae2_bee_nest_only_change_persists_and_merges(self):
        other = string("other:metadata", "keep")
        attachments = (compound(OLD + "accessories", contents("current_items", b"", b"", b"", b""))
                       + compound(OLD + "damage_system", tag(6, "shield_endurance", bytes(8)))
                       + compound(OLD + "effects_system", compound("active_buildups", b"")))
        def nest(extra):
            return contents("minecraft:bees", self.bee(compound("neoforge:attachments", other + extra)),
                            self.bee(b"", "Pollen"))

        def drive(*keys):
            cell = stack(CELL, components=contents(CELL_INV, *keys))
            drive = string("id", "ae2:drive") + compound("inv", compound("item0", cell))
            return contents("block_entities", drive)

        item = "minecraft:bee_nest"
        old = drive(ae_key(item, 1, nest(attachments)), ae_key(item, 3, nest(b"")))
        region(self.world / self.region, [(2, old)])
        preview = self.cli("scan", self.world)
        self.assertIn("Components\tminecraft:bee_nest\t\t1\t", preview)
        self.assertIn("cleared obsolete Aether II data from 1 stored bee", preview)
        self.assertIn("merged entries: 1", preview)
        self.assertTrue(self.cli("copy", self.world, self.new).startswith(preview))
        expected = drive(ae_key(item, 4, nest(b"")))
        self.assertEqual(read_chunk(self.new / self.region, 0), compound("", expected))
        self.assertIn("Mapped stacks: 0, souvenir stacks: 0, blockers: 0", self.cli("scan", self.new))

    def test_beehive_item_keeps_occupants_and_vanilla_effects(self):
        effect = string("id", "minecraft:speed") + tag(3, "duration", integer(100))
        old_effect = string("id", OLD + "stun")
        def inventory(*effects):
            bees = contents("minecraft:bees", self.bee(contents("active_effects", *effects)), self.bee(b"", "Bee 2"))
            return contents("Inventory", stack("minecraft:beehive", components=bees))
        dat(self.world / self.player, inventory(old_effect, effect))
        self.cli("copy", self.world, self.new)
        self.assertEqual(gzip.decompress((self.new / self.player).read_bytes()), compound("", inventory(effect)))

    def test_bee_cleanup_blocks_occupied_slots_and_unknown_data(self):
        occupied = compound(OLD + "accessories", contents("current_items", stack("minecraft:diamond")))
        for bee in (self.bee(compound("neoforge:attachments", occupied)),
                    self.bee(compound("neoforge:attachments", compound(OLD + "unknown", b""))),
                    self.bee(string("unknown", OLD + "unknown")),
                    self.bee(b"", mob=OLD + "other")):
            with self.subTest(bee=bee):
                components = contents("minecraft:bees", bee)
                dat(self.world / self.player, contents("Inventory", stack("minecraft:bee_nest", components=components)))
                report = self.cli("copy", self.world, self.new, "--souvenirs", "--substitute", success=False)
                self.assertIn("Blocked\t", report)
                self.assertIn("minecraft:bees", report)
                self.assertFalse(self.new.exists())

    def test_ae2_drive_bulk_quantities_and_key_collisions(self):
        def drive(*keys):
            cell = stack(CELL, components=contents(CELL_INV, *keys))
            position = b"".join(tag(3, k, integer(v)) for k, v in zip("xyz", (12, 113, -1413)))
            return contents("block_entities", string("id", "ae2:drive") + position +
                            compound("inv", compound("item7", cell)))

        named = string("minecraft:custom_name", "My wool")
        old = drive(ae_key("minecraft:white_wool", 567), ae_key(OLD + "cloudwool", 347),
                    ae_key(OLD + "white_cloudwool", 1024), ae_key(OLD + "cloudwool", 109, named),
                    ae_key(OLD + "holystone", 15123), ae_key(OLD + "skyroot_pickaxe", 126),
                    ae_key("minecraft:diamond", 101))
        region(self.world / self.region, [(2, old)])
        blocked = self.cli("copy", self.world, self.new, success=False)
        self.assertIn("Blocked\taether_ii:cloudwool\tCloudwool\t347", blocked)
        self.assertIn("(12,113,-1413)/inv/item7/components/ae2:storage_cell_inv[1]", blocked)
        self.assertFalse(self.new.exists())
        preview = self.cli("scan", self.world, "--substitute")
        report = self.cli("copy", self.world, self.new, "--substitute")
        self.assertTrue(report.startswith(preview))
        self.assertIn("merged entries: 2", report)
        self.assertIn("Holystone\t15123\taether:holystone", report)
        expected = drive(ae_key("minecraft:white_wool", 1938), ae_key("minecraft:white_wool", 109, named),
                         ae_key("aether:holystone", 15123), ae_key("aether:skyroot_pickaxe", 126),
                         ae_key("minecraft:diamond", 101))
        self.assertEqual(read_chunk(self.new / self.region, 0), compound("", expected))
        self.assertIn("Mapped stacks: 0, souvenir stacks: 0, blockers: 0", self.cli("scan", self.new))

    def test_ae2_filter_only_keeps_slot_positions(self):
        config = contents(CELL_CONFIG, b"", ae_key(OLD + "coarse_aether_dirt", 0),
                          b"", ae_key(OLD + "aether_dirt", 0), b"")
        dat(self.world / self.player, contents("Inventory", stack(CELL, components=config)))
        report = self.cli("copy", self.world, self.new, "--substitute")
        self.assertIn("Filter\taether_ii:coarse_aether_dirt\tCoarse Aether Dirt\t0\t", report)
        self.assertIn("Mapped stacks: 0, souvenir stacks: 0, blockers: 0", report)
        self.assertIn("partition filters updated: 2", report)
        expected = ae_key("aether:aether_dirt", 0)
        actual = gzip.decompress((self.new / self.player).read_bytes())
        self.assertIn(contents(CELL_CONFIG, b"", expected, b"", expected, b""), actual)

    def test_ae2_souvenirs_filter_and_contents_match(self):
        custom = string("minecraft:custom_name", "Old plate")
        key = OLD + "arkenium_plate"
        entries = contents(CELL_INV, ae_key(key, 796, custom)) + contents(CELL_CONFIG, b"", ae_key(key, 1, custom))
        dat(self.world / self.player, contents("EnderItems", stack(CELL, components=entries)))
        self.assertIn("blockers: 2", self.cli("scan", self.world, "--substitute", success=False))
        report = self.cli("copy", self.world, self.new, "--souvenirs")
        self.assertIn("Souvenir\taether_ii:arkenium_plate\tArkenium Plate\t796\t", report)
        self.assertIn("souvenir stacks: 1", report)
        paper = (compound("minecraft:custom_data", compound("aether_ii_archive", stack(key, components=custom)))
                 + string("minecraft:custom_name", "Aether II - Arkenium Plate"))
        actual = gzip.decompress((self.new / self.player).read_bytes())
        self.assertIn(contents(CELL_INV, ae_key("minecraft:paper", 796, paper)), actual)
        self.assertIn(contents(CELL_CONFIG, b"", ae_key("minecraft:paper", 1, paper)), actual)
        self.assertIn("Mapped stacks: 0, souvenir stacks: 0, blockers: 0", self.cli("scan", self.new))

    def test_ae2_long_quantities_component_identity_and_nested_stacks(self):
        marker = compound("minecraft:custom_data", tag(11, "data", integer(1) + integer(7)))
        other = compound("minecraft:custom_data", tag(11, "data", integer(1) + integer(8)))
        big = 2**32 + 37
        bundle = contents("minecraft:bundle_contents", stack(OLD + "blueberry", 12))
        entries = contents(CELL_INV, ae_key(OLD + "beast_pelt", big, marker),
                           ae_key("minecraft:leather", 10, marker), ae_key("minecraft:leather", 30, other),
                           ae_key("minecraft:bundle", 4, bundle))
        dat(self.world / self.player, contents("Inventory", stack(CELL, components=entries)))
        report = self.cli("copy", self.world, self.new, "--substitute")
        self.assertIn(f"\t{big}\tminecraft:leather", report)
        actual = gzip.decompress((self.new / self.player).read_bytes())
        self.assertIn(contents(CELL_INV, ae_key("minecraft:leather", big + 10, marker),
                               ae_key("minecraft:leather", 30, other),
                               ae_key("minecraft:bundle", 4, bundle.replace(text(OLD + "blueberry"),
                                                                            text("aether:blue_berry")))), actual)

    def test_ae2_damage_scaling_combines_only_identical_shields(self):
        entries = contents(CELL_INV, ae_key("minecraft:shield", 40),
                           ae_key(OLD + "gravitite_shield", 50, tag(3, "minecraft:damage", integer(1))),
                           ae_key(OLD + "arkenium_shield", 20, tag(3, "minecraft:damage", integer(100))))
        dat(self.world / self.player, contents("Inventory", stack(CELL, components=entries)))
        self.assertIn("merged entries: 1", self.cli("copy", self.world, self.new, "--substitute"))
        actual = gzip.decompress((self.new / self.player).read_bytes())
        self.assertIn(contents(CELL_INV, ae_key("minecraft:shield", 90),
                               ae_key("minecraft:shield", 20, tag(3, "minecraft:damage", integer(21)))), actual)

    def test_ae2_invalid_keys_and_quantity_overflow_fail_closed(self):
        key = OLD + "holystone"
        for entries in (contents(CELL_INV, ae_key(key, 0)), contents(CELL_INV, ae_key(key, -5)),
                        contents(CELL_INV, ae_key(key, 1, key_type="ae2:f")),
                        contents(CELL_INV, ae_key(key, 1) + string("future", "unknown")),
                        contents(CELL_INV, string("id", key) + string("#t", "ae2:i")),
                        contents(CELL_INV, ae_key(OLD + "beast_pelt", 2**63 - 1), ae_key("minecraft:leather", 1)),
                        compound(CELL_INV, stack(key))):
            with self.subTest(entries=entries):
                dat(self.world / self.player, contents("Inventory", stack(CELL, components=entries)))
                result = self.cli("copy", self.world, self.new, "--substitute", "--souvenirs", success=False)
                self.assertIn("Blocked\t", result)
                self.assertIn(CELL_INV, result)
                self.assertFalse(self.new.exists())

    def test_mapping_targets(self):
        with (ROOT / "docs/aether-ii-items.tsv").open(encoding="ascii") as table:
            rows = list(csv.reader(table, delimiter="\t"))[1:]
        self.assertEqual(len({row[0] for row in rows}), 821)
        targets = {"aether:" + p.stem for p in ROOT.glob("src/*/resources/assets/aether/items/*.json")}
        self.assertEqual({r[3] for r in rows if r[3].startswith("aether:")} - targets, set())
        self.assertEqual(sum(r[2] == "Exact" for r in rows), 113)
        self.assertEqual(sum(r[2] == "Equivalent" for r in rows), 17)
        self.assertEqual(sum(r[2] == "Substitute" for r in rows), 108)
        self.assertEqual(sum(r[3].startswith("aether:") for r in rows), 149)
        self.assertEqual(sum(r[3].startswith("minecraft:") for r in rows), 89)
        for source, _, kind, target in rows:
            self.assertEqual(kind == "Unmapped", target == "-")
            if kind == "Exact":
                self.assertEqual(target, source.replace(OLD, "aether:"))

    def test_full_catalog(self):
        with (ROOT / "docs/aether-ii-items.tsv").open(encoding="utf-8") as table:
            rows = list(csv.reader(table, delimiter="\t"))[1:]
        # Java modified UTF-8 for a CJK character, NUL and a supplementary character.
        name = tag(8, "minecraft:custom_name", bytes.fromhex("000b e58fae c080 eda0bd edb494"))
        patch = name + string("aether_ii:drop_me", "天境 II")
        data = contents("Items", *(stack(row[0], components=patch) for row in rows))
        dat(self.world / self.player, data)
        report = self.cli("scan", self.world, success=False)
        self.assertIn("Mapped stacks: 130, souvenir stacks: 0, blockers: 691", report)
        report = self.cli("scan", self.world, "--substitute", success=False)
        self.assertIn("Mapped stacks: 238, souvenir stacks: 0, blockers: 583", report)
        report = self.cli("scan", self.world, "--souvenirs")
        self.assertIn("Mapped stacks: 130, souvenir stacks: 691, blockers: 0", report)
        report = self.cli("copy", self.world, self.new, "--substitute", "--souvenirs")
        self.assertIn("Mapped stacks: 238, souvenir stacks: 583, blockers: 0", report)
        result = gzip.decompress((self.new / self.player).read_bytes())
        self.assertEqual(result.count(string("id", "minecraft:paper")), 583)
        self.assertEqual(result.count(name), 821)
        self.assertIn("Mapped stacks: 0, souvenir stacks: 0, blockers: 0", self.cli("scan", self.new))
        if fixture is not None:
            fixture.parent.mkdir(parents=True, exist_ok=True)
            with fixture.open("xb") as out:
                out.write((self.new / self.player).read_bytes())

    def test_old_stack_format_is_blocked_but_attributes_are_not_stacks(self):
        attributes = contents("attributes", string("id", OLD + "slash_damage") + tag(6, "base", bytes(8)))
        dat(self.world / self.player, attributes + contents("Inventory", string("id", OLD + "holystone")))
        self.assertIn("Mapped stacks: 1, souvenir stacks: 0, blockers: 0, warnings: 0", self.cli("scan", self.world))
        dat(self.world / self.player, contents("Inventory", string("id", OLD + "holystone") + tag(1, "Count", b"\1")))
        self.assertIn("Unrecognized item format", self.cli("copy", self.world, self.new, success=False))
        self.assertFalse(self.new.exists())


if __name__ == "__main__":
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument("--fixture", type=Path)
    args, remaining = parser.parse_known_args()
    fixture = args.fixture
    unittest.main(argv=[__file__, *remaining])
