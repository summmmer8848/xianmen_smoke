package cn.xianmen.core;

import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** One completed GPU texture and at most one in-flight raster per view. */
final class AtlasSheet {
    private static final double NEAR_OVERSCAN = 1.65;
    private static final ExecutorService PAINT = Executors.newSingleThreadExecutor(
        Thread.ofPlatform().daemon().name("xianmen-atlas-paint").factory());
    private static final ExecutorService REGION = Executors.newSingleThreadExecutor(
        Thread.ofPlatform().daemon().name("xianmen-atlas-regional").factory());
    private record Frame(AtlasView view, long revision, NativeImage image, List<AtlasLandscape.Mark> marks,
                         List<AtlasScenery.Stroke> scenery, AtlasMassif massif, boolean mapped) {}
    private List<AtlasLandscape.Mark> marks = List.of();
    private List<AtlasScenery.Stroke> scenery = List.of();
    private boolean mapped;
    private AtlasMassif massif;
    private double datum;

    private DynamicTexture sheet;
    private ResourceLocation texture;
    private CompletableFuture<Frame> pending;
    private AtlasView ready;
    private long revision = -1;
    private int elapsed;

    void clear() {
        if (pending != null) pending.thenAccept(frame -> frame.image.close());
        if (texture != null) Minecraft.getInstance().getTextureManager().release(texture);
        scenery = List.of();
        marks = List.of();
        mapped = false;
        massif = null;
        datum = 0;
        pending = null;
        texture = null;
        sheet = null;
        ready = null;
        revision = -1;
    }

    void tick(AtlasTerrain terrain, AtlasView camera, boolean large) {
        elapsed++;
        if (pending != null) {
            if (!pending.isDone()) return;
            Frame frame;
            try {
                frame = pending.join();
            } catch (java.util.concurrent.CompletionException failure) {
                pending = null;
                org.slf4j.LoggerFactory.getLogger("xianmen/atlas").warn("Atlas render failed", failure);
                return;
            }
            pending = null;
            if (ready == null || frame.view.width() != ready.width() || frame.view.height() != ready.height()) {
                clear();
                sheet = new DynamicTexture(frame.image);
                texture = Minecraft.getInstance().getTextureManager().register("xianmen_atlas", sheet);
            } else {
                sheet.setPixels(frame.image);
                sheet.upload();
            }
            sheet.setFilter(true, false);
            ready = frame.view;
            revision = frame.revision;
            marks = frame.marks;
            scenery = frame.scenery;
            mapped = frame.mapped;
            massif = frame.massif;
        }
        // Overscan allows continuous sub-block movement using just a texture transform.
        boolean regional = camera.regional();
        // A wide, world-anchored raster makes zoom and pan instant. Rebuild only when
        // enough of its safe border is used, or a fresh survey changes the data.
        int w = regional ? 2688 : large ? 2048 : 352;
        int h = regional ? Math.clamp((int)Math.ceil(w * (double)camera.height() / camera.width()), 1664, 2688)
            : large ? Math.clamp((int)Math.round(w * (double)camera.height() / camera.width()), 384, 2048) : w;
        double span = regional ? 6400 : camera.span() * (large ? NEAR_OVERSCAN : AtlasView.MINI_OVERSCAN);
        if (ready != null) {
            boolean moved = regional ? !covers(camera) : Math.hypot(ready.x() - camera.x(), ready.z() - camera.z()) > span * .04;
            boolean changed = ready.mode() != camera.mode() || ready.span() != span || ready.height() != h
                || (regional ? !mapped && !terrain.charts().isEmpty() : ready.baseY() != camera.baseY());
            if (!changed && !moved && (revision == terrain.revision() || elapsed < (regional ? 48 : 5))) return;
            if (!changed && elapsed < 2) return;
        }
        var view = new AtlasView(large ? camera.x() : Math.floor(camera.x()),
            large ? camera.z() : Math.floor(camera.z()), camera.baseY(), span, w, h, camera.mode());
        long version = terrain.revision();
        var tiles = terrain.snapshot();
        var charts = terrain.charts();
        var details = large && !camera.regional() ? terrain.details() : java.util.Map.<Long, byte[][]>of();
        var halls = camera.regional() ? InkClient.halls() : java.util.List.<AtlasLandscape.Hall>of();
        elapsed = 0;
        pending = CompletableFuture.supplyAsync(() -> {
            List<AtlasLandscape.Mark> signs = regional ? new ArrayList<>() : List.of();
            var landscape = regional ? new AtlasLandscape(view, signs) : null;
            int[] argb = regional ? landscape.paint(tiles, halls, charts)
                : new AtlasPainter(view).paint(tiles, details);
            var image = new NativeImage(w, h, false);
            for (int y = 0, i = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int rgb = argb[i++];
                    // The overscan border can enter the frame briefly on ascent or fast pans.
                    if (large && !regional && rgb != 0) {
                        int dx = Math.min(x, w - 1 - x), dy = Math.min(y, h - 1 - y);
                        if (dx < w / 24 || dy < h / 24) {
                            float a = Math.min(dx * 24f / w, dy * 24f / h);
                            int alpha = Math.round((rgb >>> 24) * a * a * (3 - 2 * a));
                            rgb = (rgb & 0xffffff) | (alpha << 24);
                        }
                    }
                    image.setPixelRGBA(x, y, (rgb & 0xff000000) | (rgb & 255) << 16 | (rgb & 0xff00) | (rgb >>> 16 & 255));
                }
            }
            return new Frame(view, version, image, signs, regional ? landscape.scenery() : List.of(),
                regional ? landscape.massif() : null, !charts.isEmpty());
        }, regional ? REGION : PAINT);
    }

    private boolean covers(AtlasView target) {
        double dx = target.x() - ready.x(), dz = target.z() - ready.z();
        double u = Math.abs(AtlasView.right(dx, dz));
        double v = Math.abs(AtlasView.down(dx, dz));
        double room = ready.height() / (2 * ready.scale()) - target.span() * .54 * target.height() / target.width();
        return u + target.span() * .605 < ready.span() / 2 && v < Math.max(12, room);
    }

    // Limit one burst of zoom-out to the current overscan while the wider
    // sheet is being painted. This keeps the raster boundary off the screen.
    double zoomLimit() {
        return ready == null ? Double.POSITIVE_INFINITY : ready.span() / NEAR_OVERSCAN * 1.09;
    }

    boolean aligned(AtlasView target) {
        if (target.regional()) return ready != null && mapped && covers(target);
        return ready != null && ready.mode() == target.mode() && ready.span() == target.span() * NEAR_OVERSCAN
            && Math.hypot(ready.x() - target.x(), ready.z() - target.z()) < target.span() * .08;
    }

    void draw(AtlasTable table, float opacity) {
        if (ready == null || opacity <= 0) return;
        table.relief(texture, ready, opacity, datum);
        if (!scenery.isEmpty()) table.scenery(scenery, this);
    }

    // Freeze the datum during manual pans so dragging across a cliff cannot
    // change the pan rate. Following the player restores the exact centre.
    void anchor(AtlasView view) {
        datum = massif == null ? 0 : massif.at(view.x(), view.z());
    }

    double row(AtlasView view, double x, double z, int y) {
        if (!view.regional() || massif == null) return view.screenY(x, z, y);
        return view.screenY(x, z, 0) + (datum - massif.at(x, z)) * view.scale();
    }

    double groundRow(AtlasView view, double sx, double sy) {
        if (!view.regional() || massif == null) return sy;
        double u = (sx - view.width() * .5) / view.scale();
        double v = (sy - view.height() * .5) / view.scale() - datum;
        return view.height() * .5 + massif.intersect(view, u, v) * view.scale();
    }

    AtlasMassif.Peak summit(AtlasLens lens, int mx, int my) {
        if (massif == null) return null;
        AtlasMassif.Peak best = null;
        var view = lens.view();
        double nearest = 12;
        for (var peak : massif.peaks) {
            double y = row(view, peak.x(), peak.z(), 0);
            if (!lens.visible(y, 0)) continue;
            double x = view.screenX(peak.x(), peak.z());
            double distance = Math.hypot(lens.projectX(x, y) - mx, lens.projectY(y) - my);
            if (distance < nearest && Math.abs(groundRow(view, x, y) - view.screenY(peak.x(), peak.z(), 0))
                    < 4 * view.scale()) {
                best = peak;
                nearest = distance;
            }
        }
        return best;
    }

    List<AtlasLandscape.Mark> marks() { return marks; }

    void hud(GuiGraphics g, int l, int t, AtlasView camera, float yaw) {
        g.enableScissor(l, t, l + camera.width(), t + camera.height());
        RenderSystem.enableBlend();
        InkMap.Art.MIST.draw(g, l, t, camera.width(), camera.height());
        float cx = l + camera.width() * .5f, cy = t + camera.height() * .5f;
        if (ready != null) {
            double ratio = camera.scale() / ready.scale();
            g.pose().pushPose();
            g.pose().translate(cx, cy, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees(AtlasView.miniTurn(yaw)));
            g.pose().translate(-cx, -cy, 0);
            g.pose().translate(l + camera.screenX(ready.x(), ready.z()) - ready.width() * .5 * ratio,
                t + camera.screenY(ready.x(), ready.z(), 0) - ready.height() * .5 * ratio, 0);
            g.pose().scale((float)ratio, (float)ratio, 1);
            g.blit(texture, 0, 0, 0f, 0f, ready.width(), ready.height(), ready.width(), ready.height());
            g.pose().popPose();
        }
        InkMap.Art.WEAVE.draw(g, l, t, camera.width(), camera.height());
        InkMap.arrow(g, cx, cy, 0, .54f);
        g.disableScissor();
    }
}
