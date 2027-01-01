package pl.krs.visuals.render;

import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.util.ColorUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Small client-only particle system made of soft glowing dots. Frame-rate independent. */
public final class GlowParticles {
    private static final int MAX = 600;
    private final List<P> list = new ArrayList<>();
    private long last = System.nanoTime();

    public void spawn(Vec3d pos, Vec3d vel, float seconds, float size, float phase) {
        if (list.size() < MAX) list.add(new P(pos, vel, seconds, size, phase));
    }

    public void burst(Vec3d center, int count, double speed, float seconds, float size) {
        var r = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            Vec3d d = new Vec3d(r.nextGaussian(), r.nextGaussian() * 0.8 + 0.5, r.nextGaussian()).normalize();
            spawn(center, d.multiply(speed * (0.35 + 0.65 * r.nextDouble())), seconds * (0.6f + 0.4f * r.nextFloat()),
                    size * (0.6f + 0.6f * r.nextFloat()), i / (float) count);
        }
    }

    public int size() { return list.size(); }
    public void clear() { list.clear(); }

    /** Random velocity nudge per call (e.g. firefly wander); pair with a drag < 1 in render. */
    public void wander(double strength) {
        var r = ThreadLocalRandom.current();
        for (P p : list) {
            p.vel = p.vel.add(r.nextGaussian() * strength, r.nextGaussian() * strength * 0.5,
                    r.nextGaussian() * strength);
        }
    }

    /** Gentle horizontal oscillation offset by each mote's phase (e.g. drifting snow or petals). */
    public void sway(double amp, double omega) {
        double t = System.currentTimeMillis() / 1000.0;
        for (P p : list) {
            double ph = p.phase * Math.PI * 2;
            p.vel = p.vel.add(Math.sin(t * omega + ph) * amp, 0,
                    Math.cos(t * omega * 0.85 + ph) * amp * 0.8);
        }
    }

    public interface Tint { int at(float phase, float alpha); }

    /** gravity in blocks/s^2, drag = velocity kept per second, colour = (phase, alpha) -> argb. */
    public void render(Render3D.Ctx c, double gravity, double drag, Tint color) {
        step(gravity, drag, tick());
        for (P p : list) {
            float t = p.age / p.life;
            float a = Math.min(1f, t * 8f) * (1f - t * t) * near(c, p.pos);
            Render3D.glowDot(c, p.pos.x, p.pos.y, p.pos.z, p.size * (1f - 0.5f * t), color.at(p.phase, a));
        }
    }

    /** Same physics as {@link #render}, but every mote is a small camera-facing quad tilted by its phase. */
    public void renderQuads(Render3D.Ctx c, double gravity, double drag, Tint color) {
        step(gravity, drag, tick());
        double spin = System.currentTimeMillis() / 1000.0;
        for (P p : list) {
            float t = p.age / p.life;
            float a = Math.min(1f, t * 8f) * (1f - t * t) * near(c, p.pos);
            int col = color.at(p.phase, a);
            double ang = p.phase * Math.PI * 2 + spin * (0.6 + p.phase * 0.8);
            drawQuad(c, p, ang, col);
        }
    }

    /** One right before the eyes would cover the whole picture, so it fades out before it gets there. */
    private static float near(Render3D.Ctx c, Vec3d pos) {
        double k = Math.max(0, Math.min(1, (pos.distanceTo(c.camera) - 0.35) / 0.85));
        return (float) (k * k * (3 - 2 * k));
    }

    private double tick() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        return dt;
    }

    private void step(double gravity, double drag, double dt) {
        double keep = Math.pow(drag, dt);
        list.removeIf(p -> (p.age += (float) dt) >= p.life);
        for (P p : list) {
            p.vel = new Vec3d(p.vel.x * keep, p.vel.y * keep - gravity * dt, p.vel.z * keep);
            p.pos = p.pos.add(p.vel.multiply(dt));
        }
    }

    /** Tilted double-sided quad in the camera plane: soft gradient from the bottom to the top edge. */
    private static void drawQuad(Render3D.Ctx c, P p, double ang, int col) {
        var h = c.camRight;
        var v = c.camUp;
        double ca = Math.cos(ang), sa = Math.sin(ang);
        Vec3d right = new Vec3d(h.x * ca + v.x * sa, h.y * ca + v.y * sa, h.z * ca + v.z * sa);
        Vec3d up = new Vec3d(-h.x * sa + v.x * ca, -h.y * sa + v.y * ca, -h.z * sa + v.z * ca);
        double hw = p.size * 1.2, hh = p.size * 1.8;
        Vec3d rx = right.multiply(hw), uy = up.multiply(hh);
        int bottom = ColorUtil.withAlpha(col, Math.round(ColorUtil.alpha(col) * 0.95f));
        int top = ColorUtil.withAlpha(col, Math.round(ColorUtil.alpha(col) * 0.5f));
        Render3D.quad(c, Render3D.GLOW,
                p.pos.subtract(rx).subtract(uy), p.pos.add(rx).subtract(uy),
                p.pos.add(rx).add(uy), p.pos.subtract(rx).add(uy),
                bottom, bottom, top, top);
    }

    private static final class P {
        Vec3d pos, vel;
        final float life, size, phase;
        float age;

        P(Vec3d pos, Vec3d vel, float life, float size, float phase) {
            this.pos = pos; this.vel = vel; this.life = life; this.size = size; this.phase = phase;
        }
    }
}
