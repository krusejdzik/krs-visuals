package pl.krs.visuals.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import pl.krs.visuals.mixin.RenderLayerInvoker;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.attribute.EnvironmentAttributeInterpolator;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * World-space drawing for visual modules. Use only inside Module.onWorldRender(ctx).
 * All positions are WORLD coordinates; the camera offset is subtracted here.
 *
 * Layers:
 *  - GLOW: additive blend, best for trails, circles, hats (looks like neon).
 *  - QUADS: normal translucent quads.
 *  - LINES: thin lines.
 */
public final class Render3D {
    /** Additive colour without depth writes, so overlapping glow layers blend instead of z-fighting. */
    public static final RenderLayer GLOW = RenderLayerInvoker.krs$of("krs_glow", RenderSetup.builder(
            RenderPipeline.builder(RenderPipelinesAccessor.krs$positionColor())
                    .withLocation(Identifier.of("krsvisuals", "pipeline/glow"))
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .build()).expectedBufferSize(1 << 18).build());
    /** Translucent tint copy of the glow, drawn first so daylight does not wash the additive layer out to white. */
    public static final RenderLayer GLOW_TINT = RenderLayerInvoker.krs$of("krs_glow_tint", RenderSetup.builder(
            RenderPipeline.builder(RenderPipelinesAccessor.krs$positionColor())
                    .withLocation(Identifier.of("krsvisuals", "pipeline/glow_tint"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .build()).expectedBufferSize(1 << 18).build());
    /** The additive layer for closed shapes sent with one side only. */
    public static final RenderLayer GLOW_FRONT = RenderLayerInvoker.krs$of("krs_glow_front", RenderSetup.builder(
            RenderPipeline.builder(RenderPipelinesAccessor.krs$positionColor())
                    .withLocation(Identifier.of("krsvisuals", "pipeline/glow_front"))
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthWrite(false)
                    .withCull(true)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .build()).expectedBufferSize(1 << 16).build());
    /** The shine of enchanted things for shapes of light: the game's own lies only on what has left its depth, and light leaves none. */
    public static final RenderLayer GLINT_LIGHT = RenderLayerInvoker.krs$of("krs_glint_light", RenderSetup.builder(
            RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms(), RenderPipelinesAccessor.krs$fog(), RenderPipelinesAccessor.krs$globals())
                    .withLocation(Identifier.of("krsvisuals", "pipeline/glint_light"))
                    .withVertexShader("core/glint").withFragmentShader("core/glint").withSampler("Sampler0")
                    .withBlend(BlendFunction.GLINT)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE, VertexFormat.DrawMode.QUADS)
                    .build()).texture("Sampler0", net.minecraft.client.render.item.ItemRenderer.ITEM_ENCHANTMENT_GLINT)
            .textureTransform(net.minecraft.client.render.TextureTransform.ENTITY_GLINT_TEXTURING).build());
    public static final RenderLayer QUADS = RenderLayers.debugQuads();
    public static final RenderLayer LINES = RenderLayers.lines();

    private Render3D() {}

    private static VertexConsumerProvider.Immediate buffers;

    /** Own buffers: both glow layers stay open side by side, so a frame needs one draw per layer, tint first. */
    public static VertexConsumerProvider.Immediate buffers() {
        if (buffers == null) {
            var fixed = new java.util.LinkedHashMap<RenderLayer, net.minecraft.client.util.BufferAllocator>();
            fixed.put(GLOW_TINT, new net.minecraft.client.util.BufferAllocator(1 << 18));
            fixed.put(GLOW, new net.minecraft.client.util.BufferAllocator(1 << 18));
            buffers = VertexConsumerProvider.immediate(fixed, new net.minecraft.client.util.BufferAllocator(1 << 16));
        }
        return buffers;
    }

    public static final class Ctx {
        public final MatrixStack matrices;
        public final VertexConsumerProvider consumers;
        public final float tickDelta;
        public final Vec3d camera;
        /** 1 at full daylight, 0 at night or in dimensions without sky light. */
        public final float daylight;
        public final Vector3f camRight;
        public final Vector3f camUp;

        public Ctx(MatrixStack matrices, VertexConsumerProvider consumers, float tickDelta, Vec3d camera) {
            this.matrices = matrices;
            this.consumers = consumers;
            this.tickDelta = tickDelta;
            this.camera = camera;

            float d = 0f;
            Vector3f right = new Vector3f(1, 0, 0);
            Vector3f up = new Vector3f(0, 1, 0);
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.world != null && mc.gameRenderer != null) {
                Camera cam = mc.gameRenderer.getCamera();
                if (cam != null) {
                    right = new Vector3f(1, 0, 0).rotate(cam.getRotation());
                    up = new Vector3f(0, 1, 0).rotate(cam.getRotation());
                    if (mc.world.getDimension().hasSkyLight()) {
                        EnvironmentAttributeInterpolator interp = cam.getEnvironmentAttributeInterpolator();
                        if (interp != null) {
                            Float f = interp.get(EnvironmentAttributes.SKY_LIGHT_FACTOR_VISUAL, tickDelta);
                            if (f != null) d = f;
                        }
                    }
                }
            }
            this.daylight = Math.max(0f, Math.min(1f, d));
            this.camRight = right;
            this.camUp = up;
        }

        /** A view of its own, away from the world and its daylight. */
        public Ctx(MatrixStack matrices, VertexConsumerProvider consumers, float tickDelta, Vec3d camera, org.joml.Quaternionf turned) {
            this.matrices = matrices; this.consumers = consumers; this.tickDelta = tickDelta; this.camera = camera; this.daylight = 0;
            camRight = new Vector3f(1, 0, 0).rotate(turned);
            camUp = new Vector3f(0, 1, 0).rotate(turned);
        }

        private Ctx(Ctx of, VertexConsumerProvider consumers) {
            matrices = of.matrices; tickDelta = of.tickDelta; camera = of.camera; daylight = of.daylight; camRight = of.camRight; camUp = of.camUp;
            this.consumers = consumers;
        }

        /** The same view, drawn somewhere else. */
        public Ctx into(VertexConsumerProvider other) { return new Ctx(this, other); }

        public VertexConsumer buffer(RenderLayer layer) { return consumers.getBuffer(layer); }
        public Matrix4f matrix() { return matrices.peek().getPositionMatrix(); }

        /** Emit one vertex at a world position. */
        public void vertex(VertexConsumer vc, double x, double y, double z, int argb) {
            Vtx.put(vc, matrix(), (float) (x - camera.x), (float) (y - camera.y), (float) (z - camera.z), argb);
        }
    }

    /** Filled quad from four world points (both sides are visible on the debug/lightning layers). */
    public static void quad(Ctx c, RenderLayer layer, Vec3d a, Vec3d b, Vec3d d, Vec3d e, int ca, int cb, int cd, int ce) {
        if (layer == GLOW) {
            float day = c.daylight;
            if (day > 0f) quadLayer(c, GLOW_TINT, 0.75f * day, a, b, d, e, ca, cb, cd, ce);
            quadLayer(c, GLOW, 1f - 0.6f * day, a, b, d, e, ca, cb, cd, ce);
        } else {
            quadLayer(c, layer, 1f, a, b, d, e, ca, cb, cd, ce);
        }
    }

    private static void quadLayer(Ctx c, RenderLayer layer, float mul, Vec3d a, Vec3d b, Vec3d d, Vec3d e,
                                  int ca, int cb, int cd, int ce) {
        VertexConsumer vc = c.buffer(layer);
        int c0 = fade(ca, mul), c1 = fade(cb, mul), c2 = fade(cd, mul), c3 = fade(ce, mul);
        c.vertex(vc, a.x, a.y, a.z, c0);
        c.vertex(vc, b.x, b.y, b.z, c1);
        c.vertex(vc, d.x, d.y, d.z, c2);
        c.vertex(vc, e.x, e.y, e.z, c3);
        if (both(layer)) return; // these show both sides
        c.vertex(vc, e.x, e.y, e.z, c3);
        c.vertex(vc, d.x, d.y, d.z, c2);
        c.vertex(vc, b.x, b.y, b.z, c1);
        c.vertex(vc, a.x, a.y, a.z, c0);
    }

    /** The glow layers draw a face from both sides, so it is sent once. */
    private static boolean both(RenderLayer layer) { return layer == GLOW || layer == GLOW_TINT; }

    private static int fade(int argb, float mul) {
        return pl.krs.visuals.util.ColorUtil.withAlpha(argb, Math.round((argb >>> 24) * Math.max(0f, Math.min(1f, mul))));
    }

    /** Flat band whose alpha fades between the inner and the outer edge. colorFn takes 0..1000 around the circle. */
    public static void band(Ctx c, double cx, double y, double cz, double r0, double r1, float a0, float a1,
                            int segments, java.util.function.IntUnaryOperator colorFn) {
        if (r1 <= 0 || r1 <= r0) return;
        r0 = Math.max(0, r0);
        float d = c.daylight;
        if (d > 0f) bandLayer(c, GLOW_TINT, 0.75f * d, cx, y, cz, r0, r1, a0, a1, segments, colorFn);
        bandLayer(c, GLOW, 1f - 0.6f * d, cx, y, cz, r0, r1, a0, a1, segments, colorFn);
    }

    private static void bandLayer(Ctx c, RenderLayer layer, float mul, double cx, double y, double cz, double r0, double r1,
                                  float a0, float a1, int segments, java.util.function.IntUnaryOperator colorFn) {
        VertexConsumer vc = c.buffer(layer);
        float fa0 = a0 * mul, fa1 = a1 * mul;
        double pc = 1, ps = 0;
        int prev = colorFn.applyAsInt(0);
        for (int i = 1; i <= segments; i++) {
            double a = Math.PI * 2 * i / segments, co = Math.cos(a), si = Math.sin(a);
            int cur = colorFn.applyAsInt(i * 1000 / segments);
            int pi = fade(prev, fa0), po = fade(prev, fa1), ci = fade(cur, fa0), co2 = fade(cur, fa1);
            c.vertex(vc, cx + pc * r0, y, cz + ps * r0, pi); c.vertex(vc, cx + pc * r1, y, cz + ps * r1, po);
            c.vertex(vc, cx + co * r1, y, cz + si * r1, co2); c.vertex(vc, cx + co * r0, y, cz + si * r0, ci);
            pc = co; ps = si; prev = cur;
        }
    }

    /** Neon ring: thin bright core at radius r with a soft halo of width glow on both sides. */
    public static void glowRing(Ctx c, double cx, double y, double cz, double r, double core, double glow,
                                int segments, java.util.function.IntUnaryOperator colorFn) {
        band(c, cx, y, cz, r - core - glow, r - core, 0f, 0.45f, segments, colorFn);
        band(c, cx, y, cz, r - core, r + core, 1f, 1f, segments, colorFn);
        band(c, cx, y, cz, r + core, r + core + glow, 0.45f, 0f, segments, colorFn);
    }

    /** Vertical cylinder wall with a colour per segment; alpha fades from a0 (y0) to a1 (y1). */
    public static void glowWall(Ctx c, double cx, double y0, double y1, double cz, double r, float a0, float a1,
                                int segments, java.util.function.IntUnaryOperator colorFn) {
        float d = c.daylight;
        if (d > 0f) glowWallLayer(c, GLOW_TINT, 0.75f * d, cx, y0, y1, cz, r, a0, a1, segments, colorFn);
        glowWallLayer(c, GLOW, 1f - 0.6f * d, cx, y0, y1, cz, r, a0, a1, segments, colorFn);
    }

    private static void glowWallLayer(Ctx c, RenderLayer layer, float mul, double cx, double y0, double y1, double cz, double r,
                                      float a0, float a1, int segments, java.util.function.IntUnaryOperator colorFn) {
        for (int i = 0; i < segments; i++) {
            double p = Math.PI * 2 * i / segments, q = Math.PI * 2 * (i + 1) / segments;
            int k0 = colorFn.applyAsInt(i * 1000 / segments), k1 = colorFn.applyAsInt((i + 1) * 1000 / segments);
            double x0 = cx + Math.cos(p) * r, z0 = cz + Math.sin(p) * r, x1 = cx + Math.cos(q) * r, z1 = cz + Math.sin(q) * r;
            wallQuadLayer(c, layer, mul, x0, y0, y1, z0, x1, y0, y1, z1,
                    fade(k0, a0), fade(k0, a1), fade(k1, a0), fade(k1, a1));
        }
    }

    /** Double-sided upright quad between two vertical edges. */
    public static void wallQuad(Ctx c, double x0, double b0, double t0, double z0, double x1, double b1, double t1, double z1,
                                int cb0, int ct0, int cb1, int ct1) {
        float d = c.daylight;
        if (d > 0f) wallQuadLayer(c, GLOW_TINT, 0.75f * d, x0, b0, t0, z0, x1, b1, t1, z1, cb0, ct0, cb1, ct1);
        wallQuadLayer(c, GLOW, 1f - 0.6f * d, x0, b0, t0, z0, x1, b1, t1, z1, cb0, ct0, cb1, ct1);
    }

    private static void wallQuadLayer(Ctx c, RenderLayer layer, float mul, double x0, double b0, double t0, double z0,
                                      double x1, double b1, double t1, double z1, int cb0, int ct0, int cb1, int ct1) {
        VertexConsumer vc = c.buffer(layer);
        int c0 = fade(cb0, mul), c1 = fade(ct0, mul), c2 = fade(cb1, mul), c3 = fade(ct1, mul);
        c.vertex(vc, x0, b0, z0, c0); c.vertex(vc, x1, b1, z1, c2); c.vertex(vc, x1, t1, z1, c3); c.vertex(vc, x0, t0, z0, c1);
    }

    /** Camera-facing soft round glow: full colour in the centre, transparent at the edge. */
    public static void glowDot(Ctx c, double x, double y, double z, double r, int argb) {
        if (Vtx.behind(x - c.camera.x, y - c.camera.y, z - c.camera.z, r)) return;
        float d = c.daylight;
        int tip = argb & 0xFFFFFF;
        if (d > 0f) {
            float m = 0.75f * d;
            discLayer(c, GLOW_TINT, m, x, y, z, 0, r, argb, tip);
            discLayer(c, GLOW_TINT, m, x, y, z, 0, r * 0.35, argb, tip);
        }
        float g = 1f - 0.6f * d;
        discLayer(c, GLOW, g, x, y, z, 0, r, argb, tip);
        discLayer(c, GLOW, g, x, y, z, 0, r * 0.35, argb, tip);
    }

    /** Camera-facing neon ring. */
    public static void glowRingFacing(Ctx c, double x, double y, double z, double r, double core, double glow, int argb) {
        if (Vtx.behind(x - c.camera.x, y - c.camera.y, z - c.camera.z, r + core + glow)) return;
        int half = fade(argb, 0.45f), none = argb & 0xFFFFFF;
        double r0 = Math.max(0, r - core - glow), r1 = Math.max(0, r - core), r2 = r + core, r3 = r + core + glow;
        float d = c.daylight;
        if (d > 0f) {
            float m = 0.75f * d;
            discLayer(c, GLOW_TINT, m, x, y, z, r0, r1, none, half);
            discLayer(c, GLOW_TINT, m, x, y, z, r1, r2, argb, argb);
            discLayer(c, GLOW_TINT, m, x, y, z, r2, r3, half, none);
        }
        float g = 1f - 0.6f * d;
        discLayer(c, GLOW, g, x, y, z, r0, r1, none, half);
        discLayer(c, GLOW, g, x, y, z, r1, r2, argb, argb);
        discLayer(c, GLOW, g, x, y, z, r2, r3, half, none);
    }

    private static void discLayer(Ctx c, RenderLayer layer, float mul, double x, double y, double z,
                                  double r0, double r1, int in, int out) {
        Vector3f h = c.camRight, v = c.camUp;
        VertexConsumer vc = c.buffer(layer);
        double[] turn = r1 > 0.3 ? TURN40 : TURN12;
        int inW = fade(in, mul), outW = fade(out, mul), n = turn.length;
        if ((inW | outW) >>> 24 == 0) return;
        double hx = h.x * r1, hy = h.y * r1, hz = h.z * r1, vx = v.x * r1, vy = v.y * r1, vz = v.z * r1, k = r1 <= 0 ? 0 : r0 / r1;
        if (k == 0) { // a full disc: every face takes two slices around the middle
            for (int i = 0; i + 5 < n; i += 4) {
                c.vertex(vc, x, y, z, inW);
                for (int q = i; q < i + 6; q += 2) c.vertex(vc, x + hx * turn[q] + vx * turn[q + 1], y + hy * turn[q] + vy * turn[q + 1], z + hz * turn[q] + vz * turn[q + 1], outW);
            }
            return;
        }
        for (int i = 0; i + 3 < n; i += 2) {
            double ax = hx * turn[i] + vx * turn[i + 1], ay = hy * turn[i] + vy * turn[i + 1], az = hz * turn[i] + vz * turn[i + 1];
            double bx = hx * turn[i + 2] + vx * turn[i + 3], by = hy * turn[i + 2] + vy * turn[i + 3], bz = hz * turn[i + 2] + vz * turn[i + 3];
            c.vertex(vc, x + ax * k, y + ay * k, z + az * k, inW); c.vertex(vc, x + ax, y + ay, z + az, outW);
            c.vertex(vc, x + bx, y + by, z + bz, outW); c.vertex(vc, x + bx * k, y + by * k, z + bz * k, inW);
        }
    }

    private static final double[] TURN12 = circle(12), TURN40 = circle(40);
    /** Cosine and sine of n equal steps and of the first one again. */
    private static double[] circle(int n) {
        double[] t = new double[n * 2 + 2];
        for (int i = 0; i <= n; i++) { t[i * 2] = Math.cos(Math.PI * 2 * i / n); t[i * 2 + 1] = Math.sin(Math.PI * 2 * i / n); }
        return t;
    }

    /**
     * Flat horizontal ring (annulus) at height y. Colour per segment comes from colorFn(fraction 0..1),
     * so rainbow/gradient rings are one call. Used by jump circles / target ESP.
     */
    public static void ring(Ctx c, RenderLayer layer, double cx, double y, double cz, double innerR, double outerR,
                            int segments, java.util.function.IntUnaryOperator colorFn) {
        VertexConsumer vc = c.buffer(layer);
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2 * i / segments, a1 = Math.PI * 2 * (i + 1) / segments;
            int c0 = colorFn.applyAsInt(i * 1000 / segments), c1 = colorFn.applyAsInt((i + 1) * 1000 / segments);
            double cos0 = Math.cos(a0), sin0 = Math.sin(a0), cos1 = Math.cos(a1), sin1 = Math.sin(a1);
            double[][] p = {
                    {cx + cos0 * innerR, cz + sin0 * innerR}, {cx + cos0 * outerR, cz + sin0 * outerR},
                    {cx + cos1 * outerR, cz + sin1 * outerR}, {cx + cos1 * innerR, cz + sin1 * innerR}};
            int[] col = {c0, c0, c1, c1};
            for (int k = 0; k < 4; k++) c.vertex(vc, p[k][0], y, p[k][1], col[k]);
            if (!both(layer)) for (int k = 3; k >= 0; k--) c.vertex(vc, p[k][0], y, p[k][1], col[k]);
        }
    }

    /** Vertical band (cylinder wall) around a centre: from y0 to y1, colours fade between bottom and top. */
    public static void cylinder(Ctx c, RenderLayer layer, double cx, double y0, double y1, double cz, double r,
                                int segments, int bottom, int top) {
        VertexConsumer vc = c.buffer(layer);
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2 * i / segments, a1 = Math.PI * 2 * (i + 1) / segments;
            double x0 = cx + Math.cos(a0) * r, z0 = cz + Math.sin(a0) * r;
            double x1 = cx + Math.cos(a1) * r, z1 = cz + Math.sin(a1) * r;
            c.vertex(vc, x0, y0, z0, bottom); c.vertex(vc, x1, y0, z1, bottom);
            c.vertex(vc, x1, y1, z1, top);    c.vertex(vc, x0, y1, z0, top);
            if (both(layer)) continue;
            c.vertex(vc, x0, y1, z0, top);    c.vertex(vc, x1, y1, z1, top);
            c.vertex(vc, x1, y0, z1, bottom); c.vertex(vc, x0, y0, z0, bottom);
        }
    }

    /** Cone: tip at (cx, tipY, cz), base circle of radius r at baseY. Used by China hat. */
    public static void cone(Ctx c, RenderLayer layer, double cx, double baseY, double tipY, double cz, double r,
                            int segments, java.util.function.IntUnaryOperator colorFn, int tipColor) {
        if (layer == GLOW) {
            float d = c.daylight;
            if (d > 0f) coneLayer(c, GLOW_TINT, 0.75f * d, cx, baseY, tipY, cz, r, segments, colorFn, tipColor);
            coneLayer(c, GLOW, 1f - 0.6f * d, cx, baseY, tipY, cz, r, segments, colorFn, tipColor);
        } else {
            coneLayer(c, layer, 1f, cx, baseY, tipY, cz, r, segments, colorFn, tipColor);
        }
    }

    private static void coneLayer(Ctx c, RenderLayer layer, float mul, double cx, double baseY, double tipY, double cz, double r,
                                  int segments, java.util.function.IntUnaryOperator colorFn, int tipColor) {
        VertexConsumer vc = c.buffer(layer);
        int tip = fade(tipColor, mul);
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2 * i / segments, a1 = Math.PI * 2 * (i + 1) / segments;
            int c0 = fade(colorFn.applyAsInt(i * 1000 / segments), mul);
            int c1 = fade(colorFn.applyAsInt((i + 1) * 1000 / segments), mul);
            double x0 = cx + Math.cos(a0) * r, z0 = cz + Math.sin(a0) * r;
            double x1 = cx + Math.cos(a1) * r, z1 = cz + Math.sin(a1) * r;
            // degenerate quad = triangle
            c.vertex(vc, x0, baseY, z0, c0); c.vertex(vc, x1, baseY, z1, c1);
            c.vertex(vc, cx, tipY, cz, tip); c.vertex(vc, cx, tipY, cz, tip);
            if (both(layer)) continue;
            c.vertex(vc, cx, tipY, cz, tip); c.vertex(vc, cx, tipY, cz, tip);
            c.vertex(vc, x1, baseY, z1, c1); c.vertex(vc, x0, baseY, z0, c0);
        }
    }

    /** Box outline with lines. */
    public static void boxOutline(Ctx c, Box b, int argb) {
        VertexConsumer vc = c.buffer(LINES);
        double[][] e = {
                {b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ}, {b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ},
                {b.minX, b.minY, b.minZ, b.minX, b.minY, b.maxZ}, {b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ},
                {b.maxX, b.maxY, b.maxZ, b.maxX, b.minY, b.maxZ}, {b.maxX, b.maxY, b.maxZ, b.maxX, b.maxY, b.minZ},
                {b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ}, {b.minX, b.maxY, b.minZ, b.minX, b.maxY, b.maxZ},
                {b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ}, {b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ},
                {b.minX, b.minY, b.maxZ, b.maxX, b.minY, b.maxZ}, {b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ}};
        for (double[] l : e) line(c, vc, l[0], l[1], l[2], l[3], l[4], l[5], argb);
    }

    public static void line(Ctx c, double x0, double y0, double z0, double x1, double y1, double z1, int argb) {
        line(c, c.buffer(LINES), x0, y0, z0, x1, y1, z1, argb);
    }

    private static void line(Ctx c, VertexConsumer vc, double x0, double y0, double z0, double x1, double y1, double z1, int argb) {
        float nx = (float) (x1 - x0), ny = (float) (y1 - y0), nz = (float) (z1 - z0);
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len == 0) return;
        nx /= len; ny /= len; nz /= len;
        MatrixStack.Entry entry = c.matrices.peek();
        vc.vertex(entry, (float) (x0 - c.camera.x), (float) (y0 - c.camera.y), (float) (z0 - c.camera.z))
                .color(argb).normal(entry, nx, ny, nz).lineWidth(2f);
        vc.vertex(entry, (float) (x1 - c.camera.x), (float) (y1 - c.camera.y), (float) (z1 - c.camera.z))
                .color(argb).normal(entry, nx, ny, nz).lineWidth(2f);
    }

    /** Interpolated entity position for smooth rendering. */
    public static Vec3d lerpPos(net.minecraft.entity.Entity e, float tickDelta) {
        return e.getLerpedPos(tickDelta);
    }

    public static Vec3d cameraPos() {
        return MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos();
    }
}
