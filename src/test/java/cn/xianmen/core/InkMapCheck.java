package cn.xianmen.core;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;

import static cn.xianmen.core.AtlasTerrain.*;

public final class InkMapCheck {
    public static void run() {
        projection();
        silk();
        compass();
        glide();
        regions();
        massifs();
        crossings();
        exploration();
        relief();
        journey();
        System.out.println("Ink map: compass, camera motion, exploration, facades, regional relief, summits, picking, bridges and ferries passed");
    }

    private static void projection() {
        assert AtlasView.ease(-1, 0, 355) == 0 && AtlasView.ease(400, 0, 355) == 1;
        for (int t = 1; t < 355; t++)
            assert AtlasView.ease(t, 0, 355) >= AtlasView.ease(t - 1, 0, 355);
        var view = new AtlasView(-13, 4, 72, 200, 800, 450);
        for (int yaw : new int[]{180, -90, 0, 90, 45, -115}) {
            double x = -Math.sin(Math.toRadians(yaw)), z = Math.cos(Math.toRadians(yaw));
            double u = AtlasView.right(x, z), v = AtlasView.down(x, z);
            double a = Math.toRadians(AtlasView.rotation(yaw));
            double model = Math.toRadians(AtlasView.modelTurn(yaw));
            assert Math.abs(-Math.sin(model) - u) < 1e-6;
            assert Math.abs(Math.cos(model) * AtlasView.PITCH - v) < 1e-6;
            assert Math.abs(Math.sin(a) - u / Math.hypot(u, v)) < 1e-6;
            assert Math.abs(-Math.cos(a) - v / Math.hypot(u, v)) < 1e-6;
            assert Math.abs(AtlasView.dx(u, v) - x) < 1e-9;
            assert Math.abs(AtlasView.dz(u, v) - z) < 1e-9;
        }
        assert view.screenX(-13, 4) == 400 && view.screenY(-13, 4, 72) == 225;
        assert view.screenY(-13, 4, 85) < 200;
        assert view.screenX(-13, 3) > 400 && view.screenY(-13, 3, 72) < 225;
        assert view.screenX(-12, 4) > 400 && view.screenY(-12, 4, 72) > 225;
    }

    private static void silk() {
        var view = new AtlasView(-14, 19, 72, 228, 480, 270);
        var far = new AtlasView(-14, 19, 72, AtlasView.FAR_SPAN, 480, 270, AtlasView.Mode.FAR);
        assert view.zoom(-500) == 410 && view.zoom(500) == 60;
        assert far.zoom(500) == 680 && far.zoom(-500) == 3600;
        var edge = new AtlasView(985, -701, 112, 410, 480, 270);
        var closeFar = new AtlasView(-972, 485, 62, 680, 480, 270, AtlasView.Mode.FAR);
        assert edge.zoom(-100) == 410 && closeFar.zoom(100) == 680;
        assert AtlasFlight.easeOut(0) == 0 && AtlasFlight.easeOut(1) == 1;
        double increment = 1, lastProgress = 0;
        for (int i = 1; i <= 100; i++) {
            double t = AtlasFlight.easeOut(i / 100.);
            assert t > lastProgress && t - lastProgress < increment;
            increment = t - lastProgress;
            lastProgress = t;
        }
        for (int span : new int[]{60, 120, 228, 410}) {
            var camera = new AtlasView(0, 0, 64, span, 480, 270);
            var lens = new AtlasLens(camera, 0);
            double avatar = lens.avatarScale(135);
            for (int y : new int[]{-52, 64, 194, 384, 600}) {
                double wall = camera.screenY(0, 0, y) - camera.screenY(0, 0, y + 20);
                assert Math.abs(wall - 20 * AtlasView.RISE * camera.scale()) < 1e-9;
                assert Math.abs(avatar / wall - .32 / (20 * AtlasView.RISE)) < 1e-9;
            }
        }
        var flight = new AtlasFlight(new AtlasLens(edge, 0), far.mode(), 900);
        assert flight.progress(1000) == 0;
        flight.prepare(1000, true);
        var descent = new AtlasFlight(new AtlasLens(closeFar, 1), view.mode(), 900);
        descent.prepare(1000, true);
        double last = edge.span(), previous = closeFar.span(), distance = Double.POSITIVE_INFINITY;
        for (int ms = 0; ms <= AtlasFlight.DURATION; ms++) {
            var up = flight.camera(far, 1000 + ms);
            var down = descent.camera(view, 1000 + ms);
            double d = Math.hypot(up.x() - view.x(), up.z() - view.z())
                + Math.hypot(down.x() - view.x(), down.z() - view.z());
            assert d <= distance && up.span() >= last && up.span() <= far.span();
            assert down.span() <= previous && down.span() >= view.span();
            last = up.span();
            previous = down.span();
            distance = d;
        }
        assert distance == 0 && flight.camera(far, 1690).equals(far) && descent.camera(view, 1690).equals(view);
        var mid = new AtlasLens(flight.camera(far, 1350), flight.altitude(1350));
        var back = new AtlasFlight(mid, view.mode(), 1350);
        assert back.camera(view, 1350).equals(mid.view()) && back.altitude(1350) == mid.altitude();
        back.prepare(1350 + AtlasFlight.MAX_WAIT, false);
        int finish = 1350 + AtlasFlight.MAX_WAIT + AtlasFlight.DURATION;
        var moving = new AtlasView(-8, 26, 69, 228, 480, 270);
        assert back.done(finish) && back.camera(moving, finish).equals(moving);
        var page = AtlasPage.around(view.x(), view.z());
        for (double ratio : new double[]{.56, 1, 1.777, 2.4}) {
            double groundWidth = page.artWidth(ratio);
            double depth = groundWidth / ratio;
            assert Math.abs(AtlasView.down(AtlasView.SIN * depth, AtlasView.COS * depth)
                - depth * AtlasView.PITCH) < 1e-6;
        }
        assert page.clampU(999999) < page.right() && page.clampV(-999999) > page.top();
        for (double t : new double[]{0, .3, .5, 1}) {
            var lens = new AtlasLens(view, t);
            for (int x = 0; x <= 480; x += 30) for (int y = 0; y <= 270; y += 9) {
                double u = lens.u(x,y), v = lens.v(y);
                assert Math.abs(lens.x(u,v) - x) < 1e-7 && Math.abs(lens.y(v) - y) < 1e-7;
            }
            assert lens.x(50,-90) < lens.x(50,90);
        }
        for (String name : new String[]{"scroll", "mountains", "mist"}) {
            try (var in = InkMapCheck.class.getResourceAsStream("/assets/xianmen/textures/gui/atlas/" + name + ".png")) {
                var image = javax.imageio.ImageIO.read(in);
                assert image.getWidth() > 1200 && image.getHeight() > 720;
            } catch (IOException e) { throw new AssertionError(e); }
        }
    }

    private static void compass() {
        // Verify both the transformed terrain and the upright labels, including yaw wraparound.
        for (int yaw = -360; yaw <= 360; yaw++) {
            double turn = Math.toRadians(AtlasView.miniTurn(yaw));
            for (int i = 0; i < 4; i++) {
                double dx = Math.sin(i * Math.PI / 2), dz = -Math.cos(i * Math.PI / 2);
                double u = dx, v = dz;
                double angle = AtlasView.bearing(i, yaw);
                assert Math.abs(u * Math.cos(turn) - v * Math.sin(turn) - Math.sin(angle)) < 1e-5;
                assert Math.abs(u * Math.sin(turn) + v * Math.cos(turn) + Math.cos(angle)) < 1e-5;
                assert Math.abs(Math.cos(AtlasView.bearing(i, i * 90 - 180)) - 1) < 1e-6;
            }
        }
        AtlasView mini = AtlasView.mini(1, 3, 106);
        assert mini.screenX(2, 3) == 54 && mini.screenY(1, 4, -1) == 54;
        assert mini.screenY(4, 6, 311) == mini.screenY(4, 6, 15);
        double radius = Math.sqrt(.5);
        assert radius + .04 * AtlasView.MINI_OVERSCAN < AtlasView.MINI_OVERSCAN * .5;
    }

    private static void exploration() {
        assert visible(-192, 0) && !visible(-192, 1);
        int pine = pack(-51, Cover.SNOW, Tree.PINE, 14);
        assert elevation(pine) == -51 && tree(pine) == Tree.PINE && height(pine) == 14;
        int bridge = raised(110, Cover.TIMBER, Cover.WATER, 47);
        assert floorY(bridge) == 63 && below(bridge) == Cover.WATER && tree(bridge) == Tree.NONE;
        var terrain = new AtlasTerrain();
        int[] old = new int[256];
        old[255] = old[254] = pine;
        terrain.publish(-1, -2, old);
        assert terrain.get(-1, -17) == pine && terrain.get(0, -17) == 0;
        var snapshot = terrain.snapshot();
        int[] recent = new int[256];
        recent[255] = pack(90, Cover.BRICK, Tree.NONE, 0);
        terrain.publish(-1, -2, recent);
        assert snapshot.get(key(-1, -2))[255] == pine;
        try {
            var dir = Files.createTempDirectory("xianmen-test");
            var file = dir.resolve("map.gz");
            try {
                AtlasTerrain.write(file, snapshot);
                terrain.restore(AtlasTerrain.read(file));
                assert terrain.get(-1, -17) == recent[255] && terrain.get(-2, -17) == pine;
                assert recent[254] == 0;
                assert AtlasTerrain.read(dir.resolve("other.gz")).isEmpty();
                var parts = new byte[256][];
                parts[4] = new byte[]{(byte)(Cover.TILE.ordinal() | LOWER), 0, (byte)Cover.BEAM.ordinal(),
                    (byte)Cover.LATTICE.ordinal(), (byte)Cover.DOOR.ordinal(), (byte)Cover.MASONRY.ordinal()};
                AtlasTerrain.write(file, snapshot, java.util.Map.of(key(-1,-2), parts));
                var cached = new AtlasTerrain();
                cached.restore(AtlasTerrain.load(file));
                assert Arrays.equals(cached.sections(-1,-2)[4], parts[4]);
                assert material(parts[4][0]) == Cover.TILE;
                Files.write(file, new byte[]{12, 34});
                try {
                    AtlasTerrain.read(file);
                    throw new AssertionError("Truncated file accepted");
                } catch (IOException expected) { /* reject incomplete data */ }
            } finally {
                Files.deleteIfExists(file);
                Files.deleteIfExists(dir);
            }
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        for (int i = 0; i <= LIMIT; i++) terrain.publish(i, 0, old);
        assert terrain.snapshot().size() == LIMIT && terrain.chunk(0, 0) == null;
    }

    private static void journey() {
        var view = new AtlasView(-8, -8, 72, 214, 470, 280);
        var terrain = new AtlasTerrain();
        int[] land = new int[256];
        Arrays.fill(land, pack(79, Cover.MEADOW, Tree.NONE, 0));
        terrain.publish(-1, -1, land);
        double x = view.screenX(-8.5, -3.5), y = view.screenY(-8.5, -3.5, 79);
        assert AtlasPath.pick(view, terrain, x, y).equals(new AtlasPath.Point(-9, 79, -4));
        assert AtlasPath.pick(view, terrain, 0, 0) == null;
        var map = new AtlasPath.Ground() {
            @Override public int floor(int x, int z, int fromY) {
                if (x < 0 || z < 0 || x > 35 || z > 15) return AtlasPath.BLOCKED;
                if (x == 15 && z != 9) return AtlasPath.BLOCKED;
                if (x == 31) return 66;
                return x >= 19 && x <= 21 ? 65 : 64;
            }
            @Override public boolean road(int x, int z) { return z == 9; }
        };
        var start = new AtlasPath.Point(1, 64, 2);
        var end = new AtlasPath.Point(26, 64, 3);
        var path = new AtlasPath(map, start, end);
        assert path.advance(1, Long.MAX_VALUE) == null;
        var result = path.advance(5000, Long.MAX_VALUE);
        assert result.getFirst().equals(start) && result.getLast().equals(end);
        assert result.contains(new AtlasPath.Point(15, 64, 9)) : "Must cross the bridge";
        assert result.contains(new AtlasPath.Point(16, 64, 9)) : "No cutting blocked corners";
        assert result.stream().anyMatch(p -> p.y() == 65);
        var blocked = new AtlasPath(map, start, new AtlasPath.Point(33, 64, 3));
        assert blocked.advance(5000, Long.MAX_VALUE).isEmpty();
        assert new AtlasPath(map, start, start).advance(1, Long.MAX_VALUE).size() == 1;
    }

    private static void glide() {
        double last = 0;
        for (int fps : new int[]{30, 60, 144}) {
            var motion = new AtlasMotion();
            double distance = 0;
            for (int i = 0; i < fps; i++) {
                assert motion.step(1, 1, 1.0 / fps);
                distance += Math.hypot(motion.du, motion.dv);
            }
            assert distance > .63 && distance < .65;
            if (last != 0) assert Math.abs(last - distance) < 1e-7;
            last = distance;
            for (int i = 0; i < fps; i++) motion.step(0, 0, 1.0 / fps);
            assert motion.du == 0 && motion.dv == 0;
        }
    }

    private static void crossings() {
        class Banks implements AtlasPath.Ground {
            boolean bridge, boat, blocked;
            public int floor(int x, int z, int from) {
                if (Math.abs(z) > 9 || x < 0 || x > 21) return AtlasPath.BLOCKED;
                if (x > 4 && x < 16 && !(bridge && z == 5)) return AtlasPath.BLOCKED;
                return 66;
            }
            public boolean road(int x, int z) { return z == 5; }
            public int water(int x, int z, int y) {
                return boat && x > 4 && x < 16 && !(blocked && x == 8) && Math.abs(z) < 4 ? 65 : AtlasPath.BLOCKED;
            }
        }
        var banks = new Banks();
        var a = new AtlasPath.Point(1, 66, 0);
        var b = new AtlasPath.Point(20, 66, 0);
        assert new AtlasPath(banks, a, b).advance(5000, Long.MAX_VALUE).isEmpty();
        banks.boat = true;
        var sailing = new AtlasPath(banks, a, b).advance(5000, Long.MAX_VALUE);
        assert sailing.stream().filter(AtlasPath.Point::boat).count() == 11;
        banks.blocked = true;
        assert new AtlasPath(banks, a, b).advance(5000, Long.MAX_VALUE).isEmpty();
        banks.blocked = false;
        banks.bridge = true;
        var walking = new AtlasPath(banks, a, b).advance(5000, Long.MAX_VALUE);
        assert walking.contains(new AtlasPath.Point(9, 66, 5)) && walking.stream().noneMatch(AtlasPath.Point::boat);
    }

    private static void massifs() {
        int n = 161;
        float[] y = new float[n*n], known = new float[n*n], water = new float[n*n];
        Arrays.fill(known, 1);
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            double x = (i - 80) * 8, z = (j - 80) * 8;
            // Two unequal summits joined above sea level, one much wider than the other.
            y[j*n+i] = (float)Math.max(64, Math.max(292 - .63 * Math.hypot(x + 160, z),
                210 - .91 * Math.hypot(x - 160, z)));
        }
        var map = new AtlasMassif(-644, -644, 8, n, y, known, water);
        assert map.peaks.size() == 2 : map.peaks;
        assert map.peaks.stream().anyMatch(p -> p.x() == -160 && p.y() == 292 && p.z() == 0);
        assert map.peaks.stream().anyMatch(p -> p.x() == 160 && p.y() == 210 && p.rise() < 146);
        assert map.at(-160, 0) > map.at(160, 0);
        assert map.at(-160, 208) > 0 && map.at(160, 208) == 0;
        var view = new AtlasView(0, 0, 64, 720, 640, 360, AtlasView.Mode.FAR);
        for (double x : new double[]{-160, -80, 160, 240}) {
            double u = AtlasView.right(x, 0), v = AtlasView.down(x, 0) - map.at(x, 0);
            double hit = map.intersect(view, u, v);
            assert Math.abs(AtlasView.dx(u, hit) - x) < .01 && Math.abs(AtlasView.dz(u, hit)) < .01;
        }
        var chart = new short[AtlasRelief.CELLS];
        Arrays.fill(chart, AtlasRelief.encode(64, false));
        var region = new AtlasLandscape(view);
        var terrain = new AtlasTerrain();
        terrain.overview(new AtlasRelief(0, 0, chart, false));
        int[] before = region.paint(terrain.snapshot(), java.util.List.of(), terrain.charts());
        assert region.massif().peaks.isEmpty();
        for (int j = -4; j < 4; j++) for (int i = -4; i < 4; i++) {
            int[] tile = new int[256];
            Arrays.fill(tile, pack(360, Cover.ROCK, Tree.NONE, 0));
            terrain.publish(i, j, tile);
        }
        int[] after = region.paint(terrain.snapshot(), java.util.List.of(), terrain.charts());
        assert !Arrays.equals(before, after);
        assert Arrays.stream(after).allMatch(pixel -> pixel >>> 24 == 255) : "Hole on a cliff";
        assert region.massif().peaks.size() == 1 : "Split plateau";
        assert region.massif().at(0, 0) == AtlasMassif.lift(360);

        // A recent coarse survey must not clobber older fine measurements.
        var older = chart.clone();
        Arrays.fill(older, 0, AtlasRelief.INNER, AtlasRelief.encode(140, false));
        region.paint(java.util.Map.of(), java.util.List.of(), java.util.List.of(
            new AtlasRelief(960, 0, chart, false), new AtlasRelief(0, 0, older, false)));
        assert region.massif().at(0, 0) == AtlasMassif.lift(140);
    }

    private static void regions() {
        var far = new AtlasView(0, 0, 64, 440, 800, 450, AtlasView.Mode.FAR);
        var area = new AtlasTerrain();
        for (int j = -4; j < 4; j++) for (int i = -4; i < 4; i++) {
            int[] tile = new int[256];
            Arrays.fill(tile, pack(64, i == 0 ? Cover.WATER : Cover.MEADOW, Tree.NONE, 0));
            area.publish(i, j, tile);
        }
        short[] grid = new short[AtlasRelief.CELLS];
        Arrays.fill(grid, AtlasRelief.encode(74, false));
        var survey = new AtlasRelief(0, 0, grid, false);
        assert elevation(survey.sample(-668, 0)) == 74 && elevation(survey.sample(-673, 0)) == 74;
        assert elevation(survey.sample(-4050, 3900)) == 74 && survey.sample(4608, 0) == 0;
        var sea = new short[AtlasRelief.CELLS];
        Arrays.fill(sea, AtlasRelief.encode(-33, true));
        var coast = new AtlasRelief(100, 100, sea, false);
        for (int x : new int[]{0, 644, 900, 4199}) {
            assert elevation(coast.sample(100 + x, 100)) == -33;
            assert cover(coast.sample(100 + x, 100)) == Cover.WATER;
        }
        area.overview(survey);
        assert area.get(-560, 0) == 0 : "Chart cannot authorize a walk";
        var panorama = new AtlasView(0, 0, 74, AtlasView.FAR_SPAN, 960, 540, AtlasView.Mode.FAR);
        int[] opened = new AtlasLandscape(panorama).paint(area.snapshot(), java.util.List.of(), area.charts());
        assert Arrays.stream(opened).allMatch(pixel -> pixel >>> 24 == 255) : "Holes in far terrain";
        try (var in = InkMapCheck.class.getResourceAsStream("/assets/xianmen/textures/gui/atlas/qinglu.png")) {
            var image = javax.imageio.ImageIO.read(in);
            assert image.getWidth() == AtlasScenery.WIDTH && image.getHeight() == AtlasScenery.HEIGHT;
            try (var cityStream = InkMapCheck.class.getResourceAsStream("/assets/xianmen/textures/gui/atlas/walled_city.png")) {
                var wall = javax.imageio.ImageIO.read(cityStream);
                assert wall.getWidth() >= 640 && (wall.getRGB(0, 0) >>> 24) < 12;
                assert (wall.getRGB(wall.getWidth() / 2, wall.getHeight() / 2) >>> 24) > 180;
            }
            for (var m : AtlasScenery.Motif.values()) {
                if (m == AtlasScenery.Motif.CITY) continue;
                int opaque = 0, clear = 0;
                for (int j = 0; j < 32; j++) for (int i = 0; i < 32; i++) {
                    int x = (int)(image.getWidth() * (m.left + (m.right - m.left) * (i + .5) / 32));
                    int y = (int)(image.getHeight() * (m.top + (m.bottom - m.top) * (j + .5) / 32));
                    int alpha = image.getRGB(x, y) >>> 24;
                    if (alpha > 192) opaque++;
                    if (alpha < 12) clear++;
                }
                assert opaque > 200 && clear > 80 : "Invalid cutout " + m;
            }
        } catch (IOException e) { throw new AssertionError(e); }
        var signs = new java.util.ArrayList<AtlasLandscape.Mark>();
        var site = new AtlasLandscape.Hall(-24, 0, 96, "青松门");
        var sheet = new AtlasLandscape(panorama, signs);
        sheet.paint(area.snapshot(), java.util.List.of(site), area.charts());
        double depth = Double.NEGATIVE_INFINITY;
        for (var stroke : sheet.scenery()) {
            assert stroke.depth() >= depth;
            depth = stroke.depth();
            assert stroke.width() > 0 && stroke.top() < stroke.height();
        }
        assert sheet.scenery().contains(AtlasScenery.landmark(signs.getFirst()));
        assert signs.equals(java.util.List.of(new AtlasLandscape.Mark(-24, 0, true, "青松门")));
        var shifted = new AtlasView(845, -628, 74, 3600, 640, 360, AtlasView.Mode.FAR);
        int[] edge = new AtlasLandscape(shifted).paint(area.snapshot(), java.util.List.of(), area.charts());
        assert Arrays.stream(edge).allMatch(pixel -> pixel >>> 24 == 255);
        int[] plain = new AtlasLandscape(far).paint(area.snapshot(), java.util.List.of());
        assert plain[0] == 0 && plain[225 * 800 + 400] != 0;
        assert !Arrays.equals(plain, new AtlasLandscape(far).paint(area.snapshot(),
            java.util.List.of(new AtlasLandscape.Hall(-24, 0, 96))));
        // Dense buildings share one city stamp. Do not invent one on natural slate.
        var built = new AtlasTerrain();
        for (int j = -2; j <= 2; j++) for (int i = -2; i <= 2; i++) {
            int[] piece = new int[256];
            Arrays.fill(piece, pack(64, Cover.TILE, Tree.NONE, 0));
            built.publish(i, j, piece);
        }
        int[] town = new AtlasLandscape(far).paint(built.snapshot(), java.util.List.of());
        assert Arrays.stream(town).anyMatch(p -> (p & 0xffffff) == 0x372d24) : "Missing arched gate";
        var city = new java.awt.image.BufferedImage(352, 272, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var graphics = city.createGraphics();
        try {
            graphics.translate(176, 144);
            graphics.scale(4, 4);
            AtlasCity.draw(graphics);
        } finally { graphics.dispose(); }
        // Both flanks join the north and south walls. All four corner roofs remain distinct.
        for (int side : new int[]{-1, 1}) {
            assert (city.getRGB(176 + side * 98, 34) >>> 24) != 0;
            assert (city.getRGB(176 + side * 128, 178) >>> 24) != 0;
            assert (city.getRGB(176 + side * 115, 144) >>> 24) != 0;
        }
        assert (city.getRGB(176, 222) & 0xffffff) == 0x372d24;
        assert city.getRGB(2, 2) == 0;
        var home = new AtlasLandscape.Hall(0, 0, 224);
        assert home.contains(key(-10, 0)) && !home.contains(key(20, -1));
        var grouped = new AtlasLandscape(far).paint(built.snapshot(), java.util.List.of(home));
        assert !Arrays.equals(grouped, town);
        assert Arrays.stream(grouped).noneMatch(p -> (p & 0xffffff) == 0x372d24) : "City inside sect";
        var wide = new AtlasView(-43, -76, 68, 2112, 1152, 648, AtlasView.Mode.FAR);
        assert Arrays.stream(new AtlasLandscape(wide).paint(area.snapshot(), java.util.List.of())).anyMatch(p -> p != 0);
        assert AtlasPath.pick(far, area, 400, 225).equals(new AtlasPath.Point(0, 64, 0));
        var mini = AtlasView.mini(0, 0, 212);
        int[] map = new AtlasPainter(mini).paint(area.snapshot());
        assert map[106 * 212 + 112] != map[106 * 212 + 86];
        var near = new AtlasView(0, 0, 64, 60, 720, 432);
        var tile = area.chunk(0, 0).clone();
        tile[0] = pack(71, Cover.SLATE, Tree.NONE, 0);
        area.publish(0, 0, tile);
        var parts = new byte[256][];
        parts[0] = new byte[]{(byte)Cover.SLATE.ordinal(), 0, (byte)Cover.WINDOW.ordinal(),
            (byte)Cover.WINDOW.ordinal(), (byte)Cover.POST.ordinal()};
        area.detail(0, 0, parts);
        int[] windows = new AtlasPainter(near).paint(area.snapshot(), area.details());
        assert Arrays.stream(windows).anyMatch(color -> (color & 0xffffff) == 0x523625);
    }

    private static void relief() {
        var terrain = new AtlasTerrain();
        var camera = new AtlasView(0, 0, 64, 144, 720, 432);
        int[] empty = new AtlasPainter(camera).paint(terrain.snapshot());
        for (int i : empty) assert i == 0;
        for (int z = -3; z < 3; z++) {
            for (int x = -3; x < 3; x++) {
                int[] tile = new int[256];
                Arrays.fill(tile, pack(64, Cover.MEADOW, Tree.NONE, 0));
                terrain.publish(x, z, tile);
            }
        }
        for (int y : new int[]{-52, 284, 496}) {
            var distant = new AtlasTerrain();
            int[] high = new int[256];
            Arrays.fill(high, pack(y, Cover.TILE, Tree.NONE, 0));
            double lift = camera.lift(y);
            int x = (int)Math.floor(AtlasView.dx(0, lift));
            int z = (int)Math.floor(AtlasView.dz(0, lift));
            for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++)
                distant.publish((x >> 4) + dx, (z >> 4) + dz, high);
            assert AtlasPath.pick(camera, distant, 360, 216).equals(new AtlasPath.Point(x, y, z));
            int[] roof = new AtlasPainter(camera).paint(distant.snapshot());
            assert roof[216 * 720 + 360] >>> 24 == 255;
        }
        var before = terrain.snapshot();
        int[] flat = new AtlasPainter(camera).paint(before);
        assert flat[0] == empty[0];
        int center = 216 * 720 + 360;
        for (int j = -40; j <= 40; j++)
            for (int i = -80; i <= 80; i++)
                assert (flat[center + j * 720 + i] >>> 24) == 255 : "Hole in flat terrain";
        int[] tile = terrain.chunk(0, 0).clone();
        Arrays.fill(tile, pack(76, Cover.SLATE, Tree.NONE, 0));
        tile[35] = pack(76, Cover.MEADOW, Tree.CHERRY, 9);
        terrain.publish(0, 0, tile);
        int[] raised = new AtlasPainter(camera).paint(terrain.snapshot());
        assert raised[center - 23 * 720] != flat[center - 23 * 720];
        assert raised[0] == flat[0] && Arrays.equals(new AtlasPainter(camera).paint(before), flat);
        int[] away = new AtlasPainter(new AtlasView(1000, 1000, 64, 144, 720, 432)).paint(terrain.snapshot());
        assert Arrays.equals(empty, away);
    }
}
