package cn.xianmen.sect;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Persistent anchors for important cities on the continuous overworld map. */
final class CityRegistry extends SavedData {
    record City(String id, String name, BlockPos center, int radius, int tier) {}

    private final Map<String, City> cities = new LinkedHashMap<>();

    static CityRegistry world(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
            new Factory<>(CityRegistry::new, CityRegistry::load), "xianmen_cities");
    }

    static void registerQingxi(ServerLevel level, BlockPos center) {
        registerCity(level, "qingxi", "清溪城", center, 192, 3);
    }

    static void registerCity(ServerLevel level, String id, String name, BlockPos center, int radius, int tier) {
        var registry = world(level);
        var old = registry.cities.get(id);
        var city = new City(id, name, center.immutable(), Math.max(32, radius), Math.clamp(tier, 1, 3));
        if (old == null || !old.center().equals(city.center()) || old.radius() != city.radius()
            || !old.name().equals(city.name()) || old.tier() != city.tier()) {
            registry.cities.put(city.id(), city);
            registry.setDirty();
        }
    }

    /** Lets existing special-seed saves discover the city after this system is added. */
    static void discoverKnown(ServerLevel level) {
        if (level.getSeed() != Valley.SEED) return;
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            RiverCity.X, RiverCity.Z);
        var probe = new BlockPos(RiverCity.X, Math.max(level.getSeaLevel() + 2, y), RiverCity.Z);
        if (level.hasChunkAt(probe)) registerQingxi(level, probe);
    }

    static City nearest(ServerLevel level, BlockPos pos) {
        City result = null;
        double distance = Double.POSITIVE_INFINITY;
        for (var city : world(level).cities.values()) {
            double current = city.center().distSqr(pos);
            if (current < distance) {
                result = city;
                distance = current;
            }
        }
        return result;
    }

    static City find(ServerLevel level, String id) {
        return id == null || id.isEmpty() ? null : world(level).cities.get(id);
    }

    private static CityRegistry load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup) {
        var registry = new CityRegistry();
        for (Tag raw : tag.getList("cities", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) raw;
            String id = entry.getString("id");
            if (id.isEmpty() || !entry.contains("center")) continue;
            String name = entry.getString("name");
            if (name.isEmpty()) name = id;
            registry.cities.put(id, new City(id, name, BlockPos.of(entry.getLong("center")),
                Math.max(32, entry.getInt("radius")), Math.clamp(entry.getInt("tier"), 1, 3)));
        }
        return registry;
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup) {
        var list = new ListTag();
        for (var city : cities.values()) {
            var entry = new CompoundTag();
            entry.putString("id", city.id());
            entry.putString("name", city.name());
            entry.putLong("center", city.center().asLong());
            entry.putInt("radius", city.radius());
            entry.putInt("tier", city.tier());
            list.add(entry);
        }
        tag.put("cities", list);
        tag.putInt("version", 1);
        return tag;
    }
}
