package cn.xianmen.core;

import static cn.xianmen.core.AtlasTerrain.*;

/** Two concentric surveys. The inner 8-block grid also accepts saved heights.
 * The outer square covers the whole viewport, including projected corners.
 * Neither grid constitutes collision data. */
record AtlasRelief(int x, int z, short[] grid, boolean qingxi) {
    static final int STEP = 8, RADIUS = 672;
    static final int SIZE = 2 * RADIUS / STEP + 1;
    static final int OUTER_STEP = 24, EXTENT = 4608;
    static final int SIDE = 2 * EXTENT / OUTER_STEP + 1;
    static final int INNER = SIZE * SIZE, CELLS = INNER + SIDE * SIDE;

    AtlasRelief {
        if (grid.length != CELLS) throw new IllegalArgumentException("Bad survey dimensions");
    }

    static short encode(int y, boolean water) {
        return (short)(Math.clamp(y + 2048, 0, 4095) | (water ? 4096 : 0));
    }

    private static int biasedHeight(short val) { return val & 4095; }

    // Fixed-point interpolation keeps sub-block shoreline coverage in the high byte.
    private int read(int dx, int dz, int radius, int step, int size, int offset) {
        int i = offset + (dz + radius) / step * size + (dx + radius) / step;
        int a = (dx + radius) % step, b = (dz + radius) % step;
        int n = step * step;
        int row0 = biasedHeight(grid[i]) * (step - a) + biasedHeight(grid[i + 1]) * a;
        int row1 = biasedHeight(grid[i + size]) * (step - a) + biasedHeight(grid[i + size + 1]) * a;
        int y = (row0 * (step - b) + row1 * b + n / 2) / n;
        int water = ((grid[i] >> 12 & 1) * (step - a) + (grid[i + 1] >> 12 & 1) * a) * (step - b)
            + ((grid[i + size] >> 12 & 1) * (step - a) + (grid[i + size + 1] >> 12 & 1) * a) * b;
        return y | (255 * water / n) << 16;
    }

    int surface(int wx, int wz) {
        int dx = wx - x, dz = wz - z;
        int range = Math.max(Math.abs(dx), Math.abs(dz));
        if (range >= EXTENT) return -1;
        if (range >= RADIUS) return read(dx, dz, EXTENT, OUTER_STEP, SIDE, INNER);
        int local = read(dx, dz, RADIUS, STEP, SIZE, 0);
        // Interpolate data across the change of resolution. Opacity stays at 100%.
        if (range <= RADIUS - 72) return local;
        int outer = read(dx, dz, EXTENT, OUTER_STEP, SIDE, INNER);
        int k = RADIUS - range;
        int y = ((local & 4095) * k + (outer & 4095) * (72 - k) + 36) / 72;
        int river = ((local >>> 16) * k + (outer >>> 16) * (72 - k)) / 72;
        return y | river << 16;
    }

    int sample(int wx, int wz) {
        int value = surface(wx, wz);
        if (value < 0) return 0;
        int y = (value & 4095) - 2048;
        Cover kind = (value >>> 16) >= 128 ? Cover.WATER : y > 185 ? Cover.ROCK : Cover.MEADOW;
        return pack(y, kind, Tree.NONE, 0);
    }
}
