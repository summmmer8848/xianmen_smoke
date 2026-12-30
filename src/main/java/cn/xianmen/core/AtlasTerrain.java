package cn.xianmen.core;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Client-owned, bounded exploration history. Published chunk arrays are immutable. */
final class AtlasTerrain {
    static final int RADIUS = 192;
    static final int LIMIT = 8192;
    private static final int FORMAT = 0x584d4102; // XMA + version, including palette order

    enum Cover {
        UNKNOWN(0), MEADOW(0xa9ae79), EARTH(0x9a8050), PATH(0xdec796), SAND(0xdec389),
        WATER(0x398686), ICE(0x9fc9c4), SNOW(0xf4ecd1), ROCK(0x829382), PAVING(0xd1ba8c),
        SLATE(0x315253), TIMBER(0xa87b45), DARK_WOOD(0x784327), PLASTER(0xe3d0a1),
        BRICK(0xa44829), COPPER(0x39837a), CROP(0x879447), FIELD(0x95724e),
        HEDGE(0x416e52), LAVA(0xd76729), LAMP(0xf1c773), NETHER(0x854735), CLAY(0xb58758),
        WINDOW(0x87af9d), LATTICE(0xe5c48b), POST(0x824226), DOOR(0x9d3921), TILE(0x315253),
        MASONRY(0x969b89), BEAM(0x854827), RAIL(0x98522e);

        final int color;
        Cover(int color) { this.color = color; }
    }

    enum Tree { NONE, BROADLEAF, PINE, CHERRY }

    private static final Cover[] COVERS = Cover.values();
    private static final Tree[] TREES = Tree.values();

    static boolean visible(int dx, int dz) {
        return dx * dx + dz * dz <= RADIUS * RADIUS;
    }

    // One int per column. Low 16 bits are signed Y, then 5 bits of surface material.
    // The upper 11 bits hold either a lower surface + gap, or a tree. Zero is unobserved.
    static int pack(int y, Cover cover, Tree tree, int height) {
        return (y & 65535) | cover.ordinal() << 16 | Math.clamp(height, 0, 15) << 26 | tree.ordinal() << 30;
    }

    static int raised(int y, Cover top, Cover below, int drop) {
        return (y & 65535) | top.ordinal() << 16 | below.ordinal() << 21 | drop << 26;
    }

    static int elevation(int cell) { return (short) cell; }
    static Cover cover(int cell) { return COVERS[cell >>> 16 & 31]; }
    static Cover below(int cell) { return COVERS[cell >>> 21 & 31]; }
    static Tree tree(int cell) { return below(cell) == Cover.UNKNOWN ? TREES[cell >>> 30] : Tree.NONE; }
    static int height(int cell) { return cell >>> 26 & 15; }
    static int floorY(int cell) { return elevation(cell) - (below(cell) == Cover.UNKNOWN ? 0 : cell >>> 26); }
    static long key(int cx, int cz) { return (long) cx << 32 | (cz & 0xffffffffL); }

    private final LinkedHashMap<Long, int[]> chunks = new LinkedHashMap<>(256, .75f, true);
    // The original palette occupies five bits. Upper bits in a facade byte store
    // the shape of the visible course without making the exploration cells larger.
    static final int LOWER = 32, UPPER = 64, STAIR = 96;
    static final int PROFILE_HEIGHT = 56;
    private static final int WITH_FACADES = 0x584d4103;
    private static final int MAX_SECTIONS = 1024;
    private final LinkedHashMap<Long, byte[][]> sections = new LinkedHashMap<>(128, .75f, true);
    private long revision;
    private java.util.List<AtlasRelief> charts = java.util.List.of();

    java.util.List<AtlasRelief> charts() { return charts; }
    void overview(AtlasRelief chart) {
        var copy = new java.util.ArrayList<>(charts);
        copy.removeIf(c -> c.x() == chart.x() && c.z() == chart.z());
        copy.addFirst(chart);
        if (copy.size() > 8) copy.removeLast();
        charts = java.util.List.copyOf(copy);
        revision++;
    }

    byte[][] sections(int cx, int cz) { return sections.get(key(cx, cz)); }
    Map<Long, byte[][]> details() { return new LinkedHashMap<>(sections); }
    void detail(int cx, int cz, byte[][] tile) {
        sections.put(key(cx, cz), tile);
        if (sections.size() > MAX_SECTIONS) sections.pollFirstEntry();
        revision++;
    }

    static Cover material(byte id) { return COVERS[id & 31]; }

    long revision() { return revision; }

    int[] chunk(int cx, int cz) { return chunks.get(key(cx, cz)); }

    int get(int x, int z) {
        int[] tile = chunk(x >> 4, z >> 4);
        return tile == null ? 0 : tile[(z & 15) * 16 + (x & 15)];
    }

    // A conservative envelope for the near-view picking ray. Evicted columns
    // may widen this range, but only currently known surfaces can be selected.
    private int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
    int minY() { return minY; }
    int maxY() { return maxY; }

    private void includeHeights(int[] tile) {
        for (int cell : tile) {
            if (cell == 0) continue;
            minY = Math.min(minY, elevation(cell));
            maxY = Math.max(maxY, elevation(cell));
        }
    }

    void publish(int cx, int cz, int[] tile) {
        includeHeights(tile);
        chunks.put(key(cx, cz), tile);
        if (chunks.size() > LIMIT) sections.remove(chunks.pollFirstEntry().getKey());
        revision++;
    }

    Map<Long, int[]> snapshot() { return new LinkedHashMap<>(chunks); }

    // Loading is asynchronous. Preserve newly surveyed columns even in overlapping chunks.
    void restore(Map<Long, int[]> history) {
        if (history.isEmpty()) return;
        var recent = snapshot();
        chunks.clear();
        chunks.putAll(history);
        history.values().forEach(this::includeHeights);
        recent.forEach((k, tile) -> {
            int[] old = chunks.get(k);
            if (old != null) {
                int[] merged = tile.clone();
                for (int i = 0; i < 256; i++) if (merged[i] == 0) merged[i] = old[i];
                chunks.put(k, merged);
            } else chunks.put(k, tile);
        });
        while (chunks.size() > LIMIT) chunks.pollFirstEntry();
        revision++;
    }

    record History(Map<Long, int[]> cells, Map<Long, byte[][]> sections) {}

    void restore(History history) {
        restore(history.cells);
        for (var entry : history.sections.entrySet()) {
            if (sections.size() >= MAX_SECTIONS) break;
            if (chunks.containsKey(entry.getKey())) sections.putIfAbsent(entry.getKey(), entry.getValue());
        }
    }

    static Map<Long, int[]> read(Path path) throws IOException { return load(path).cells; }

    static History load(Path path) throws IOException {
        if (!Files.isRegularFile(path)) return new History(Map.of(), Map.of());
        try (var in = new DataInputStream(new GZIPInputStream(new BufferedInputStream(Files.newInputStream(path))))) {
            int format = in.readInt();
            if (format != FORMAT && format != WITH_FACADES) throw new IOException("Unrecognized atlas version");
            var walls = new LinkedHashMap<Long, byte[][]>();
            int count = in.readInt();
            if (count < 0 || count > LIMIT) throw new IOException("Invalid atlas size");
            Map<Long, int[]> result = new LinkedHashMap<>();
            for (int n = 0; n < count; n++) {
                long key = in.readLong();
                int[] tile = new int[256];
                for (int i = 0; i < tile.length; i++) {
                    int cell = in.readInt();
                    if ((cell >>> 16 & 31) >= COVERS.length || (cell >>> 21 & 31) >= COVERS.length)
                        throw new IOException("Invalid atlas palette");
                    tile[i] = cell;
                }
                result.put(key, tile);
                if (format == WITH_FACADES && in.readBoolean()) {
                    if (walls.size() >= MAX_SECTIONS) throw new IOException("Invalid atlas sections");
                    byte[][] parts = new byte[256][];
                    for (int i = 0; i < parts.length; i++) {
                        int depth = in.readUnsignedByte();
                        if (depth == 0) continue;
                        if (depth > PROFILE_HEIGHT) throw new IOException("Invalid profile depth");
                        parts[i] = new byte[depth];
                        in.readFully(parts[i]);
                        for (byte id : parts[i])
                            if (id < 0 || (id & 31) >= COVERS.length) throw new IOException("Invalid material");
                    }
                    walls.put(key, parts);
                }
            }
            if (in.read() != -1) throw new IOException("Unexpected atlas data");
            return new History(result, walls);
        }
    }

    static void write(Path path, Map<Long, int[]> snapshot) throws IOException {
        write(path, snapshot, Map.of());
    }

    static void write(Path path, Map<Long, int[]> snapshot, Map<Long, byte[][]> details) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "survey-", ".tmp");
        try {
            try (var out = new DataOutputStream(new GZIPOutputStream(new BufferedOutputStream(Files.newOutputStream(temp))))) {
                out.writeInt(details.isEmpty() ? FORMAT : WITH_FACADES);
                out.writeInt(snapshot.size());
                for (var entry : snapshot.entrySet()) {
                    out.writeLong(entry.getKey());
                    for (int cell : entry.getValue()) out.writeInt(cell);
                    if (!details.isEmpty()) {
                        var sections = details.get(entry.getKey());
                        out.writeBoolean(sections != null);
                        if (sections != null) for (var profile : sections) {
                            out.writeByte(profile == null ? 0 : profile.length);
                            if (profile != null) out.write(profile);
                        }
                    }
                }
            }
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
