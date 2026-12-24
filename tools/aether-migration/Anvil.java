import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.BitSet;

/** Reads the source as read-only. Write changed chunks only to a private copy. */
class Anvil {
    private static final int SECTOR = 4096;

    @FunctionalInterface
    interface Visitor {
        boolean process(Nbt.Tag root, String location) throws IOException;
    }

    /** Resolve a block entity's host block using 26.1.2's on-disk section palette. */
    static String blockAt(Nbt.Tag chunk, Nbt.Tag entity) throws IOException {
        int x = entity.get("x").number(0), y = entity.get("y").number(0), z = entity.get("z").number(0);
        for (var section : chunk.get("sections").elements()) {
            if (section.get("Y").number(0) != y >> 4) continue;
            var states = section.get("block_states");
            var palette = states.get("palette").elements();
            if (palette.size() == 1) return palette.getFirst().get("Name").str();
            if (palette.isEmpty() || palette.size() > 4096 || states.get("data").type() != 12)
                throw new IOException("Missing or corrupt chunk block palette.");

            // SimpleBitStorage pads each long. An index never crosses a word boundary.
            int bits = Math.max(4, Integer.SIZE - Integer.numberOfLeadingZeros(palette.size() - 1));
            int perWord = Long.SIZE / bits;
            int index = (y & 15) << 8 | (z & 15) << 4 | (x & 15);
            byte[] data = (byte[]) states.get("data").value();
            if (data.length != Math.ceilDiv(4096, perWord) * Long.BYTES)
                throw new IOException("Invalid block state array length in chunk.");
            long word = ByteBuffer.wrap(data).getLong(index / perWord * Long.BYTES);
            int state = (int) (word >>> (index % perWord * bits)) & ((1 << bits) - 1);
            if (state >= palette.size()) throw new IOException("Invalid block state index in chunk.");
            return palette.get(state).get("Name").str();
        }
        return "";
    }

    static void visit(Path source, Path copy, Visitor visitor) throws IOException {
        String[] name = source.getFileName().toString().split("\\.");
        int regionX = Integer.parseInt(name[1]), regionZ = Integer.parseInt(name[2]);
        try (var input = new RandomAccessFile(source.toFile(), "r");
             var output = copy == null ? null : new RandomAccessFile(copy.toFile(), "rw")) {
            if (input.length() == 0) return;
            if (input.length() < 2L * SECTOR) throw new IOException("Missing or truncated region file header.");
            long sectors = Math.ceilDiv(input.length(), SECTOR);
            var used = new BitSet();
            for (int i = 0; i < 1024; i++) {
                input.seek(i * 4L);
                int entry = input.readInt();
                if (entry == 0) continue;
                int start = entry >>> 8, size = entry & 255;
                if (start + size > sectors) throw new IOException("Region sector extends beyond the end of the file.");
                if (start < 2 || size == 0 || used.get(start, start + size).cardinality() != 0)
                    throw new IOException("Overlapping or invalid region sectors.");
                used.set(start, start + size);
                input.seek((long) start * SECTOR);
                int length = input.readInt();
                int version = input.readUnsignedByte();
                boolean external = (version & 128) != 0;
                if (length < 1 || length > size * SECTOR - 4 || external && length != 1)
                    throw new IOException("Invalid chunk length.");
                int x = regionX * 32 + i % 32, z = regionZ * 32 + i / 32;
                String file = "c." + x + "." + z + ".mcc";
                byte[] raw;
                if (external) {
                    Path path = source.resolveSibling(file);
                    if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Missing external chunk: " + file);
                    try (var stream = Files.newInputStream(path)) {
                        raw = Nbt.decompress(stream, version & 127);
                    }
                } else {
                    byte[] data = new byte[length - 1];
                    input.readFully(data);
                    raw = Nbt.decompress(new ByteArrayInputStream(data), version);
                }
                if (!containsNamespace(raw)) continue;
                Nbt nbt = Nbt.read(raw);
                if (!visitor.process(nbt.root(), " chunk(" + x + "," + z + ")")) continue;
                if (output == null) {
                    nbt.validateOutput();
                    continue;
                }

                byte[] data = nbt.compress(false);
                if (external) {
                    Files.write(copy.resolveSibling(file), data, StandardOpenOption.TRUNCATE_EXISTING);
                    output.seek((long) start * SECTOR + 4);
                    output.writeByte(128 | 2);
                } else {
                    // Append instead of shifting existing sectors or overwriting adjacent chunks.
                    int needed = Math.ceilDiv(data.length + 5, SECTOR);
                    long offset = Math.ceilDiv(output.length(), SECTOR);
                    if (needed > 255 || offset > 0xffffff) throw new IOException("Migrated chunk is too large: " + file);
                    output.setLength((offset + needed) * SECTOR);
                    output.seek(offset * SECTOR);
                    output.writeInt(data.length + 1);
                    output.writeByte(2);
                    output.write(data);
                    output.seek(i * 4L);
                    output.writeInt(((int) offset << 8) | needed);
                }
            }
        }
    }

    private static boolean containsNamespace(byte[] raw) {
        byte[] marker = "aether_ii:".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        for (int i = 0; i <= raw.length - marker.length; i++) {
            if (raw[i] == 'a' && java.util.Arrays.equals(raw, i, i + marker.length, marker, 0, marker.length)) return true;
        }
        return false;
    }
}
