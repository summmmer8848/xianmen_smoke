package cn.xianmen.core;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.xianmen.core.AtlasTerrain.*;
import static cn.xianmen.core.AtlasPainter.*;
import static java.lang.Math.*;

/** Regional survey. Reduce the surface before drawing water, shaded slopes and landmarks. */
final class AtlasLandscape {
    record Hall(int x, int z, int radius, String name) {
        Hall(int x, int z, int radius) { this(x, z, radius, "宗门"); }

        boolean contains(long chunk) {
            return abs((int)(chunk >> 32) * 16 + 8 - x) <= radius + 8
                && abs((int)chunk * 16 + 8 - z) <= radius + 8;
        }
    }
    record Mark(int x, int z, boolean hall, String name) {}
    private final List<Mark> marks;
    private List<AtlasScenery.Stroke> scenery = List.of();
    List<AtlasScenery.Stroke> scenery() { return scenery; }
    private final AtlasView view;
    private final int step;
    private int stride, rows, x0, z0;
    private float[] land, water, known, trees, roads;
    private AtlasMassif massif;
    AtlasMassif massif() { return massif; }
    private boolean[] roofs;
    private final Map<Long, Integer> built = new HashMap<>();

    AtlasLandscape(AtlasView view) { this(view, null); }

    AtlasLandscape(AtlasView view, List<Mark> marks) {
        this.view = view;
        this.marks = marks;
        step = view.span() >= 2100 ? 8 : 4;
    }

    // At high altitude a coarser grid cuts the scratch area by a factor of four.
    private void allocate() {
        double half = view.span() / 2, depth = view.height() / (2 * view.scale() * AtlasView.PITCH);
        depth += AtlasMassif.MAX_LIFT / AtlasView.PITCH;
        int r = (int)ceil(max(.8 * half + .6 * depth, .6 * half + .8 * depth) / step) + 8;
        int cx = (int)floor(view.x() / step), cz = (int)floor(view.z() / step);
        x0 = (cx - r) * step;
        z0 = (cz - r) * step;
        stride = rows = 2 * r;
        land = new float[stride * rows];
        water = new float[land.length];
        known = new float[land.length];
        trees = new float[land.length];
        roads = new float[land.length];
        roofs = new boolean[land.length];
    }

    int[] paint(Map<Long, int[]> chunks, List<Hall> halls) {
        return paint(chunks, halls, List.of());
    }

    int[] paint(Map<Long, int[]> chunks, List<Hall> halls, List<AtlasRelief> charts) {
        allocate();
        chunks.forEach(this::reduce);
        // Use live columns first, then every fine survey before coarse coverage.
        fill(charts, AtlasRelief.RADIUS);
        fill(charts, AtlasRelief.EXTENT);
        simplify();
        if (step >= 8) smoothBanks();
        massif = new AtlasMassif(x0, z0, step, stride, land, known, water);
        int w = view.width(), h = view.height();
        var image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] pixels = ((DataBufferInt)image.getRaster().getDataBuffer()).getData();
        project(pixels, pigment());
        var g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (Hall hall : halls) {
                // Exclude outlying courtyards before grouping, even if the central
                // plaque is still hidden. A hall becomes visible only after discovery.
                built.keySet().removeIf(hall::contains);
                if (seen(chunks, hall.x, hall.z) || charts.stream().anyMatch(c -> c.sample(hall.x, hall.z) != 0))
                    stamp(g, hall.x, hall.z, true, hall.name);
            }
            if (!charts.isEmpty() && charts.getFirst().qingxi()) {
                var city = new Hall(cn.xianmen.sect.Valley.CITY_X, cn.xianmen.sect.Valley.CITY_Z, 128);
                built.keySet().removeIf(city::contains);
                stamp(g, city.x(), city.z(), false, "清溪城");
            }
            towns(g);
            if (marks != null) {
                var scene = new AtlasScenery(view, massif);
                if (!charts.isEmpty()) scene.arrange(x0, z0, stride, step, land, water, known, trees, roads, roofs);
                scenery = scene.finish(g, marks);
            }
        } finally { g.dispose(); }
        return pixels;
    }

    private void fill(List<AtlasRelief> charts, int r) {
        for (AtlasRelief chart : charts) {
            int l = max(0, (chart.x() - r - x0) / step), end = min(stride, (chart.x() + r - x0) / step);
            int t = max(0, (chart.z() - r - z0) / step), bottom = min(rows, (chart.z() + r - z0) / step);
            for (int j = t; j < bottom; j++) {
                int z = z0 + j * step + step / 2;
                for (int i = l; i < end; i++) {
                    int k = j * stride + i;
                    if (known[k] != 0) continue;
                    int surface = chart.surface(x0 + i * step + step / 2, z);
                    if (surface < 0) continue;
                    known[k] = 1;
                    land[k] = (surface & 4095) - 2048;
                    water[k] = (surface >>> 16) / 255f;
                }
            }
            if (l == 0 && end == stride && t == 0 && bottom == rows) break;
        }
    }

    private static boolean seen(Map<Long, int[]> chunks, int x, int z) {
        int[] tile = chunks.get(key(x >> 4, z >> 4));
        return tile != null && tile[(z & 15) * 16 + (x & 15)] != 0;
    }

    private void reduce(long id, int[] tile) {
        int x = (int)(id >> 32) << 4, z = (int)id << 4;
        int buildings = 0;
        for (int j = 0; j < 16; j += step) for (int i = 0; i < 16; i += step) {
            int a = (x + i - x0) / step, b = (z + j - z0) / step;
            int low = Integer.MAX_VALUE, blue = 0, forest = 0, count = 0, paths = 0, blocks = 0;
            for (int dz = 0; dz < step; dz++) for (int dx = 0; dx < step; dx++) {
                int c = tile[(j + dz) * 16 + i + dx];
                if (c == 0) continue;
                count++;
                low = min(low, floorY(c));
                if (cover(c) == Cover.WATER || below(c) == Cover.WATER) blue++;
                if (tree(c) != Tree.NONE || cover(c) == Cover.HEDGE) forest++;
                switch (cover(c)) {
                    case TIMBER, DARK_WOOD, POST, COPPER, PLASTER, BRICK, LATTICE, DOOR, WINDOW, TILE -> blocks++;
                    case PATH, PAVING -> paths++;
                    default -> {}
                }
            }
            buildings += blocks;
            if (count == 0 || a < 0 || b < 0 || a >= stride || b >= rows) continue;
            int k = b * stride + a;
            known[k] = 1;
            land[k] = low;
            water[k] = blue / (float)count;
            trees[k] = min(1, forest * .35f);
            roads[k] = paths / (float)count;
            roofs[k] = blocks > step * step / 8;
        }
        if (buildings >= 26) built.put(id, buildings);
    }

    // Filter out roof relief without flattening natural ridgelines. A short water
    // interruption under a roof/deck is joined only when both banks line up.
    private void simplify() {
        float[] original = land.clone(), blue = water.clone();
        for (int z = 6; z < rows - 6; z++) for (int x = 6; x < stride - 6; x++) {
            int k = z * stride + x;
            if (known[k] == 0) continue;
            int count = 0;
            double elevation = 0;
            int radius = roofs[k] ? 20 / step : 1;
            for (int j = -radius; j <= radius; j++) for (int i = -radius; i <= radius; i++) {
                int m = k + j * stride + i;
                if (known[m] == 0 || roofs[m]) continue;
                elevation += original[m];
                count++;
            }
            if (count > 0) land[k] = (float)(elevation / count);
            // Retain narrow tributaries but soften the angular banks of the outer survey.
            water[k] = (blue[k] * 4 + blue[k - 1] + blue[k + 1] + blue[k - stride] + blue[k + stride]) / 8;
            if (roofs[k] || roads[k] > .25) {
                if (channel(blue, k, 1) || channel(blue, k, stride)) water[k] = .86f;
            }
        }
    }

    // Work on the regional water mask alone. A two-pass tent filter removes
    // isolated flecks and keeps the centreline of narrow continuous channels.
    private void smoothBanks() {
        float[] across = new float[water.length];
        for (int k = 3; k < water.length - 3; k++) {
            across[k] = (4 * water[k] + 3 * (water[k - 1] + water[k + 1])
                + 2 * (water[k - 2] + water[k + 2]) + water[k - 3] + water[k + 3]) / 16;
        }
        for (int k = 3 * stride; k < water.length - 3 * stride; k++) {
            float smooth = (4 * across[k] + 3 * (across[k - stride] + across[k + stride])
                + 2 * (across[k - stride * 2] + across[k + stride * 2])
                + across[k - stride * 3] + across[k + stride * 3]) / 16;
            water[k] = smooth * .9f + water[k] * .1f;
        }
    }

    private boolean channel(float[] blue, int k, int step) {
        int before = 1, after = 1;
        while (before < 5 && blue[k - before * step] < .5f) before++;
        while (after < 5 && blue[k + after * step] < .5f) after++;
        return before < 5 && after < 5 && before + after <= 6;
    }

    private double sample(float[] data, int k, double a, double b) {
        return (data[k] * (1 - a) + data[k + 1] * a) * (1 - b)
            + (data[k + stride] * (1 - a) + data[k + stride + 1] * a) * b;
    }

    // Build normals on the surveyed footprint. Small-scale fluting changes the
    // light on steep ground only, never the measured summit or the shoreline.
    private int[] pigment() {
        int[] ink = new int[land.length];
        float[] rock = land.clone();
        int reach = 48 / step;
        for (int j = reach; j < rows - reach; j++) for (int i = reach; i < stride - reach; i++) {
            int k = j * stride + i;
            if (known[k] == 0 || land[k] < 85 || water[k] > .15) continue;
            double dx = land[k + reach] - land[k - reach];
            double dz = land[k + stride * reach] - land[k - stride * reach];
            double length = sqrt(dx * dx + dz * dz);
            double amount = min(1, length / 39);
            if (amount < .04) continue;
            int x = x0 + i * step, z = z0 + j * step;
            // Average along the downhill vector. The rock folds follow changes
            // in slope direction rather than a repeated vertical brush pattern.
            double sx = dx * 18 / length, sz = dz * 18 / length;
            double seam = 0;
            for (int t = -2; t <= 2; t++)
                seam += (3 - abs(t)) * noise((int)(x + t * sx), (int)(z + t * sz), 39);
            rock[k] += (float)(amount * (4 - 2.7 * abs(seam) + 1.8 * noise(x, z, 20)));
        }
        int r = 64 / step, margin = r + 1;
        for (int j = 0; j < rows; j++) for (int i = 0; i < stride; i++) {
            int k = j * stride + i;
            if (known[k] == 0) continue;
            double y = land[k], sun = 0, ridge = 0, slope = 0, occlusion = 0;
            if (i >= margin && j >= margin && i < stride - margin && j < rows - margin
                    && known[k-r] * known[k+r] * known[k-r*stride] * known[k+r*stride] != 0) {
                int row = r * stride;
                double dx = (rock[k+1] - rock[k-1]) * .36 / step + (land[k+r] - land[k-r]) * .14 / 64;
                double dz = (rock[k+stride] - rock[k-stride]) * .36 / step + (land[k+row] - land[k-row]) * .14 / 64;
                slope = sqrt(dx * dx + dz * dz);
                ridge = y - .25 * (land[k-r] + land[k+r] + land[k-row] + land[k+row]);
                // Raking light from the right, with a matching horizon test.
                sun = (-.76 * dx + .65 * dz + .36) / sqrt(1 + slope * slope) - .36;
                for (int d = 32 / step; d <= 512 / step && d <= j && i + d < stride; d *= 2) {
                    int m = k - (int)(d * .86) * stride + d;
                    occlusion = max(occlusion, (land[m] - y) / (step * d) - .25);
                }
            }
            int x = x0 + i * step, z = z0 + j * step;
            double field = noise(x, z, 317) + .45 * noise(x, z, 85) + .23 * noise(x, z, 22);
            double shade = clamp(occlusion * 1.25, 0, 1);
            double cliff = clamp((y - 88) / 118 + slope * .83 + ridge * .004, 0, 1);
            double crest = 0;
            int d = 144 / step;
            if (y > 95 && i >= d && j >= d && i + d < stride && j + d < rows
                    && known[k-d] * known[k+d] * known[k-stride*d] * known[k+stride*d] != 0) {
                crest = y - .25 * (land[k-d] + land[k+d] + land[k-stride*d] + land[k+stride*d]);
            }
            double light = sun * (1 - .58 * shade) + clamp(ridge * .012, -.28, .24)
                + clamp(crest * .004, -.12, .24) - .16 * shade - .052;
            int plain = blend(0xe8cfa1, 0x7e9880, .38 + field * .32 + (y - 72) * .008);
            plain = blend(plain, 0x466863, shade * .53 + trees[k] * .39);
            int stone = blend(0x0f303b, 0x628581, .55 + .14 * field + light * .93);
            stone = blend(stone, 0xdac28e, (light - .095) * 1.45);
            stone = blend(stone, 0xffe7b7, (light - .50) * 1.8);
            // Reflected light gathers at the foot of shadowed slopes.
            stone = blend(stone, 0xb7c1ac, clamp((225 - y) / 155, 0, 1) * (.24 + .08 * field));
            int base = blend(plain, stone, cliff);
            if (roads[k] > .12) base = blend(base, 0xffe4ae, roads[k] * .82);
            ink[k] = shade(base, (int)(clamp(light, -.55, .6) * (1 - cliff) * 75 + 6 * field));
        }
        return ink;
    }

    private static int blend(int a, int b, double t) {
        return mix(a, b, (int)clamp(t * 256, 0, 256));
    }

    // Rear-to-front scan conversion. Join adjacent rows on the same slope, so
    // a steep near face cannot leave holes or show a valley through the rock.
    private void project(int[] pixels, int[] ink) {
        int w = view.width(), h = view.height();
        double scale = view.scale(), unit = 1 / scale;
        int[] last = new int[w], previous = new int[w];
        for (int j = 0; j <= h + AtlasMassif.MAX_LIFT * scale; j++) {
            double v = (j + .5 - .5 * h) * unit;
            for (int i = 0; i < w; i++) {
                double u = (i + .5 - .5 * w) * unit;
                double x = view.x() + AtlasView.dx(u, v), z = view.z() + AtlasView.dz(u, v);
                double a = (x - x0) / step - .5, b = (z - z0) / step - .5;
                if (a < 1 || b < 1 || a >= stride - 2 || b >= rows - 2) { previous[i] = 0; continue; }
                int k = (int)b * stride + (int)a;
                if (known[k] == 0) { previous[i] = 0; continue; }
                a -= (int)a;
                b -= (int)b;
                double y = sample(land, k, a, b);
                int row = j - (int)round(AtlasMassif.lift(y) * scale);
                int color = wash(ink, k, a, b, (int)floor(x), (int)floor(z));
                if (previous[i] != 0 && row > last[i] + 1) {
                    for (int r = max(0, last[i] + 1); r < min(h, row); r++)
                        pixels[r * w + i] = 0xff000000 | mix(previous[i], color, 256 * (r - last[i]) / (row - last[i]));
                }
                if (row >= 0 && row < h) pixels[row * w + i] = color;
                last[i] = row;
                previous[i] = color;
            }
        }
    }

    private int wash(int[] ink, int k, double a, double b, int x, int z) {
        int base = blend(blend(ink[k], ink[k+1], a), blend(ink[k+stride], ink[k+stride+1], a), b);
        double wash = noise(x, z, 27), tooth = noise(x, z, 7);
        double river = sample(water, k, a, b);
        if (river > .10) {
            double depth = river + wash * .041 + tooth * .022;
            int bank = blend(base, 0xf4dca9, (depth - .12) * 2.65);
            int pool = blend(0x91b3a3, 0x385e61, (depth - .30) * 1.45);
            double glint = noise((4*x - 3*z) / 5, (3*x + 4*z), 13);
            pool = shade(pool, (int)(8 * wash + 13 * max(0, glint)));
            base = blend(bank, pool, (depth - .285) * 13);
        }
        return 0xff000000 | shade(base, (int)(wash * 4 + tooth * 5));
    }

    // Use whole discovered clusters, not just the viewport, so panning keeps stamps anchored.
    private void towns(Graphics2D g) {
        var queue = new ArrayDeque<Long>();
        while (!built.isEmpty()) {
            long first = built.keySet().iterator().next();
            queue.add(first);
            double sx = 0, sz = 0;
            int mass = 0;
            var members = new java.util.ArrayList<Long>();
            while (!queue.isEmpty()) {
                long id = queue.removeFirst();
                Integer weight = built.remove(id);
                if (weight == null) continue;
                members.add(id);
                int x = (int)(id >> 32), z = (int)id;
                sx += (x * 16 + 8.) * weight;
                sz += (z * 16 + 8.) * weight;
                mass += weight;
                for (int j = -2; j <= 2; j++) for (int i = -2; i <= 2; i++) {
                    long next = key(x + i, z + j);
                    if (built.containsKey(next)) queue.add(next);
                }
            }
            if (mass < 1024 || members.size() < 8) continue;
            double best = Double.MAX_VALUE;
            int cx = 0, cz = 0;
            for (long id : members) {
                int x = (int)(id >> 32) * 16 + 8, z = (int)id * 16 + 8;
                double d = hypot(x - sx / mass, z - sz / mass);
                if (d < best) { best = d; cx = x; cz = z; }
            }
            stamp(g, cx, cz, false, "城池");
        }
    }

    private void stamp(Graphics2D base, int x, int z, boolean hall, String name) {
        if (marks != null) {
            marks.add(new Mark(x, z, hall, name));
            return;
        }
        var g = (Graphics2D)base.create();
        try {
            g.translate(view.screenX(x, z), view.screenY(x, z, 0) - massif.at(x, z) * view.scale());
            double s = clamp(view.scale() * .92, .74, 1.48);
            g.scale(s, s);
            icon(g, hall);
        } finally { g.dispose(); }
    }

    private static void icon(Graphics2D g, boolean hall) {
        if (!hall) {
            AtlasCity.draw(g);
            return;
        }
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(new Color(0x60564726, true));
        g.fillOval(-38, 4, 76, 13);
        g.setColor(new Color(0x315847));
        for (int side : new int[]{-1, 1}) {
            int px = 36 * side;
            g.fillPolygon(new int[]{px-5,px,px+5}, new int[]{8,-7,8}, 3);
            g.fillPolygon(new int[]{px-4,px,px+4}, new int[]{2,-11,2}, 3);
        }
        g.setColor(new Color(0x627c65));
        g.fillPolygon(new int[]{-35,-24,-17,-10,3,17,26,34}, new int[]{6,-16,-9,-31,-12,-25,-9,6},8);
        g.setColor(new Color(0xc4a265));
        g.drawLine(0, -37, 0, -25);
        g.fillOval(-2, -35, 4, 4);
        tier(g, 0, -19, 12);
        tier(g, 0, -10, 19);
        tier(g, 0, 0, 25);
        tier(g, -25, 5, 11);
        tier(g, 25, 5, 11);
        g.setColor(new Color(0xe3c488));
        for (int i = 0; i < 4; i++) g.drawLine(-5 - i, 8 + 2 * i, 5 + i, 8 + 2 * i);
    }

    private static void tier(Graphics2D g, int x, int y, int r) {
        g.setColor(new Color(0x763222));
        g.fillRect(x - r + 4, y - 1, r * 2 - 8, 8);
        g.setColor(new Color(0xefd49d));
        for (int i = -r + 6; i <= r - 6; i += 4) g.fillRect(x + i, y + 1, 2, 4);
        g.setColor(new Color(0xa47d44));
        for (int i = -r + 6; i <= r - 6; i += 4) g.fillRect(x + i, y + 3, 2, 1);
        int[] xs = {x-r-1,x-r+3,x-r/2,x-r/3,x+r/3,x+r/2,x+r-3,x+r+1,x+r-3,x-r+3};
        int[] ys = {y-5,y-4,y-7,y-10,y-10,y-7,y-4,y-5,y,y};
        g.setColor(new Color(0x244745));
        g.fillPolygon(xs,ys,xs.length);
        g.setColor(new Color(0x466962));
        g.setStroke(new BasicStroke(.6f));
        for (int i = -r + 4; i <= r - 4; i += 3) g.drawLine(x + i / 3, y - 9, x + i, y - 1);
        g.setStroke(new BasicStroke(1.15f));
        g.setColor(new Color(0xc89c54));
        g.drawLine(x-r+2,y,x+r-2,y);
        g.drawLine(x-r/3-2,y-10,x+r/3+2,y-10);
    }
}
