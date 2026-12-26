package pl.krs.visuals.effect;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.render.Lines3D;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

/** Light around the body. Everything is a function of time, so no state per player is needed. */
public class Aura extends Module {
    private final ModeSetting kind = add(new ModeSetting("Kind", "Laser", "Minecraft", "Laser"));
    private final ModeSetting mode = add(new ModeSetting("Mode", "Flame", "Flame", "Spiral", "Runes", "Particles",
            "Electric", "Galaxy", "Energy shield", "Whirlwind", "Butterflies", "Pulse waves").when(() -> kind.is("Laser")));
    private final ModeSetting auraModel = add(new ModeSetting("Aura model", "Cherry petals", ModelAuras.NAMES).when(() -> kind.is("Minecraft")));
    private final NumberSetting size = add(new NumberSetting("Size", 1.0, 0.5, 2.0, 0.1));
    private final NumberSetting intensity = add(new NumberSetting("Intensity", 0.8, 0.1, 1.0, 0.05));
    private final BoolSetting others = add(new BoolSetting("Others", false));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6));

    public Aura() {
        super("Aura", "Light around your character.", Category.PLAYER);
    }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        render(c, mc.player);
        if (others.isOn()) for (AbstractClientPlayerEntity p : mc.world.getPlayers()) if (p != mc.player && SharedEffects.of(p) == null) render(c, p);
    }

    private int col(double phase, double alpha) {
        return VisualUtil.color(useTheme.isOn(), color, (float) (phase - Math.floor(phase)),
                (float) Math.max(0, Math.min(1, alpha * intensity.get() * (foreign() ? 1 : 1 + MusicPulse.aura()))));
    }

    void render(Render3D.Ctx c, AbstractClientPlayerEntity p) {
        if (BodyPose.of(p, c.tickDelta) == null) return;
        Vec3d feet = Render3D.lerpPos(p, c.tickDelta).add(Ride.aside(p, c.tickDelta));
        double t = VisualUtil.now() % 3600, tall = p.getHeight(), s = size.get() * (foreign() ? 1 : 1 + MusicPulse.aura());
        Ride.Around ride = Ride.around(p, c.tickDelta);
        if (ride == null) { draw(c, feet, tall, s, t); return; }
        // on a vehicle it goes around both of them, and the wind of the ride bends it back
        double k = ride.how(), wide = Math.max(ride.wide() + 0.15, ride.deep() * 0.72) / 0.5, yaw = Math.toRadians(ride.yaw()), bend = 0.55 * Math.min(1, ride.fast()) * k;
        feet = feet.add(0, ride.lift() * k, 0);
        s *= 1 + (Math.max(1, wide) - 1) * k;
        tall += (ride.tall() * 0.95 - tall) * k;
        double y = feet.y - c.camera.y;
        org.joml.Matrix4f blown = new org.joml.Matrix4f();
        blown.m10((float) (Math.sin(yaw) * bend)).m12((float) (-Math.cos(yaw) * bend)).m30((float) (-Math.sin(yaw) * bend * y)).m32((float) (Math.cos(yaw) * bend * y));
        c.matrices.push();
        c.matrices.multiplyPositionMatrix(blown);
        draw(c, feet, tall, s, t);
        c.matrices.pop();
    }

    private void draw(Render3D.Ctx c, Vec3d feet, double tall, double s, double t) {
        if (kind.is("Minecraft")) {
            ModelAuras.draw(c, auraModel.get(), feet, tall, s, t, intensity.get(),
                    VisualUtil.color(useTheme.isOn(), color, 0, 1f));
            return;
        }
        switch (mode.get()) {
            case "Spiral" -> spiral(c, feet, tall, s, t);
            case "Runes" -> runes(c, feet, tall, s, t);
            case "Particles" -> particles(c, feet, tall, s, t);
            case "Electric" -> electric(c, feet, tall, s, t);
            case "Galaxy" -> galaxy(c, feet, tall, s, t);
            case "Energy shield" -> shield(c, feet, tall, s, t);
            case "Whirlwind" -> whirlwind(c, feet, tall, s, t);
            case "Butterflies" -> butterflies(c, feet, tall, s, t);
            case "Pulse waves" -> pulseWaves(c, feet, tall, s, t);
            default -> flame(c, feet, tall, s, t);
        }
    }

    /** Separate tongues of fire that rise along the body; strongest at the silhouette so the character stays visible. */
    private void flame(Render3D.Ctx c, Vec3d f, double tall, double s, double t) {
        int tongues = 44, n = 7;
        Vec3d view = c.camera.subtract(f);
        double flat = Math.max(1e-3, Math.sqrt(view.x * view.x + view.z * view.z));
        for (int k = 0; k < tongues; k++) {
            double life = t * (0.85 + 0.5 * hash(k)) + hash(k + 31), turn = Math.floor(life), y = life - turn;
            double th = Math.PI * 2 * (k + hash(k + turn * 3)) / tongues, ca = Math.cos(th), sa = Math.sin(th);
            double rim = 0.22 + 0.78 * Math.pow(1 - Math.min(1, Math.abs(ca * view.x + sa * view.z) / flat), 1.2);
            double alpha = 0.75 * rim * Math.pow(Math.sin(Math.PI * y), 0.7);
            double base = tall * 0.82 * y, len = tall * (0.30 + 0.28 * hash(k * 5 + turn)) * (0.7 + 0.3 * s), wide = s * (0.10 + 0.07 * hash(k * 9 + turn));
            Vec3d[] mid = new Vec3d[n + 1], lo = new Vec3d[n + 1], hi = new Vec3d[n + 1];
            for (int i = 0; i <= n; i++) {
                double q = i / (double) n, h = (base + len * q) / tall, over = Math.max(0, h - 0.6);
                double r = Math.max(0.02, s * (0.50 - 0.75 * over * over - 0.18 * over));
                double sway = 0.07 * q * Math.sin(t * 7 + k * 2.1 - q * 4), w = wide * Math.sin(Math.PI * Math.pow(0.08 + 0.92 * q, 0.6));
                mid[i] = new Vec3d(f.x + ca * r - sa * sway, f.y + 0.02 + base + len * q, f.z + sa * r + ca * sway);
                Vec3d side = new Vec3d(-(c.camera.z - mid[i].z), 0, c.camera.x - mid[i].x).normalize().multiply(w);
                lo[i] = mid[i].subtract(side);
                hi[i] = mid[i].add(side);
            }
            for (int i = 0; i < n; i++) {
                double q0 = i / (double) n, q1 = (i + 1) / (double) n;
                int m0 = col(q0 * 0.4, alpha * Math.min(1, q0 * 3.5) * (1 - q0 * 0.8)), m1 = col(q1 * 0.4, alpha * Math.min(1, q1 * 3.5) * (1 - q1 * 0.8)), e0 = m0 & 0xFFFFFF, e1 = m1 & 0xFFFFFF;
                Render3D.quad(c, Render3D.GLOW, lo[i], mid[i], mid[i + 1], lo[i + 1], e0, m0, m1, e1);
                Render3D.quad(c, Render3D.GLOW, mid[i], hi[i], hi[i + 1], mid[i + 1], m0, e0, e1, m1);
            }
        }
        sparks(c, f, tall * 1.3, 0.55 * s, t, 12, 0.05);
        Render3D.band(c, f.x, f.y + 0.02, f.z, 0.1, 0.85 * s, 0.5f, 0f, 40, i -> col(0, 0.8));
    }

    private void spiral(Render3D.Ctx c, Vec3d f, double tall, double s, double t) {
        int n = 64;
        for (int k = 0; k < 2; k++) {
            Vec3d[] p = new Vec3d[n + 1];
            for (int i = 0; i <= n; i++) {
                double y = i / (double) n, a = y * Math.PI * 4.4 - t * 2.6 + Math.PI * k;
                double r = s * (0.72 - 0.26 * y + 0.03 * Math.sin(t * 2 + y * 9));
                p[i] = new Vec3d(f.x + Math.cos(a) * r, f.y + 0.05 + y * tall * 1.12, f.z + Math.sin(a) * r);
            }
            double shift = k * 0.5;
            Lines3D.path(c, p, 0.016, 0.075, false, i -> {
                double y = i / (double) n, run = 0.45 + 0.55 * Math.pow(0.5 + 0.5 * Math.sin(y * 10 - t * 6 + shift * 6), 2);
                return col(shift + y * 0.4, Math.min(1, Math.sin(Math.PI * y) * 1.6) * run);
            });
        }
        sparks(c, f, tall * 1.1, 0.75 * s, t, 10, 0.05);
        Render3D.glowRing(c, f.x, f.y + 0.02, f.z, 0.72 * s, 0.01, 0.12, 56, i -> col(i / 1000.0, 0.7));
    }

    /** Own simple signs; each stroke is x0, y0, x1, y1 in a unit box. */
    private static final double[][][] SIGNS = {
            {{0.5, 0, 0.5, 1}, {0.5, 1, 1, 0.65}, {0.5, 0.55, 0, 0.8}},
            {{0, 0, 0.5, 1}, {0.5, 1, 1, 0}, {0.25, 0.4, 0.75, 0.4}},
            {{0.1, 0, 0.1, 1}, {0.1, 1, 0.9, 0.5}, {0.9, 0.5, 0.1, 0.3}},
            {{0.5, 0, 0, 0.5}, {0, 0.5, 0.5, 1}, {0.5, 1, 1, 0.5}, {1, 0.5, 0.5, 0}},
            {{0, 1, 1, 1}, {0.5, 1, 0.5, 0}, {0.5, 0.5, 1, 0.2}},
            {{0, 0, 1, 1}, {0, 1, 0.45, 0.55}, {0.55, 0.45, 1, 0}, {1, 1, 1, 0.6}}
    };

    private void runes(Render3D.Ctx c, Vec3d f, double tall, double s, double t) {
        runeRing(c, f, f.y + 0.28 + 0.04 * Math.sin(t * 1.3), 0.86 * s, 0.24 * s, 10, t * 0.5, t, 0);
        runeRing(c, f, f.y + tall * 0.66 + 0.04 * Math.cos(t * 1.1), 0.72 * s, 0.17 * s, 9, -t * 0.7, t, 3);
        Render3D.glowRing(c, f.x, f.y + 0.02, f.z, 0.95 * s, 0.012, 0.10, 64, i -> col(i / 1000.0, 0.85));
        Render3D.glowRing(c, f.x, f.y + 0.02, f.z, 0.70 * s, 0.006, 0.05, 56, i -> col(i / 1000.0 + 0.5, 0.6));
    }

    private void runeRing(Render3D.Ctx c, Vec3d f, double y, double r, double h, int count, double turn, double t, int first) {
        for (int k = 0; k < count; k++) {
            double a = Math.PI * 2 * k / count + turn, w = h * 0.62;
            Vec3d base = new Vec3d(f.x + Math.cos(a) * r, y, f.z + Math.sin(a) * r);
            Vec3d side = new Vec3d(-Math.sin(a) * w, 0, Math.cos(a) * w);
            int cc = col(k / (double) count, 0.55 + 0.45 * Math.sin(t * 2.2 + k * 1.7));
            for (double[] l : SIGNS[(k + first) % SIGNS.length]) {
                Lines3D.line(c, base.add(side.multiply(l[0] - 0.5)).add(0, l[1] * h, 0),
                        base.add(side.multiply(l[2] - 0.5)).add(0, l[3] * h, 0), 0.008, 0.035, cc, cc);
            }
        }
    }

    private void particles(Render3D.Ctx c, Vec3d f, double tall, double s, double t) {
        sparks(c, f, tall * 1.2, 0.8 * s, t, 34, 0.11);
        Render3D.band(c, f.x, f.y + 0.02, f.z, 0.1, 0.9 * s, 0.35f, 0f, 40, i -> col(i / 1000.0, 0.7));
    }

    /** Arcs that crawl over the outline of the body: each bolt lives ~0.45 s, bends smoothly between two seeded
     *  shapes, fades in and out and forks; a ring of light at the feet keeps it from strobing. */
    private void electric(Render3D.Ctx c, Vec3d f, double tall, double s, double t) {
        int bolts = 5, n = 9;
        double body = 0.34 + 0.20 * s;
        for (int k = 0; k < bolts; k++) {
            double life = t / 0.45 + hash(k + 5) * 3, cyc = Math.floor(life), y = life - cyc;
            double fade = Math.pow(Math.sin(Math.PI * y), 0.8), w = smooth(y);
            double th = hash(k * 7 + 2) * Math.PI * 2 + t * (0.7 + 0.5 * hash(k + 9)) * (k % 2 == 0 ? 1 : -1);
            double hA = 0.06 + 0.55 * hash(k * 13 + cyc * 17), hB = 0.06 + 0.55 * hash(k * 13 + (cyc + 1) * 17);
            double sA = 0.24 + 0.34 * hash(k * 5 + cyc * 7), sB = 0.24 + 0.34 * hash(k * 5 + (cyc + 1) * 7);
            double h0 = hA + (hB - hA) * w, span = sA + (sB - sA) * w;
            double fA = 1 + 3 * hash(k + 31), fB = 1 + 3 * hash(k + 47), pA = hash(k + 51) * 6.28, pB = hash(k + 67) * 6.28;
            Vec3d[] p = new Vec3d[n + 1];
            for (int i = 0; i <= n; i++) {
                double q = i / (double) n, hh = h0 + span * q, a = th + q * (0.9 + hash(k + 3) * 0.8);
                double wob = (1 - w) * Math.sin(q * Math.PI * fA + pA) * 0.10 + w * Math.sin(q * Math.PI * fB + pB) * 0.10;
                p[i] = new Vec3d(f.x + Math.cos(a) * (body + wob * s), f.y + tall * hh + Math.cos(a * 2 + q * 5) * 0.02 * s, f.z + Math.sin(a) * (body + wob * s));
            }
            int cc = col(k / (double) bolts, fade);
            Lines3D.path(c, p, 0.006, 0.03, false, i -> cc);
            int cf = col(k / (double) bolts + 0.5, fade * 0.6);
            int fork = 2 + (int) (hash(k * 3 + cyc) * (n - 4));
            for (int j = 0; j < 2; j++) {   // forks off the main line
                if (hash(k * 9 + cyc * 3 + j) < 0.35) continue;
                Vec3d a = p[fork + j], dir = new Vec3d(a.x - f.x, 0.03, a.z - f.z).normalize();
                Vec3d[] b = new Vec3d[4];
                for (int i = 0; i < 4; i++) b[i] = a.add(dir.multiply(0.16 * i / 3.0 * s)).add(0, 0.10 * s * Math.sin(Math.PI * i / 3.0), 0);
                Lines3D.path(c, b, 0.004, 0.02, false, i -> cf);
            }
        }
        Render3D.glowRing(c, f.x, f.y + 0.02, f.z, 0.52 * s + 0.1, 0.008, 0.05, 48, i -> col(i / 1000.0, 0.55));
        for (int k = 0; k < 6; k++) {   // little arcs hopping on the ring
            double life = t / 0.6 + k / 6.0, y = life - Math.floor(life);
            double a = k * Math.PI * 2 / 6 + hash(k + 77) * 6.28;
            double fade = Math.sin(Math.PI * y);
            int ca = col(k / 6.0, fade * 0.55);
            Vec3d[] p = new Vec3d[4];
            for (int i = 0; i < 4; i++) {
                double u = i / 3.0, aa = a + u * 0.7;
                p[i] = new Vec3d(f.x + Math.cos(aa) * (0.52 * s + 0.1), f.y + 0.02 + Math.sin(Math.PI * u) * 0.09 * s, f.z + Math.sin(aa) * (0.52 * s + 0.1));
            }
            Lines3D.path(c, p, 0.004, 0.02, false, i -> ca);
        }
    }

    /** Tilted spiral disc of dots around the waist, three arms with the inner dots turning faster, a few stars and a thin rim. */
    private void galaxy(Render3D.Ctx c, Vec3d f, double tall, double s, double t) {
        Vec3d centre = new Vec3d(f.x, f.y + tall * 0.55, f.z);
        double tilt = 0.42, psi = t * 0.14;
        Vec3d n = new Vec3d(Math.sin(tilt) * Math.cos(psi), Math.cos(tilt), Math.sin(tilt) * Math.sin(psi));
        Vec3d u = new Vec3d(-Math.sin(psi), 0, Math.cos(psi)), v = u.crossProduct(n).normalize();
        for (int arm = 0; arm < 3; arm++) {
            for (int i = 0; i < 24; i++) {
                double q = i / 24.0;
                double a = arm * Math.PI * 2 / 3 + t * (1.6 / (0.35 + 0.65 * q)) + q * 4.2;
                double r = s * (0.45 + 0.7 * q) * (0.96 + 0.07 * Math.sin(t * 1.5 + q * 9 + arm * 2));
                Vec3d at = centre.add(u.multiply(Math.cos(a) * r)).add(v.multiply(Math.sin(a) * r));
                double alpha = (0.25 + 0.6 * (1 - q)) * (0.7 + 0.3 * Math.sin(t * 2.1 + i * 2.6 + arm * 3));
                Render3D.glowDot(c, at.x, at.y, at.z, (0.014 + 0.02 * (1 - q)) * s, col(arm / 3.0 + q * 0.25, alpha));
            }
        }
        for (int k = 0; k < 5; k++) {   // a few bright stars
            double a = hash(k * 7 + 3) * Math.PI * 2 + t * 0.5 * (k % 2 == 0 ? 1 : -1);
            double r = s * (0.5 + 0.5 * hash(k + 11));
            Vec3d at = centre.add(u.multiply(Math.cos(a) * r)).add(v.multiply(Math.sin(a) * r));
            double tw = 0.6 + 0.4 * Math.sin(t * 1.7 + k * 2.4);
            Render3D.glowDot(c, at.x, at.y, at.z, 0.035 * s * tw, col(k / 5.0, 0.9 * tw));
        }
        Vec3d[] rim = new Vec3d[41];   // thin halo rim
        for (int i = 0; i <= 40; i++) {
            double a = Math.PI * 2 * i / 40 + t * 0.3, r = s * 1.18;
            rim[i] = centre.add(u.multiply(Math.cos(a) * r)).add(v.multiply(Math.sin(a) * r));
        }
        Lines3D.path(c, rim, 0.004, 0.018, true, i -> col(i / 40.0, 0.3));
    }

    /** A capsule of hexagon outlines: bright at the silhouette rim, nearly invisible in front of the body,
     *  with a wave of light running from the feet to the head every few seconds. */
    private void shield(Render3D.Ctx c, Vec3d f, double tall, double s, double t) {
        double R = Math.max(0.42, 0.62 * s);
        double y0 = f.y + 0.03, y1 = f.y + tall + 0.18;
        double wave = (t % 3.5) / 1.1;
        int rows = 5, cols = 10;
        double dy = (y1 - y0) / rows;
        for (int ri = 0; ri < rows; ri++) {
            double q = (ri + 0.5) / rows, yy = y0 + dy * (ri + 0.5);
            double cap = q < 0.14 ? Math.sqrt(Math.max(0, 1 - Math.pow((0.14 - q) / 0.14, 2)))
                    : q > 0.86 ? Math.sqrt(Math.max(0, 1 - Math.pow((q - 0.86) / 0.14, 2))) : 1;
            double rr = R * cap;
            for (int ci = 0; ci < cols; ci++) {
                double a = (ci + (ri % 2) * 0.5) * Math.PI * 2 / cols + t * 0.1;
                Vec3d mid = new Vec3d(f.x + Math.cos(a) * rr, yy, f.z + Math.sin(a) * rr);
                Vec3d toCam = c.camera.subtract(mid).normalize();
                double facing = Math.abs(toCam.x * Math.cos(a) + toCam.z * Math.sin(a));
                double alpha = 0.05 + 0.55 * Math.pow(1 - facing * facing, 1.5);
                if (wave < 1) alpha += 0.5 * Math.exp(-Math.pow((q - wave) / 0.16, 2)) * (1 - wave * 0.3);
                alpha *= 0.8 + 0.2 * Math.sin(t * 1.1);
                if (alpha < 0.02) continue;
                double ha = Math.PI / cols, hv = dy * 0.48;
                int cc = col(a / (Math.PI * 2) + q * 0.2, alpha);
                Vec3d[] hex = new Vec3d[6];
                for (int e = 0; e < 6; e++) {
                    double da = e == 0 ? ha : e == 1 ? ha * 0.5 : e == 2 ? -ha * 0.5 : e == 3 ? -ha : e == 4 ? -ha * 0.5 : ha * 0.5;
                    double dv = e == 1 || e == 2 ? hv : e == 4 || e == 5 ? -hv : 0;
                    double ae = a + da, ye = yy + dv;
                    double re = rr * (1 - Math.abs(dv) / dy * (1 - cap) * 0.3);
                    hex[e] = new Vec3d(f.x + Math.cos(ae) * re, ye, f.z + Math.sin(ae) * re);
                }
                Lines3D.path(c, hex, 0.004, 0.016, true, i -> cc);
            }
        }
        if (wave < 1) {   // the wave itself as a faint ring
            double q = wave, yy = y0 + (y1 - y0) * q;
            double cap = q < 0.14 ? Math.sqrt(Math.max(0, 1 - Math.pow((0.14 - q) / 0.14, 2)))
                    : q > 0.86 ? Math.sqrt(Math.max(0, 1 - Math.pow((q - 0.86) / 0.14, 2))) : 1;
            Render3D.glowRing(c, f.x, yy, f.z, R * cap, 0.006, 0.04, 40, i -> col(i / 1000.0 + 0.5, 0.4 * (1 - wave)));
        }
    }

    /** Six to eight tilted ribbons of wind of different radius: wide at the top, narrow at the feet, tapered at both
     *  ends and turning, with specks carried round. */
    private void whirlwind(Render3D.Ctx c, Vec3d f, double tall, double s, double t) {
        int ribbons = 7, n = 36;
        for (int k = 0; k < ribbons; k++) {
            double speed = (0.9 + 0.5 * hash(k + 2)) * (k % 2 == 0 ? 1 : -1);
            double base = hash(k * 5 + 1) * Math.PI * 2 + t * speed;
            double r0 = s * (0.45 + 0.15 * hash(k * 3)), spread = s * (0.5 + 0.3 * hash(k * 7));
            double wide = 0.05 + 0.05 * hash(k + 4);
            double breathe = 0.75 + 0.25 * Math.sin(t * 0.9 + k * 1.1);
            Vec3d[] p = new Vec3d[n + 1];
            for (int i = 0; i <= n; i++) {
                double q = i / (double) n, a = base + q * 2.6 * (k % 2 == 0 ? 1 : -1);
                double r = r0 + spread * q;
                p[i] = new Vec3d(f.x + Math.cos(a) * r, f.y + 0.03 + q * tall * 1.12, f.z + Math.sin(a) * r);
            }
            Vec3d[] lo = new Vec3d[n + 1], hi = new Vec3d[n + 1];
            int[] mid = new int[n + 1];
            for (int i = 0; i <= n; i++) {      // soft on both edges, thin at the ends, light runs along it
                double q = i / (double) n, env = Math.sin(Math.PI * (0.02 + 0.96 * q));
                Vec3d dir = p[Math.min(n, i + 1)].subtract(p[Math.max(0, i - 1)]), side = dir.crossProduct(c.camera.subtract(p[i]));
                side = (side.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : side.normalize()).multiply(wide * 1.5 * Math.pow(env, 0.7));
                lo[i] = p[i].subtract(side);
                hi[i] = p[i].add(side);
                double run = 0.55 + 0.45 * Math.sin(q * 9 - t * 6 + k * 2);
                mid[i] = col(k / (double) ribbons + q * 0.3, breathe * env * run * 0.85);
            }
            for (int i = 0; i < n; i++) {
                int m0 = mid[i], m1 = mid[i + 1], e0 = m0 & 0xFFFFFF, e1 = m1 & 0xFFFFFF;
                Render3D.quad(c, Render3D.GLOW, lo[i], p[i], p[i + 1], lo[i + 1], e0, m0, m1, e1);
                Render3D.quad(c, Render3D.GLOW, p[i], hi[i], hi[i + 1], p[i + 1], m0, e0, e1, m1);
            }
        }
        for (int k = 0; k < 12; k++) {   // specks carried round
            double life = t * (0.35 + 0.2 * hash(k + 7)) + hash(k * 3 + 5), y = life - Math.floor(life);
            double a = hash(k * 11 + 1) * Math.PI * 2 + t * (1.2 + 0.8 * hash(k + 9)) * (k % 2 == 0 ? 1 : -1) + y * 2.0;
            double r = s * (0.45 + 0.5 * y) * (0.8 + 0.4 * hash(k + 3));
            double alpha = Math.min(1, y * 5) * (1 - y * y) * 0.8;
            Render3D.glowDot(c, f.x + Math.cos(a) * r, f.y + 0.05 + y * tall * 1.1, f.z + Math.sin(a) * r,
                    0.02 * (0.7 + 0.6 * hash(k + 6)), col(k / 12.0, alpha));
        }
    }

    /** Nine butterflies of light on wandering smooth paths round the body: two flapping wing quads each with a soft
     *  edge, bodies pointing along the flight, a tiny dust tail behind. */
    /** Outlines of the fore and the hind wing: outwards, forwards; one is the length of a wing. */
    private static final double[][][] WINGS = {
            {{0, .1}, {.35, .55}, {.75, .82}, {1, .78}, {1.02, .5}, {.85, .15}, {.5, -.02}},
            {{0, -.05}, {.45, -.08}, {.78, -.25}, {.8, -.55}, {.58, -.8}, {.35, -.75}, {.14, -.4}}};

    private void butterflies(Render3D.Ctx c, Vec3d f, double tall, double s, double t) {
        for (int k = 0; k < 9; k++) {
            double life = t / 7.0 + k / 9.0, y = life - Math.floor(life);
            double env = Math.pow(Math.sin(Math.PI * y), 0.6);
            Vec3d at = butterflyAt(f, tall, s, t, k), next = butterflyAt(f, tall, s, t + 0.05, k);
            Vec3d dir = next.subtract(at);
            dir = dir.lengthSquared() < 1e-8 ? new Vec3d(1, 0, 0) : dir.normalize();
            // glides now and then between quick strokes
            double flap = 0.2 + 0.95 * Math.abs(Math.sin(t * 7 + k * 2.39)) * (0.55 + 0.45 * Math.sin(t * 0.9 + k));
            double len = s * 0.21 * (0.75 + 0.5 * hash(k + 2)) * (0.3 + 0.7 * env);
            Vec3d side = dir.crossProduct(new Vec3d(0, 1, 0));
            side = side.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : side.normalize();
            Vec3d up = side.crossProduct(dir).normalize();
            double phase = k / 9.0;
            for (int sd = -1; sd <= 1; sd += 2) {
                Vec3d out = side.multiply(sd * Math.cos(flap)).add(up.multiply(Math.sin(flap)));
                for (double[][] w : WINGS) {
                    Vec3d[] e = new Vec3d[w.length];
                    for (int i = 0; i < w.length; i++) e[i] = at.add(out.multiply(w[i][0] * len)).add(dir.multiply(w[i][1] * len));
                    int in = col(phase, 0.55 * env), rim = col(phase + 0.15, 0.2 * env), line = col(phase + 0.15, 0.95 * env);
                    for (int i = 1; i < e.length - 1; i++) Render3D.quad(c, Render3D.GLOW, at, e[i], e[i + 1], at, in, rim, rim, in);
                    Lines3D.path(c, e, 0.0022, 0.009, true, i -> line);
                }
            }
            int body = col(phase, env);
            Lines3D.line(c, at.subtract(dir.multiply(len * 0.4)), at.add(dir.multiply(len * 0.45)), 0.004, 0.014, body, body);
            for (int j = 0; j < 4; j++) {   // tiny dust tail
                double back = 0.08 + 0.06 * j;
                Vec3d dust = at.subtract(dir.multiply(back * s)).add(Math.sin(t * 2 + j * 2.1 + k) * 0.01, Math.cos(t * 1.7 + j + k) * 0.012, 0);
                Render3D.glowDot(c, dust.x, dust.y, dust.z, 0.012 * s, col(k / 9.0 + 0.5, env * 0.35 * (1 - j / 4.0)));
            }
        }
    }

    private static Vec3d butterflyAt(Vec3d f, double tall, double s, double t, int k) {
        double dirn = hash(k * 3 + 1) > 0.5 ? 1 : -1;
        double a = hash(k + 7) * Math.PI * 2 + t * 0.4 * dirn + Math.sin(t * 0.23 * (0.8 + hash(k)) + k * 2.1) * 1.4;
        double r = s * (0.66 + 0.2 * Math.sin(t * 0.31 + k * 1.7));
        double h = tall * (0.12 + 0.72 * (0.5 + 0.5 * Math.sin(t * 0.27 + k * 2.3)));
        return new Vec3d(f.x + Math.cos(a) * r, f.y + h, f.z + Math.sin(a) * r);
    }

    /** Rings that leave the feet and climb the body as they widen and fade, with a fine second ring,
     *  overlapping evenly in time. */
    private void pulseWaves(Render3D.Ctx c, Vec3d f, double tall, double s, double t) {
        double period = 1.3;
        for (int j = 0; j < 3; j++) {
            double y = (t / period + j / 3.0) % 1;
            double alpha = Math.pow(1 - y, 1.4) * Math.min(1, y * 5);
            double r = s * (0.45 + 0.85 * y);
            double h = f.y + 0.04 + y * tall * 1.2;
            int c1 = col(j / 3.0 + y * 0.3, alpha * 0.85);
            Render3D.glowRing(c, f.x, h, f.z, r, 0.012 + 0.01 * (1 - y), 0.07, 56, i -> c1);
            int c2 = col(j / 3.0 + 0.5 + y * 0.3, alpha * 0.4);
            Render3D.glowRing(c, f.x, h + 0.02, f.z, r + 0.10 + 0.05 * Math.sin(t * 0.5 + j), 0.005, 0.03, 48, i -> c2);
        }
        Render3D.band(c, f.x, f.y + 0.02, f.z, 0.1, 0.55 * s, 0.3f, 0f, 40, i -> col(0, 0.35));
    }

    private static double smooth(double x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }

    /** Motes that rise and slowly circle the body; each one repeats on its own cycle. */
    private void sparks(Render3D.Ctx c, Vec3d f, double tall, double reach, double t, int count, double dot) {
        for (int k = 0; k < count; k++) {
            double life = t * (0.32 + 0.22 * hash(k)) + hash(k + 50), n = Math.floor(life), y = life - n;
            double a = hash(k * 7 + n) * Math.PI * 2 + t * 0.6 * (k % 2 == 0 ? 1 : -1), r = reach * (0.62 + 0.45 * hash(k * 3 + n));
            double alpha = Math.min(1, y * 5) * (1 - y * y);
            Render3D.glowDot(c, f.x + Math.cos(a) * r, f.y + 0.08 + y * tall, f.z + Math.sin(a) * r,
                    dot * (0.6 + 0.7 * hash(k + 11)) * (1 - 0.4 * y), col(k / (double) count, alpha));
        }
    }

    private static double hash(double n) {
        double v = Math.sin(n * 127.1 + 11.7) * 43758.5453;
        return v - Math.floor(v);
    }
}
