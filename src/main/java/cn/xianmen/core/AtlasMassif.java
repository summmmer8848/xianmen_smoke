package cn.xianmen.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static java.lang.Math.*;

/** Elevation and summits published atomically with a regional raster. All units are blocks. */
final class AtlasMassif {
    static final double MAX_LIFT = 520;
    record Peak(int x, int z, int y, int rise) {}

    private final int x0, z0, step, stride;
    private final float[] elevation;
    final List<Peak> peaks;

    AtlasMassif(int x0, int z0, int step, int stride, float[] elevation, float[] known, float[] water) {
        this.x0 = x0 + step / 2;
        this.z0 = z0 + step / 2;
        this.step = step;
        this.stride = stride;
        this.elevation = elevation;
        peaks = summits(known, water);
    }

    // Smooth compression keeps the tallest ridges from hiding the entire valley.
    static double lift(double y) {
        double rise = max(0, y - 64);
        return 1.12 * rise / sqrt(1 + (rise * 1.12 / MAX_LIFT) * (rise * 1.12 / MAX_LIFT));
    }

    double at(double x, double z) {
        double a = (x - x0) / step, b = (z - z0) / step;
        if (a < 0 || b < 0 || a >= stride - 1 || b >= stride - 1) return 0;
        int k = (int)b * stride + (int)a;
        a -= (int)a;
        b -= (int)b;
        return lift((elevation[k] * (1 - a) + elevation[k + 1] * a) * (1 - b)
            + (elevation[k + stride] * (1 - a) + elevation[k + stride + 1] * a) * b);
    }

    // Traverse from the foreground. If several slopes project onto the same
    // point, the first crossing matches the last scanline painted.
    double intersect(AtlasView view, double u, double v) {
        double x = view.x() + AtlasView.dx(u, v), z = view.z() + AtlasView.dz(u, v);
        double dx = AtlasView.dx(0, 1), dz = AtlasView.dz(0, 1);
        double tx = boundary(x - x0, dx), tz = boundary(z - z0, dz);
        double hi = MAX_LIFT;
        while (hi > 0) {
            // Include grid boundaries exactly. A pointed summit can touch the
            // ray at just one vertex, without crossing either adjacent face.
            double lo = max(0, max(tx, tz));
            if (tx >= lo) tx -= step / dx;
            if (tz >= lo) tz -= step / dz;
            if (heightOnRay(view, u, v + lo) >= lo - 1e-6) {
                for (int i = 0; i < 18; i++) {
                    double m = (lo + hi) * .5;
                    if (heightOnRay(view, u, v + m) >= m) lo = m;
                    else hi = m;
                }
                return v + lo;
            }
            hi = lo;
        }
        return v;
    }

    private double boundary(double offset, double direction) {
        return (floor((offset + MAX_LIFT * direction) / step) * step - offset) / direction;
    }

    private double heightOnRay(AtlasView view, double u, double v) {
        return at(view.x() + AtlasView.dx(u, v), view.z() + AtlasView.dz(u, v));
    }

    // Lower a contour through the survey in one-block steps. Each island owns
    // its highest sample until it meets a higher neighbour at a saddle. Equal
    // plateaus merge without producing dozens of extra summits.
    private List<Peak> summits(float[] known, float[] water) {
        int[] head = new int[2048], next = new int[elevation.length];
        Arrays.fill(head, -1);
        for (int k = 0; k < elevation.length; k++) {
            if (known[k] == 0 || water[k] >= .3f || elevation[k] <= 64) continue;
            int level = min(2047, round(elevation[k]));
            next[k] = head[level];
            head[level] = k;
        }
        var found = new ArrayList<Peak>();
        int[] parent = new int[elevation.length];
        Arrays.fill(parent, -1);
        int[] neighbours = {-1, 1, -stride, stride, -stride-1, -stride+1, stride-1, stride+1};
        for (int level = 2047; level >= 64; level--) {
            for (int k = head[level]; k >= 0; k = next[k]) {
                if (k < stride || k >= elevation.length - stride || k % stride == 0 || k % stride == stride - 1) continue;
                int root = parent[k] = k;
                for (int d : neighbours) {
                    if (parent[k + d] < 0) continue;
                    int other = rootOf(parent, k + d);
                    if (root == other) continue;
                    if (elevation[other] > elevation[root]) {
                        int tmp = root;
                        root = other;
                        other = tmp;
                    }
                    parent[other] = root;
                    recordPeak(found, other, level);
                }
            }
        }
        for (int k = 0; k < parent.length; k++) if (parent[k] == k) recordPeak(found, k, 64);
        return List.copyOf(found);
    }

    private static int rootOf(int[] parent, int k) {
        while (parent[k] != k) {
            parent[k] = parent[parent[k]];
            k = parent[k];
        }
        return k;
    }

    private void recordPeak(List<Peak> found, int k, int saddle) {
        int y = round(elevation[k]);
        if (y - saddle < 18) return;
        found.add(new Peak(x0 + k % stride * step, z0 + k / stride * step, y, y - saddle));
    }
}
