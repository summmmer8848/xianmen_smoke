package cn.xianmen.sect;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Persistent road and river links. Routes are discovered before fast travel exists. */
final class TravelNetwork extends SavedData {
    record Route(String id, String kind, String from, String to, int length, boolean open) {}
    private final Map<String, Route> routes = new LinkedHashMap<>();

    static TravelNetwork world(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
            new Factory<>(TravelNetwork::new, TravelNetwork::load), "xianmen_routes");
    }

    static void register(ServerLevel level, String id, String kind, String from, String to, int length) {
        var network = world(level);
        var route = new Route(id, kind, from, to, Math.max(1, length), true);
        var old = network.routes.get(id);
        if (old == null || !old.equals(route)) {
            network.routes.put(id, route);
            network.setDirty();
        }
    }

    static int openCount(ServerLevel level, String kind) {
        int count = 0;
        for (var route : world(level).routes.values())
            if (route.open() && (kind == null || kind.equals(route.kind()))) count++;
        return count;
    }

    static Route find(ServerLevel level, String id) {
        return world(level).routes.get(id);
    }

    private static TravelNetwork load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup) {
        var network = new TravelNetwork();
        for (Tag raw : tag.getList("routes", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) raw;
            String id = entry.getString("id");
            if (id.isEmpty()) continue;
            network.routes.put(id, new Route(id, entry.getString("kind"), entry.getString("from"),
                entry.getString("to"), Math.max(1, entry.getInt("length")), entry.getBoolean("open")));
        }
        return network;
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup) {
        var list = new ListTag();
        for (var route : routes.values()) {
            var entry = new CompoundTag();
            entry.putString("id", route.id());
            entry.putString("kind", route.kind());
            entry.putString("from", route.from());
            entry.putString("to", route.to());
            entry.putInt("length", route.length());
            entry.putBoolean("open", route.open());
            list.add(entry);
        }
        tag.put("routes", list);
        tag.putInt("version", 1);
        return tag;
    }
}
