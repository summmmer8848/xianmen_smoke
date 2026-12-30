package cn.xianmen.sect;

import cn.xianmen.core.Register;
import cn.xianmen.core.Xianmen;
import cn.xianmen.core.Warehouse;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Persistent four-stage construction state for the sect's starter buildings. */
public final class BuildingStages {
    static final int RUIN = 0;
    static final int REPAIRED = 1;
    static final int EXPANDED = 2;
    static final int PRESTIGE = 3;
    static final int HALL = 0;
    static final int LODGE = 1;
    private static final String CONSTRUCTION = "construction";
    private static final String HALL_BASE = "hallBase";
    private static final String LODGE_BASE = "lodgeBase";

    private BuildingStages() {}

    static String name(int stage) {
        return switch (Math.clamp(stage, RUIN, PRESTIGE)) {
            case RUIN -> "破败";
            case REPAIRED -> "修缮";
            case EXPANDED -> "扩建";
            default -> "名门";
        };
    }

    static int efficiency(int stage) {
        return switch (Math.clamp(stage, RUIN, PRESTIGE)) {
            case RUIN -> 70;
            case REPAIRED -> 85;
            case EXPANDED -> 100;
            default -> 120;
        };
    }

    static int stage(CompoundTag school, int building) {
        return Math.clamp(school.getInt(building == HALL ? "hallStage" : "lodgeStage"), RUIN, PRESTIGE);
    }

    static BlockPos base(Register.Home home, int building) {
        var d = home.school();
        String key = building == HALL ? HALL_BASE : LODGE_BASE;
        if (d.contains(key)) return BlockPos.of(d.getLong(key));
        return building == HALL ? home.center().below(5) : home.quartersOrigin().offset(0, 0, 12);
    }

    /** Called on both new and old homes. Existing structures migrate as complete buildings. */
    public static void initialize(ServerPlayer p, Register.Home home, boolean starterWorld) {
        var d = home.school();
        d.putLong(HALL_BASE, base(home, HALL).asLong());
        d.putLong(LODGE_BASE, base(home, LODGE).asLong());
        if (!d.contains("hallStage")) {
            int initial = d.getBoolean("starterBuildings") ? RUIN : PRESTIGE;
            d.putInt("hallStage", initial);
            d.putInt("lodgeStage", initial);
            if (d.getBoolean("starterBuildings")) {
                applyStage(p.serverLevel(), Blueprint.ALL[9], base(home, HALL), 0, initial);
                applyStage(p.serverLevel(), Blueprint.ALL[13], base(home, LODGE), 0, initial);
            }
        }
        Register.get(p).setDirty();
    }

    static String requestUpgrade(ServerPlayer p, Register.Home home, int building, int requestedTarget) {
        if (building != HALL && building != LODGE) return "建筑编号无效";
        if (!Economy.present(p, home)) return "请回到本宗领地施工";
        var d = home.school();
        if (d.contains(CONSTRUCTION)) return "已有工程在施工，请先完成当前工程";
        int current = stage(d, building);
        int target = requestedTarget <= current ? current + 1 : requestedTarget;
        if (target > PRESTIGE) return "该建筑已达到名门阶段";
        String error = begin(p, home, building, -1, target);
        return error.isEmpty() ? name(current) + " → " + name(target) + "，已开工" : error;
    }

    static String requestSiteUpgrade(ServerPlayer p, Register.Home home, int index) {
        if (!Economy.present(p, home)) return "请回到本宗领地施工";
        var list = Sites.sites(home);
        if (index < 0 || index >= list.size()) return "建筑记录已变更";
        var record = list.getCompound(index);
        if (!record.contains("stage")) record.putInt("stage", PRESTIGE);
        if (record.getInt("stage") >= PRESTIGE) return "该建筑已达到名门阶段";
        if (home.school().contains(CONSTRUCTION)) return "已有工程在施工，请先完成当前工程";
        int current = Math.clamp(list.getCompound(index).getInt("stage"), RUIN, PRESTIGE);
        String error = begin(p, home, 2, index, current + 1);
        return error.isEmpty() ? name(current) + " → " + name(current + 1) + "，已开工" : error;
    }

    private static String begin(ServerPlayer p, Register.Home home, int building, int siteIndex, int target) {
        var d = home.school();
        var box = Warehouse.inventory(p, home);
        boolean free = p.isCreative();
        int money = target == REPAIRED ? 8 : target == EXPANDED ? 20 : 48;
        int wood = target == REPAIRED ? 16 : target == EXPANDED ? 32 : 64;
        int rock = target == REPAIRED ? 24 : target == EXPANDED ? 48 : 96;
        if (!free) {
            if (box == null) return "请先绑定可用的大殿仓箱";
            if (box.countItem(Economy.stone()) < money) return "仓中缺少雪花钱 × " + (money - box.countItem(Economy.stone()));
            if (box.countItem(Items.SPRUCE_PLANKS) < wood) return "仓中缺少云杉木板 × " + (wood - box.countItem(Items.SPRUCE_PLANKS));
            if (box.countItem(Items.COBBLESTONE) < rock) return "仓中缺少圆石 × " + (rock - box.countItem(Items.COBBLESTONE));
            Economy.pay(box, Economy.stone(), money);
            Economy.pay(box, Items.SPRUCE_PLANKS, wood);
            Economy.pay(box, Items.COBBLESTONE, rock);
        }
        var job = new CompoundTag();
        job.putInt("building", building);
        job.putInt("siteIndex", siteIndex);
        job.putInt("from", building < 2 ? stage(d, building) : Math.clamp(Sites.sites(home).getCompound(siteIndex).getInt("stage"), RUIN, PRESTIGE));
        job.putInt("target", target);
        job.putInt("progress", 0);
        job.putInt("required", target == REPAIRED ? 1200 : target == EXPANDED ? 2400 : 4800);
        job.putLong("started", p.serverLevel().getGameTime());
        job.putBoolean("interrupted", false);
        d.put(CONSTRUCTION, job);
        Register.get(p).setDirty();
        return "";
    }

    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || p.level() != p.server.overworld()) return;
        var home = Xianmen.home(p);
        if (home == null || !home.contains(p.blockPosition())) return;
        var d = home.school();
        if (!d.contains(CONSTRUCTION)) return;
        var job = d.getCompound(CONSTRUCTION);
        int building = job.getInt("building");
        BlockPos base;
        Blueprint plan;
        CompoundTag site = null;
        if (building < 2) {
            if (building != HALL && building != LODGE) {
                d.remove(CONSTRUCTION);
                return;
            }
            base = base(home, building);
            plan = Blueprint.ALL[building == HALL ? 9 : 13];
        } else {
            var list = Sites.sites(home);
            int index = job.getInt("siteIndex");
            if (index < 0 || index >= list.size()) {
                d.remove(CONSTRUCTION);
                Register.get(p).setDirty();
                return;
            }
            site = list.getCompound(index);
            base = Sites.base(site);
            plan = Blueprint.recorded(site);
        }
        if (!p.serverLevel().hasChunksAt(base.offset(-plan.w, 0, -plan.d), base.offset(plan.w, plan.height, plan.d))) return;
        if (!validAnchor(p.serverLevel(), plan, base, building == 2 ? site.getInt("turn") : 0)) {
            job.putBoolean("interrupted", true);
            Register.get(p).setDirty();
            return;
        }
        job.putBoolean("interrupted", false);
        int crew = 1 + (d.getBoolean("joined") ? 1 : 0) + (d.hasUUID("clerk") ? 1 : 0);
        job.putInt("crew", crew);
        job.putInt("progress", Math.min(job.getInt("required"), job.getInt("progress") + 20 * crew));
        if (job.getInt("progress") < job.getInt("required")) {
            Register.get(p).setDirty();
            return;
        }
        int target = job.getInt("target");
        int turn = building == 2 ? site.getInt("turn") : 0;
        applyStage(p.serverLevel(), plan, base, turn, target);
        if (building < 2) d.putInt(building == HALL ? "hallStage" : "lodgeStage", target);
        else site.putInt("stage", target);
        d.remove(CONSTRUCTION);
        Register.get(p).setDirty();
        Xianmen.hint(p, plan.name + "已升级至" + name(target) + "阶段");
    }

    private static boolean validAnchor(ServerLevel world, Blueprint plan, BlockPos base, int turn) {
        BlockPos utility = base.offset(plan.anchor.rotate(Blueprint.ROT[turn]));
        return world.hasChunkAt(utility) && !world.getBlockState(utility).isAir();
    }

    /** Rebuilds the visible shell while retaining containers and other block entities. */
    static void applyStage(ServerLevel world, Blueprint plan, BlockPos base, int turn, int stage) {
        int threshold = switch (Math.clamp(stage, RUIN, PRESTIGE)) {
            case RUIN -> 36;
            case REPAIRED -> 64;
            case EXPANDED -> 86;
            default -> 100;
        };
        for (var part : plan.parts) {
            var at = base.offset(part.delta().rotate(Blueprint.ROT[turn]));
            if (world.getBlockEntity(at) != null) continue;
            boolean keep = stage >= PRESTIGE || part.delta().getY() <= 1 || part.delta().equals(plan.anchor)
                || Math.floorMod(part.delta().getX() * 31 + part.delta().getY() * 17 + part.delta().getZ() * 13, 100) < threshold;
            if (keep) world.setBlock(at, part.state().rotate(Blueprint.ROT[turn]), 18);
            else if (!world.getBlockState(at).hasBlockEntity()) world.setBlock(at, Blocks.AIR.defaultBlockState(), 18);
        }
    }

    static void describe(Register.Home home, CompoundTag out) {
        var d = home.school();
        out.putInt("hallStage", stage(d, HALL));
        out.putInt("lodgeStage", stage(d, LODGE));
        out.putInt("hallEfficiency", efficiency(stage(d, HALL)));
        out.putInt("lodgeEfficiency", efficiency(stage(d, LODGE)));
        out.putString("hallStageName", name(stage(d, HALL)));
        out.putString("lodgeStageName", name(stage(d, LODGE)));
        if (d.contains(CONSTRUCTION)) {
            var job = d.getCompound(CONSTRUCTION);
            out.putInt("constructionBuilding", job.getInt("building"));
            out.putInt("constructionTarget", job.getInt("target"));
            out.putInt("constructionProgress", job.getInt("progress"));
            out.putInt("constructionRequired", job.getInt("required"));
            out.putBoolean("constructionInterrupted", job.getBoolean("interrupted"));
        } else out.putInt("constructionBuilding", -1);
    }
}
