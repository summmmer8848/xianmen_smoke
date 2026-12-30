package cn.xianmen.core;

import static cn.xianmen.core.AtlasView.*;

/** A single finite sheet in map coordinates. Only exploration grows the paper. */
record AtlasPage(double left, double top, double right, double bottom) {
    static final double HALF_WIDTH = 1060, HALF_HEIGHT = 582;

    static AtlasPage around(double x, double z) {
        double u = AtlasView.right(x, z), v = down(x, z) - 6;
        return new AtlasPage(u - HALF_WIDTH, v - HALF_HEIGHT, u + HALF_WIDTH, v + HALF_HEIGHT);
    }

    AtlasPage include(double x, double z, int margin) {
        double u = AtlasView.right(x, z), v = down(x, z);
        if (u >= left + margin && u <= right - margin && v >= top + margin * PITCH
                && v <= bottom - margin * PITCH) return this;
        return new AtlasPage(Math.min(left, u - margin), Math.min(top, v - margin * PITCH),
            Math.max(right, u + margin), Math.max(bottom, v + margin * PITCH));
    }

    // Preserve the native image ratio in ground space, including for portrait art.
    // A wide painting can dissolve into the surrounding blank silk above and below.
    double artWidth(double aspect) {
        double width = right - left;
        return Math.max(width, Math.min(width * 1.2, (bottom - top) * aspect / PITCH * .66));
    }

    double clampU(double u) {
        double inset = Math.min((right - left) * .5, 80);
        return Math.clamp(u, left + inset, Math.max(left + inset, right - inset));
    }

    double clampV(double v) {
        double inset = Math.min((bottom - top) * .5, 42);
        return Math.clamp(v, top + inset, Math.max(top + inset, bottom - inset));
    }
}
