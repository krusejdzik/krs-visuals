package pl.krs.visuals.effect;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.render.Lines3D;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

import java.util.Map;
import java.util.WeakHashMap;

/** Wings of light, or the painted ones from {@link ModelWings}, on the player's back. Every shape is drawn in wing space: u = outwards, v = up, in blocks at size 1. */
public class Wings extends Module {
    private static final double SPAN = 1.3;

    private final ModeSetting animation = add(new ModeSetting("Wing animation", "Classic", "Classic", "Blazingback"));
    private final ModeSetting kind = add(new ModeSetting("Kind", "Laser", "Model", "Laser"));
    private final ModeSetting model = add(new ModeSetting("Model wings", "Angel", WingPack.names()).when(() -> kind.is("Model")));
    private final ModeSetting mode = add(new ModeSetting("Mode", "Energy", "Energy", "Feathers", "Butterfly", "Dragon", "Crystal",
            "Phoenix", "Fairy", "Pixel", "Mechanical", "Bolts").when(() -> kind.is("Laser")));
    private final NumberSetting size = add(new NumberSetting("Size", 1.0, 0.5, 1.8, 0.05));
    private final NumberSetting flap = add(new NumberSetting("Flap speed", 1.0, 0.2, 3.0, 0.1));
    private final BoolSetting others = add(new BoolSetting("Others", false));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true).when(this::tinted));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6).when(this::tinted));

    private final Map<AbstractClientPlayerEntity, Motion> motions = new WeakHashMap<>();

    public Wings() {
        super("Wings", "Blocky wings in the style of the game, or wings of light.", Category.PLAYER);
    }

    /** Painted wings have their own colours, apart from the butterfly and the shadow. */
    private boolean tinted() { return kind.is("Laser") || model.is("Monarch") || model.is("Shadow"); }

    @Override
    protected void onDisable() { motions.clear(); }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        render(c, mc.player);
        if (others.isOn()) for (AbstractClientPlayerEntity p : mc.world.getPlayers()) if (p != mc.player && SharedEffects.of(p) == null) render(c, p);
    }

    /** Pictures from the player's own folder exist only on their computer. */
    boolean isKnownToAll() { return !kind.is("Model") || java.util.List.of(ModelWings.NAMES).contains(model.get()); }

    void render(Render3D.Ctx c, AbstractClientPlayerEntity p) {
        BodyPose pose = BodyPose.of(p, c.tickDelta);
        if (pose == null) return;
        Motion m = motions.computeIfAbsent(p, k -> new Motion());
        boolean blazing = animation.is("Blazingback");
        m.update(p, flap.get(), blazing);
        // armour and a cape make the back thicker; the wings sit on top of them
        double gap = 0.16 + (p.getEquippedStack(EquipmentSlot.CHEST).isEmpty() ? 0 : 0.05) + (p.getSkin().cape() == null ? 0 : 0.05);
        int light = kind.is("Model") ? WorldRenderer.getLightmapCoordinates(p.getEntityWorld(), BlockPos.ofFloored(p.getCameraPosVec(c.tickDelta))) : 0;
        // how far the arms swing, the number the game uses for them; the wings give way a little ahead of the arms
        double stride = Math.min(1, p.limbAnimator.getAmplitude(c.tickDelta) * 2.2);
        double[] ride = Ride.wings(p, c.tickDelta);
        if (ride != null && ride[4] < 0.04) return; // folded away under a roof
        for (int side = -1; side <= 1; side += 2) {
            Wing w = new Wing(pose, side, m, size.get() * (p == mc.player ? 1 + MusicPulse.wings() : 1) * (ride == null ? 1 : ride[4]), gap, stride, kind.is("Model") ? 0.17 : 0.24, blazing);
            w.ride = ride;
            if (kind.is("Model")) {
                ModelWings.draw(c, w::at, model.get(), light, VisualUtil.color(useTheme.isOn(), color, 0, 1f));
                continue;
            }
            switch (mode.get()) {
                case "Feathers" -> feathers(c, w);
                case "Butterfly" -> butterfly(c, w);
                case "Dragon" -> dragon(c, w);
                case "Crystal" -> crystal(c, w);
                case "Phoenix" -> phoenix(c, w);
                case "Fairy" -> fairy(c, w);
                case "Pixel" -> pixel(c, w);
                case "Mechanical" -> mechanical(c, w);
                case "Bolts" -> bolts(c, w, side);
                default -> energy(c, w);
            }
        }
    }

    /** Colour flows from the root to the tip. */
    private int col(double u, float alpha) {
        return VisualUtil.color(useTheme.isOn(), color, (float) (Math.max(0, u) / SPAN * 0.45), alpha);
    }

    // ---- shapes ----

    private void energy(Render3D.Ctx c, Wing w) {
        double t = VisualUtil.now();
        int blades = 6, n = 10;
        for (int b = 0; b < blades; b++) {
            double f = b / (double) (blades - 1);
            double a0 = Math.toRadians(68 - 98 * f), len = 1.35 - 0.62 * f, wide = 0.20 - 0.07 * f;
            // per point: u, v, normal u, normal v, half width
            double[][] mid = new double[n + 1][];
            double x = 0.05, y = 0.04 - 0.16 * f;
            for (int i = 0; i <= n; i++) {
                double s = i / (double) n, a = a0 - 0.75 * s * s;
                double wd = i == n ? 0 : wide * Math.pow(Math.sin(Math.PI * Math.pow(Math.max(s, 0.02), 0.6)), 0.8);
                mid[i] = new double[]{x, y, -Math.sin(a), Math.cos(a), wd};
                x += Math.cos(a) * len / n;
                y += Math.sin(a) * len / n;
            }
            Vec3d[] top = new Vec3d[n + 1];
            for (int i = 0; i <= n; i++) top[i] = w.at(mid[i][0] + mid[i][2] * mid[i][4] * 0.5, mid[i][1] + mid[i][3] * mid[i][4] * 0.5);
            for (int i = 0; i < n; i++) {
                double[] p = mid[i], q = mid[i + 1];
                Vec3d lo0 = w.at(p[0] - p[2] * p[4], p[1] - p[3] * p[4]), lo1 = w.at(q[0] - q[2] * q[4], q[1] - q[3] * q[4]);
                // light runs along every blade from the back to the tip
                float g0 = pulse(i / (double) n, t, f), g1 = pulse((i + 1) / (double) n, t, f);
                Render3D.quad(c, Render3D.GLOW, lo0, lo1, top[i + 1], top[i],
                        col(p[0], 0.02f), col(q[0], 0.02f), col(q[0], 0.7f * g1), col(p[0], 0.7f * g0));
            }
            Lines3D.path(c, top, 0.009 * w.size, 0.045 * w.size, false,
                    i -> col(mid[i][0], (1f - 0.65f * i / n) * (0.55f + 0.45f * pulse(i / (double) n, t, f))));
        }
    }

    private static float pulse(double s, double time, double shift) {
        return (float) (0.65 + 0.35 * Math.sin(s * 5 - time * 4 + shift * 2));
    }

    private void feathers(Render3D.Ctx c, Wing w) {
        featherRow(c, w, 13, 0.95, 0.085, 0.30f, 0.0);
        featherRow(c, w, 11, 0.55, 0.075, 0.34f, 0.02);
        featherRow(c, w, 9, 0.28, 0.065, 0.40f, 0.04);
        Vec3d[] arm = new Vec3d[13];
        for (int i = 0; i < arm.length; i++) {
            double[] a = arm(i / 12.0);
            arm[i] = w.at(a[0], a[1]);
        }
        Lines3D.path(c, arm, 0.016 * w.size, 0.05 * w.size, false, i -> col(i / 12.0, 0.9f - 0.4f * i / 12f));
    }

    private static double[] arm(double s) {
        return new double[]{0.04 + 0.98 * s, 0.04 + 0.62 * Math.sin(Math.PI * 0.62 * s) - 0.10 * s * s};
    }

    private void featherRow(Render3D.Ctx c, Wing w, int count, double length, double width, float alpha, double lift) {
        int n = 5;
        for (int k = 0; k < count; k++) {
            double f = k / (double) (count - 1);
            double[] base = arm(0.06 + 0.94 * f);
            double a0 = Math.toRadians(-98 + 92 * Math.pow(f, 1.5)), len = length * (0.55 + 0.45 * Math.sin(Math.PI * (0.18 + 0.62 * f)));
            double x = base[0], y = base[1] + lift * 0.5;
            Vec3d[] shaft = new Vec3d[n + 1], lo = new Vec3d[n + 1], hi = new Vec3d[n + 1];
            double[] us = new double[n + 1];
            for (int i = 0; i <= n; i++) {
                double s = i / (double) n, a = a0 - 0.28 * s * (1 - f) + 0.22 * s * f;
                double wd = i == n ? 0.006 : width * (0.45 + 0.75 * s - 0.55 * s * s * s);
                double ox = -Math.sin(a) * wd, oy = Math.cos(a) * wd;
                us[i] = x;
                shaft[i] = w.at(x, y, lift);
                lo[i] = w.at(x - ox, y - oy, lift);
                hi[i] = w.at(x + ox * 0.7, y + oy * 0.7, lift);
                x += Math.cos(a) * len / n;
                y += Math.sin(a) * len / n;
            }
            for (int i = 0; i < n; i++) {
                float e0 = alpha * (1f - 0.35f * i / n), e1 = alpha * (1f - 0.35f * (i + 1) / n);
                Render3D.quad(c, Render3D.GLOW, lo[i], lo[i + 1], shaft[i + 1], shaft[i],
                        col(us[i], e0), col(us[i + 1], e1), col(us[i + 1], e1 * 0.35f), col(us[i], e0 * 0.35f));
                Render3D.quad(c, Render3D.GLOW, shaft[i], shaft[i + 1], hi[i + 1], hi[i],
                        col(us[i], e0 * 0.35f), col(us[i + 1], e1 * 0.35f), col(us[i + 1], e1 * 0.8f), col(us[i], e0 * 0.8f));
            }
            Lines3D.path(c, lo, 0.004 * w.size, 0.012 * w.size, false, i -> col(us[i], 0.7f));
        }
    }

    private void butterfly(Render3D.Ctx c, Wing w) {
        lobe(c, w, 40, 50, 1.28, 0.02);
        lobe(c, w, -46, 44, 0.86, -0.06);
    }

    private void lobe(Render3D.Ctx c, Wing w, double centerDeg, double halfDeg, double reach, double rootV) {
        int cols = 18, rows = 6;
        Vec3d[][] g = new Vec3d[cols + 1][rows + 1];
        double[][] us = new double[cols + 1][rows + 1];
        for (int i = 0; i <= cols; i++) {
            double k = i / (double) cols * 2 - 1, a = Math.toRadians(centerDeg + halfDeg * k);
            double r = reach * Math.pow(Math.cos(k * Math.PI / 2 * 0.98), 0.42) * (1 + 0.035 * Math.cos(k * 15));
            for (int j = 0; j <= rows; j++) {
                double rr = 0.04 + r * j / rows;
                us[i][j] = Math.cos(a) * rr;
                g[i][j] = w.at(us[i][j], rootV + Math.sin(a) * rr);
            }
        }
        // pale near the body, a saturated band close to the rim
        float[] fill = {0.45f, 0.26f, 0.18f, 0.22f, 0.42f, 0.62f, 0.5f};
        for (int i = 0; i < cols; i++) for (int j = 0; j < rows; j++) {
            Render3D.quad(c, Render3D.GLOW, g[i][j], g[i + 1][j], g[i + 1][j + 1], g[i][j + 1],
                    col(us[i][j], fill[j]), col(us[i + 1][j], fill[j]), col(us[i + 1][j + 1], fill[j + 1]), col(us[i][j + 1], fill[j + 1]));
        }
        Vec3d[] rim = new Vec3d[cols + 1];
        for (int i = 0; i <= cols; i++) rim[i] = g[i][rows];
        Lines3D.path(c, rim, 0.011 * w.size, 0.05 * w.size, false, i -> col(us[i][rows], 1f));
        for (int i = 3; i < cols; i += 3) {
            double[] row = us[i];
            Lines3D.path(c, g[i], 0.004 * w.size, 0.014 * w.size, false, j -> col(row[j], 0.75f));
        }
        for (int i = 4; i < cols - 1; i += 3) {
            Vec3d d = g[i][rows - 1];
            Render3D.glowDot(c, d.x, d.y, d.z, 0.06 * w.size, 0xCCFFFFFF);
        }
    }

    private static final double[][] FINGERS = {{1.38, 0.40}, {1.24, -0.16}, {0.88, -0.50}, {0.46, -0.62}, {0.05, -0.42}};

    private void dragon(Render3D.Ctx c, Wing w) {
        double wu = 0.48, wv = 0.60;
        int n = 8, m = 5;
        double[][][] f = new double[FINGERS.length][n + 1][];
        for (int k = 0; k < FINGERS.length; k++) {
            double du = FINGERS[k][0] - wu, dv = FINGERS[k][1] - wv;
            for (int i = 0; i <= n; i++) {
                double s = i / (double) n, bow = 0.12 * Math.sin(Math.PI * s) * (k == 4 ? -0.4 : 1);
                f[k][i] = new double[]{wu + du * s - dv * bow, wv + dv * s + du * bow};
            }
        }
        for (int k = 0; k < FINGERS.length - 1; k++) {
            Vec3d[][] g = new Vec3d[m + 1][n + 1];
            double[][] us = new double[m + 1][n + 1];
            for (int a = 0; a <= m; a++) for (int i = 0; i <= n; i++) {
                double s = a / (double) m, pull = 0.26 * Math.sin(Math.PI * s) * Math.pow(i / (double) n, 2);
                double u = f[k][i][0] + (f[k + 1][i][0] - f[k][i][0]) * s, v = f[k][i][1] + (f[k + 1][i][1] - f[k][i][1]) * s;
                us[a][i] = u + (wu - u) * pull;
                g[a][i] = w.at(us[a][i], v + (wv - v) * pull, -0.05 * Math.sin(Math.PI * s) * i / n);
            }
            for (int a = 0; a < m; a++) for (int i = 0; i < n; i++) {
                float e0 = 0.22f + 0.30f * i / n, e1 = 0.22f + 0.30f * (i + 1) / n;
                Render3D.quad(c, Render3D.GLOW, g[a][i], g[a + 1][i], g[a + 1][i + 1], g[a][i + 1],
                        col(us[a][i], e0), col(us[a + 1][i], e0), col(us[a + 1][i + 1], e1), col(us[a][i + 1], e1));
            }
            Vec3d[] hem = new Vec3d[m + 1];
            for (int a = 0; a <= m; a++) hem[a] = g[a][n];
            Lines3D.path(c, hem, 0.005 * w.size, 0.025 * w.size, false, a -> col(us[a][n], 0.8f));
        }
        for (double[][] finger : f) {
            Vec3d[] line = new Vec3d[n + 1];
            for (int i = 0; i <= n; i++) line[i] = w.at(finger[i][0], finger[i][1]);
            Lines3D.path(c, line, 0.010 * w.size, 0.03 * w.size, false, i -> col(finger[i][0], 0.95f - 0.35f * i / n));
        }
        Vec3d[] arm = {w.at(0.02, 0), w.at(0.16, 0.27), w.at(0.32, 0.47), w.at(wu, wv)};
        Lines3D.path(c, arm, 0.022 * w.size, 0.045 * w.size, false, i -> col(i * 0.16, 1f));
        Lines3D.line(c, w.at(wu, wv), w.at(wu + 0.05, wv + 0.17), 0.012 * w.size, 0.03 * w.size, col(wu, 1f), col(wu, 0.1f));
    }

    private void crystal(Render3D.Ctx c, Wing w) {
        double t = VisualUtil.now();
        int shards = 8;
        for (int k = 0; k < shards; k++) {
            double f = k / (double) (shards - 1), a = Math.toRadians(62 - 112 * f), odd = k % 2;
            double len = 0.95 - 0.5 * f - 0.22 * odd, start = 0.22 + 0.10 * odd + 0.03 * Math.sin(t * 1.8 + k * 1.3);
            double wd = 0.085 - 0.02 * f, ca = Math.cos(a), sa = Math.sin(a);
            Vec3d in = w.at(ca * start, sa * start), out = w.at(ca * (start + len), sa * (start + len));
            double mu = ca * (start + len * 0.32), mv = sa * (start + len * 0.32);
            Vec3d hi = w.at(mu - sa * wd, mv + ca * wd), lo = w.at(mu + sa * wd, mv - ca * wd);
            Vec3d ridge = w.at(mu, mv, 0.05), under = w.at(mu, mv, -0.05);
            float g = (float) (0.75 + 0.25 * Math.sin(t * 2.4 - k * 0.8));
            int dim = col(mu, 0.22f * g), bright = col(mu, 0.62f * g), tip = col(ca * (start + len), 0.35f * g);
            facet(c, in, hi, ridge, bright, dim, bright);
            facet(c, hi, out, ridge, dim, tip, bright);
            facet(c, lo, in, ridge, dim, dim, dim);
            facet(c, out, lo, ridge, tip, bright, dim);
            facet(c, in, hi, under, dim, dim, dim);
            facet(c, lo, out, under, dim, tip, dim);
            Lines3D.path(c, new Vec3d[]{in, hi, out, lo}, 0.005 * w.size, 0.02 * w.size, true, i -> col(mu, 0.95f));
            Render3D.glowDot(c, out.x, out.y, out.z, 0.07 * w.size, col(ca * len, 0.7f * g));
        }
    }

    /** Feathers of fire: every tongue licks on its own, embers rise from the wing. */
    private void phoenix(Render3D.Ctx c, Wing w) {
        double t = VisualUtil.now();
        int tongues = 15, n = 8;
        for (int layer = 0; layer < 2; layer++) for (int k = 0; k < tongues; k++) {
            double f = k / (double) (tongues - 1);
            double[] base = arm(0.04 + 0.96 * f);
            double a0 = Math.toRadians(-104 + 112 * Math.pow(f, 1.4)), lick = 0.86 + 0.14 * Math.sin(t * 7 + k * 2.4 + layer);
            double len = (layer == 0 ? 0.92 : 0.5) * (0.5 + 0.5 * Math.sin(Math.PI * (0.15 + 0.65 * f))) * lick, x = base[0], y = base[1], lift = layer * 0.03;
            Vec3d[] mid = new Vec3d[n + 1], lo = new Vec3d[n + 1], hi = new Vec3d[n + 1];
            double[] us = new double[n + 1];
            for (int i = 0; i <= n; i++) {
                double s = i / (double) n, a = a0 + 0.42 * s * Math.sin(t * 5.2 - s * 4 + k * 1.7) + 0.35 * s * f;
                double wd = (layer == 0 ? 0.085 : 0.06) * Math.pow(1 - s, 0.7) * (0.6 + 1.1 * s);
                us[i] = x;
                mid[i] = w.at(x, y, lift);
                lo[i] = w.at(x + Math.sin(a) * wd, y - Math.cos(a) * wd, lift);
                hi[i] = w.at(x - Math.sin(a) * wd, y + Math.cos(a) * wd, lift);
                x += Math.cos(a) * len / n;
                y += Math.sin(a) * len / n;
            }
            for (int i = 0; i < n; i++) {
                int m0 = heat(us[i], i / (double) n, 0.62f), m1 = heat(us[i + 1], (i + 1) / (double) n, 0.62f);
                int e0 = heat(us[i], i / (double) n + 0.35, 0.10f), e1 = heat(us[i + 1], (i + 1) / (double) n + 0.35, 0.10f);
                Render3D.quad(c, Render3D.GLOW, lo[i], lo[i + 1], mid[i + 1], mid[i], e0, e1, m1, m0);
                Render3D.quad(c, Render3D.GLOW, mid[i], mid[i + 1], hi[i + 1], hi[i], m0, m1, e1, e0);
            }
        }
        Vec3d[] bone = new Vec3d[13];
        for (int i = 0; i < bone.length; i++) bone[i] = w.at(arm(i / 12.0)[0], arm(i / 12.0)[1]);
        Lines3D.path(c, bone, 0.014 * w.size, 0.07 * w.size, false, i -> heat(i / 12.0, 0.1, 0.9f));
        for (int k = 0; k < 12; k++) {
            double life = (t * (0.45 + 0.04 * k) + k * 0.37) % 1, f = (k * 0.618) % 1;
            double[] b = arm(0.15 + 0.85 * f);
            Vec3d p = w.at(b[0] + 0.07 * Math.sin(t * 3 + k * 2), b[1] - 0.55 + 1.15 * life, 0.05 + 0.12 * life);
            Render3D.glowDot(c, p.x, p.y, p.z, 0.028 * w.size * (1 - 0.5 * life), heat(b[0], 0.2 + life * 0.5, (float) (0.9 * Math.sin(Math.PI * life))));
        }
    }

    /** Nearly white at the root of a flame, then the chosen colour. */
    private int heat(double u, double s, float alpha) {
        int base = col(u, 1f);
        float white = (float) Math.max(0, 0.75 - s * 1.5);
        return ColorUtil.withAlpha(ColorUtil.lerp(base, 0xFFFFF3D6, white), alpha * (float) Math.max(0.03, 1 - 0.75 * Math.min(1, s)));
    }

    /** Four slim, glassy blades like a dragonfly, with dust falling from them. */
    private void fairy(Render3D.Ctx c, Wing w) {
        double t = VisualUtil.now();
        blade(c, w, 52, 1.36, 0.17, 0.06);
        blade(c, w, 22, 1.22, 0.16, 0.02);
        blade(c, w, -18, 0.92, 0.15, -0.04);
        blade(c, w, -52, 0.66, 0.13, -0.08);
        for (int k = 0; k < 14; k++) {
            double life = (t * 0.28 + k * 0.173) % 1, f = (k * 0.618) % 1;
            Vec3d p = w.at(0.2 + 1.0 * f + 0.05 * Math.sin(t * 2 + k), 0.75 * (0.3 + 0.7 * f) - 1.25 * life, 0.04 * Math.sin(k));
            Render3D.glowDot(c, p.x, p.y, p.z, 0.022 * w.size, ColorUtil.withAlpha(ColorUtil.lerp(col(f, 1f), 0xFFFFFFFF, 0.5f), (float) (Math.sin(Math.PI * life) * (0.5 + 0.5 * Math.sin(t * 9 + k * 3)))));
        }
    }

    private void blade(Render3D.Ctx c, Wing w, double deg, double len, double wide, double rootV) {
        double a = Math.toRadians(deg), ca = Math.cos(a), sa = Math.sin(a), t = VisualUtil.now();
        int n = 14, m = 4;
        Vec3d[][] g = new Vec3d[2 * m + 1][n + 1];
        double[][] us = new double[2 * m + 1][n + 1];
        for (int i = 0; i <= n; i++) {
            double s = i / (double) n, half = wide * Math.pow(Math.sin(Math.PI * Math.pow(s, 0.62)), 0.75), bow = 0.05 * Math.sin(Math.PI * s);
            for (int j = -m; j <= m; j++) {
                double r = 0.04 + len * s, o = bow + half * j / m;
                us[j + m][i] = ca * r - sa * o;
                g[j + m][i] = w.at(us[j + m][i], rootV + sa * r + ca * o);
            }
        }
        for (int j = 0; j < 2 * m; j++) for (int i = 0; i < n; i++) {
            // light slides over the glass
            float e0 = sheen(i / (double) n, j, t), e1 = sheen((i + 1) / (double) n, j, t);
            Render3D.quad(c, Render3D.GLOW, g[j][i], g[j][i + 1], g[j + 1][i + 1], g[j + 1][i], col(us[j][i], e0), col(us[j][i + 1], e1), col(us[j + 1][i + 1], e1), col(us[j + 1][i], e0));
        }
        for (int edge : new int[]{0, 2 * m}) Lines3D.path(c, g[edge], 0.006 * w.size, 0.03 * w.size, false, i -> col(us[edge][i], 0.95f));
        for (int j = 2; j < 2 * m; j += 2) {
            int row = j;
            Lines3D.path(c, g[j], 0.003 * w.size, 0.010 * w.size, false, i -> col(us[row][i], 0.6f));
        }
        for (int i = 3; i < n; i += 2) {
            Vec3d[] rib = new Vec3d[2 * m + 1];
            for (int j = 0; j <= 2 * m; j++) rib[j] = g[j][Math.min(n, i + Math.abs(j - m) / 2)];
            int at = i;
            Lines3D.path(c, rib, 0.002 * w.size, 0.006 * w.size, false, j -> col(us[j][at], 0.45f));
        }
        Vec3d tip = g[m][n];
        Render3D.glowDot(c, tip.x, tip.y, tip.z, 0.05 * w.size, 0xB0FFFFFF);
    }

    private static float sheen(double s, int j, double t) {
        return (float) (0.13 + 0.10 * s + 0.26 * Math.pow(0.5 + 0.5 * Math.sin(s * 5 + j * 0.5 - t * 2.2), 4));
    }

    /** Top to bottom; o edge, # shade, + body. */
    private static final String[] PIXELS = {
            "........ooo..",
            ".....ooo++oo.",
            "...oo+++++++o",
            "ooo++++++++#o",
            "o+++++++###o#",
            "o++++###o##o#",
            ".o+##o##o##o#",
            "..oo#o##o##o#",
            "....oo#o.#o.o",
            ".....oo..#o.o",
            "......o..oo.o",
            "..........o.."};

    /** Wings built of blocks, like a drawing made in the game. */
    private void pixel(Render3D.Ctx c, Wing w) {
        double t = VisualUtil.now(), e = 0.1, gap = 0.006, thick = 0.045;
        for (int y = 0; y < PIXELS.length; y++) for (int x = 0; x < PIXELS[y].length(); x++) {
            char ch = PIXELS[y].charAt(x);
            if (ch == '.') continue;
            double u = 0.03 + x * e, v = 0.46 - y * e;
            // the colours pass over the blocks in steps
            double wave = Math.floor((0.5 + 0.5 * Math.sin(t * 2.2 - (x + y) * 0.55)) * 4) / 4;
            float a = ch == 'o' ? 0.80f : ch == '+' ? 0.34f + 0.22f * (float) wave : 0.20f + 0.16f * (float) wave;
            int face = col(u, a), rim = col(u, a * 0.45f);
            Vec3d[] f = new Vec3d[8];
            for (int k = 0; k < 8; k++) f[k] = w.at(u + ((k & 1) == 0 ? gap : e - gap), v + ((k & 2) == 0 ? gap : e - gap), (k & 4) == 0 ? 0 : thick);
            Render3D.quad(c, Render3D.GLOW, f[4], f[5], f[7], f[6], face, face, face, face);
            Render3D.quad(c, Render3D.GLOW, f[0], f[1], f[3], f[2], rim, rim, rim, rim);
            // sides only where the neighbour is missing
            if (empty(x, y - 1)) Render3D.quad(c, Render3D.GLOW, f[2], f[3], f[7], f[6], rim, rim, rim, rim);
            if (empty(x, y + 1)) Render3D.quad(c, Render3D.GLOW, f[0], f[1], f[5], f[4], rim, rim, rim, rim);
            if (empty(x - 1, y)) Render3D.quad(c, Render3D.GLOW, f[0], f[2], f[6], f[4], rim, rim, rim, rim);
            if (empty(x + 1, y)) Render3D.quad(c, Render3D.GLOW, f[1], f[3], f[7], f[5], rim, rim, rim, rim);
        }
    }

    private static boolean empty(int x, int y) { return y < 0 || y >= PIXELS.length || x < 0 || x >= PIXELS[y].length() || PIXELS[y].charAt(x) == '.'; }

    /** Plates on a jointed arm; they fan out further with every beat, and the joints turn. */
    private void mechanical(Render3D.Ctx c, Wing w) {
        double t = VisualUtil.now(), open = 0.80 + 0.20 * w.beat;
        double[][] joints = {{0.04, 0.02}, {0.34, 0.42}, {0.78, 0.50}};
        int plates = 8;
        for (int k = 0; k < plates; k++) {
            double f = k / (double) (plates - 1), on = f * 2, j = Math.min(1, Math.floor(on)), s = on - j;
            double[] p = joints[(int) j], q = joints[(int) j + 1];
            double bu = p[0] + (q[0] - p[0]) * s, bv = p[1] + (q[1] - p[1]) * s;
            double a = Math.toRadians(-100 + (112 * open) * Math.pow(f, 1.25)), len = 0.50 + 0.42 * Math.sin(Math.PI * (0.12 + 0.62 * f)), wide = 0.062;
            double ca = Math.cos(a), sa = Math.sin(a), lift = 0.012 * (k % 2);
            // a plate: narrow root, straight sides, slanted end
            double[][] shape = {{0.02, -0.35}, {0.16, -1}, {0.84, -1}, {1, 0.55}, {0.90, 1}, {0.16, 1}, {0.02, 0.35}};
            Vec3d[] r = new Vec3d[shape.length];
            double[] us = new double[shape.length];
            for (int i = 0; i < r.length; i++) {
                double l = shape[i][0] * len, o = shape[i][1] * wide;
                us[i] = bu + ca * l - sa * o;
                r[i] = w.at(us[i], bv + sa * l + ca * o, lift);
            }
            int dim = col(bu, 0.16f), mid = col(bu + ca * len * 0.5, 0.34f), tip = col(bu + ca * len, 0.50f);
            Render3D.quad(c, Render3D.GLOW, r[0], r[1], r[5], r[6], dim, mid, mid, dim);
            Render3D.quad(c, Render3D.GLOW, r[1], r[2], r[4], r[5], mid, tip, tip, mid);
            Render3D.quad(c, Render3D.GLOW, r[2], r[3], r[4], r[4], tip, tip, tip, tip);
            Lines3D.path(c, r, 0.005 * w.size, 0.018 * w.size, true, i -> col(us[i], 0.95f));
            // a light runs down the middle of every plate
            double at = (t * 0.7 + f * 0.8) % 1, l0 = 0.18 + 0.60 * at, l1 = Math.min(0.86, l0 + 0.16);
            Lines3D.line(c, w.at(bu + ca * len * l0, bv + sa * len * l0, lift), w.at(bu + ca * len * l1, bv + sa * len * l1, lift), 0.007 * w.size, 0.03 * w.size, 0x10FFFFFF, 0xE0FFFFFF);
        }
        for (int j = 0; j < 2; j++) for (int o = -1; o <= 1; o += 2) {
            double[] p = joints[j], q = joints[j + 1];
            double du = q[0] - p[0], dv = q[1] - p[1], l = Math.hypot(du, dv), ou = -dv / l * 0.028 * o, ov = du / l * 0.028 * o;
            Lines3D.line(c, w.at(p[0] + ou, p[1] + ov, 0.02), w.at(q[0] + ou, q[1] + ov, 0.02), 0.011 * w.size, 0.025 * w.size, col(p[0], 1f), col(q[0], 1f));
        }
        for (int j = 0; j < 3; j++) {
            int teeth = 8, n = teeth * 4;
            double r = j == 2 ? 0.05 : 0.075, turn = t * (j % 2 == 0 ? 1.6 : -1.6), ju = joints[j][0], jv = joints[j][1];
            Vec3d[] gear = new Vec3d[n];
            for (int i = 0; i < n; i++) {
                double a = turn + i * Math.PI * 2 / n, rr = r * (i % 4 < 2 ? 1.22 : 0.95);
                gear[i] = w.at(ju + Math.cos(a) * rr, jv + Math.sin(a) * rr, 0.03);
            }
            Lines3D.path(c, gear, 0.005 * w.size, 0.016 * w.size, true, i -> col(ju, 1f));
            Vec3d m = w.at(ju, jv, 0.03);
            Render3D.glowDot(c, m.x, m.y, m.z, 0.05 * w.size, 0xD0FFFFFF);
        }
    }

    /** Wings of lightning. The shape of every branch melts into the next one, so it lives without flashing. */
    private void bolts(Render3D.Ctx c, Wing w, int side) {
        double t = VisualUtil.now() * 5;
        int branches = 7, n = 12;
        for (int b = 0; b < branches; b++) {
            double f = b / (double) (branches - 1), a = Math.toRadians(64 - 122 * f), len = 1.32 - 0.62 * f;
            double own = t + b * 0.37, step = Math.floor(own), mixed = own - step;
            mixed = mixed * mixed * (3 - 2 * mixed);
            double[][] pts = new double[n + 1][];
            Vec3d[] line = new Vec3d[n + 1];
            for (int i = 0; i <= n; i++) {
                double s = i / (double) n, amp = 0.085 * Math.sin(Math.PI * Math.min(1, s * 1.15 + 0.05));
                double jag = (jitter(step, b, i, side) * (1 - mixed) + jitter(step + 1, b, i, side) * mixed) * amp, bend = a - 0.55 * s * s;
                pts[i] = new double[]{0.04 + Math.cos(bend) * len * s - Math.sin(bend) * jag, 0.03 + Math.sin(bend) * len * s + Math.cos(bend) * jag};
                line[i] = w.at(pts[i][0], pts[i][1]);
            }
            float power = (float) (0.75 + 0.25 * Math.sin(t * 0.9 + b * 1.9));
            Lines3D.path(c, line, 0.009 * w.size, 0.075 * w.size, false, i -> ColorUtil.withAlpha(ColorUtil.lerp(col(pts[i][0], 1f), 0xFFFFFFFF, 0.45f), power * (1f - 0.75f * i / n)));
            // two side branches
            for (int k = 0; k < 2; k++) {
                int from = 4 + k * 3, m = 4;
                double dir = a - 0.4 + (k == 0 ? 0.62 : -0.62), l = len * 0.24;
                Vec3d[] twig = new Vec3d[m + 1];
                for (int i = 0; i <= m; i++) {
                    double s = i / (double) m, jag = i == 0 ? 0 : (jitter(step, b + 20 + k, i, side) * (1 - mixed) + jitter(step + 1, b + 20 + k, i, side) * mixed) * 0.045;
                    twig[i] = w.at(pts[from][0] + Math.cos(dir) * l * s - Math.sin(dir) * jag, pts[from][1] + Math.sin(dir) * l * s + Math.cos(dir) * jag);
                }
                Lines3D.path(c, twig, 0.005 * w.size, 0.035 * w.size, false, i -> col(pts[from][0], power * 0.8f * (1f - i / (float) m)));
            }
            if (b == branches - 1) continue;
            // a thin veil between neighbouring branches gives the wing a body
            double a2 = Math.toRadians(64 - 122 * (b + 1) / (double) (branches - 1)), len2 = 1.32 - 0.62 * (b + 1) / (double) (branches - 1);
            Vec3d prev0 = null, prev1 = null;
            for (int i = 0; i <= 6; i++) {
                double s = i / 6.0 * 0.82, b1 = a - 0.55 * s * s, b2 = a2 - 0.55 * s * s;
                Vec3d p0 = w.at(0.04 + Math.cos(b1) * len * s, 0.03 + Math.sin(b1) * len * s), p1 = w.at(0.04 + Math.cos(b2) * len2 * s, 0.03 + Math.sin(b2) * len2 * s);
                if (i > 0) {
                    int c0 = col(s, 0.22f * (1 - (i - 1) / 6f)), c1 = col(s, 0.22f * (1 - i / 6f));
                    Render3D.quad(c, Render3D.GLOW, prev0, p0, p1, prev1, c0, c1, c1, c0);
                }
                prev0 = p0;
                prev1 = p1;
            }
        }
        Vec3d root = w.at(0.05, 0.03);
        Render3D.glowDot(c, root.x, root.y, root.z, 0.14 * w.size, col(0, 0.9f));
    }

    private static double jitter(double step, int b, int i, int side) {
        double v = Math.sin(step * 12.9898 + b * 78.233 + i * 37.719 + side * 4.7) * 43758.5453;
        return (v - Math.floor(v)) * 2 - 1;
    }

    private static void facet(Render3D.Ctx c, Vec3d a, Vec3d b, Vec3d d, int ca, int cb, int cd) {
        Render3D.quad(c, Render3D.GLOW, a, b, d, d, ca, cb, cd, cd);
    }

    // ---- motion ----

    /** Flap phase and strength per player, independent of the frame rate. */
    private static final class Motion {
        double phase, power = 0.25;
        long last = System.nanoTime();

        void update(AbstractClientPlayerEntity p, double speed, boolean blazing) {
            long now = System.nanoTime();
            double dt = Math.min(0.1, (now - last) / 1e9);
            last = now;
            double want = !p.isOnGround() ? 1 : p.isSprinting() ? 0.65 : 0.25;
            power += (want - power) * (1 - Math.exp(-dt * 6));
            // Blazingback: slow on the ground, at once nine times faster in the air
            phase += dt * speed * (blazing ? p.isOnGround() ? 1.25 : 11.25 : 1.6 + 6.5 * power);
        }
    }

    /** Maps wing space to the world. The wing bends along its length, so the tip follows the root with a delay. */
    private static final class Wing {
        private static final int N = 14;
        private static final double STEP = SPAN * 1.15 / N;
        final double size;
        /** -1 to 1, where the wing is in its beat. */
        final double beat;
        /** On a vehicle: how the wing is turned and moved, see {@link Ride#wings}. */
        double[] ride;
        private final BodyPose pose;
        private final int side;
        private final double gap;
        /** Where the wing grows out of the back, measured down from the neck. */
        private final double root;
        private final boolean blazing;
        /** Blazingback: how far the wing is turned towards the back, along its length. */
        private final double[] turn = new double[N + 1];
        private final double[] out = new double[N + 1], back = new double[N + 1], rise = new double[N + 1];

        /** While running, the part next to the body points straight back and the rest opens behind the arms, so they never meet. */
        Wing(BodyPose pose, int side, Motion m, double size, double gap, double stride, double root, boolean blazing) {
            this.blazing = blazing;
            this.root = root;
            this.gap = gap;
            this.pose = pose;
            this.side = side;
            this.size = size;
            this.beat = Math.sin(m.phase);
            if (blazing) {
                // a stiff piece on a hinge at the shoulder blade, spread wide and never folded against the other wing;
                // while running, a short part next to the body points back, so the rest opens behind the arms
                double open = Math.toRadians(44 - 17 * (1 - 0.3 * stride) * beat);
                for (int i = 0; i <= N; i++) {
                    double near = stride * Math.max(0, Math.min(1, (0.50 - i * STEP * size) / 0.12));
                    turn[i] = open + (Math.toRadians(76) - open) * near;
                    if (i == N) break;
                    out[i + 1] = out[i] + Math.cos(turn[i]) * STEP;
                    back[i + 1] = back[i] + Math.sin(turn[i]) * STEP;
                }
                return;
            }
            for (int i = 0; i < N; i++) {
                double s = i / (double) N, beat = Math.sin(m.phase - s * 1.5);
                double near = Math.max(0, Math.min(1, (0.70 - i * STEP * size) / 0.12));
                double a = 0.72 + (0.14 + 0.36 * m.power) * beat * (1 - 0.9 * stride * near) - 0.16 * s; // never in front of the back
                a += stride * (near * 0.70 - (1 - near) * 0.22);
                out[i + 1] = out[i] + Math.cos(a) * STEP;
                back[i + 1] = back[i] + Math.sin(a) * STEP;
                rise[i + 1] = rise[i] + STEP * (0.05 + 0.22 * m.power) * Math.cos(m.phase - s * 1.5);
            }
        }

        Vec3d at(double u, double v) { return at(u, v, 0); }

        /** lift moves the point out of the wing surface, away from the player. */
        Vec3d at(double u, double v, double lift) {
            int i = Math.max(0, Math.min(N - 1, (int) Math.floor(u / STEP)));
            double f = u / STEP - i;
            if (blazing) {
                double off = lift + 0.09 * v, a = mix(turn, i, Math.max(0, Math.min(1, f))); // the lower edge stands a little further out
                // each wing keeps to its own half of the back
                double x = Math.max(0.02, 0.14 + (mix(out, i, f) - off * Math.sin(a)) * size);
                return put(x, root - v * size, gap + (mix(back, i, f) + off * Math.cos(a)) * size);
            }
            return put(0.05 + mix(out, i, f) * size, root - (v + mix(rise, i, f)) * size, gap + (mix(back, i, f) + lift) * size);
        }

        private Vec3d put(double x, double down, double y) {
            if (ride == null) return pose.torso(side * x, down, y);
            // swept back around the shoulder and half closed
            x *= ride[3];
            double c = Math.cos(ride[0]), s = Math.sin(ride[0]), dy = y - gap;
            return pose.torso(side * (x * c - dy * s * 0.6), down - ride[1], gap + ride[2] + x * s + dy * c);
        }

        private static double mix(double[] a, int i, double f) { return a[i] + (a[i + 1] - a[i]) * f; }
    }
}
