package cn.xianmen.core;

/** Screen-space displacement in fractions of the current span, independent of FPS. */
final class AtlasMotion {
    private double vx, vy;
    double du, dv;

    void stop() { vx = vy = du = dv = 0; }

    boolean step(int x, int y, double dt) {
        double speed = .68 / Math.max(1, Math.hypot(x, y));
        double rate = x == 0 && y == 0 ? 28 : 16;
        double mix = -Math.expm1(-rate * dt);
        // Exact integral of the exponentially damped velocity over this frame.
        du = x * speed * dt + (vx - x * speed) * mix / rate;
        dv = y * speed * dt + (vy - y * speed) * mix / rate;
        vx += (x * speed - vx) * mix;
        vy += (y * speed - vy) * mix;
        if (x == 0 && y == 0 && Math.abs(vx) + Math.abs(vy) < .001) stop();
        return du != 0 || dv != 0;
    }
}
