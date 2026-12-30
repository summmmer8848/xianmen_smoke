package cn.xianmen.core;

import java.util.Map;

import static cn.xianmen.core.AtlasTerrain.*;
import static cn.xianmen.core.AtlasView.*;
import static java.lang.Math.*;

/** Software relief renderer. Its inputs are immutable and contain no Minecraft objects. */
final class AtlasPainter {
    private static final int[] FOLIAGE = foliage();
    private static int[] foliage() {
        try (var in = AtlasPainter.class.getResourceAsStream("/assets/xianmen/textures/gui/atlas/trees.png")) {
            if (in == null) throw new java.io.IOException("Missing atlas tree palette");
            var atlas = javax.imageio.ImageIO.read(in);
            return atlas.getRGB(0, 0, 512, 512, null, 0, 512);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
    private final AtlasView view;
    private final int width, height;
    private int size, x0, z0;
    private final double scale;
    private final int[] pixels;
    private int[] cells;
    private byte[] distance;
    private Map<Long, byte[][]> details;
    private long lastTile = Long.MIN_VALUE;
    private byte[][] sections;

    AtlasPainter(AtlasView view) {
        this.view = view;
        width = view.width();
        height = view.height();
        scale = view.scale();
        pixels = new int[width * height];
    }

    // Find the tiles that can project into the raster. Very high terraces can
    // now enter from outside the old fixed 74-block camera padding.
    private void allocate(Map<Long, int[]> chunks) {
        double half = view.span() * .5;
        double depth = height / (2 * scale);
        int radius = (int)ceil(view.topDown() ? half : max(COS * half + SIN * depth / PITCH,
            SIN * half + COS * depth / PITCH));
        if (!view.topDown()) {
            for (var entry : chunks.entrySet()) {
                long key = entry.getKey();
                double dx = (int)(key >> 32) * 16. + 8 - view.x();
                double dz = (int)key * 16. + 8 - view.z();
                int extent = (int)ceil(max(abs(dx), abs(dz))) + 8;
                if (extent <= radius || abs(right(dx, dz)) > half + 18) continue;
                double v = down(dx, dz);
                for (int cell : entry.getValue()) {
                    if (cell == 0) continue;
                    double row = v - view.lift(elevation(cell));
                    if (row >= -depth - PROFILE_HEIGHT && row <= depth + 26) {
                        radius = extent;
                        break;
                    }
                }
            }
        }
        radius += 24;
        size = 2 * radius;
        x0 = (int)floor(view.x()) - radius;
        z0 = (int)floor(view.z()) - radius;
        cells = new int[size * size];
        distance = new byte[cells.length];
    }

    int[] paint(Map<Long, int[]> chunks) { return paint(chunks, Map.of()); }

    int[] paint(Map<Long, int[]> chunks, Map<Long, byte[][]> details) {
        // Only use surveyed columns in the architectural view. The height-only
        // overview would otherwise put a featureless apron around the trees.
        this.details = details;
        allocate(chunks);
        chunks.forEach((key, tile) -> {
            int x = ((int)(key >> 32) << 4) - x0;
            int z = (key.intValue() << 4) - z0;
            int first = max(0, -x), last = min(16, size - x);
            if (last <= first) return;
            for (int j = max(0, -z); j < min(16, size - z); j++)
                System.arraycopy(tile, j * 16 + first, cells, (z + j) * size + x + first, last - first);
        });
        measureFog();

        // Back to front. Both visible neighbours (east and south) are on the next diagonal.
        for (int sum = 4; sum <= 2 * (size - 3); sum++) {
            for (int i = max(2, sum - size + 3); i <= min(size - 3, sum - 2); i++) {
                int j = sum - i, index = j * size + i;
                if (cells[index] != 0) column(index, x0 + i, z0 + j);
            }
        }
        if (view.topDown()) crowns();
        softenMist();
        return pixels;
    }

    // Chamfer distance in thirds of a block, measured on the union of all visits.
    // No stale circles, seams between chunks, or screen-space masks when panning.
    private void measureFog() {
        for (int i = size + 1; i < cells.length - size - 1; i++) {
            if (cells[i] == 0) continue;
            int straight = min(distance[i - 1], distance[i - size]) + 3;
            int diagonal = min(distance[i - size - 1], distance[i - size + 1]) + 4;
            distance[i] = (byte) min(96, min(straight, diagonal));
        }
        for (int i = cells.length - size - 2; i > size; i--) {
            if (distance[i] == 0) continue;
            int straight = min(distance[i + 1], distance[i + size]) + 3;
            int diagonal = min(distance[i + size - 1], distance[i + size + 1]) + 4;
            distance[i] = (byte) min(distance[i], min(straight, diagonal));
        }
    }

    private int opacity(int index, int x, int z) {
        if (distance[index] >= 84) return 255;
        double d = distance[index] / 3.0;
        double wobble = 6.5 * noise(x, z, 18) + 2.5 * noise(x, z, 7) + 1.1 * noise(x, z, 3);
        double band = view.topDown() ? 13 : clamp(49 / scale, 5.5, 11);
        double t = clamp((d - 1 + wobble * min(1, d * .13)) / band, 0, 1);
        return (int) (255 * t * t * (3 - 2 * t));
    }

    private void column(int index, int x, int z) {
        int cell = cells[index], y = elevation(cell);
        double u = view.screenX(x, z);
        double v = view.screenY(x, z, y);
        if (u < -5 * scale || u >= width + 5 * scale || v >= height + 18 * scale) return;
        int alpha = opacity(index, x, z);
        if (alpha == 0) return;
        Cover kind = cover(cell);
        int east = cells[index + 1], south = cells[index + size];
        int hash = hash(x, z);
        int tone = (hash & 7) - 3;
        int shadow = 0;
        if (cells[index - 1] != 0) shadow = elevation(cells[index - 1]) - y;
        if (cells[index - size] != 0) shadow = max(shadow, elevation(cells[index - size]) - y);
        if (kind == Cover.WATER) {
            tone += (int) (9 * noise(x, z, 14));
            if (shore(east) || shore(south) || shore(cells[index - 1]) || shore(cells[index - size])) tone += 21;
        } else if (kind == Cover.MEADOW || kind == Cover.EARTH || kind == Cover.SAND) {
            tone += (int) (15 * noise(x, z, 10) + 7 * noise(x, z, 4));
        } else if (kind == Cover.CROP || kind == Cover.FIELD) tone += (x & 1) == 0 ? 9 : -9;
        tone -= clamp(shadow * 7, 0, 24);
        if (tree(cells[index - 1]) != Tree.NONE || tree(cells[index - size]) != Tree.NONE
                || tree(cells[index - size - 1]) != Tree.NONE || tree(cells[index - size * 2 - 1]) != Tree.NONE)
            tone -= 23;
        int pigment = kind.color;
        if (kind == Cover.MEADOW || kind == Cover.ROCK || kind == Cover.EARTH) {
            // Malachite at the foot, azurite near exposed summits. Leave level fields warm.
            double band = (y - 95) / 110.0 + .16 * noise(x, z, 22);
            int wash = (int)(205 * clamp(band, 0, 1));
            pigment = mix(pigment, mix(0x448877, 0x17577b, (int)(255 * clamp(band - .35, 0, 1))), wash);
            tone += (int)(7 * noise(x, z, 21));
        }
        int top = shade(pigment, tone);
        if (view.topDown()) {
            int start = max(0, (int)ceil(u - .5)), end = min(width, (int)ceil(u + scale - .5));
            if (end <= start) return;
            for (int line = max(0, (int)ceil(v - .5)); line < min(height, (int)ceil(v + scale - .5)); line++)
                java.util.Arrays.fill(pixels, line * width + start, line * width + end, alpha << 24 | top);
            return;
        }
        if (!details.isEmpty()) {
            long id = key(x >> 4, z >> 4);
            if (id != lastTile) { lastTile = id; sections = details.get(id); }
            byte[] profile = sections == null ? null : sections[(z & 15) * 16 + (x & 15)];
            if (profile != null && v + PROFILE_HEIGHT * scale >= 0) {
                building(profile, u, v, y, top, alpha);
                return;
            }
        }
        int wall = switch (kind) {
            case MEADOW -> mix(pigment, 0x496552, 100);
            case FIELD, CROP -> 0x9f774a;
            case SLATE -> 0x274749;
            default -> kind.color;
        };
        double lift = view.lift(y);
        double rightDrop = east == 0 ? 0 : max(0, lift - view.lift(floorY(east))) * scale;
        double leftDrop = south == 0 ? 0 : max(0, lift - view.lift(floorY(south))) * scale;
        if (below(cell) != Cover.UNKNOWN) {
            double gap = (lift - view.lift(floorY(cell))) * scale;
            int floor = shade(below(cell).color, -18);
            block(u, v + gap, scale, max(0, leftDrop - gap), max(0, rightDrop - gap), floor, floor, alpha, Cover.UNKNOWN);
            double lip = (lift - view.lift(y - 1)) * scale;
            leftDrop = min(leftDrop, lip);
            rightDrop = min(rightDrop, lip);
        }
        if ((kind == Cover.SLATE || kind == Cover.TILE || kind == Cover.COPPER)
                && max(leftDrop, rightDrop) > 2 * scale) {
            // Old surface-only cache: avoid stretching the roof over the entire facade
            // while the live section is still being surveyed.
            double eave = .67 * scale;
            block(u, v + eave, scale, max(0, leftDrop - eave), max(0, rightDrop - eave),
                0x645340, 0xada487, alpha, Cover.MASONRY);
            leftDrop = min(eave, leftDrop);
            rightDrop = min(eave, rightDrop);
        }
        block(u, v, scale, leftDrop, rightDrop, top, wall, alpha, kind);

        if (kind == Cover.WATER && (hash & 31) == 0 && scale >= 2) {
            int row = (int) (v + .37 * scale);
            if (row >= 0 && row < height)
                for (int i = max(0, (int)(u - .76 * scale)); i < min(width, (int)(u + .86 * scale)); i++)
                    pixels[row * width + i] = alpha << 24 | 0x89b39c;
        }
        if (tree(cell) != Tree.NONE) treeShape(u + .1 * scale, v + .7 * PITCH * scale, cell, alpha, hash);
    }

    // Painter's order within each column. Voids expose the actual rooms, recessed fronts
    // and pillars behind the eaves instead of extending a roof down to street level.
    private void building(byte[] profile, double u, double v, int y, int top, int alpha) {
        double origin = view.lift(y);
        for (int i = profile.length - 1; i >= 0;) {
            int bottom = i;
            byte id = profile[i--];
            int shape = id & 96;
            if (shape == 0) while (i >= 0 && profile[i] == id) i--;
            if (id == 0) continue;
            Cover part = material(id);
            int course = y - i - 1;
            double cap = view.lift(course);
            double unit = cap - view.lift(course - 1);
            if (shape == LOWER) cap -= .5 * unit;
            if (shape == STAIR) cap -= .18 * unit;
            double base = view.lift(y - bottom - 1) + (shape == UPPER ? .5 * unit : 0);
            double drop = (cap - base) * scale;
            int pigment = i < 0 ? top : shade(part.color, -12);
            double start = v + (origin - cap) * scale;
            if ((part == Cover.TILE || part == Cover.SLATE || part == Cover.COPPER) && drop > 1.6 * scale) {
                // A continuous stone course below the tiles is drawn as shaded masonry.
                double lip = .64 * scale;
                block(u, start + lip, scale, drop - lip, drop - lip, 0x696858, 0x8c9789, alpha, Cover.MASONRY);
                drop = lip;
            }
            block(u, start, scale, drop, drop, pigment, part.color, alpha, part);
        }
    }

    private void crowns() {
        for (int i = 0; i < cells.length; i++) {
            Tree kind = tree(cells[i]);
            if (kind == Tree.NONE) continue;
            int x = x0 + i % size, z = z0 + i / size;
            int u = (int)view.screenX(x + .5, z + .5), v = (int)view.screenY(x + .5, z + .5, 0);
            int radius = (int)round(scale * (kind == Tree.PINE ? 1.7 : 2.3));
            int rgb = kind == Tree.CHERRY ? 0xc4826d : kind == Tree.PINE ? 0x285749 : 0x448067;
            for (int j = max(-radius, -v); j <= min(radius, height - 1 - v); j++) {
                for (int k = max(-radius, -u); k <= min(radius, width - 1 - u); k++) {
                    if (j * j + k * k > radius * radius) continue;
                    int q = (v + j) * width + u + k;
                    pixels[q] = (pixels[q] & 0xff000000) | shade(rgb, -3 * (j + k));
                }
            }
        }
    }

    private static boolean shore(int cell) { return cell != 0 && cover(cell) != Cover.WATER; }

    /** Scan vertical strips of a diamond and its two exposed faces; shared edges round identically. */
    private void block(double u, double v, double side, double leftDrop, double rightDrop,
                       int top, int wall, int alpha, Cover part) {
        boolean tiled = part == Cover.TILE || part == Cover.SLATE || part == Cover.COPPER;
        boolean window = part == Cover.WINDOW || part == Cover.LATTICE;
        int start = max(0, (int) ceil(u - SIN * side - .5));
        int end = min(width, (int) ceil(u + COS * side - .5));
        int cap = alpha << 24 | top;
        int light = alpha << 24 | shade(wall, -21), dark = alpha << 24 | shade(wall, -45);
        for (int x = start; x < end; x++) {
            double dx = x + .5 - u;
            boolean left = dx < (COS - SIN) * side;
            double back = v + PITCH * (dx < 0 ? -dx * COS / SIN : dx * SIN / COS);
            double front = v + PITCH * (left ? side / COS + dx * SIN / COS : side / SIN - dx * COS / SIN);
            int first = max(0, (int) ceil(back - .5));
            int ridge = (int) ceil(front - .5);
            int last = min(height, (int) ceil(front + (left ? leftDrop : rightDrop) - .5));
            int pigment = cap;
            if (tiled && side > 3 && abs(dx) < .52) pigment = alpha << 24 | shade(top, 13);
            for (int y = first; y < min(height, ridge); y++) pixels[y * width + x] = pigment;
            int depth = last - ridge;
            double across = left ? (dx / side + SIN) / COS : (COS - dx / side) / SIN;
            int stone = max(2, (int)round(.36 * side));
            for (int y = max(0, ridge); y < last; y++) {
                int color = left ? light : dark;
                if (window) {
                    boolean frame = across < .15 || across > .88 || y == ridge || y == last - 1;
                    boolean bar = side > 7 && (abs(across - .5) < .06 || y == ridge + depth / 2);
                    int glass = part == Cover.WINDOW ? 0x83b3a6 : 0xe7c887;
                    color = alpha << 24 | (frame || bar ? 0x523625 : shade(glass, left ? -6 : -31));
                } else if (part == Cover.DOOR) {
                    if (across < .14 || across > .88 || y == ridge || y == last - 1)
                        color = alpha << 24 | 0x552f21;
                    else if (y == ridge + depth / 2 && (across < .39 || across > .65))
                        color = alpha << 24 | 0xe2af5c;
                } else if (part == Cover.BEAM || part == Cover.POST) {
                    if (y == ridge || y == last - 1) color = alpha << 24 | 0x502f24;
                    else if ((part == Cover.BEAM && y == ridge + 1) || (part == Cover.POST && across < .22))
                        color = alpha << 24 | 0xb37242;
                } else if (part == Cover.RAIL) {
                    if (abs(across - .5) > .17 && (y - ridge) % stone != 0) continue;
                } else if (part == Cover.LAMP) {
                    color = alpha << 24 | (y == ridge || y == last - 1 ? 0x9e4122 : 0xffdc89);
                } else if (part == Cover.MASONRY || part == Cover.BRICK || part == Cover.PAVING && depth > side) {
                    int row = (last - y - 1) / stone;
                    if ((last - y) % stone == 0 || abs(across - ((row & 1) == 0 ? .5 : .04)) * side < .44)
                        color = alpha << 24 | shade(wall, left ? -43 : -61);
                } else if (tiled && y == ridge && depth > 1) color = alpha << 24 | 0x53716b;
                pixels[y * width + x] = color;
            }
        }
    }

    // The same botanical brushwork used in docs/design/atlas, anchored to surveyed trunks.
    private void treeShape(double u, double v, int cell, int alpha, int seed) {
        int row = switch (tree(cell)) {
            case CHERRY -> (seed & 3) == 0 ? 1 : 3;
            case PINE -> (seed & 3) == 0 ? 0 : 2;
            default -> (seed & 7) == 0 ? 1 : 0;
        };
        int size = max(4, (int)round(clamp(3.7 + height(cell) * .5, 5, 11) * scale));
        int start = (int)round(u - size * .5), top = (int)round(v - size * .92);
        int source = (row * 512 + ((seed >>> 5) & 3)) * 128;
        for (int j = max(0, -top); j < min(size, height - top); j++) {
            int line = source + ((2 * j + 1) * 64 / size) * 512;
            for (int i = max(0, -start); i < min(size, width - start); i++) {
                int paint = FOLIAGE[line + (2 * i + 1) * 64 / size];
                int a = paint >>> 24;
                if (a < 24) continue;
                int index = (top + j) * width + start + i;
                int base = pixels[index];
                int opacity = max(base >>> 24, a * alpha / 255);
                pixels[index] = opacity << 24 | mix(base, paint, a);
            }
        }
    }

    private void softenMist() {
        // Soften block steps at the mist edge without blurring the explored interior.
        int radius = view.topDown() ? clamp((int)round(scale * 1.55), 1, 14)
            : clamp((int)round(scale * .85), 1, 6);
        for (int y = radius; y < height - radius; y++) {
            for (int x = radius, i = y * width + radius; x < width - radius; x++, i++) {
                int a = pixels[i] >>> 24;
                if (a == 0 || a == 255) continue;
                int sum = 0;
                for (int j = -radius; j <= radius; j++)
                    sum += (pixels[i + j] >>> 24) + (pixels[i + j * width] >>> 24);
                pixels[i] = (pixels[i] & 0xffffff) | (sum / (4 * radius + 2)) << 24;
            }
        }
    }

    static int mix(int a, int b, int amount) {
        int t = 256 - amount;
        int rb = ((a & 0xff00ff) * t + (b & 0xff00ff) * amount) >>> 8 & 0xff00ff;
        int g = ((a & 0xff00) * t + (b & 0xff00) * amount) >>> 8 & 0xff00;
        return rb | g;
    }

    static int shade(int rgb, int n) {
        return clamp((rgb >> 16) + n, 0, 255) << 16
            | clamp((rgb >> 8 & 255) + n, 0, 255) << 8 | clamp((rgb & 255) + n, 0, 255);
    }

    private static int hash(int x, int z) {
        int h = x * 0x369dea0f ^ z * 0x6c8e9cf5;
        h = (h ^ h >>> 16) * 0x45d9f3b;
        return h ^ h >>> 16;
    }

    static double noise(int x, int z, int step) {
        int i = floorDiv(x, step), j = floorDiv(z, step);
        double a = (x - i * step) / (double)step, b = (z - j * step) / (double)step;
        a = a * a * (3 - 2 * a);
        b = b * b * (3 - 2 * b);
        double t = (hash(i, j) & 255) * (1 - a) + (hash(i + 1, j) & 255) * a;
        double s = (hash(i, j + 1) & 255) * (1 - a) + (hash(i + 1, j + 1) & 255) * a;
        return (t + (s - t) * b) / 127.5 - 1;
    }
}
