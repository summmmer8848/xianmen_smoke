package cn.xianmen.core;

import java.util.Comparator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import static cn.xianmen.core.AtlasPath.*;
import static cn.xianmen.core.AtlasTerrain.*;

/** One journey belongs to one open atlas, player and dimension. Never changes player position directly. */
final class AtlasTravel implements Ground {
    private static final TicketType<ChunkPos> AHEAD = TicketType.create("xianmen_journey",
        Comparator.comparingLong(ChunkPos::toLong), 100);
    private final AtlasSurvey survey;
    private final LocalPlayer player;
    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
    private Point target, avoid;
    private AtlasPath search;
    private List<Point> route = List.of();
    private int next, stalled, replans, waiting, ticks;
    private double closest;
    private boolean walking, canSail, sprint;
    private enum Passage { WALK, BOARD, ROW, LAND }
    private Passage passage = Passage.WALK;
    private int shore, ferryTicks;
    private String message = "";
    private ChunkPos warmed;

    AtlasTravel(AtlasSurvey survey, LocalPlayer player) {
        this.survey = survey;
        this.player = player;
    }

    boolean active() { return walking; }
    boolean ready() { return !walking && !route.isEmpty(); }
    Point target() { return target; }
    List<Point> route() { return route; }
    int next() { return next; }
    String message() { return message; }

    private Point position() {
        return new Point(player.getBlockX(), (int)Math.ceil(player.getY() - .001) - 1, player.getBlockZ());
    }

    private static boolean dangerous(BlockState s) {
        return s.is(BlockTags.FIRE) || s.is(BlockTags.CAMPFIRES)
            || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.CACTUS) || s.is(Blocks.POWDER_SNOW)
            || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.WITHER_ROSE) || s.is(Blocks.COBWEB)
            || s.is(Blocks.POINTED_DRIPSTONE) || s.is(Blocks.NETHER_PORTAL) || s.is(Blocks.END_PORTAL);
    }

    private static boolean road(Cover kind) {
        return kind == Cover.PATH || kind == Cover.PAVING || kind == Cover.TIMBER || kind == Cover.DARK_WOOD;
    }

    @Override public boolean road(int x, int z) {
        int cell = survey.terrain.get(x, z);
        return road(cover(cell)) || road(below(cell));
    }

    @Override public boolean dock(int x, int y, int z) {
        return AtlasFerry.dock(survey.level, probe.set(x, y, z));
    }

    @Override public int water(int x, int z, int bankY) {
        if (!canSail || survey.terrain.get(x, z) == 0 || avoid != null && avoid.x() == x && avoid.z() == z)
            return BLOCKED;
        for (int y = bankY; y >= bankY - 1; y--)
            if (AtlasFerry.clear(survey.level, probe.set(x, y, z))) return y;
        return BLOCKED;
    }

    private static boolean open(BlockState state) {
        return (state.is(BlockTags.DOORS) || state.is(BlockTags.FENCE_GATES))
            && state.getValue(BlockStateProperties.OPEN);
    }

    @Override public int floor(int x, int z, int fromY) {
        int cell = survey.terrain.get(x, z);
        if (cell == 0 || avoid != null && avoid.x() == x && avoid.z() == z) return BLOCKED;
        LevelChunk chunk = survey.level.getChunkSource().getChunk(x >> 4, z >> 4, false);
        if (chunk == null) {
            if (road(below(cell)) && elevation(cell) - floorY(cell) >= 3 && Math.abs(floorY(cell) - fromY) <= 1)
                return floorY(cell);
            if (cover(cell) == Cover.WATER || cover(cell) == Cover.LAVA || tree(cell) != Tree.NONE) return BLOCKED;
            return Math.abs(elevation(cell) - fromY) <= 1 ? elevation(cell) : BLOCKED;
        }
        // Probe from the current walking level, not the roof height. A gate may be many storeys high.
        for (int y = fromY + 1; y >= fromY - 1; y--) {
            BlockState ground = chunk.getBlockState(probe.set(x, y, z));
            if (dangerous(ground)) return BLOCKED;
            if (open(ground)) continue;
            if (!ground.getFluidState().isEmpty() && !ground.is(BlockTags.SLABS)
                    && !ground.is(BlockTags.STAIRS)) return BLOCKED;
            var shape = ground.getCollisionShape(survey.level, probe);
            if (shape.isEmpty()) continue;
            double top = shape.max(Direction.Axis.Y);
            if (top > 1 || top < .49 && !ground.is(BlockTags.WOOL_CARPETS) && !ground.is(Blocks.SNOW)
                    || ground.is(BlockTags.WALLS) || ground.is(BlockTags.FENCES) || ground.is(BlockTags.DOORS)
                    || ground.is(BlockTags.FENCE_GATES) || ground.is(Blocks.SCAFFOLDING)) return BLOCKED;
            if (!ground.getFluidState().isEmpty() && top < .99) return BLOCKED;
            for (int h = 1; h <= 2; h++) {
                BlockState air = chunk.getBlockState(probe.set(x, y + h, z));
                if (dangerous(air) || !air.getFluidState().isEmpty()
                        || !open(air) && !air.getCollisionShape(survey.level, probe).isEmpty()) return BLOCKED;
            }
            return y;
        }
        return BLOCKED;
    }

    void select(Point point) {
        cancel("");
        if (point == null) { message = "此处尚未探明或为陡壁"; return; }
        int cell = survey.terrain.get(point.x(), point.z());
        int low = floorY(cell);
        if (point.y() - low >= 3 && road(below(cell)) && Math.abs(position().y() - low) < Math.abs(position().y() - point.y())
                && floor(point.x(), point.z(), low) == low)
            point = new Point(point.x(), low, point.z());
        if (floor(point.x(), point.z(), point.y()) != point.y()) {
            message = "落脚处不安全，请选择道路或平地";
            return;
        }
        target = point;
        replans = 0;
        plan();
    }

    private void plan() {
        route = List.of();
        canSail = !AtlasFerry.find(player).isEmpty();
        search = new AtlasPath(this, position(), target);
        next = 0;
        message = walking ? "重新寻路中" : "勘察路线中";
    }

    void start() {
        if (!ready()) return;
        if (!available() || !player.onGround()) { cancel("请先落地并结束骑乘或飞行"); return; }
        walking = true;
        ticks = 0;
        if (!position().equals(route.getFirst())) plan();
        else message = "赶路中";
    }

    void cancel(String reason) {
        if (sprint) player.setSprinting(false);
        sprint = false;
        passage = Passage.WALK;
        walking = false;
        target = avoid = null;
        search = null;
        route = List.of();
        next = 0;
        warmed = null;
        message = reason;
    }

    private boolean available() {
        return player.isAlive() && (!player.isPassenger() || passage != Passage.WALK && player.getVehicle() instanceof Boat) && !player.isSleeping() && !player.isInWater()
            && !player.isInLava() && !player.isSpectator() && !player.getAbilities().flying
            && !player.isFallFlying() && !player.isUsingItem() && player.hurtTime == 0;
    }

    void tick(Minecraft mc) {
        if (mc.player != player || mc.level != survey.level) { cancel(""); return; }
        if (walking && (!available() || !mc.isWindowActive())) { cancel("已中止赶路"); return; }
        if (search != null) {
            var result = search.advance(320, 1_500_000);
            if (result == null) return;
            search = null;
            if (result.isEmpty()) { cancel(canSail ? "前路不通，请改选落脚处" : "未找到陆路，可携带普通船再试"); return; }
            if (result.size() == 1) { cancel("已抵达"); return; }
            route = result;
            next = 1;
            resetProgress();
            message = walking ? "赶路中" : result.stream().anyMatch(Point::boat) ? "含乘船渡河" : "路线已定";
        }
        if (walking && ticks++ % 10 == 0) preload(mc);
    }

    private void preload(Minecraft mc) {
        // Refresh the forward corridor from already received chunks within the normal discovery radius.
        for (int i = next + 12; i < route.size() && i < next + 60; i += 24) {
            Point p = route.get(i);
            survey.ahead(p.x(), p.z(), player.getBlockX(), player.getBlockZ());
        }
        var server = mc.getSingleplayerServer();
        if (server == null) return;
        // The integrated server already keeps a margin of chunks beyond the client view.
        int lead = Math.clamp((mc.options.getEffectiveRenderDistance() + 3) * 16, 64, 224);
        Point p = route.get(Math.min(route.size() - 1, next + lead));
        ChunkPos chunk = new ChunkPos(p.x() >> 4, p.z() >> 4);
        if (chunk.equals(warmed) && ticks % 40 != 1 || p.distance(player.getX(), player.getZ()) < 32) return;
        warmed = chunk;
        var dimension = survey.level.dimension();
        server.execute(() -> {
            var level = server.getLevel(dimension);
            if (level == null || server.getAverageTickTimeNanos() > 40_000_000L) return;
            var source = level.getChunkSource();
            if (source.getChunkNow(chunk.x, chunk.z) == null)
                source.addRegionTicket(AHEAD, chunk, 0, chunk);
        });
    }

    private void resetProgress() {
        stalled = waiting = 0;
        closest = Double.POSITIVE_INFINITY;
    }

    private void detour(Point blocked) {
        if (++replans > 3 || !player.onGround()) { cancel("前路受阻，已停止"); return; }
        avoid = blocked;
        plan();
    }

    private void ferry(Input input) {
        Point bank = route.get(next - 1), water = route.get(next);
        int dx = water.x() - bank.x(), dz = water.z() - bank.z();
        float yaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
        player.setYRot(yaw);
        if (passage == Passage.WALK) {
            if (!player.onGround()) { if (++waiting > 20) cancel("请在岸边落地"); return; }
            if (AtlasFerry.find(player).isEmpty()) { cancel("背包中需要普通船"); return; }
            shore = next;
            while (route.get(shore).boat()) {
                Point q = route.get(shore++);
                if (water(q.x(), q.z(), q.y()) != q.y()) { detour(q); return; }
            }
            Point end = route.get(shore);
            if (floor(end.x(), end.z(), water.y()) != end.y() || !dock(end.x(), end.y(), end.z())) { detour(end); return; }
            player.setSprinting(false);
            passage = Passage.BOARD;
            ferryTicks = 0;
            PacketDistributor.sendToServer(new AtlasFerry(dx, dz, false));
            message = "登船中";
            return;
        }
        ferryTicks++;
        if (passage == Passage.LAND && !player.isPassenger()) {
            if (route.get(shore).distance(player.getX(), player.getZ()) > 1.4) {
                if (ferryTicks > 42) cancel("请检查停船位置");
                return;
            }
            passage = Passage.WALK;
            next = shore;
            resetProgress();
            message = "已靠岸";
            return;
        }
        if (!(player.getVehicle() instanceof Boat boat)) {
            if (passage != Passage.BOARD || ferryTicks > 50) cancel("无法登船，请检查岸边");
            return;
        }
        Point end = route.get(shore);
        double remaining = (end.x() + .5 - boat.getX()) * dx + (end.z() + .5 - boat.getZ()) * dz;
        double drift = (end.x() + .5 - boat.getX()) * dz - (end.z() + .5 - boat.getZ()) * dx;
        if (Math.abs(drift) > .68 || ferryTicks > (shore - next) * 10 + 90) { cancel("航道受阻，请手动操船"); return; }
        boat.setYRot(yaw);
        if (remaining <= 1.46 || passage == Passage.LAND) {
            message = "靠岸中";
            if (passage != Passage.LAND || ferryTicks % 6 == 0) {
                if (floor(end.x(), end.z(), water.y()) != end.y()) { cancel("岸边受阻，请手动操船"); return; }
                PacketDistributor.sendToServer(new AtlasFerry(dx, dz, true));
            }
            if (passage != Passage.LAND) ferryTicks = 0;
            passage = Passage.LAND;
            if (ferryTicks > 42) cancel("无法靠岸，请手动操船");
            return;
        }
        message = "乘船渡河";
        passage = Passage.ROW;
        input.up = true;
        input.forwardImpulse = 1;
    }

    // Called after vanilla keyboard input has been sampled. No sticky keys or movement packets.
    void steer(Minecraft mc, Input input) {
        if (!walking || search != null) return;
        if (mc.player != player || mc.level != survey.level || !mc.isWindowActive() || !available()
                || input.forwardImpulse != 0 || input.leftImpulse != 0 || input.jumping || input.shiftKeyDown) {
            cancel("已中止赶路");
            return;
        }
        Point step = route.get(next);
        if (step.boat()) { ferry(input); return; }
        double distance = step.distance(player.getX(), player.getZ());
        boolean bank = next + 1 < route.size() && route.get(next + 1).boat();
        if (distance < (bank ? .29 : .43) && (next + 1 < route.size() && !bank
                || player.onGround() && position().y() == step.y())) {
            if (++next == route.size()) { cancel("已抵达"); return; }
            resetProgress();
            step = route.get(next);
            if (step.boat()) { ferry(input); return; }
            bank = next + 1 < route.size() && route.get(next + 1).boat();
            distance = step.distance(player.getX(), player.getZ());
        }
        if (distance > 3) { cancel("已偏离路线"); return; }
        if (survey.level.getChunkSource().getChunk(step.x() >> 4, step.z() >> 4, false) == null) {
            message = "等待前方区块";
            if (++waiting > 100) cancel("区块尚未就绪，已停止");
            return;
        }
        waiting = 0;
        Point previous = route.get(next - 1);
        boolean diagonal = previous.x() != step.x() && previous.z() != step.z();
        if (floor(step.x(), step.z(), previous.y()) != step.y()
                || diagonal && (floor(previous.x(), step.z(), previous.y()) != previous.y()
                    || floor(step.x(), previous.z(), previous.y()) != previous.y())) {
            detour(step);
            return;
        }
        if (distance < closest - .025) {
            closest = distance;
            stalled = 0;
        } else if (++stalled > 24) { detour(step); return; }
        message = "赶路中";
        if (distance < .16) return;
        double dx = step.x() + .5 - player.getX(), dz = step.z() + .5 - player.getZ();
        player.setYRot((float)Math.toDegrees(Math.atan2(-dx, dz)));
        boolean slow = (bank || next == route.size() - 1) && distance < 1.15;
        if (!slow && (player.getFoodData().getFoodLevel() > 6 || player.getAbilities().mayfly)
                && !player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)) {
            player.setSprinting(true);
            sprint = true;
        } else if (sprint) {
            sprint = false;
            player.setSprinting(false);
        }
        input.forwardImpulse = slow ? .48f : 1;
        input.up = true;
        var state = survey.level.getBlockState(probe.set(step.x(), step.y(), step.z()));
        double top = state.getCollisionShape(survey.level, probe).max(Direction.Axis.Y);
        input.jumping = player.onGround() && step.y() + top - player.getY() > .61 && distance < 1.06;
    }
}
