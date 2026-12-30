package cn.xianmen.core;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.math.Axis;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

final class InkMap {
    private static final int INK = 0xff1c322e, GOLD = 0xffbb995e, SILK = 0xfff5e5bc;

    enum Art {
        MIST, SCROLL, MOUNTAINS, WEAVE, TITLE, COMPASS, ARROW, ROLLER, WASH, DIRECTIONS, LACQUER;

        final ResourceLocation texture = ResourceLocation.fromNamespaceAndPath("xianmen",
            "textures/gui/atlas/" + name().toLowerCase(java.util.Locale.ROOT) + ".png");

        void draw(GuiGraphics g, int x, int y, int w, int h) {
            g.blit(texture, x, y, w, h, 0f, 0f, 1, 1, 1, 1);
        }
    }

    private final AtlasSheet mini = new AtlasSheet(), full = new AtlasSheet(), distant = new AtlasSheet();
    private final AtlasAvatar avatar = new AtlasAvatar();
    private AtlasSurvey survey;
    private AtlasRelief pending;

    void chart(AtlasRelief relief) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.dimension() == net.minecraft.world.level.Level.OVERWORLD)
            pending = relief;
    }

    void steer(net.neoforged.neoforge.client.event.MovementInputUpdateEvent event) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof Atlas atlas && atlas.travel != null && event.getEntity() == mc.player)
            atlas.travel.steer(mc, event.getInput());
    }

    void clear() {
        if (survey != null) survey.save();
        survey = null;
        pending = null;
        mini.clear();
        full.clear();
        distant.clear();
    }

    void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        if (survey == null || survey.level != mc.level) {
            AtlasRelief incoming = pending;
            clear();
            pending = incoming;
            survey = new AtlasSurvey(mc);
            if (mc.screen instanceof Atlas atlas) atlas.resetJourney();
        }
        var player = mc.player;
        if (pending != null) {
            if (mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD)
                survey.overview(pending);
            pending = null;
        }
        survey.tick(player.getBlockX(), player.getBlockZ());
        if (mc.screen instanceof Atlas atlas) {
            if (atlas.travel == null) atlas.resetJourney();
            atlas.travel.tick(mc);
            atlas.move();
            var target = atlas.view();
            var sheet = target.regional() ? distant : full;
            var surface = survey.terrain;
            sheet.tick(surface, atlas.rasterView(target), true);
            if (atlas.flight != null) {
                atlas.flight.prepare(Util.getMillis(), sheet.aligned(target));
            } else if (!target.regional() && !surface.charts().isEmpty()) {
                distant.tick(surface, atlas.playerView(AtlasView.Mode.FAR, AtlasView.FAR_SPAN), true);
            } else if (target.regional()) {
                var home = atlas.playerView(AtlasView.Mode.NEAR, atlas.nearSpan);
                if (!full.aligned(home)) full.tick(surface, home, true);
            }
        } else if (mc.screen == null && !mc.options.hideGui) {
            mini.tick(survey.terrain, miniView(mc), false);
        }
    }

    private int ground(Minecraft mc) {
        var p = mc.player;
        int cell = survey.terrain.get(p.getBlockX(), p.getBlockZ());
        return cell == 0 || p.onGround() && AtlasTerrain.elevation(cell) > p.getY() + 2 ? p.getBlockY() - 1 : AtlasTerrain.elevation(cell);
    }

    private AtlasView miniView(Minecraft mc) {
        int size = Math.clamp(mc.getWindow().getGuiScaledHeight() / 4, 68, 108);
        return AtlasView.mini(mc.player.getX(), mc.player.getZ(), size);
    }

    void drawMini(GuiGraphics g) {
        var mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || survey == null || survey.level != mc.level) return;
        AtlasView view = miniView(mc);
        int size = view.width(), l = g.guiWidth() - size - 13, t = 13;
        if (mc.getToasts().getToast(TutorialToast.class, Toast.NO_TOKEN) != null) t += 32;
        else if (!p.getActiveEffects().isEmpty()) t += p.isCreative() ? 42 : 26;
        g.renderOutline(l - 1, t - 1, size + 2, size + 2, 0xb01c322e);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        float yaw = mc.gameRenderer.getMainCamera().getYRot();
        mini.hud(g, l, t, view, yaw);
        directions(g, l, t, size, yaw);
        RenderSystem.disableBlend();
    }

    private static void directions(GuiGraphics g, int l, int t, int size, float yaw) {
        int badge = Math.clamp(size / 7, 11, 14);
        double radius = (size + 1) * .5;
        for (int i = 0; i < 4; i++) {
            double angle = AtlasView.bearing(i, yaw);
            double dx = Math.sin(angle), dy = -Math.cos(angle);
            double distance = radius / Math.max(Math.abs(dx), Math.abs(dy));
            g.pose().pushPose();
            g.pose().translate(l + (size - badge) * .5 + dx * distance,
                t + (size - badge) * .5 + dy * distance, 0);
            g.blit(Art.DIRECTIONS.texture, 0, 0, badge, badge, i * 80f, 0f, 80, 80, 320, 80);
            g.pose().popPose();
        }
    }

    static void arrow(GuiGraphics g, double x, double y, float angle, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(angle));
        g.pose().scale(scale, scale, 1);
        Art.ARROW.draw(g, -15, -15, 30, 30);
        g.pose().popPose();
    }

    final class Atlas extends Screen {
        private final AtlasBackground background = new AtlasBackground();
        private AtlasFlight flight;
        private double x, z, span = AtlasView.NEAR_SPAN;
        private double nearSpan = AtlasView.NEAR_SPAN;
        private double zoomFrom, zoomGoal, zoomU, zoomV;
        private long zoomStart = -1;
        private long changedArt;
        private boolean follow = true;
        private final AtlasMotion motion = new AtlasMotion();
        private long lastFrame;
        private AtlasView.Mode mode = AtlasView.Mode.NEAR;
        private int baseY;
        private AtlasTravel travel;
        private String lastMessage = "";
        private long messageTime;
        private double pressedX, pressedY;
        private boolean pressed, dragged;

        @Override protected void init() { background.open(minecraft); }

        @Override public void removed() {
            if (travel != null) travel.cancel("");
            background.close();
        }

        private void resetJourney() {
            mode = AtlasView.Mode.NEAR;
            travel = new AtlasTravel(survey, minecraft.player);
            center();
        }

        private void depart() {
            if (travel == null || !travel.ready() || closing >= 0) return;
            motion.stop();
            travel.start();
            if (travel.active() && follow) pan(0, 0);
        }
        private final long opened = Util.getMillis();
        private long closing = -1;
        private float closeFrom;
        private double lastX = Double.NaN, lastZ;

        Atlas() { super(Component.translatable("key.xianmen.map")); }

        private void center() {
            zoomStart = -1;
            follow = true;
            flight = null;
            span = mode == AtlasView.Mode.NEAR ? AtlasView.NEAR_SPAN : AtlasView.FAR_SPAN;
            motion.stop();
        }

        private AtlasView playerView(AtlasView.Mode level, double range) {
            var p = minecraft.player;
            return new AtlasView(p.getX(), p.getZ(), ground(minecraft), range, width, height, level);
        }

        private AtlasView view() {
            return follow ? playerView(mode, span) : new AtlasView(x, z, baseY, span, width, height, mode);
        }

        private AtlasLens lens() {
            return new AtlasLens(view(), mode == AtlasView.Mode.FAR ? 1 : 0);
        }

        private AtlasLens projection(long now) {
            return flight == null ? lens() : new AtlasLens(flight.camera(view(), now), flight.altitude(now));
        }

        private void switchLevel() {
            if (closing >= 0) return;
            long now = Util.getMillis();
            var visible = projection(now);
            zoomStart = -1;
            motion.stop();
            dragged = pressed = false;
            follow = true;
            if (mode == AtlasView.Mode.NEAR) {
                nearSpan = span;
                span = AtlasView.FAR_SPAN;
                mode = AtlasView.Mode.FAR;
            } else {
                span = nearSpan;
                mode = AtlasView.Mode.NEAR;
            }
            // Reversing during takeoff starts at the exact image on screen.
            flight = new AtlasFlight(visible, mode, now);
        }

        private AtlasView rasterView(AtlasView current) {
            if (current.regional() || zoomStart < 0 || zoomGoal <= span) return current;
            double change = span - zoomGoal;
            return panned(current, zoomU * change, zoomV * change, zoomGoal);
        }

        private AtlasView panned(AtlasView old, double u, double v, double range) {
            double right = survey.page.clampU(AtlasView.right(old.x(), old.z()) + u);
            double down = survey.page.clampV(AtlasView.down(old.x(), old.z()) + v);
            return new AtlasView(AtlasView.dx(right, down), AtlasView.dz(right, down),
                old.baseY(), range, width, height, mode);
        }

        private void pan(double u, double v) {
            var shifted = panned(view(), u, v, span);
            x = shifted.x();
            z = shifted.z();
            baseY = shifted.baseY();
            follow = false;
        }

        private void move() {
            var player = minecraft.player;
            if (Math.hypot(lastX - player.getX(), lastZ - player.getZ()) > 96) {
                travel.cancel("");
                center();
            }
            lastX = player.getX();
            lastZ = player.getZ();
        }

        // Integrate on render frames. The raster can be reused between client ticks.
        private void glide(long now) {
            double dt = Math.clamp((now - lastFrame) * .001, 0, .05);
            lastFrame = now;
            if (closing >= 0 || pressed || flight != null || !minecraft.isWindowActive()) { motion.stop(); return; }
            var player = minecraft.player;
            long window = minecraft.getWindow().getWindow();
            int u = (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_D) ? 1 : 0)
                - (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_A) ? 1 : 0);
            int v = (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_S) ? 1 : 0)
                - (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_W) ? 1 : 0);
            if ((u != 0 || v != 0) && travel != null && travel.active()) travel.cancel("已停止赶路");
            if (motion.step(u, v, dt)) pan(motion.du * span, motion.dv * span);
            else if (travel != null && travel.active() && !follow) {
                // Let the traveller cross the sheet before easing the camera towards the edge.
                var camera = view();
                double dx = camera.screenX(lastX, lastZ) - width * .5;
                double dy = distant.row(camera, lastX, lastZ, player.getBlockY() - 1) - height * .5;
                dx -= Math.clamp(dx, -width * .28, width * .28);
                dy -= Math.clamp(dy, -height * .25, height * .26);
                double ease = -Math.expm1(-6 * dt) / camera.scale();
                if (dx != 0 || dy != 0) pan(dx * ease, dy * ease);
            }
        }

        private float reveal(long now) {
            if (closing >= 0) return closeFrom * (1 - AtlasView.ease(now - closing, 0, 235));
            return AtlasView.ease(now - opened, 0, 355);
        }

        @Override public void onClose() {
            if (closing >= 0) return;
            long now = Util.getMillis();
            if (travel != null) travel.cancel("");
            closeFrom = reveal(now);
            closing = now;
        }

        @Override public void tick() {
            if (closing >= 0 && Util.getMillis() - closing >= 235) super.onClose();
        }

        @Override public void render(GuiGraphics g, int mx, int my, float partial) {
            var p = minecraft.player;
            if (p == null || survey == null || survey.level != minecraft.level) return;
            long now = Util.getMillis(), time = now - opened;
            animateZoom(now);
            glide(now);
            float open = reveal(now);
            int left = Math.round(width * (1 - open));
            float labels = AtlasView.ease(time, 345, 736) * open;
            float marker = AtlasView.ease(time, 325, 489) * open;
            float exit = closing < 0 ? 1 : open;
            // The map stays in world coordinates. Only the leading silk edge moves.
            if (left > 0) g.fill(0, 0, width, height, ((int)(111 * AtlasView.ease(time, 0, 145) * exit) << 24) | 0x10251f);
            if (left >= width) return;
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.enableScissor(left, 0, width, height);
            try {
                if (flight != null && flight.done(now)) flight = null;
                var projection = projection(now);
                var camera = projection.view();
                double altitude = projection.altitude();
                if (follow) distant.anchor(camera);
                try (var table = new AtlasTable(g, projection)) {
                    table.paper(survey.page, background);
                    if (flight == null) {
                        (camera.regional() ? distant : full).draw(table, 1);
                    } else {
                        // The terrain opens outward behind the shrinking local survey.
                        distant.draw(table, AtlasFlight.blend(altitude, 0, .32));
                        full.draw(table, 1 - AtlasFlight.blend(altitude, .13, .66));
                    }
                }
                int haze = (int)(130 * (1 - AtlasView.ease(time, 70, 540)));
                if (haze > 0) g.fill(0, 0, width, height, haze << 24 | 0xfff4da);
                if (altitude > .74) placeNames(g, projection, labels * AtlasFlight.blend(altitude, .74, .97));
                if (marker > .01f) {
                    if (travel != null && travel.target() != null && labels > .9f) drawRoute(g, projection);
                    RenderSystem.enableBlend();
                    RenderSystem.defaultBlendFunc();
                    traveller(g, projection, partial, marker);
                }
                if (labels > 0) {
                    g.pose().pushPose();
                    g.pose().translate(0, 0, 150);
                    RenderSystem.enableBlend();
                    RenderSystem.setShaderColor(1, 1, 1, labels);
                    int compass = Math.clamp(height / 5, 47, 100);
                    int title = Math.clamp(height / 7, 32, 76);
                    Art.COMPASS.draw(g, 0, 0, compass, compass);
                    Art.TITLE.draw(g, width - title - 2, 2, title, 2 * title);

                    RenderSystem.setShaderColor(1, 1, 1, 1);
                    caption(g, camera, labels);
                    if (flight == null && camera.regional() && !pressed && toolAt(mx, my) == 0) {
                        var peak = distant.summit(projection, mx, my);
                        if (peak != null) {
                            String text = "峰顶  Y ≈ " + peak.y() + "   相对高约 " + peak.rise() + " 格";
                            int right = 13 + Math.round(font.width(text) * .75f);
                            g.fill(5, height - 46, right, height - 32, 0xdc173936);
                            Brush.ink(g, font, text, 9, height - 42, SILK, .75f, 0);
                        }
                    }
                    if (labels > .75f) mapControls(g, mx, my, now);
                    if (travel != null && labels > .95f) journeyBar(g, mx, my);
                    g.pose().popPose();
                }
            } finally {
                g.disableScissor();
                RenderSystem.setShaderColor(1, 1, 1, 1);
            }
            if (left > 0) {
                RenderSystem.enableBlend();
                int w = Math.clamp(width / 13, 36, 126);
                RenderSystem.setShaderColor(1, 1, 1, Math.min(1, (1 - open) * 12));
                Art.ROLLER.draw(g, left - w * 59 / 154, 0, w, height);
                RenderSystem.setShaderColor(1, 1, 1, 1);
            }
            RenderSystem.disableBlend();
        }

        private void placeNames(GuiGraphics g, AtlasLens lens, float alpha) {
            if (alpha < .04f) return;
            var view = lens.view();
            var occupied = new java.util.ArrayList<java.awt.Rectangle>();
            for (var mark : distant.marks()) {
                double row = distant.row(view, mark.x(), mark.z(), 0) - AtlasScenery.landmark(mark).top() * view.scale();
                if (!lens.visible(row, 0)) continue;
                int x = (int)Math.round(lens.projectX(view.screenX(mark.x(), mark.z()), row));
                int y = (int)Math.round(lens.projectY(row)) - 12;
                if (mark.name().isBlank()) continue;
                Component name = Brush.subtitle(font.plainSubstrByWidth(mark.name(), 74));
                int r = Math.round(font.width(name) * .46f) + 5;
                if (x < r || x + r >= width || y < 2 || y + 14 >= height
                        || y < 38 && x < toolsX() + LEVEL_WIDTH + 4 + r || y > height - 47 && x < 100 + r
                        || y < height * .30 && x + r > width - 50) continue;
                var box = new java.awt.Rectangle(x - r - 2, y - 2, r * 2 + 4, 17);
                if (occupied.stream().anyMatch(box::intersects)) continue;
                occupied.add(box);
                int ink = (int)(210 * alpha) << 24 | 0x173e3c;
                g.fill(x - r + 1, y, x + r - 1, y + 12, ink);
                g.fill(x - r, y + 1, x - r + 1, y + 11, ink);
                g.fill(x + r - 1, y + 1, x + r, y + 11, ink);
                g.fill(x - 4, y + 11, x + 4, y + 12, (int)(205 * alpha) << 24 | 0xd6ad6c);
                Brush.ink(g, font, name, x, y + 2, (int)(255 * alpha) << 24 | 0xffefca, .87f, 1);
            }
        }

        private static final int LEVEL_WIDTH = 57;

        private int toolsX() { return Math.clamp(height / 5, 47, 100) + 1; }

        private int toolAt(double mx, double my) {
            int base = toolsX();
            if (my < 7 || my >= 24 || mx < base) return 0;
            if (mx < base + LEVEL_WIDTH) return 1;
            return mode == AtlasView.Mode.NEAR && mx >= base + LEVEL_WIDTH + 3 && mx < base + LEVEL_WIDTH + 41 ? 2 : 0;
        }

        private void mapControls(GuiGraphics g, int mx, int my, long now) {
            int hover = toolAt(mx, my), x = toolsX();
            for (int i = 1; i <= (mode == AtlasView.Mode.NEAR ? 2 : 1); i++, x += LEVEL_WIDTH + 3) {
                int w = i == 1 ? LEVEL_WIDTH : 38;
                boolean hot = hover == i;
                String text = i == 1 ? (mode == AtlasView.Mode.NEAR ? "山川形胜" : "楼阁近览") : "换景";
                g.fill(x, 7, x + w, 24, hot ? 0xf3a13726 : 0xeaf7f7ed);
                g.fill(x + 2, 22, x + w - 2, 23, 0xa5b89665);
                if (i == 1) {
                    for (int k = -4; k <= 4; k++)
                        g.fill(x + 9 + k, 12 + Math.abs(k), x + 10 + k, 14 + Math.abs(k), hot ? SILK : INK);
                } else {
                    g.fill(x + 5, 13, x + 12, 18, GOLD);
                    g.fill(x + 7, 11, x + 14, 16, hot ? SILK : INK);
                }
                Brush.ink(g, font, i == 1 ? Brush.title(text) : Component.literal(text), x + (w + 12) / 2, 11, hot ? SILK : INK, .84f, 1);
            }
            if (mode == AtlasView.Mode.NEAR && (hover == 2 || now - changedArt < 1750)) {
                var label = Brush.subtitle(font.plainSubstrByWidth(background.name(), 96));
                int w = Math.max(38, (int)(font.width(label) * .78) + 10);
                int l = toolsX() + LEVEL_WIDTH + 3;
                g.fill(l, 25, l + w, 38, 0xdc1c322e);
                Brush.ink(g, font, label, l + w / 2, 27, SILK, .78f, 1);
            }
        }

        private void caption(GuiGraphics g, AtlasView view, float alpha) {
            var player = minecraft.player;
            if (alpha < .08f) return;
            int y = height - 13, color = (int)(255 * alpha) << 24 | 0x28291d;
            String position = (view.regional() ? "山河  " : "近景  ") + "X " + player.getBlockX() + "   Z " + player.getBlockZ();
            int blocks = view.span() < 140 ? 8 : view.span() < 330 ? 16 : view.span() < 760 ? 32 : view.span() < 1600 ? 64 : 128;
            while (blocks * view.scale() > 55) blocks /= 2;
            int line = Math.max(1, (int)Math.round(blocks * view.scale()));
            int end = 9 + line, pos = 9 + Math.round(font.width(position) * .74f);
            String units = blocks + " 格";
            int right = Math.max(pos, end + 4 + Math.round(font.width(units) * .68f));
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1, 1, 1, alpha);
            Art.WASH.draw(g, -right / 2, y - 23, right * 2, 42);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            Brush.ink(g, font, position, 9, y - 12, color, .74f, 0);
            g.fill(9, y + 2, end, y + 3, color);
            g.fill(9, y, 10, y + 3, color);
            g.fill(end, y, end + 1, y + 3, color);
            Brush.ink(g, font, units, end + 4, y - 2, color, .68f, 0);
        }

        private boolean actionAt(double mx, double my) {
            return mx >= width - 40 && mx < width - 5 && my >= height - 22 && my < height - 5;
        }

        private void traveller(GuiGraphics g, AtlasLens lens, float partial, float reveal) {
            var camera = lens.view();
            var p = minecraft.player;
            double px = p.xo + (p.getX() - p.xo) * partial;
            double pz = p.zo + (p.getZ() - p.zo) * partial;
            // Keep flying and mounted models tethered to the surface directly beneath them.
            double py = travel != null && travel.active() ? p.yo + (p.getY() - p.yo) * partial - 1 : ground(minecraft);
            int floor = (int)Math.floor(py);
            double y = distant.row(camera, px, pz, floor)
                - (camera.lift(floor + 1) - camera.lift(floor)) * (py - floor) * camera.scale();
            if (!lens.visible(y, 40)) return;
            double x = lens.projectX(camera.screenX(px, pz), y);
            double size = lens.avatarScale(y);
            double vertical = lens.pitch() * lens.scaleAt(y);
            y = lens.projectY(y);
            float handoff = AtlasFlight.blend(lens.altitude(), .30, .58);
            if (handoff > 0 && x >= 0 && y >= 0 && x <= width && y <= height)
                arrow(g, x, y, AtlasView.rotation(p.getYRot()), .76f * handoff);
            if (handoff < 1 && x >= -36 && x <= width + 36 && y >= -36 && y <= height + 64) {
                float factor = (float)(size * (1 - handoff));
                g.pose().pushPose();
                g.pose().translate(x, y, 0);
                g.pose().scale(factor, (float)(factor * vertical), 1);
                avatar.draw(g, p, 0, 0, partial, reveal);
                g.pose().popPose();
            }
        }

        private void drawRoute(GuiGraphics g, AtlasLens lens) {
            var camera = lens.view();
            var target = travel.target();
            // Cap route marks independently of journey length and skip off-screen sections.
            var route = travel.route();
            int stride = Math.max(1, Math.max((int)(5 / camera.scale()), (route.size() - travel.next()) / 140));
            int lastU = -1000, lastV = -1000;
            for (int i = travel.next(); i < route.size(); i += stride) {
                var point = route.get(i);
                double row = distant.row(camera, point.x() + .5, point.z() + .5, point.y());
                if (!lens.visible(row, 2)) continue;
                int u = (int)Math.round(lens.projectX(camera.screenX(point.x() + .5, point.z() + .5), row));
                int v = (int)Math.round(lens.projectY(row));
                if (u < 0 || v < 0 || u >= width || v >= height || Math.hypot(u - lastU, v - lastV) < 4) continue;
                if (Math.hypot(u - width * .5, v - height * .5) < 9 && follow) continue;
                g.fill(u - 1, v - 1, u + 2, v + 2, 0xe0fff0b9);
                g.fill(u, v, u + 1, v + 1, point.boat() ? 0xff126772 : 0xffa6321e);
                lastU = u;
                lastV = v;
            }
            double row = distant.row(camera, target.x() + .5, target.z() + .5, target.y());
            if (!lens.visible(row, 16)) return;
            int u = (int)Math.round(lens.projectX(camera.screenX(target.x() + .5, target.z() + .5), row));
            int v = (int)Math.round(lens.projectY(row));
            if (u >= 0 && u < width && v >= 0 && v < height) {
                g.fill(u - 1, v - 13, u + 1, v + 1, INK);
                g.fill(u, v - 14, u + 1, v, GOLD);
                for (int k = 0; k < 6; k++) g.fill(u + 1, v - 13 + k, u + 7 + Math.abs(k - 3), v - 12 + k, 0xffa73722);
                g.fill(u - 2, v - 1, u + 3, v + 1, SILK);
            }
        }

        private void journeyBar(GuiGraphics g, int mx, int my) {
            String status = travel.message();
            long now = Util.getMillis();
            if (!lastMessage.equals(status)) {
                lastMessage = status;
                messageTime = now;
            }
            if (status.isEmpty() && now - opened > 4200) return;
            if (status.isEmpty()) status = "左键选点   拖动移图   滚轮缩放";
            var target = travel.target();
            if (target == null && !lastMessage.isEmpty() && now - messageTime > 2400) return;
            if (target != null) {
                int distance = (int)Math.ceil(target.distance(minecraft.player.getX(), minecraft.player.getZ()));
                status += "  ·  " + distance + " 格";
            }
            boolean action = travel.ready() || travel.active();
            int right = width - (action ? 40 : 5), y = height - 13;
            int w = Math.round(font.width(status) * .77f) + 14;
            g.fill(right - w, y - 9, right, y + 8, 0xd71a332d);
            Brush.ink(g, font, status, right - w / 2, y - 4, SILK, .77f, 1);
            if (action) {
                g.fill(right, y - 9, width - 5, y + 8, actionAt(mx, my) ? 0xffbc502a : 0xf0a13726);
                g.fill(right, y - 9, right + 1, y + 8, GOLD);
                Brush.ink(g, font, travel.active() ? "停止" : "启程", right + 18, y - 4, SILK, .8f, 1);
            }
        }

        @Override public boolean mouseClicked(double mx, double my, int button) {
            if (closing >= 0 || travel == null || minecraft.player == null) return false;
            int tool = toolAt(mx, my);
            if (tool == 1 && button == 0) { switchLevel(); return true; }
            if (tool == 2 && (button == 0 || button == 1)) {
                background.cycle(button == 0 ? 1 : -1);
                changedArt = Util.getMillis();
                return true;
            }
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                travel.cancel("");
                pressed = false;
                return true;
            }
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || flight != null) return false;
            if (actionAt(mx, my) && (travel.active() || travel.ready())) {
                if (travel.active()) travel.cancel("已停止赶路");
                else depart();
                return true;
            }
            pressed = true;
            dragged = false;
            pressedX = mx;
            pressedY = my;
            return true;
        }

        @Override public boolean mouseReleased(double mx, double my, int button) {
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !pressed) return false;
            pressed = false;
            if (!dragged && travel != null && minecraft.player != null && closing < 0
                    && Math.hypot(mx - pressedX, my - pressedY) < 3) {
                var lens = lens();
                double sx = lens.unprojectX(mx, my);
                double sy = distant.groundRow(lens.view(), sx, lens.unprojectY(my));
                travel.select(AtlasPath.pick(lens.view(), survey.terrain, sx, sy));
            }
            return true;
        }

        @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
            if (button != 0 || minecraft.player == null || survey == null) return false;
            if (!pressed || closing >= 0) return false;
            if (!dragged && Math.hypot(mx - pressedX, my - pressedY) < 3) return true;
            dragged = true;
            var lens = lens();
            double units = 1 / lens.view().scale();
            pan((lens.u(mx - dx, my - dy) - lens.u(mx, my)) * units, (lens.v(my - dy) - lens.v(my)) * units);
            return true;
        }

        @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
            if (minecraft.player == null || survey == null) return false;
            if (flight != null || closing >= 0 || vertical == 0) return true;
            long now = Util.getMillis();
            animateZoom(now);
            var lens = lens();
            double target = zoomStart < 0 ? span : zoomGoal;
            double next = lens.view().zoomFrom(target, vertical);
            if (target == next) return true;
            zoomFrom = span;
            zoomGoal = next;
            zoomStart = now;
            zoomU = lens.u(mx, my) / width;
            zoomV = lens.v(my) / width;
            return true;
        }

        private void animateZoom(long now) {
            if (zoomStart < 0) return;
            double t = AtlasFlight.easeOut((now - zoomStart) / 220.0);
            double next = t == 1 ? zoomGoal : zoomFrom * Math.pow(zoomGoal / zoomFrom, t);
            if (mode == AtlasView.Mode.NEAR && next > span && next > full.zoomLimit()) {
                next = Math.max(span, full.zoomLimit());
                // Resume easing from the visible position when the texture arrives.
                zoomFrom = next;
                zoomStart = now;
                t = 0;
            }
            double delta = span - next;
            span = next;
            if (delta != 0 && (!follow || zoomU != 0 || zoomV != 0)) pan(zoomU * delta, zoomV * delta);
            if (t == 1) zoomStart = -1;
        }

        @Override public boolean keyPressed(int key, int scan, int mods) {
            if (InkClient.MAP.matches(key, scan)) { onClose(); return true; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { depart(); return true; }
            if (travel != null && travel.active() && (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_W
                    || key == GLFW.GLFW_KEY_A || key == GLFW.GLFW_KEY_S || key == GLFW.GLFW_KEY_D)) {
                travel.cancel("已停止赶路");
                return true;
            }
            if (key == GLFW.GLFW_KEY_SPACE) { center(); return true; }
            return super.keyPressed(key, scan, mods);
        }

        @Override public boolean isPauseScreen() { return false; }
    }
}
