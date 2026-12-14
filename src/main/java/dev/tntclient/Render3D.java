package dev.tntclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/**
 * See-through line / box renderer plus world->screen projection for HUD labels.
 *
 * 1.21.5+ removed RenderSystem.setShader / BufferRenderer / the model-view stack, so the old
 * hand-rolled batch renderer is gone. Primitives are now queued by modules during
 * WorldRenderEvents.BEFORE_DEBUG_RENDER and submitted as vanilla "gizmos" with ignoreOcclusion()
 * (drawn through walls, same path as the F3 debug overlays).
 */
public final class Render3D {
    private record Seg(Vec3d a, Vec3d b, int c) {}
    private record Fill(Box b, int c) {}

    private static final Matrix4f viewProj = new Matrix4f();
    private static Vec3d cam = Vec3d.ZERO;

    private final List<Seg> lines = new ArrayList<>();
    private final List<Fill> fills = new ArrayList<>();

    private Render3D() {}

    /** Called once per frame from WorldRenderEvents.END_EXTRACTION (view = camera rotation, camera-relative). */
    public static void capture(Matrix4fc view, Matrix4fc proj, Vec3d camera) {
        viewProj.set(proj).mul(view);
        cam = camera;
    }

    public static Render3D begin() { return new Render3D(); }

    public void line(Vec3d a, Vec3d b, int c) { lines.add(new Seg(a, b, c)); }

    public void box(Box b, int c) {
        double x1 = b.minX, y1 = b.minY, z1 = b.minZ, x2 = b.maxX, y2 = b.maxY, z2 = b.maxZ;
        Vec3d[] p = {new Vec3d(x1, y1, z1), new Vec3d(x2, y1, z1), new Vec3d(x2, y1, z2), new Vec3d(x1, y1, z2),
                new Vec3d(x1, y2, z1), new Vec3d(x2, y2, z1), new Vec3d(x2, y2, z2), new Vec3d(x1, y2, z2)};
        for (int i = 0; i < 4; i++) {
            line(p[i], p[(i + 1) % 4], c);
            line(p[i + 4], p[(i + 1) % 4 + 4], c);
            line(p[i], p[i + 4], c);
        }
    }

    public void fill(Box b, int c) { fills.add(new Fill(b, c)); }

    public void circle(Vec3d ctr, double r, int c) {
        int seg = 56;
        Vec3d prev = null;
        for (int i = 0; i <= seg; i++) {
            double a = i * Math.PI * 2 / seg;
            Vec3d p = new Vec3d(ctr.x + Math.cos(a) * r, ctr.y, ctr.z + Math.sin(a) * r);
            if (prev != null) line(prev, p, c);
            prev = p;
        }
    }

    public void poly(List<Vec3d> pts, int c) {
        for (int i = 0; i + 1 < pts.size(); i++) line(pts.get(i), pts.get(i + 1), c);
    }

    public void arrow(Vec3d a, Vec3d b, int c) {
        line(a, b, c);
        Vec3d d = b.subtract(a);
        double len = d.length();
        if (len < 1e-4) return;
        d = d.multiply(1 / len);
        Vec3d side = d.crossProduct(new Vec3d(0, 1, 0));
        if (side.lengthSquared() < 1e-4) side = new Vec3d(1, 0, 0);
        side = side.normalize().multiply(0.18);
        Vec3d up = d.crossProduct(side).normalize().multiply(0.18);
        Vec3d back = b.subtract(d.multiply(0.4));
        line(b, back.add(side), c); line(b, back.subtract(side), c);
        line(b, back.add(up), c); line(b, back.subtract(up), c);
    }

    /** Submit everything queued this frame. Must run inside the per-frame gizmo scope (BEFORE_DEBUG_RENDER). */
    public void flush(WorldRenderer wr) {
        if (lines.isEmpty() && fills.isEmpty()) return;
        try (var scope = wr.startDrawingGizmos()) {
            for (Fill f : fills) GizmoDrawing.box(f.b(), DrawStyle.filled(f.c())).ignoreOcclusion();
            for (Seg s : lines) GizmoDrawing.line(s.a(), s.b(), s.c(), 2f).ignoreOcclusion();
        }
    }

    // ---- HUD-side projection -------------------------------------------------

    /** World -> scaled GUI coordinates, or null when behind the camera. */
    public static double[] project(Vec3d p) {
        Vector4f v = new Vector4f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z), 1f);
        viewProj.transform(v);
        if (v.w <= 0.05f) return null;
        MinecraftClient mc = MinecraftClient.getInstance();
        double sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        return new double[]{(v.x / v.w * 0.5 + 0.5) * sw, (0.5 - v.y / v.w * 0.5) * sh};
    }

    public static void label(DrawContext c, Vec3d p, String s, int col) {
        double[] xy = project(p);
        if (xy == null) return;
        int w = Theme.w(s);
        int x = (int) xy[0] - w / 2, y = (int) xy[1] - 4;
        c.fill(x - 2, y - 2, x + w + 2, y + 10, 0x90000000);
        Theme.text(c, s, x, y, col);
    }
}
