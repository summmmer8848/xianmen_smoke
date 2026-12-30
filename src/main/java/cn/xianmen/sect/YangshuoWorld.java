package cn.xianmen.sect;

import cn.xianmen.core.Register;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** First-pass adapter for the imported WorldPainter Yangshuo overworld. */
public final class YangshuoWorld {
    public static final long SEED = 27_594_263L;
    public static final int SECT_X = 4560, SECT_Z = 3992;
    public static final int CITY_X = 5016, CITY_Z = 4576;
    private static final int DOCK_HINT_X = 4880, DOCK_HINT_Z = 4824;
    private static final int MARKER_RADIUS = 8;

    private YangshuoWorld() {}

    public static boolean isMainWorld(ServerLevel world) {
        return world.getSeed() == SEED && world.dimension() == net.minecraft.world.level.Level.OVERWORLD;
    }

    /** Returns the chosen gate center. Height is sampled from the imported map, never assumed to be 64. */
    public static BlockPos prepare(ServerLevel world, CompoundTag layout) {
        int grade = grade(world, SECT_X, SECT_Z);
        var center = new BlockPos(SECT_X, grade + 5, SECT_Z);
        layout.putBoolean("yangshuo", true);
        layout.putLong("yangshuoSect", center.asLong());
        layout.putLong("yangshuoCity", new BlockPos(CITY_X, surface(world, CITY_X, CITY_Z), CITY_Z).asLong());
        layout.putInt("yangshuoVersion", 1);
        return center;
    }

    /** Places the first compound and the first travel network once the player actually claims the sect. */
    public static BlockPos ensureBuilt(ServerLevel world, BlockPos planned, CompoundTag layout) {
        if (!isMainWorld(world)) return planned;
        if (layout.getBoolean("yangshuoBuilt")) return planned;
        loadBox(world, SECT_X - 48, SECT_X + 72, SECT_Z - 48, SECT_Z + 132);
        var actual = new CompoundPlan().place(world, new BlockPos(SECT_X, 0, SECT_Z), 28);
        if (actual == null) return null;
        buildCityAndRoutes(world, actual, layout);
        layout.putBoolean("yangshuoBuilt", true);
        layout.putLong("yangshuoSect", actual.asLong());
        return actual;
    }

    private static void buildCityAndRoutes(ServerLevel world, BlockPos sect, CompoundTag layout) {
        var city = new BlockPos(CITY_X, surface(world, CITY_X, CITY_Z), CITY_Z);
        loadBox(world, CITY_X - 64, CITY_X + 64, CITY_Z - 64, CITY_Z + 64);
        buildCity(world, city);
        var dock = findWater(world, DOCK_HINT_X, DOCK_HINT_Z);
        if (dock == null) dock = new BlockPos(DOCK_HINT_X, surface(world, DOCK_HINT_X, DOCK_HINT_Z), DOCK_HINT_Z);
        loadBox(world, Math.min(city.getX(), dock.getX()) - 16, Math.max(city.getX(), dock.getX()) + 16,
            Math.min(city.getZ(), dock.getZ()) - 16, Math.max(city.getZ(), dock.getZ()) + 16);
        buildRoad(world, sect.south(72), city.north(52), 2);
        buildRoad(world, city.south(34), dock, 2);
        buildDock(world, dock);

        CityRegistry.registerCity(world, "qingxi", "清溪城", city, 192, 3);
        CityRegistry.registerCity(world, "dongbu", "东埠", dock, 96, 2);
        var mine = marker(world, "mine", "矿山", SECT_X - 320, SECT_Z - 360, 2);
        var fengyang = marker(world, "fengyang", "丰阳城", 5208, 4480, 3);
        CityRegistry.registerCity(world, "mine", "矿山", mine, 96, 2);
        CityRegistry.registerCity(world, "fengyang", "丰阳城", fengyang, 192, 3);
        TravelNetwork.register(world, "sect-qingxi", "stone", "sect", "qingxi",
            sect.distManhattan(city));
        TravelNetwork.register(world, "qingxi-dongbu", "river", "qingxi", "dongbu",
            city.distManhattan(dock));
        TravelNetwork.register(world, "sect-mine", "stone", "sect", "mine",
            sect.distManhattan(mine));
        TravelNetwork.register(world, "qingxi-fengyang", "stone", "qingxi", "fengyang",
            city.distManhattan(fengyang));
        layout.putLong("yangshuoDock", dock.asLong());
    }

    private static void buildCity(ServerLevel world, BlockPos city) {
        int y = city.getY();
        for (int x = -50; x <= 50; x++) for (int z = -50; z <= 50; z++) {
            if (Math.max(Math.abs(x), Math.abs(z)) > 46) continue;
            pad(world, city.getX() + x, city.getZ() + z, y,
                Math.abs(x) <= 2 || Math.abs(z) <= 2 ? Blocks.STONE_BRICKS : Blocks.GRASS_BLOCK);
        }
        for (int x = -48; x <= 48; x++) for (int z = -48; z <= 48; z++) {
            if (Math.abs(x) != 48 && Math.abs(z) != 48) continue;
            if (Math.abs(x) <= 5 && z == -48) continue;
            for (int j = 1; j <= 4; j++) set(world, city.offset(x, j, z), Blocks.STONE_BRICKS);
        }
        box(world, city.offset(-22, 0, -24), 19, 15, "清溪府衙");
        box(world, city.offset(22, 0, -10), 17, 13, "河市会馆");
        box(world, city.offset(-22, 0, 20), 17, 13, "听雨客舍");
        box(world, city.offset(22, 0, 24), 17, 13, "百工坊");
        sign(world, city.offset(0, 2, -48), "清溪城");
        sign(world, city.offset(-22, 2, -32), "清溪府衙");
        sign(world, city.offset(22, 2, -18), "河市会馆");
        sign(world, city.offset(0, 2, 48), "南门水路");
    }

    private static void box(ServerLevel world, BlockPos base, int width, int depth, String title) {
        int y = base.getY();
        for (int x = -width / 2; x <= width / 2; x++) for (int z = -depth / 2; z <= depth / 2; z++) {
            int wall = Math.abs(x) == width / 2 || Math.abs(z) == depth / 2 ? 1 : 0;
            pad(world, base.getX() + x, base.getZ() + z, y,
                wall == 1 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS);
            if (wall == 1) for (int h = 1; h <= 4; h++) set(world, base.offset(x, h, z), Blocks.SPRUCE_LOG);
            else for (int h = 1; h <= 4; h++) set(world, base.offset(x, h, z), Blocks.AIR);
        }
        for (int x = -width / 2 - 1; x <= width / 2 + 1; x++)
            for (int z = -depth / 2 - 1; z <= depth / 2 + 1; z++)
                if (Math.max(Math.abs(x), Math.abs(z)) == Math.max(width / 2 + 1, depth / 2 + 1))
                    set(world, base.offset(x, 5, z), Blocks.DARK_OAK_SLAB);
        sign(world, base.offset(0, 2, -depth / 2), title);
    }

    private static BlockPos marker(ServerLevel world, String id, String name, int x, int z, int tier) {
        int y = surface(world, x, z);
        var at = new BlockPos(x, y, z);
        loadBox(world, x - MARKER_RADIUS, x + MARKER_RADIUS, z - MARKER_RADIUS, z + MARKER_RADIUS);
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++)
            pad(world, x + dx, z + dz, y, Blocks.STONE_BRICKS);
        for (int h = 1; h <= 3; h++) set(world, at.offset(0, h, 0), Blocks.CHISELED_STONE_BRICKS);
        sign(world, at.offset(0, 4, 0), name);
        return at;
    }

    private static void buildDock(ServerLevel world, BlockPos dock) {
        int y = dock.getY();
        for (int i = 0; i <= 18; i++) {
            var at = dock.offset(0, 0, i);
            set(world, at, Blocks.SPRUCE_PLANKS);
            set(world, at.above(), Blocks.SPRUCE_PLANKS);
            if (i % 4 == 0) {
                set(world, at.below(), Blocks.SPRUCE_LOG);
                set(world, at.below(2), Blocks.SPRUCE_LOG);
            }
        }
        sign(world, dock.offset(0, 2, 0), "东埠渡口");
    }

    private static void buildRoad(ServerLevel world, BlockPos from, BlockPos to, int radius) {
        int length = Math.max(1, Math.max(Math.abs(to.getX() - from.getX()), Math.abs(to.getZ() - from.getZ())));
        for (int i = 0; i <= length; i++) {
            int x = from.getX() + Math.round((to.getX() - from.getX()) * i / (float) length);
            int z = from.getZ() + Math.round((to.getZ() - from.getZ()) * i / (float) length);
            int y = surface(world, x, z);
            for (int s = -radius; s <= radius; s++) {
                int px = Math.abs(to.getZ() - from.getZ()) >= Math.abs(to.getX() - from.getX()) ? x + s : x;
                int pz = Math.abs(to.getZ() - from.getZ()) >= Math.abs(to.getX() - from.getX()) ? z : z + s;
                pad(world, px, pz, y, Math.abs(s) == radius ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS);
            }
        }
    }

    private static BlockPos findWater(ServerLevel world, int x, int z) {
        BlockPos best = null;
        double distance = Double.POSITIVE_INFINITY;
        for (int dx = -64; dx <= 64; dx++) for (int dz = -64; dz <= 64; dz++) {
            var at = new BlockPos(x + dx, surface(world, x + dx, z + dz), z + dz);
            if (world.getBlockState(at).is(Blocks.WATER) && world.isEmptyBlock(at.above())) {
                double d = dx * dx + dz * dz;
                if (d < distance) { best = at; distance = d; }
            }
        }
        return best;
    }

    private static int grade(ServerLevel world, int x, int z) {
        var values = new ArrayList<Integer>();
        for (int dx = -24; dx <= 24; dx += 8) for (int dz = 0; dz <= 72; dz += 8)
            values.add(surface(world, x + dx, z + dz) - 1);
        values.sort(Comparator.naturalOrder());
        return values.get(values.size() / 2);
    }

    private static int surface(ServerLevel world, int x, int z) {
        return world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static void loadBox(ServerLevel world, int minX, int maxX, int minZ, int maxZ) {
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++)
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) world.getChunk(cx, cz);
    }

    private static void pad(ServerLevel world, int x, int z, int y, Block surface) {
        int old = surface(world, x, z) - 1;
        if (old > y) for (int i = old; i >= y; i--) set(world, new BlockPos(x, i, z), Blocks.AIR);
        else for (int i = old + 1; i < y; i++) set(world, new BlockPos(x, i, z), Blocks.STONE);
        set(world, new BlockPos(x, y, z), surface);
        for (int i = y + 1; i <= y + 5; i++) {
            var at = new BlockPos(x, i, z);
            if (!world.getBlockState(at).is(BlockTags.AIR)) set(world, at, Blocks.AIR);
        }
    }

    private static void set(ServerLevel world, BlockPos at, Block block) {
        world.setBlock(at, block.defaultBlockState(), 18);
    }

    private static void sign(ServerLevel world, BlockPos at, String text) {
        set(world, at, Blocks.DARK_OAK_SIGN);
        if (world.getBlockEntity(at) instanceof SignBlockEntity sign) {
            var front = sign.getFrontText().setMessage(1, Component.literal(text))
                .setMessage(2, Component.literal("· 阳朔 ·"));
            sign.setText(front, true);
            sign.setWaxed(true);
            sign.setChanged();
        }
    }
}
