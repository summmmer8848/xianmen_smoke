package cn.xianmen.core;

/**
 * Perspective camera looking down on the scroll. The plane is tilted about its
 * horizontal axis. Coordinates here use the same units as the relief raster.
 */
record AtlasLens(AtlasView view, double altitude) {
    private double cx() { return view.width() * .5; }
    private double cy() { return view.height() * .5; }
    double depth() { return (.38 - .10 * altitude) / view.height(); }
    double pitch() { return 1 + .13 * altitude; }

    // Perspective divide at the depth of the row being drawn. A positive v
    // comes towards the eye. Raster samples, markers and touch all use this transform.
    double magnification(double v) { return 1 / (1 - v * pitch() * depth()); }
    double x(double u, double v) { return cx() + u * magnification(v); }
    double y(double v) { return cy() + v * pitch() * magnification(v); }
    double u(double x, double y) { return (x - cx()) / (1 + (y - cy()) * depth()); }
    double v(double y) { return (y - cy()) / (pitch() * (1 + (y - cy()) * depth())); }

    double projectX(double sx, double sy) { return x(sx - cx(), sy - cy()); }
    double projectY(double sy) { return y(sy - cy()); }
    double unprojectX(double sx, double sy) { return cx() + u(sx, sy); }
    double unprojectY(double sy) { return cy() + v(sy); }
    double scaleAt(double sy) { return magnification(sy - cy()); }
    // The miniature is authored in sixteenths. Its model scale stays fixed
    // in world units, with the same perspective derivative as the ground.
    double avatarScale(double row) { return view.scale() * .32 * scaleAt(row); }

    boolean visible(double sy, double margin) {
        return sy > unprojectY(-margin) && sy < unprojectY(view.height() + margin);
    }
}
