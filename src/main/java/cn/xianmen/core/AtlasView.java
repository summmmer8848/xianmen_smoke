package cn.xianmen.core;

/** Orthographic camera. Horizontal units are blocks, including for dragging and zooming. */
record AtlasView(double x, double z, int baseY, double span, int width, int height, Mode mode) {
    enum Mode { NEAR, FAR, MINI }

    AtlasView(double x, double z, int baseY, double span, int width, int height) {
        this(x, z, baseY, span, width, height, Mode.NEAR);
    }

    static AtlasView mini(double x, double z, int size) {
        return new AtlasView(x, z, 0, 106, size, size, Mode.MINI);
    }

    boolean topDown() { return mode == Mode.MINI; }
    boolean regional() { return mode == Mode.FAR; }
    static final double NEAR_SPAN = 228, FAR_SPAN = 3300;

    double zoom(double wheel) { return zoomFrom(span, wheel); }

    double zoomFrom(double start, double wheel) {
        return Math.clamp(start * Math.pow(1.18, -wheel), regional() ? 680 : 60, regional() ? 3600 : 410);
    }

    // Use the same map units for a vertical block everywhere on the sheet.
    static final double RISE = .74;
    static final double COS = .8, SIN = .6, PITCH = .59;
    static final double MINI_OVERSCAN = 176.0 / 106;
    private static final float ATLAS_ANGLE = (float) Math.toDegrees(Math.atan2(SIN, COS));

    // Minecraft yaw is zero at south. The HUD raster is north-up and square.
    static float miniTurn(float yaw) { return -(yaw % 360f + 180f); }

    static double bearing(int cardinal, float yaw) {
        return Math.toRadians(90 * cardinal + miniTurn(yaw));
    }

    double scale() { return width / span; }

    static float modelTurn(float yaw) { return yaw % 360f + ATLAS_ANGLE; }

    static float ease(long time, int start, int end) {
        float t = Math.clamp((time - start) / (float)(end - start), 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    static double right(double dx, double dz) { return COS * dx - SIN * dz; }
    static double down(double dx, double dz) { return (SIN * dx + COS * dz) * PITCH; }

    double lift(int y) {
        return mode == Mode.NEAR ? RISE * (y - baseY) : 0;
    }

    double screenX(double wx, double wz) { return width * .5 + (topDown() ? wx - x : right(wx - x, wz - z)) * scale(); }

    double screenY(double wx, double wz, int wy) {
        return height * .5 + (topDown() ? wz - z : down(wx - x, wz - z) - lift(wy)) * scale();
    }

    static double dx(double u, double v) { return COS * u + SIN * v / PITCH; }
    static double dz(double u, double v) { return -SIN * u + COS * v / PITCH; }

    static float rotation(float yaw) {
        double a = Math.toRadians(yaw);
        double x = -Math.sin(a), z = Math.cos(a);
        return (float) Math.toDegrees(Math.atan2(right(x, z), -down(x, z)));
    }
}
