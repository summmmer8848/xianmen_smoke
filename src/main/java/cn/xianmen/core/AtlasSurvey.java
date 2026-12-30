package cn.xianmen.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.LevelResource;

import static cn.xianmen.core.AtlasTerrain.*;

/** All world reads stay on the client thread. Neither the camera nor the HUD drives exploration. */
final class AtlasSurvey {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("xianmen/atlas");
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(
        Thread.ofPlatform().daemon().name("xianmen-atlas-io").factory());
    private static final int CHUNKS_PER_TICK = 8;
    private static final long BUDGET_NS = 1_200_000;
    private record Offset(int x, int z) {}
    private static final Offset[] ORDER = surveyOrder();

    final ClientLevel level;
    final AtlasTerrain terrain = new AtlasTerrain();
    AtlasPage page;

    void overview(AtlasRelief relief) {
        page = page.include(relief.x(), relief.z(), AtlasRelief.RADIUS + 90);
        terrain.overview(relief);
    }
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final Path path;
    private final byte[] section = new byte[PROFILE_HEIGHT];
    private int depth;
    private final IdentityHashMap<BlockState, Cover> finishes = new IdentityHashMap<>();
    private CompletableFuture<AtlasTerrain.History> loading;
    private int cursor, near, ticks;
    private final Offset[] priority = new Offset[2];
    private int queued;
    private int originX = Integer.MIN_VALUE, originZ;
    private long savedRevision;

    AtlasSurvey(Minecraft client) {
        level = client.level;
        page = AtlasPage.around(client.player.getX(), client.player.getZ());
        var local = client.getSingleplayerServer();
        var remote = client.getCurrentServer();
        String world = local != null
            ? "local/" + local.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize()
                + "/" + local.getWorldData().worldGenOptions().seed()
            : remote != null ? "server/" + remote.ip : null;
        if (world == null) {
            path = null;
            return;
        }
        String identity = world + "/" + client.player.getUUID() + "/" + level.dimension().location();
        UUID id = UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
        path = client.gameDirectory.toPath().resolve("xianmen/atlas").resolve(id + ".gz");
        loading = CompletableFuture.supplyAsync(() -> {
            try {
                return AtlasTerrain.load(path);
            } catch (IOException e) {
                LOG.warn("Could not read exploration history {}", path, e);
                return new AtlasTerrain.History(Map.of(), Map.of());
            }
        }, IO);
    }

    void save() {
        if (path == null || terrain.revision() == savedRevision) return;
        var snapshot = terrain.snapshot();
        var sections = terrain.details();
        var pending = loading;
        savedRevision = terrain.revision();
        IO.execute(() -> {
            try {
                if (pending != null) {
                    // A quick dimension change may close the survey before its first read completes.
                    var merged = new AtlasTerrain();
                    snapshot.forEach((k, v) -> merged.publish((int)(k >> 32), k.intValue(), v));
                    sections.forEach((k, v) -> merged.detail((int)(k >> 32), k.intValue(), v));
                    merged.restore(pending.join());
                    AtlasTerrain.write(path, merged.snapshot(), merged.details());
                } else AtlasTerrain.write(path, snapshot, sections);
            } catch (IOException e) {
                LOG.warn("Could not save exploration history {}", path, e);
            }
        });
    }

    private static Offset[] surveyOrder() {
        var offsets = new ArrayList<Offset>();
        int range = (RADIUS + 15) / 16;
        for (int z = -range; z <= range; z++) {
            for (int x = -range; x <= range; x++) offsets.add(new Offset(x, z));
        }
        offsets.sort(Comparator.comparingInt(o -> o.x * o.x + o.z * o.z));
        return offsets.toArray(Offset[]::new);
    }

    void ahead(int x, int z, int px, int pz) {
        if (queued < priority.length && visible(x - px, z - pz))
            priority[queued++] = new Offset(x >> 4, z >> 4);
    }

    void tick(int x, int z) {
        page = page.include(x, z, RADIUS + 90);
        if (loading != null && loading.isDone()) {
            var history = loading.join();
            terrain.restore(history);
            for (long id : history.cells().keySet()) {
                int hx = (int)(id >> 32) * 16, hz = (int)id * 16;
                if (Math.hypot(hx - x, hz - z) < 4096) page = page.include(hx, hz, 112);
            }
            loading = null;
        }
        if (++ticks % 600 == 0 && loading == null) save();
        int cx = x >> 4, cz = z >> 4;
        if (Math.abs((long)cx - originX) > 2 || Math.abs((long)cz - originZ) > 2) cursor = 0;
        originX = cx;
        originZ = cz;
        long deadline = System.nanoTime() + BUDGET_NS;
        for (int i = 0; i < CHUNKS_PER_TICK; i++) {
            // Reserve one slot for the 3x3 around the player, without starving the outer ring.
            if (queued > 0 && i >= 2) {
                Offset ahead = priority[--queued];
                if (Math.abs(ahead.x - cx) <= RADIUS / 16 && Math.abs(ahead.z - cz) <= RADIUS / 16)
                    sample(ahead.x, ahead.z, x, z);
            } else {
                Offset offset = i == 1 ? ORDER[near] : ORDER[cursor];
                if (i == 1) near = (near + 1) % 9;
                else cursor = (cursor + 1) % ORDER.length;
                sample(cx + offset.x, cz + offset.z, x, z);
            }
            if (System.nanoTime() >= deadline) break;
        }
    }

    private void sample(int cx, int cz, int px, int pz) {
        int x0 = cx << 4, z0 = cz << 4;
        if (!visible(Math.clamp(px, x0, x0 + 15) - px, Math.clamp(pz, z0, z0 + 15) - pz)) return;
        LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, false);
        if (chunk == null) return;
        int[] old = terrain.chunk(cx, cz);
        int[] updated = null;
        byte[][] oldParts = terrain.sections(cx, cz), parts = null;
        for (int i = 0; i < 256; i++) {
            int x = x0 + (i & 15), z = z0 + (i >> 4);
            if (!visible(x - px, z - pz)) continue;
            depth = 0;
            int cell = surface(chunk, x, z);
            byte[] prev = oldParts == null ? null : oldParts[i];
            if (depth == 0 ? prev != null : prev == null || !Arrays.equals(prev, 0, prev.length, section, 0, depth)) {
                if (parts == null) parts = oldParts == null ? new byte[256][] : oldParts.clone();
                parts[i] = depth == 0 ? null : Arrays.copyOf(section, depth);
            }
            if (cell == (old == null ? 0 : old[i])) continue;
            if (updated == null) updated = old == null ? new int[256] : old.clone();
            updated[i] = cell;
        }
        if (updated != null) terrain.publish(cx, cz, updated);
        if (parts != null) terrain.detail(cx, cz, parts);
    }

    private int surface(LevelChunk chunk, int x, int z) {
        int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
        int bottom = level.getMinBuildHeight();
        if (y < bottom) return 0;
        BlockState state = chunk.getBlockState(pos.set(x, y, z));
        if (state.is(BlockTags.LEAVES)) {
            int crown = y;
            Tree kind = state.is(Blocks.CHERRY_LEAVES) ? Tree.CHERRY
                : state.is(Blocks.SPRUCE_LEAVES) ? Tree.PINE : Tree.BROADLEAF;
            // MOTION_BLOCKING_NO_LEAVES is not sent to clients. Search under canopy
            // only, bounded even for floating leaves in a high-build-limit world.
            while (y > bottom && crown - y < 32) {
                state = chunk.getBlockState(pos.set(x, --y, z));
                if (!state.is(BlockTags.LEAVES) && (state.blocksMotion() || !state.getFluidState().isEmpty())) break;
            }
            if (state.is(BlockTags.LEAVES) || state.isAir()) return pack(crown, Cover.HEDGE, Tree.NONE, 0);
            int logTop = y;
            while (y > bottom && logTop - y < 32 && state.is(BlockTags.LOGS)) {
                state = chunk.getBlockState(pos.set(x, --y, z));
            }
            // Retain real trunk locations, leaving paths and water visible under the canopy.
            if (logTop - y >= 2) return pack(y, material(state), kind, crown - y);
            if (crown - y <= 2) return pack(crown, Cover.HEDGE, Tree.NONE, 0);
        }
        if (state.is(Blocks.FARMLAND) && chunk.getBlockState(pos.set(x, y + 1, z)).is(BlockTags.CROPS))
            return pack(y, Cover.CROP, Tree.NONE, 0);
        pos.set(x, y, z);
        Cover cover = material(state);
        boolean overhang = y > bottom + 1 && chunk.getBlockState(pos.set(x, y - 1, z)).isAir();
        if (y > bottom + 1 && (architectural(cover) || overhang && (cover == Cover.ROCK || cover == Cover.SAND
                || cover == Cover.SLATE || cover == Cover.HEDGE))) {
            // A covered bridge or arcade may have several solid courses over a clear passage.
            section[0] = course(state, cover);
            int gap = 0, floor = 0, natural = 0;
            for (int i = 1; i < section.length && y - i >= bottom; i++) {
                var part = chunk.getBlockState(pos.set(x, y - i, z));
                Cover kind = part.isAir() ? Cover.UNKNOWN : material(part);
                section[i] = course(part, kind);
                if (kind == Cover.UNKNOWN) { gap++; continue; }
                if (gap >= 2 && floor == 0) floor = i;
                gap = 0;
                // Sandstone, stone bands and under-roof foliage need not end a building.
                if (architectural(kind)) natural = 0;
                else if (kind == Cover.ROCK || kind == Cover.SAND || kind == Cover.SLATE || kind == Cover.HEDGE) {
                    if (++natural >= 3) break;
                } else break;
                depth = i + 1;
            }
            if (floor != 0) {
                depth = Math.max(depth, floor + 1);
                return raised(y, cover, AtlasTerrain.material(section[floor]), floor);
            }
            if (depth > 1) return pack(y, cover, Tree.NONE, 0);
        }
        if (cover != Cover.WATER && cover != Cover.MEADOW && cover != Cover.EARTH && cover != Cover.SAND
                && y > bottom + 1 && chunk.getBlockState(pos.set(x, y - 1, z)).isAir()) {
            // A thin deck, roof edge or floating platform. Limit the descent even over the void.
            for (int h = y - 2; h >= Math.max(bottom, y - 48); h--) {
                var lower = chunk.getBlockState(pos.set(x, h, z));
                if (lower.blocksMotion() || !lower.getFluidState().isEmpty())
                    return raised(y, cover, material(lower), y - h);
            }
        }
        return pack(y, cover, Tree.NONE, 0);
    }

    private static byte course(BlockState state, Cover material) {
        if (material == Cover.UNKNOWN) return 0;
        int shape = 0;
        if (state.hasProperty(BlockStateProperties.SLAB_TYPE))
            shape = switch (state.getValue(BlockStateProperties.SLAB_TYPE)) {
                case TOP -> UPPER;
                case BOTTOM -> LOWER;
                default -> 0;
            };
        else if (state.is(BlockTags.STAIRS)) shape = STAIR;
        if (state.is(BlockTags.FENCE_GATES) && state.getValue(BlockStateProperties.OPEN)) return 0;
        return (byte)(material.ordinal() | shape);
    }

    private static boolean architectural(Cover kind) {
        return switch (kind) {
            case TILE, PAVING, TIMBER, DARK_WOOD, PLASTER, BRICK, COPPER, LAMP, CLAY,
                 WINDOW, LATTICE, POST, DOOR, MASONRY, BEAM, RAIL -> true;
            default -> false;
        };
    }

    private Cover material(BlockState s) {
        Cover cached = finishes.get(s);
        if (cached != null) return cached;
        Cover kind = classify(s);
        // Only vanilla finishes are position-independent. Modded map colours may vary by position.
        if (s.getBlock().getClass().getName().startsWith("net.minecraft.")) finishes.put(s, kind);
        return kind;
    }

    private Cover classify(BlockState s) {
        if (s.is(Blocks.DEEPSLATE_TILES) || s.is(Blocks.DEEPSLATE_BRICKS)
                || s.is(Blocks.POLISHED_DEEPSLATE) || s.is(Blocks.POLISHED_BLACKSTONE_BRICKS)) return Cover.TILE;
        if (s.is(Blocks.BRICKS) || s.is(Blocks.RED_NETHER_BRICKS) || s.is(Blocks.RED_TERRACOTTA)) return Cover.BRICK;
        if (s.is(Blocks.SANDSTONE) || s.is(Blocks.SMOOTH_SANDSTONE) || s.is(Blocks.CUT_SANDSTONE)
                || s.is(Blocks.MUD_BRICKS) || s.is(Blocks.PACKED_MUD)) return Cover.CLAY;
        if (s.is(BlockTags.WALLS) || s.is(Blocks.ANDESITE) || s.is(Blocks.POLISHED_DIORITE)
                || s.is(Blocks.TUFF_BRICKS) || s.is(Blocks.POLISHED_TUFF)) return Cover.MASONRY;
        if (s.is(BlockTags.DOORS)) return Cover.DOOR;
        if (s.is(BlockTags.FENCES)) return Cover.RAIL;
        if (s.is(BlockTags.FENCE_GATES) || s.is(BlockTags.TRAPDOORS)) return Cover.LATTICE;
        if (s.is(BlockTags.LOGS)) return s.hasProperty(BlockStateProperties.AXIS)
            && s.getValue(BlockStateProperties.AXIS) != Direction.Axis.Y ? Cover.BEAM : Cover.POST;
        if (s.is(Blocks.GLASS) || s.is(Blocks.TINTED_GLASS) || s.is(Blocks.GLASS_PANE)
                || s.is(Blocks.IRON_BARS) || s.getBlock() instanceof net.minecraft.world.level.block.StainedGlassBlock
                || s.getBlock() instanceof net.minecraft.world.level.block.StainedGlassPaneBlock) return Cover.WINDOW;
        if (s.is(Blocks.DIRT_PATH)) return Cover.PATH;
        if (s.is(Blocks.FARMLAND)) return Cover.FIELD;
        if (s.is(Blocks.LANTERN) || s.is(Blocks.GLOWSTONE) || s.is(Blocks.SEA_LANTERN)) return Cover.LAMP;
        if (s.is(Blocks.DARK_OAK_PLANKS) || s.is(Blocks.SPRUCE_PLANKS)) return Cover.DARK_WOOD;
        if (s.is(BlockTags.PLANKS) || s.is(BlockTags.WOODEN_STAIRS)
                || s.is(BlockTags.WOODEN_SLABS)) return Cover.TIMBER;
        if (s.is(BlockTags.STONE_BRICKS) || s.is(Blocks.POLISHED_ANDESITE)
                || s.is(Blocks.STONE_BRICK_SLAB) || s.is(Blocks.ANDESITE_SLAB) || s.is(Blocks.SMOOTH_STONE)
                || s.is(Blocks.COBBLESTONE) || s.is(Blocks.GRAVEL)) return Cover.PAVING;
        var m = s.getMapColor(level, pos);
        if (m == MapColor.WATER || s.is(Blocks.BUBBLE_COLUMN)) return Cover.WATER;
        if (m == MapColor.ICE) return Cover.ICE;
        if (s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.SNOW) || s.is(Blocks.POWDER_SNOW)) return Cover.SNOW;
        if (m == MapColor.SNOW || m == MapColor.QUARTZ || m == MapColor.TERRACOTTA_WHITE) return Cover.PLASTER;
        if (m == MapColor.GRASS) return Cover.MEADOW;
        if (m == MapColor.PLANT || m == MapColor.COLOR_GREEN || m == MapColor.COLOR_LIGHT_GREEN) return Cover.HEDGE;
        if (m == MapColor.SAND) return Cover.SAND;
        if (m == MapColor.DIRT || m == MapColor.PODZOL) return Cover.EARTH;
        if (m == MapColor.WOOD || m == MapColor.COLOR_BROWN) return Cover.TIMBER;
        if (m == MapColor.DEEPSLATE || m == MapColor.COLOR_BLACK || m == MapColor.COLOR_GRAY
                || m == MapColor.TERRACOTTA_BLACK || m == MapColor.TERRACOTTA_GRAY)
            return s.is(BlockTags.SLABS) || s.is(BlockTags.STAIRS) || s.is(BlockTags.WALLS)
                || m == MapColor.COLOR_GRAY || m == MapColor.COLOR_BLACK ? Cover.TILE : Cover.SLATE;
        if (m == MapColor.COLOR_CYAN || m == MapColor.WARPED_STEM || m == MapColor.DIAMOND) return Cover.COPPER;
        if (m == MapColor.FIRE) return Cover.LAVA;
        if (m == MapColor.NETHER) return Cover.NETHER;
        if (m == MapColor.COLOR_RED || m == MapColor.TERRACOTTA_RED || m == MapColor.COLOR_ORANGE) return Cover.BRICK;
        if (m == MapColor.TERRACOTTA_ORANGE || m == MapColor.TERRACOTTA_YELLOW) return Cover.CLAY;
        return Cover.ROCK;
    }
}
