import java.io.*;
import java.util.*;
import java.util.zip.*;

/** A named NBT document. Keep numeric bit patterns and the type of empty lists intact. */
record Nbt(String name, Tag root) {
    private static final int LIMIT = 64 * 1024 * 1024;

    record Tag(int type, Object value) {
        static Tag compound() { return new Tag(10, new LinkedHashMap<String, Tag>()); }
        static Tag text(String value) { return new Tag(8, value); }
        static Tag integer(int value) { return new Tag(3, value); }
        static Tag longTag(long value) { return new Tag(4, value); }

        // Array payloads are stored as raw bytes. AE2 keys compare their contents, not array identity.
        @Override public boolean equals(Object other) {
            return other instanceof Tag tag && type == tag.type && Objects.deepEquals(value, tag.value);
        }

        @Override public int hashCode() {
            return 31 * type + (value instanceof byte[] bytes ? Arrays.hashCode(bytes) : Objects.hashCode(value));
        }

        @SuppressWarnings("unchecked")
        Map<String, Tag> fields() {
            return type == 10 ? (Map<String, Tag>) value : Map.of();
        }

        List<Tag> elements() {
            return value instanceof Sequence seq ? seq.items : List.of();
        }

        Tag get(String key) { return fields().getOrDefault(key, END); }
        String str() { return type == 8 ? (String) value : ""; }
        int number(int fallback) { return type >= 1 && type <= 3 ? (int) value : fallback; }
    }

    record Sequence(int type, List<Tag> items) {}
    static final Tag END = new Tag(0, null);

    static byte[] decompress(InputStream input, int format) throws IOException {
        try (var stream = switch (format) {
            case 1 -> new GZIPInputStream(input);
            case 2 -> new InflaterInputStream(input);
            case 3 -> input;
            case 4 -> lz4(input);
            default -> throw new IOException("Unsupported chunk compression type: " + format);
        }) {
            byte[] bytes = stream.readNBytes(LIMIT + 1);
            if (bytes.length > LIMIT) throw new IOException("NBT data exceeds the 64 MiB limit.");
            return bytes;
        }
    }

    private static InputStream lz4(InputStream input) throws IOException {
        try {
            return (InputStream) Class.forName("net.jpountz.lz4.LZ4BlockInputStream")
                    .getConstructor(InputStream.class).newInstance(input);
        } catch (ReflectiveOperationException e) {
            throw new IOException("LZ4 chunks require lz4-java on the classpath. Run java -cp with both jars and the AetherMigration main class.", e);
        }
    }

    static Nbt read(byte[] bytes) throws IOException {
        var in = new DataInputStream(new ByteArrayInputStream(bytes));
        if (in.readUnsignedByte() != 10) throw new IOException("The NBT root tag must be a compound.");
        var nbt = new Nbt(in.readUTF(), readTag(in, 10, 0));
        if (in.available() != 0) throw new IOException("Trailing data after the NBT root tag.");
        return nbt;
    }

    private static void checkDepth(int type, int depth) throws IOException {
        if (depth >= 512 && (type == 9 || type == 10)) throw new IOException("NBT nesting exceeds the depth limit of 512.");
    }

    private static Tag readTag(DataInputStream in, int type, int depth) throws IOException {
        checkDepth(type, depth);
        return switch (type) {
            case 1 -> new Tag(type, (int) in.readByte());
            case 2 -> new Tag(type, (int) in.readShort());
            case 3, 5 -> new Tag(type, in.readInt());
            case 4, 6 -> new Tag(type, in.readLong());
            case 7, 11, 12 -> {
                int length = in.readInt();
                int width = width(type);
                if (length < 0 || length > in.available() / width) throw new IOException("Invalid NBT array length.");
                yield new Tag(type, in.readNBytes(length * width));
            }
            case 8 -> Tag.text(in.readUTF());
            case 9 -> {
                int kind = in.readUnsignedByte(), length = in.readInt();
                if (length < 0 || length > in.available() || kind > 12 || (kind == 0 && length != 0))
                    throw new IOException("Invalid NBT list.");
                var list = new ArrayList<Tag>();
                for (int i = 0; i < length; i++) list.add(readTag(in, kind, depth + 1));
                yield new Tag(type, new Sequence(kind, list));
            }
            case 10 -> {
                Tag compound = Tag.compound();
                int child;
                while ((child = in.readUnsignedByte()) != 0) {
                    String key = in.readUTF();
                    if (compound.fields().put(key, readTag(in, child, depth + 1)) != null)
                        throw new IOException("Duplicate NBT key: " + key);
                }
                yield compound;
            }
            default -> throw new IOException("Unknown NBT tag type: " + type);
        };
    }

    private static int width(int type) { return type == 7 ? 1 : type == 11 ? 4 : 8; }

    byte[] compress(boolean gzip) throws IOException {
        var buffer = new ByteArrayOutputStream();
        writeTo(gzip ? new GZIPOutputStream(buffer) : new DeflaterOutputStream(buffer));
        return buffer.toByteArray();
    }

    // Souvenir wrappers can make a valid input exceed the size or depth limit on the next load.
    void validateOutput() throws IOException {
        writeTo(OutputStream.nullOutputStream());
    }

    private void writeTo(OutputStream stream) throws IOException {
        try (var out = new DataOutputStream(stream)) {
            out.writeByte(10);
            out.writeUTF(name);
            writeTag(out, root, 0);
            if (out.size() > LIMIT) throw new IOException("Migrated NBT data exceeds the 64 MiB limit.");
        }
    }

    private static void writeTag(DataOutputStream out, Tag tag, int depth) throws IOException {
        checkDepth(tag.type, depth);
        switch (tag.type) {
            case 1 -> out.writeByte((int) tag.value);
            case 2 -> out.writeShort((int) tag.value);
            case 3, 5 -> out.writeInt((int) tag.value);
            case 4, 6 -> out.writeLong((long) tag.value);
            case 7, 11, 12 -> {
                byte[] array = (byte[]) tag.value;
                out.writeInt(array.length / width(tag.type));
                out.write(array);
            }
            case 8 -> out.writeUTF(tag.str());
            case 9 -> {
                Sequence seq = (Sequence) tag.value;
                out.writeByte(seq.type);
                out.writeInt(seq.items.size());
                for (Tag item : seq.items) writeTag(out, item, depth + 1);
            }
            case 10 -> {
                for (var field : tag.fields().entrySet()) {
                    out.writeByte(field.getValue().type);
                    out.writeUTF(field.getKey());
                    writeTag(out, field.getValue(), depth + 1);
                }
                out.writeByte(0);
            }
            default -> throw new IOException("Unknown NBT tag type: " + tag.type);
        }
    }
}
