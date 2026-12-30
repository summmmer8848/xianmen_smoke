package cn.xianmen.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.PriorityQueue;

/** Incremental A* on walkable surfaces. Work is resumed on subsequent client ticks. */
final class AtlasPath {
    static final int BLOCKED = Integer.MIN_VALUE;
    private static final int MAX_NODES = 48000;
    private static final int[] DX = {1, 0, -1, 0, 1, -1, -1, 1};
    private static final int[] DZ = {0, 1, 0, -1, 1, 1, -1, -1};

    record Point(int x, int y, int z, boolean boat) {
        Point(int x, int y, int z) { this(x, y, z, false); }
        double distance(double px, double pz) { return Math.hypot(x + .5 - px, z + .5 - pz); }
    }

    interface Ground {
        int floor(int x, int z, int fromY);
        boolean road(int x, int z);
        default boolean dock(int x, int y, int z) { return true; }
        default int water(int x, int z, int bankY) { return BLOCKED; }
    }

    private record Node(Point point, Node parent, int cost, int estimate) {}
    private final PriorityQueue<Node> open = new PriorityQueue<>(
        Comparator.comparingInt(Node::estimate).thenComparingInt(n -> -n.cost));
    private final HashMap<Point, Node> best = new HashMap<>();
    private final Ground ground;
    private final Point target;
    private final int[] side = new int[4];
    private List<Point> route;

    AtlasPath(Ground ground, Point start, Point target) {
        this.ground = ground;
        this.target = target;
        offer(start, null, 0);
    }

    private void offer(Point p, Node parent, int cost) {
        Node old = best.get(p);
        if (old != null && old.cost <= cost) return;
        int x = Math.abs(target.x - p.x), z = Math.abs(target.z - p.z);
        int distance = Math.max(x, z) * 10 + Math.min(x, z) * 4;
        Node next = new Node(p, parent, cost, cost + distance);
        best.put(p, next);
        open.add(next);
    }

    // null = work remains. An empty list is a completed, unsuccessful search.
    List<Point> advance(int budget, long nanos) {
        if (route != null) return route;
        long start = System.nanoTime();
        for (int count = 0; count < budget; count++) {
            if (open.isEmpty() || best.size() >= MAX_NODES) return route = List.of();
            if (count > 0 && System.nanoTime() - start >= nanos) break;
            Node current = open.remove();
            Point p = current.point;
            if (best.get(p) != current) continue;
            if (p.equals(target)) {
                List<Point> reversed = new ArrayList<>();
                for (Node n = current; n != null; n = n.parent) reversed.add(n.point);
                return route = List.copyOf(reversed.reversed());
            }
            for (int i = 0; i < 8; i++) {
                // Never clip a corner or make a diagonal jump across a gap.
                if (i >= 4 && (side[i - 4] != p.y || side[(i - 3) & 3] != p.y)) continue;
                int x = p.x + DX[i], z = p.z + DZ[i];
                int y = ground.floor(x, z, p.y);
                if (i < 4) {
                    side[i] = y;
                    if (y == BLOCKED) cross(current, DX[i], DZ[i]);
                }
                if (y == BLOCKED || Math.abs(y - p.y) > 1 || i >= 4 && y != p.y) continue;
                int cost = (i < 4 ? 10 : 14) + (ground.road(x, z) ? 0 : 4) + (y == p.y ? 0 : 7);
                offer(new Point(x, y, z), current, current.cost + cost);
            }
        }
        return null;
    }

    // A single edge between dry banks. Water nodes cannot branch or finish in midstream.
    private void cross(Node start, int dx, int dz) {
        Point p = start.point;
        int water = ground.water(p.x + dx, p.z + dz, p.y);
        if (water == BLOCKED || water > p.y || water < p.y - 1 || !ground.dock(p.x, p.y, p.z)) return;
        for (int n = 1; n <= 65; n++) {
            int x = p.x + n * dx, z = p.z + n * dz;
            if (ground.water(x, z, water) != water) {
                if (n < 5) return;
                int bank = ground.floor(x, z, water);
                if (bank != water && bank != water + 1 || !ground.dock(x, bank, z)) return;
                Point end = new Point(x, bank, z);
                int cost = start.cost + 170 + 16 * n;
                if (best.containsKey(end) && best.get(end).cost <= cost) return;
                Node tail = start;
                for (int j = 1; j < n; j++)
                    tail = new Node(new Point(p.x + j * dx, water, p.z + j * dz, true), tail, 0, 0);
                offer(end, tail, cost);
                return;
            }
            if (ground.water(x + dz, z - dx, water) != water
                    || ground.water(x - dz, z + dx, water) != water) return;
        }
    }

    // Intersect the oblique screen ray with the frontmost surveyed top face.
    static Point pick(AtlasView view, AtlasTerrain terrain, double mx, double my) {
        double u = (mx - view.width() * .5) / view.scale();
        double v = (my - view.height() * .5) / view.scale();
        if (view.regional()) {
            int x = (int)Math.floor(view.x() + AtlasView.dx(u, v));
            int z = (int)Math.floor(view.z() + AtlasView.dz(u, v));
            int cell = terrain.get(x, z);
            return cell == 0 ? null : new Point(x, AtlasTerrain.elevation(cell), z);
        }
        // Each surveyed top has an integer height. Test its exact projection
        // from front to back, including rooftops far above or below the player.
        for (int y = terrain.maxY(); y >= terrain.minY(); y--) {
            double row = v + view.lift(y);
            int x = (int)Math.floor(view.x() + AtlasView.dx(u, row));
            int z = (int)Math.floor(view.z() + AtlasView.dz(u, row));
            int cell = terrain.get(x, z);
            if (cell != 0 && AtlasTerrain.elevation(cell) == y) return new Point(x, y, z);
        }
        return null;
    }
}
