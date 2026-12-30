package cn.xianmen.core;

import cn.xianmen.sect.Valley;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.WeakHashMap;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import static cn.xianmen.core.AtlasRelief.*;

/** Fixed-size overview sent by the server. No chunk tickets, world generation or seed transfer. */
record AtlasChart(AtlasRelief surface) implements CustomPacketPayload {
    static final Type<AtlasChart> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("xianmen", "chart"));
    static final StreamCodec<FriendlyByteBuf, AtlasChart> CODEC = StreamCodec.of((out, packet) -> {
        out.writeInt(packet.surface.x()).writeInt(packet.surface.z()).writeBoolean(packet.surface.qingxi());
        for (short value : packet.surface.grid()) out.writeShort(value);
    }, in -> {
        int x = in.readInt(), z = in.readInt();
        boolean city = in.readBoolean();
        short[] grid = new short[CELLS];
        for (int i = 0; i < grid.length; i++) grid[i] = in.readShort();
        return new AtlasChart(new AtlasRelief(x, z, grid, city));
    });
    static Consumer<AtlasRelief> receive = ignored -> {};
    @Override public Type<AtlasChart> type() { return TYPE; }

    private static final java.util.concurrent.ExecutorService WORKER = Executors.newSingleThreadExecutor(
        Thread.ofPlatform().daemon().name("xianmen-opening-survey").factory());
    private static final WeakHashMap<ServerPlayer, Origin> ORIGINS = new WeakHashMap<>();
    private record Origin(int x, int z, boolean city) {}

    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 60 != 8) return;
        if (p.level().dimension() != Level.OVERWORLD) {
            ORIGINS.remove(p);
            return;
        }
        Origin previous = ORIGINS.get(p);
        if (previous != null && Math.hypot(previous.x - p.getX(), previous.z - p.getZ()) < 480) return;
        var level = p.serverLevel();
        var book = Register.get(p);
        boolean city = Valley.hasRiverCity(level, book.prepared) || book.homes.values().stream()
            .anyMatch(h -> h.school().getBoolean("mountain") && Valley.hasRiverCity(level, h.center()));
        // Align to both grids so repeated surveys don't move river banks.
        Origin origin = new Origin(Math.floorDiv(p.getBlockX(), 48) * 48 + 4,
            Math.floorDiv(p.getBlockZ(), 48) * 48 + 4, city);
        ORIGINS.put(p, origin);
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        var state = source.randomState();
        var depth = state.router().depth();
        int sea = generator.getSeaLevel();
        var bounds = LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight());
        Path region = p.server.getWorldPath(LevelResource.ROOT).resolve("region");
        int flat = generator instanceof FlatLevelSource
            ? generator.getBaseHeight(0, 0, Heightmap.Types.WORLD_SURFACE_WG, bounds, state) - 1 : Integer.MIN_VALUE;
        int spawn = p.getBlockY() - 1;
        WORKER.execute(() -> {
            try {
                short[] grid = new short[CELLS];
                if (flat != Integer.MIN_VALUE) {
                    java.util.Arrays.fill(grid, encode(flat < bounds.getMinBuildHeight() ? spawn : flat, false));
                } else {
                    survey(grid, 0, origin, SIZE, STEP, RADIUS, depth, sea);
                    survey(grid, INNER, origin, SIDE, OUTER_STEP, EXTENT, depth, sea);
                }
                send(p, origin, grid);
                // The first overview is ready immediately. Refine with the actual saved
                // surface, including custom worlds, without touching live chunks off-thread.
                short[] saved = grid.clone();
                if (refine(region, origin, saved, bounds.getMinBuildHeight(), bounds.getHeight()))
                    send(p, origin, saved);
            } catch (RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger("xianmen/atlas").warn("Regional survey failed", e);
            }
        });
    }

    private static void survey(short[] data, int offset, Origin origin, int size, int step, int radius,
                               DensityFunction depth, int sea) {
        for (int j = 0; j < size; j++) for (int i = 0; i < size; i++) {
            int x = origin.x + i * step - radius, z = origin.z + j * step - radius;
            int h = (int)Math.round(99.2 + 128 * depth.compute(new DensityFunction.SinglePointContext(x, 64, z)));
            data[offset + j * size + i] = encode(Math.max(h, sea - 1), h < sea);
        }
    }

    private static void send(ServerPlayer p, Origin origin, short[] data) {
        p.server.execute(() -> {
            if (ORIGINS.get(p) != origin || p.hasDisconnected() || p.level().dimension() != Level.OVERWORLD) return;
            PacketDistributor.sendToPlayer(p, new AtlasChart(new AtlasRelief(origin.x, origin.z, data, origin.city)));
        });
    }

    // Read-only Anvil snapshot. Only collect two heightmaps, never load entities or sections.
    // A sector being replaced by the game, external chunks and unknown compression retain the estimate.
    private static final int SAVED_RADIUS = 1200;

    private static boolean refine(Path dir, Origin origin, short[] data, int bottom, int height) {
        int x0 = origin.x - RADIUS, z0 = origin.z - RADIUS;
        int bits = 32 - Integer.numberOfLeadingZeros(height);
        var header = ByteBuffer.allocate(4096);
        var buffer = ByteBuffer.allocate(256 * 1024);
        boolean changed = false;
        for (int rz = (origin.z - SAVED_RADIUS) >> 9; rz <= (origin.z + SAVED_RADIUS) >> 9; rz++) {
            for (int rx = (origin.x - SAVED_RADIUS) >> 9; rx <= (origin.x + SAVED_RADIUS) >> 9; rx++) {
                Path path = dir.resolve("r." + rx + "." + rz + ".mca");
                if (!Files.isRegularFile(path)) continue;
                try (var channel = FileChannel.open(path)) {
                    header.clear();
                    if (channel.read(header, 0) != header.capacity()) continue;
                    for (int k = 0; k < 1024; k++) {
                        int loc = header.getInt(4 * k), bytes = (loc & 255) * 4096;
                        if ((loc >>> 8) < 2 || bytes == 0 || bytes > buffer.capacity()) continue;
                        int wx = rx * 512 + (k & 31) * 16 + 4, wz = rz * 512 + (k >> 5) * 16 + 4;
                        int i = (wx - x0) / STEP, j = (wz - z0) / STEP;
                        boolean local = i >= 0 && j >= 0 && i < SIZE && j < SIZE;
                        // Each 16-block chunk contains at most one point of the
                        // coarser grid. Skip the rest before reading any sectors.
                        int ox = Math.floorMod(origin.x - wx, OUTER_STEP);
                        int oz = Math.floorMod(origin.z - wz, OUTER_STEP);
                        int dx = wx + ox - origin.x, dz = wz + oz - origin.z;
                        boolean outer = ox < 12 && oz < 12 && Math.max(Math.abs(dx), Math.abs(dz)) >= RADIUS - 72
                            && dx * dx + dz * dz <= SAVED_RADIUS * SAVED_RADIUS;
                        if (!local && !outer) continue;
                        buffer.clear().limit(bytes);
                        if (channel.read(buffer, (long)(loc >>> 8) * 4096) != bytes) continue;
                        try {
                            CompoundTag maps = heights(buffer, bytes);
                            if (maps == null) continue;
                            long[] top = maps.getLongArray("MOTION_BLOCKING_NO_LEAVES");
                            long[] floor = maps.getLongArray("OCEAN_FLOOR");
                            int words = (255 / (64 / bits)) + 1;
                            if (top.length != words || floor.length != words) continue;
                            if (outer) {
                                int at = (4 + oz) * 16 + 4 + ox;
                                int y = unpack(top, bits, at);
                                if (y > 0 && y <= height) {
                                    int index = INNER + (dz + EXTENT) / OUTER_STEP * SIDE + (dx + EXTENT) / OUTER_STEP;
                                    data[index] = encode(bottom + y - 1, unpack(floor, bits, at) < y);
                                    changed = true;
                                }
                            }
                            if (!local) continue;
                            for (int v = 0; v < 2 && j + v < SIZE; v++) for (int u = 0; u < 2 && i + u < SIZE; u++) {
                                int at = (4 + v * STEP) * 16 + 4 + u * STEP;
                                int y = unpack(top, bits, at);
                                if (y == 0 || y > height) continue;
                                data[(j + v) * SIZE + i + u] = encode(bottom + y - 1, unpack(floor, bits, at) < y);
                                changed = true;
                            }
                        } catch (IOException | RuntimeException ignored) { /* concurrent save */ }
                    }
                } catch (IOException ignored) { /* overview remains available */ }
            }
        }
        return changed;
    }

    private static int unpack(long[] data, int bits, int at) {
        int n = 64 / bits;
        return (int)(data[at / n] >>> (at % n * bits)) & ((1 << bits) - 1);
    }

    private static CompoundTag heights(ByteBuffer buf, int bytes) throws IOException {
        int n = buf.getInt(0);
        if (n <= 1 || n > bytes - 4) return null;
        int compression = buf.get(4) & 255;
        if (compression < 1 || compression > 4) return null;
        var fields = new CollectFields(
            new FieldSelector("Heightmaps", LongArrayTag.TYPE, "MOTION_BLOCKING_NO_LEAVES"),
            new FieldSelector("Heightmaps", LongArrayTag.TYPE, "OCEAN_FLOOR"));
        try (var in = new DataInputStream(RegionFileVersion.fromId(compression)
                .wrap(new ByteArrayInputStream(buf.array(), 5, n - 1)))) {
            NbtIo.parse(in, fields, NbtAccounter.create(16 * 1024 * 1024));
            return fields.getResult() instanceof CompoundTag root ? root.getCompound("Heightmaps") : null;
        }
    }
}
