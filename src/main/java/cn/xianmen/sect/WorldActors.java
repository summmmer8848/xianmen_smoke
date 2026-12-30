package cn.xianmen.sect;

import cn.xianmen.core.Register;
import cn.xianmen.core.Xianmen;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Small named actors that connect the generated city and the sect without a new GUI. */
final class WorldActors {
    private static final String TAG = "xianmen_actor";
    private static final String ROLE = "xianmenActor";

    private record Actor(String role, String name, int dx, int dz, int workDx, int workDz) {}

    private static final Actor CITY_CLERK = new Actor("city_clerk", "苏墨 · 城务书吏", -12, -29, 12, -29);
    private static final Actor CITY_MERCHANT = new Actor("city_merchant", "周七 · 河市掌柜", -13, -9, -13, 16);
    private static final Actor CITY_FERRYMAN = new Actor("city_ferryman", "阿渡 · 渡口脚夫", 86, 0, 86, 18);
    private static final Actor CITY_DOCKHAND = new Actor("city_dockhand", "沈月 · 船娘", 5, 4, -5, 4);
    private static final Actor SECT_SCRIBE = new Actor("sect_scribe", "白简 · 山门文书", 8, -2, -8, 6);
    private static final Actor SECT_LABORER = new Actor("sect_laborer", "石头 · 山门杂役", 0, 14, 16, 14);

    private WorldActors() {}

    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 0
            || player.level() != player.server.overworld()) return;
        var world = player.serverLevel();
        CityRegistry.discoverKnown(world);
        var city = CityRegistry.nearest(world, player.blockPosition());
        if (city != null && city.center().distSqr(player.blockPosition()) <= 192 * 192) {
            ensure(world, city, CITY_CLERK, "city:" + city.id());
            if (city.tier() >= 3) ensure(world, city, CITY_MERCHANT, "city:" + city.id());
            ensure(world, city, CITY_FERRYMAN, "city:" + city.id());
            if ("dongbu".equals(city.id())) ensure(world, city, CITY_DOCKHAND, "city:" + city.id());
        }
        var home = Xianmen.home(player);
        if (home != null && home.contains(player.blockPosition())) {
            ensure(world, null, home.center(), SECT_SCRIBE, "sect:" + player.getUUID());
            ensure(world, null, home.quartersOrigin(), SECT_LABORER, "sect:" + player.getUUID());
        }
        animate(world, player.blockPosition());
    }

    private static void ensure(ServerLevel world, CityRegistry.City city, Actor actor, String scope) {
        ensure(world, city, city.center(), actor, scope);
    }

    private static void ensure(ServerLevel world, CityRegistry.City city, BlockPos anchor, Actor actor, String scope) {
        UUID id = UUID.nameUUIDFromBytes(("xianmen_actor:" + scope + ":" + actor.role())
            .getBytes(StandardCharsets.UTF_8));
        if (world.getEntity(id) != null) return;
        int x = anchor.getX() + actor.dx();
        int z = anchor.getZ() + actor.dz();
        if (!world.hasChunkAt(new BlockPos(x, anchor.getY(), z))) return;
        int y = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        var at = new BlockPos(x, y, z);
        var villager = EntityType.VILLAGER.create(world);
        if (villager == null || !world.getBlockState(at.below()).isFaceSturdy(world, at.below(), net.minecraft.core.Direction.UP)) return;
        villager.setUUID(id);
        villager.addTag(TAG);
        villager.getPersistentData().putString(ROLE, actor.role());
        if (city != null) villager.getPersistentData().putString("xianmenCity", city.id());
        villager.getPersistentData().putLong("xianmenOrigin", new BlockPos(x, y, z).asLong());
        villager.getPersistentData().putInt("xianmenWorkDx", actor.workDx());
        villager.getPersistentData().putInt("xianmenWorkDz", actor.workDz());
        villager.setCustomName(Component.literal(actor.name()));
        villager.setCustomNameVisible(true);
        villager.setPersistenceRequired();
        villager.setInvulnerable(true);
        villager.setNoAi(true);
        villager.moveTo(x + .5, y, z + .5, 0, 0);
        if (world.noCollision(villager) && !world.containsAnyLiquid(villager.getBoundingBox())) world.addFreshEntity(villager);
    }

    /** Low-cost two-point schedules keep named people alive without chunk-forcing or full villager AI. */
    private static void animate(ServerLevel world, BlockPos player) {
        for (var villager : world.getEntitiesOfClass(Villager.class, new AABB(player).inflate(96, 24, 96),
            e -> e.getTags().contains(TAG))) {
            var data = villager.getPersistentData();
            long tick = world.getGameTime();
            if (tick % 20 != 0 || tick < data.getLong("xianmenNextMove")) continue;
            var origin = BlockPos.of(data.getLong("xianmenOrigin"));
            boolean atWork = ((tick / 200 + Math.abs(villager.getUUID().hashCode())) & 1) == 0;
            int targetX = origin.getX() + (atWork ? data.getInt("xianmenWorkDx") : 0);
            int targetZ = origin.getZ() + (atWork ? data.getInt("xianmenWorkDz") : 0);
            int dx = Integer.compare(targetX, villager.getBlockX());
            int dz = Integer.compare(targetZ, villager.getBlockZ());
            if (dx != 0 || dz != 0) {
                int x = villager.getBlockX() + dx;
                int z = villager.getBlockZ() + dz;
                int y = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                var next = new BlockPos(x, y, z);
                if (Math.abs(y - villager.getBlockY()) <= 3 && world.noCollision(villager.getBoundingBox().move(dx, y - villager.getY(), dz)))
                    villager.moveTo(x + .5, y, z + .5, villager.getYRot(), villager.getXRot());
            }
            data.putLong("xianmenNextMove", tick + 20);
        }
    }

    static void use(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Villager villager) || !villager.getTags().contains(TAG)) return;
        event.setCanceled(true);
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ServerPlayer player)) return;
        interact(player, villager);
    }

    private static void interact(ServerPlayer player, Villager villager) {
        String role = villager.getPersistentData().getString(ROLE);
        var city = CityRegistry.find(player.serverLevel(), villager.getPersistentData().getString("xianmenCity"));
        switch (role) {
            case "city_clerk" -> registerCity(player, city == null ? "qingxi" : city.id(), city == null ? "清溪城" : city.name());
            case "city_merchant" -> trade(player);
            case "city_ferryman" -> ferry(player);
            case "city_dockhand" -> ferry(player);
            case "sect_scribe" -> sectScribe(player);
            case "sect_laborer" -> sectLaborer(player);
            default -> Xianmen.hint(player, "这位人物暂时没有可接的事务");
        }
    }

    private static void registerCity(ServerPlayer player) {
        registerCity(player, "qingxi", "清溪城");
    }

    private static void registerCity(ServerPlayer player, String id, String name) {
        var home = Xianmen.home(player);
        if (home == null || home.family().name().isEmpty()) {
            Xianmen.hint(player, "先完成掌门接印，再来" + name + "登记宗门");
            return;
        }
        var data = home.school();
        var cities = data.getCompound("cities");
        if (!cities.getBoolean(id)) {
            cities.putBoolean(id, true);
            data.put("cities", cities);
            if ("qingxi".equals(id)) data.putBoolean("cityRegistered", true);
            data.putString("cityName", name);
            data.putInt("cityReputation", Math.max(1, data.getInt("cityReputation")));
            Register.get(player).setDirty();
            Xianmen.refresh(player);
            Xianmen.hint(player, "已在" + name + "登记宗门，城中商路向你开放");
        } else {
            Xianmen.hint(player, "宗门已登记，" + name + "声望 " + data.getInt("cityReputation"));
        }
    }

    private static void trade(ServerPlayer player) {
        var home = Xianmen.home(player);
        if (home == null || !home.school().getBoolean("cityRegistered")) {
            Xianmen.hint(player, "先找城务书吏登记宗门");
            return;
        }
        if (player.getInventory().countItem(Economy.stone()) < 1) {
            Xianmen.hint(player, "河市补给需要雪花钱 × 1");
            return;
        }
        int remaining = 1;
        for (var stack : player.getInventory().items) {
            if (!stack.is(Economy.stone())) continue;
            int take = Math.min(remaining, stack.getCount());
            stack.shrink(take);
            remaining -= take;
            if (remaining == 0) break;
        }
        player.getInventory().setChanged();
        Xianmen.give(player, new ItemStack(Items.BREAD, 3));
        var data = home.school();
        data.putInt("cityReputation", Math.min(100, data.getInt("cityReputation") + 1));
        Register.get(player).setDirty();
        Xianmen.refresh(player);
        Xianmen.hint(player, "换得面包 × 3，清溪城声望 +1");
    }

    private static void ferry(ServerPlayer player) {
        var home = Xianmen.home(player);
        if (home == null || !home.school().getBoolean("cityRegistered")) {
            Xianmen.hint(player, "渡口只为已登记的宗门记路");
            return;
        }
        var data = home.school();
        data.putLong("cityDock", player.blockPosition().asLong());
        if (TravelNetwork.find(player.serverLevel(), "qingxi-dongbu") != null)
            data.putBoolean("riverRoute", true);
        Register.get(player).setDirty();
        Xianmen.refresh(player);
        Xianmen.hint(player, "已记下清溪渡口，后续河运与驿站系统会从这里接入");
    }

    private static void sectScribe(ServerPlayer player) {
        var home = Xianmen.home(player);
        if (home == null) return;
        var data = home.school();
        String city = data.getBoolean("cityRegistered") ? "已登记清溪城" : "尚未登记城市";
        Xianmen.hint(player, "山门文书：大殿" + BuildingStages.name(BuildingStages.stage(data, BuildingStages.HALL))
            + "，厢房" + BuildingStages.name(BuildingStages.stage(data, BuildingStages.LODGE)) + "，" + city);
    }

    private static void sectLaborer(ServerPlayer player) {
        var home = Xianmen.home(player);
        if (home == null) return;
        var data = home.school();
        if (data.contains("construction")) {
            var job = data.getCompound("construction");
            Xianmen.hint(player, "山门杂役：当前工程进度 " + job.getInt("progress") + " / " + job.getInt("required"));
        } else {
            Xianmen.hint(player, "山门杂役：现在没有工程，去营建簿查看下一阶段蓝图");
        }
    }
}
