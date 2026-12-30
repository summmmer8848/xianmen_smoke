package cn.xianmen.core;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.minecraft.Util;
import java.io.IOException;
import org.joml.Matrix4f;

/** One camera for the painting, architecture and landscape. The paper continues
 * beyond the ink, while the survey bounds limit travel independently of the art. */
final class AtlasTable implements AutoCloseable {
    private static ShaderInstance veil;

    static void register(RegisterShadersEvent event) {
        veil = null;
        try {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("xianmen", "atlas_veil");
            event.registerShader(new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.POSITION_TEX_COLOR),
                loaded -> veil = loaded);
        } catch (IOException | RuntimeException ex) {
            org.slf4j.LoggerFactory.getLogger("xianmen/atlas").warn("Using static atlas edges", ex);
        }
    }

    private static final int PAPER = 0xfff8f6eb;
    private static final double[] IMAGE = {0, .028, .058, .095, .905, .942, .972, 1};
    private static final double[] SOLID = {0, 1};
    private final AtlasLens lens;
    private final Matrix4f matrix;
    private final Matrix4f original;
    private final VertexSorting sorting;
    private final double scale, far, near;
    private final float cx, cy;

    AtlasTable(GuiGraphics g, AtlasLens lens) {
        this.lens = lens;
        var view = lens.view();
        matrix = g.pose().last().pose();
        scale = view.scale();
        far = lens.v(-1);
        near = lens.v(view.height() + 1);
        cx = view.width() * .5f;
        cy = view.height() * .5f;
        g.fill(0, 0, view.width(), view.height(), PAPER);
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        original = RenderSystem.getProjectionMatrix();
        sorting = RenderSystem.getVertexSorting();
        // The perspective divide w' = 1 - depth * (y - cy) also interpolates
        // texture coordinates across the triangles without strip distortion.
        float ox = original.m00() * cx + original.m30(), oy = original.m11() * cy + original.m31();
        var projection = new Matrix4f().translation(ox, oy, 0)
            .mul(new Matrix4f().m13((float)(-lens.depth() / original.m11())))
            .translate(-ox, -oy, 0).mul(original);
        RenderSystem.setProjectionMatrix(projection, sorting);
    }

    @Override public void close() {
        RenderSystem.setProjectionMatrix(original, sorting);
    }

    void paper(AtlasPage page, AtlasBackground background) {
        var camera = lens.view();
        double u = ((page.left() + page.right()) * .5 - AtlasView.right(camera.x(), camera.z())) * scale;
        double v = ((page.top() + page.bottom()) * .5 - AtlasView.down(camera.x(), camera.z())) * scale;
        // Image pixels are square on the ground before applying the same pitch as a block.
        double w = page.artWidth(background.aspect()) * scale * .5;
        double h = w * AtlasView.PITCH / background.aspect();
        if (veil != null) veil.safeGetUniform("AtlasWind").set(0f, 0f, 0f, 0f);
        plane(background.texture(), u, v, w, h, 1, IMAGE);
    }

    void relief(ResourceLocation texture, AtlasView raster, float opacity, double datum) {
        var camera = lens.view();
        double u = AtlasView.right(raster.x() - camera.x(), raster.z() - camera.z()) * scale;
        double v = (AtlasView.down(raster.x() - camera.x(), raster.z() - camera.z())
            + raster.lift(camera.baseY()) + datum) * scale;
        double w = raster.span() * scale * .5;
        if (veil != null && raster.regional()) {
            veil.safeGetUniform("AtlasPlane").set((float)raster.span(),
                (float)(raster.span() * raster.height() / raster.width()),
                (float)AtlasView.right(raster.x(), raster.z()), (float)AtlasView.down(raster.x(), raster.z()));
            veil.safeGetUniform("AtlasWind").set(-3f, 0f, 0f, 0f);
        } else if (veil != null) {
            float unit = (float)Math.clamp(21 / scale, 4.5, 9.5);
            float time = (Util.getMillis() % 628319L) * .001f;
            float dx = (float)(u / scale), dz = (float)(v / scale);
            veil.safeGetUniform("AtlasPlane").set((float)raster.span(),
                (float)(raster.span() * raster.height() / raster.width()),
                (float)AtlasView.right(raster.x(), raster.z()), (float)AtlasView.down(raster.x(), raster.z()));
            veil.safeGetUniform("AtlasWind").set(unit, time, .022f * dx, .022f * dz);
        }
        plane(texture, u, v, w, w * raster.height() / raster.width(), opacity, SOLID);
    }

    private static final ResourceLocation SCENERY = ResourceLocation.fromNamespaceAndPath(
        "xianmen", "textures/gui/atlas/qinglu.png");
    private static final ResourceLocation CITY = ResourceLocation.fromNamespaceAndPath(
        "xianmen", "textures/gui/atlas/walled_city.png");

    // Keep the painter's order across texture changes. All quads share the ground lens.
    void scenery(java.util.List<AtlasScenery.Stroke> strokes, AtlasSheet ground) {
        float opacity = AtlasFlight.blend(lens.altitude(), .50, .85);
        if (opacity <= 0) return;
        var view = lens.view();
        BufferBuilder buf = null;
        ResourceLocation active = null;
        for (var s : strokes) {
            double u = view.screenX(s.x(), s.z()) - cx, w = s.width() * scale;
            double top = ground.row(view, s.x(), s.z(), 0) - cy - s.top() * scale;
            double h = s.height() * scale;
            if (top >= near || top + h <= far || Math.abs(u) > cx * 1.3 + .5 * w) continue;
            var art = s.motif();
            ResourceLocation texture = art == AtlasScenery.Motif.CITY ? CITY : SCENERY;
            if (texture != active) {
                if (buf != null) BufferUploader.drawWithShader(buf.buildOrThrow());
                active = texture;
                if (veil != null) {
                    veil.safeGetUniform("AtlasWind").set(texture == CITY ? -2f : -1f, 0f, 0f, 0f);
                    RenderSystem.setShader(() -> veil);
                } else RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0, texture);
                buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            }
            double y0 = Math.max(far, top), y1 = Math.min(near, top + h);
            double t0 = art.top + (art.bottom - art.top) * ((y0 - top) / h);
            double t1 = art.top + (art.bottom - art.top) * ((y1 - top) / h);
            vertex(buf, u - .5 * w, y0, art.left, t0, opacity, false);
            vertex(buf, u - .5 * w, y1, art.left, t1, opacity, false);
            vertex(buf, u + .5 * w, y1, art.right, t1, opacity, false);
            vertex(buf, u + .5 * w, y0, art.right, t0, opacity, false);
        }
        if (buf != null) BufferUploader.drawWithShader(buf.buildOrThrow());
        if (veil != null) veil.safeGetUniform("AtlasWind").set(0f, 0f, 0f, 0f);
    }

    private void plane(ResourceLocation texture, double u, double v, double w, double h, float opacity, double[] cuts) {
        if (opacity <= 0 || v + h <= far || v - h >= near) return;
        if (veil != null) RenderSystem.setShader(() -> veil);
        else RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, texture);
        var buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int j = 1; j < cuts.length; j++) {
            double y0 = Math.max(far, v + (2 * cuts[j - 1] - 1) * h);
            double y1 = Math.min(near, v + (2 * cuts[j] - 1) * h);
            if (y0 >= y1) continue;
            double t0 = .5 + (y0 - v) / (2 * h), t1 = .5 + (y1 - v) / (2 * h);
            for (int i = 1; i < cuts.length; i++) {
                double s0 = cuts[i - 1], s1 = cuts[i];
                double x0 = u + (2 * s0 - 1) * w, x1 = u + (2 * s1 - 1) * w;
                boolean ink = cuts == IMAGE;
                vertex(buf, x0, y0, s0, t0, opacity, ink);
                vertex(buf, x0, y1, s0, t1, opacity, ink);
                vertex(buf, x1, y1, s1, t1, opacity, ink);
                vertex(buf, x1, y0, s1, t0, opacity, ink);
            }
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
    }

    private void vertex(BufferBuilder buf, double x, double y, double u, double v, float opacity, boolean ink) {
        if (ink) opacity *= edge(u) * edge(v);
        int color = Math.clamp(Math.round(opacity * 255), 0, 255) << 24 | 0xffffff;
        buf.addVertex(matrix, (float)(cx + x), (float)(cy + y * lens.pitch()), 0)
            .setUv((float)u, (float)v).setColor(color);
    }

    private static double edge(double t) {
        double a = Math.clamp(Math.min(t, 1 - t) / .095, 0, 1);
        return a * a * (3 - 2 * a);
    }
}
