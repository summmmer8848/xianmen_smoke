package cn.xianmen.core;

/** Travel to the player, moving most of the horizontal distance at high altitude. */
final class AtlasFlight {
    static final int DURATION = 690, MAX_WAIT = 850;
    private long start = -1;
    private final long requested;
    private final AtlasView from;
    private final double initial, end;
    private final int duration;

    AtlasFlight(AtlasLens visible, AtlasView.Mode target, long now) {
        from = visible.view();
        initial = visible.altitude();
        end = target == AtlasView.Mode.FAR ? 1 : 0;
        requested = now;
        duration = (int)Math.round(DURATION * Math.max(.36, Math.abs(initial - end)));
    }

    void prepare(long now, boolean aligned) {
        // A stale snapshot or a moving player must never block input indefinitely.
        if (start < 0 && (aligned || now - requested >= MAX_WAIT)) start = now;
    }

    boolean done(long now) { return start >= 0 && now - start >= duration; }

    double progress(long now) {
        return start < 0 ? 0 : easeOut((now - start) / (double)duration);
    }

    static double easeOut(double t) {
        double remaining = 1 - Math.clamp(t, 0, 1);
        return 1 - remaining * remaining * remaining;
    }

    double altitude(long now) { return initial + (end - initial) * progress(now); }

    static float blend(double t, double begin, double end) {
        double x = Math.clamp((t - begin) / (end - begin), 0, 1);
        return (float)(x * x * (3 - 2 * x));
    }

    AtlasView camera(AtlasView player, long now) {
        double t = progress(now);
        if (t >= 1) return player;
        double span = from.span() * Math.pow(player.span() / from.span(), t);
        double pan = t;
        return new AtlasView(from.x() + (player.x() - from.x()) * pan,
            from.z() + (player.z() - from.z()) * pan,
            (int)Math.round(from.baseY() + (player.baseY() - from.baseY()) * pan),
            span, player.width(), player.height(), altitude(now) > .58 ? AtlasView.Mode.FAR : AtlasView.Mode.NEAR);
    }
}
