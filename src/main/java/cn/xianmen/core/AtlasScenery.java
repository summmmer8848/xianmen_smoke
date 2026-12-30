package cn.xianmen.core;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static cn.xianmen.core.AtlasPainter.noise;
import static java.lang.Math.*;

/** World-space layout shared by the ground, relief, architecture and title anchors. */
final class AtlasScenery {
    static final int WIDTH = 1312, HEIGHT = 1199;
    enum Motif {
        PINE(2, 412, 432, 748), GROVE(441, 411, 864, 739), GOLD(879, 411, 1309, 735),
        CITY(0, 0, WIDTH, HEIGHT), TEMPLE(441, 758, 870, 1156);

        final double left, top, right, bottom;
        Motif(int x, int y, int r, int b) {
            left = x / (double)WIDTH;
            top = y / (double)HEIGHT;
            right = r / (double)WIDTH;
            bottom = b / (double)HEIGHT;
        }
    }

    // Width and height are always expressed in map units. Only the lens applies
    // magnification, including at the closest and widest zoom settings.
    record Stroke(Motif motif, int x, int z, double width, double height) {
        double depth() { return AtlasView.down(x, z); }
        double top() { return height * .82; }
        boolean landmark() { return motif == Motif.CITY || motif == Motif.TEMPLE; }

    }

    static Stroke landmark(AtlasLandscape.Mark mark) {
        return mark.hall() ? new Stroke(Motif.TEMPLE, mark.x(), mark.z(), 312, 244)
            : new Stroke(Motif.CITY, mark.x(), mark.z(), 361, 225);
    }

    private final List<Stroke> strokes = new ArrayList<>();
    private final AtlasView view;
    private final AtlasMassif massif;
    AtlasScenery(AtlasView view, AtlasMassif massif) {
        this.view = view;
        this.massif = massif;
    }

    List<Stroke> finish(Graphics2D g, List<AtlasLandscape.Mark> marks) {
        // Reserve the footprint around architecture before sorting the whole scene.
        for (var mark : marks) {
            var site = landmark(mark);
            strokes.removeIf(s -> {
                double u = AtlasView.right(s.x - site.x, s.z - site.z);
                double v = s.depth() - site.depth();
                return abs(u) < site.width * .45 + s.width * .32
                    && v > -site.height * .58 && v < s.top() + 62;
            });
        }
        for (var mark : marks) strokes.add(landmark(mark));
        strokes.sort(Comparator.comparingDouble(Stroke::depth));
        // Diffuse contact shadows stay on the ground when the camera moves.
        var transform = g.getTransform();
        var shadow = new RadialGradientPaint(0, 0, 1, new float[]{0, .5f, 1},
            new Color[]{new Color(0x51295c53, true), new Color(0x25295c53, true), new Color(0x00295c53, true)});
        g.setPaint(shadow);
        for (var s : strokes) {
            double width = s.width * view.scale();
            g.translate(view.screenX(s.x, s.z) + .056 * width, view.screenY(s.x, s.z, 0) - massif.at(s.x, s.z) * view.scale() + .008 * width);
            g.scale(width * .58, width * (s.landmark() ? .25 : .12));
            g.fillRect(-1, -1, 2, 2);
            g.setTransform(transform);
        }
        return List.copyOf(strokes);
    }

    // Jittered sites are anchored to the same integer lattice even after crossing x/z zero.
    void arrange(int x0, int z0, int stride, int step, float[] land, float[] water,
               float[] known, float[] trees, float[] roads, boolean[] roofs) {
        var banks = new Banks(water, stride, step);
        int spacing = 94, offset = 56 / step;
        for (int a = floorDiv(x0, spacing) * spacing; a < x0 + stride * step; a += spacing) {
            for (int b = floorDiv(z0, spacing) * spacing; b < z0 + stride * step; b += spacing) {
                int x = a + (int)(spacing * (.5 + .47 * noise(a + 41, b, 27)));
                int z = b + (int)(spacing * (.5 + .47 * noise(a, b - 45, 27)));
                int i = (x - x0) / step, j = (z - z0) / step;
                if (i < offset || i >= stride - offset || j < offset || j >= stride - offset) continue;
                int k = j * stride + i;
                if (known[k] == 0 || water[k] > .1 || roads[k] > .15 || roofs[k] || land[k] > 168) continue;
                double u = view.screenX(x, z), v = view.screenY(x, z, 0) - massif.at(x, z) * view.scale();
                if (u < -160 || v < -50 || u > view.width() + 160 || v > view.height() + 160) continue;
                double roll = noise(x - 290, z, 13), variation = noise(x, z, 11);
                double woods = noise(x, z, 285) + .28 * noise(x + 333, z, 97);
                if (woods + .30 * roll + trees[k] + .002 * (land[k] - 100) < .49) continue;
                if (abs(land[k + offset] - land[k - offset]) + abs(land[k + stride * offset]
                        - land[k - stride * offset]) > 43) continue;
                Motif group = land[k] > 124 || roll < -.20 ? Motif.PINE
                    : variation > .65 && woods > .34 ? Motif.GOLD : Motif.GROVE;
                double width = 91 + 36 * variation + 24 * woods;
                double height = width * (.48 + .08 * roll);
                if (banks.dry(i, j, width, height)) strokes.add(new Stroke(group, x, z, width, height));
            }
        }
    }

    private record Banks(float[] water, int stride, int step) {
        boolean dry(int i, int j, double w, double h) {
            for (double v = .08 * h; v >= -.72 * h; v -= 12) {
                double half = w * (.48 + min(0, v / h) * .39);
                for (double u = -half; u <= half; u += 14) {
                    int a = i + (int)round(AtlasView.dx(u, v) / step);
                    int b = j + (int)round(AtlasView.dz(u, v) / step);
                    if (a >= 0 && b >= 0 && a < stride && b < stride && water[b * stride + a] > .47f)
                        return false;
                }
            }
            return true;
        }
    }

}
