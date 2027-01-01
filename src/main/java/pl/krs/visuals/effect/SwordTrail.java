package pl.krs.visuals.effect;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.GlowParticles;
import pl.krs.visuals.render.Lines3D;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Light left behind by the blade. The place of the blade is read from the matrices the item is drawn with, so it fits every swing style.
 * In first person the trail lives in the space of the view, like the hand itself; seen from outside it stays in the world.
 */
public class SwordTrail extends Module {
    private static final int FINE = 5;
    private static final int[] RAINBOW = {0xFFFF4D5E, 0xFFFF9A3D, 0xFFFFE14D, 0xFF55E07A, 0xFF4DB8FF, 0xFFA873FF};

    private final ModeSetting mode = add(new ModeSetting("Trail style", "Blade", "Blade", "Fire", "Lightning", "Frost", "Petals", "Shadow", "Squares", "Rainbow"));
    private final ModeSetting items = add(new ModeSetting("Trail items", "Weapons", "Weapons", "Weapons and tools"));
    private final NumberSetting length = add(new NumberSetting("Trail length", 0.28, 0.1, 0.8, 0.02));
    private final NumberSetting width = add(new NumberSetting("Width", 1.0, 0.4, 1.8, 0.05));
    private final NumberSetting brightness = add(new NumberSetting("Brightness", 1.0, 0.3, 1.5, 0.05));
    private final BoolSetting firstPerson = add(new BoolSetting("First person", true));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true).when(this::tinted));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6).when(this::tinted));

    /** The edge of the blade at one moment. */
    private record Cut(Vec3d low, Vec3d tip, long at, double power) {}

    /** A moment of the smoothed trail; life is 1 for the newest and 0 for the oldest. */
    private record Edge(Vec3d low, Vec3d tip, double life, double way) {
        Vec3d at(double k) { return low.lerp(tip, k); }
    }

    private static final class Swing { final List<Cut> cuts = new ArrayList<>(); double dust; Vec3d last; }

    private final Swing hand = new Swing();
    private final Map<Integer, Swing> swings = new HashMap<>();
    private final GlowParticles near = new GlowParticles(), far = new GlowParticles();
    private Object world;
    private static boolean inWorld;

    @Override public void leaveWorld() { super.leaveWorld(); world = null; onDisable(); }

    public SwordTrail() { super("SwordTrail", "Light following your blade, in eight styles.", Category.COMBAT); }

    private boolean tinted() { return mode.is("Blade") || mode.is("Lightning") || mode.is("Shadow") || mode.is("Squares"); }

    @Override
    protected void onDisable() { hand.cuts.clear(); swings.clear(); near.clear(); far.clear(); }

    /** Players are also drawn in the inventory; only those in the world count. */
    public static void world(boolean now) { inWorld = now; }

    private static SwordTrail active() {
        SwordTrail m = ModuleManager.get(SwordTrail.class);
        return m != null && m.isEnabled() && mc.player != null ? m : null;
    }

    private boolean fits(ItemStack s) {
        // the spear and the trident are stabbed or thrown and have their own models
        if (s.isIn(ItemTags.SWORDS) || s.isIn(ItemTags.AXES) || s.isOf(Items.MACE)) return true;
        return items.is("Weapons and tools") && (s.isIn(ItemTags.PICKAXES) || s.isIn(ItemTags.SHOVELS) || s.isIn(ItemTags.HOES));
    }

    // ------------------------------------------------------------------ where the blade is

    /** The item of the first-person hand is about to be drawn. */
    public static void onHand(ItemStack s, MatrixStack matrices, boolean left) {
        SwordTrail m = active();
        if (m == null || !m.firstPerson.isOn() || !m.fits(s)) return;
        float swing = mc.player.getHandSwingProgress(mc.getRenderTickCounter().getTickProgress(false));
        double t = SwingAnimation.progress(swing);
        if (t <= (t == swing ? 0 : 0.2) || t > 0.72) return; // our own swings draw back first
        Matrix4f at = new Matrix4f(RenderSystem.getModelViewStack()).mul(matrices.peek().getPositionMatrix());
        m.add(m.hand, at, left, 25, 1.13f, 3.2f, 1.13f, 0.68f, Vec3d.ZERO, 0.008);
    }

    /** The item of a player seen from outside is about to be drawn. */
    public static void onBody(PlayerEntityRenderState p, ItemStack s, MatrixStack matrices, Arm arm) {
        if (mc.player == null) return;
        boolean own = p.id == mc.player.getId(), dressed = !own && SharedEffects.dressed(p.id);
        SwordTrail m = dressed ? SharedEffects.sword(p.id) : active();
        if (m == null || !inWorld || arm != p.mainArm || p.handSwingProgress <= 0 || p.handSwingProgress > 0.8 || p.invisible || !m.fits(s)) return;
        if (!own && !dressed) return;
        Vector3f[] knife = dressed ? null : Knives.blade(p, s, arm, matrices.peek().getPositionMatrix());
        if (knife != null) {
            Vec3d eye = mc.gameRenderer.getCamera().getCameraPos();
            m.add(m.swings.computeIfAbsent(p.id, k -> new Swing()), eye.add(knife[0].x, knife[0].y, knife[0].z), eye.add(knife[1].x, knife[1].y, knife[1].z), 0.03);
            return;
        }
        m.add(m.swings.computeIfAbsent(p.id, k -> new Swing()), matrices.peek().getPositionMatrix(), arm == Arm.LEFT, 55, 0, 4, 0.5f, 0.85f, mc.gameRenderer.getCamera().getCameraPos(), 0.03);
    }

    /** Repeats the placing of a held item by its model (handheld.json), then takes two points of the blade. */
    private void add(Swing s, Matrix4f at, boolean left, float tilt, float x, float y, float z, float scale, Vec3d origin, double step) {
        Matrix4f q = new Matrix4f(at).translate((left ? -x : x) / 16, y / 16, z / 16).rotate(new Quaternionf().rotationXYZ(0, (float) Math.toRadians(-90), (float) Math.toRadians(tilt))).scale(scale);
        float reach = 0.5f + 0.10f * width.getFloat(), from = 0.5f - 0.62f * width.getFloat();
        Vector3f a = q.transformPosition(new Vector3f(from, from, 0)), b = q.transformPosition(new Vector3f(reach, reach, 0));
        add(s, origin.add(a.x, a.y, a.z), origin.add(b.x, b.y, b.z), step);
    }

    /** The blade of a knife that takes the place of the item ({@link Knives}); at leads to the picture of the hand. */
    static void onKnife(Matrix4f at, Vector3f low, Vector3f tip) {
        SwordTrail m = active();
        if (m == null || !m.firstPerson.isOn()) return;
        Matrix4f q = new Matrix4f(RenderSystem.getModelViewStack()).mul(at);
        Vector3f a = q.transformPosition(new Vector3f(low)), b = q.transformPosition(new Vector3f(tip));
        m.add(m.hand, new Vec3d(a.x, a.y, a.z), new Vec3d(b.x, b.y, b.z), 0.008);
    }

    private void add(Swing s, Vec3d low, Vec3d tip, double step) {
        long now = System.nanoTime();
        Cut last = s.cuts.isEmpty() ? null : s.cuts.getLast();
        if (last != null && now - last.at < 90_000_000L) {
            double moved = last.tip.distanceTo(tip);
            if (moved < step) return;
            // a slow blade leaves nothing
            double speed = moved / Math.max(1e-4, (now - last.at) / 1e9) / (step * 100);
            s.cuts.add(new Cut(low, tip, now, last.power + (MathHelper.clamp(speed * 1.4, 0, 1) - last.power) * 0.6));
        } else s.cuts.add(new Cut(low, tip, now, 0));
    }

    // ------------------------------------------------------------------ drawing

    /** Called at the end of the hand, while its projection is still set. */
    public static void afterHand() {
        SwordTrail m = active();
        if (m == null || !m.firstPerson.isOn()) return;
        MatrixStack view = new MatrixStack();
        view.multiplyPositionMatrix(new Matrix4f(RenderSystem.getModelViewStack()).invert());
        Render3D.Ctx c = new Render3D.Ctx(view, Render3D.buffers(), 1, Vec3d.ZERO);
        c.camRight.set(1, 0, 0);
        c.camUp.set(0, 1, 0);
        m.draw(c, m.hand, m.near, 0.30);
        m.particles(c, m.near, 0.30);
        Render3D.buffers().draw();
    }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        if (world != mc.world) { world = mc.world; swings.clear(); far.clear(); }
        for (Swing s : swings.values()) draw(c, s, far, 1);
        swings.values().removeIf(s -> s.cuts.isEmpty());
        particles(c, far, 1);
    }

    private void particles(Render3D.Ctx c, GlowParticles g, double k) {
        if (g.size() == 0) return;
        switch (mode.get()) {
            case "Petals" -> g.renderQuads(c, 0.9 * k, 0.15, (p, a) -> ColorUtil.withAlpha(p < 0.5 ? 0xFFFF9EC4 : 0xFFFFD3E4, alpha(a)));
            case "Fire" -> g.render(c, -1.2 * k, 0.1, (p, a) -> ColorUtil.withAlpha(p < 0.4 ? 0xFFFFD36B : 0xFFFF7A2A, alpha(a)));
            case "Frost" -> g.renderQuads(c, 2.2 * k, 0.2, (p, a) -> ColorUtil.withAlpha(p < 0.5 ? 0xFFE8FAFF : 0xFF8FD8FF, alpha(a)));
            default -> g.render(c, 0, 0.1, (p, a) -> col(p, a));
        }
    }

    private int alpha(double a) { return (int) (255 * Fx.clamp(a * brightness.get())); }
    private int col(double phase, double a) { return VisualUtil.color(useTheme.isOn(), color, (float) phase * 0.5f, (float) Fx.clamp(a * brightness.get())); }
    private int fixed(int rgb, double a) { return ColorUtil.withAlpha(rgb, alpha(a)); }

    private void draw(Render3D.Ctx c, Swing s, GlowParticles dust, double k) {
        long now = System.nanoTime();
        double life = length.get() * 1e9;
        s.cuts.removeIf(x -> now - x.at > life);
        if (s.cuts.size() < 2) { s.dust = 0; s.last = null; return; }
        // separate swings are separate trails
        for (int from = 0, i = 1; i <= s.cuts.size(); i++) {
            if (i < s.cuts.size() && s.cuts.get(i).power > 0) continue;
            if (i - from >= 3) {
                List<Edge> e = even(smooth(s.cuts.subList(from, i), now, life), 0.05 * k);
                trail(c, e, k);
                if (i == s.cuts.size()) scatter(s, e, dust, k);
            }
            from = i;
        }
    }

    /** More points on a curve through the recorded ones, so a fast swing has no corners. */
    private static List<Edge> smooth(List<Cut> l, long now, double life) {
        List<Edge> out = new ArrayList<>();
        double way = 0;
        Vec3d before = null;
        for (int i = 0; i + 1 < l.size(); i++) {
            Cut a = l.get(Math.max(0, i - 1)), b = l.get(i), d = l.get(i + 1), e = l.get(Math.min(l.size() - 1, i + 2));
            for (int j = 0; j < FINE || j == FINE && i + 2 == l.size(); j++) {
                double f = j / (double) FINE;
                Vec3d tip = curve(a.tip, b.tip, d.tip, e.tip, f);
                if (before != null) way += before.distanceTo(tip);
                before = tip;
                double age = (now - (b.at + (d.at - b.at) * f)) / life, power = b.power + (d.power - b.power) * f;
                out.add(new Edge(curve(a.low, b.low, d.low, e.low, f), tip, Fx.clamp(1 - age) * power, way));
            }
        }
        return out;
    }

    /** The same trail in equal steps, so patterns along it do not depend on the number of frames. Steps count from the blade. */
    private static List<Edge> even(List<Edge> l, double step) {
        double all = l.getLast().way;
        int n = (int) MathHelper.clamp(all / step, 6, 60);
        List<Edge> out = new ArrayList<>();
        for (int i = 0, j = 0; i <= n; i++) {
            double way = all * i / n;
            while (j + 2 < l.size() && l.get(j + 1).way < way) j++;
            Edge a = l.get(j), b = l.get(j + 1);
            double f = b.way - a.way < 1e-9 ? 0 : MathHelper.clamp((way - a.way) / (b.way - a.way), 0, 1);
            out.add(new Edge(a.low.lerp(b.low, f), a.tip.lerp(b.tip, f), a.life + (b.life - a.life) * f, way));
        }
        return out;
    }

    private static Vec3d curve(Vec3d a, Vec3d b, Vec3d c, Vec3d d, double t) {
        double t2 = t * t, t3 = t2 * t;
        return b.multiply(2).add(c.subtract(a).multiply(t)).add(a.multiply(2).subtract(b.multiply(5)).add(c.multiply(4)).subtract(d).multiply(t2))
                .add(b.multiply(3).subtract(c.multiply(3)).add(d).subtract(a).multiply(t3)).multiply(0.5);
    }

    private interface Shade { int at(Edge e, int i); }

    /** A strip of the trail between two heights of the blade. */
    private static void strip(Render3D.Ctx c, List<Edge> l, net.minecraft.client.render.RenderLayer layer, double lo, double hi, Shade low, Shade high) {
        for (int i = 0; i + 1 < l.size(); i++) {
            Edge a = l.get(i), b = l.get(i + 1);
            if (a.life <= 0 && b.life <= 0) continue;
            // the tail gets narrower towards the tip
            double la = hi - (hi - lo) * (0.25 + 0.75 * Math.sqrt(a.life)), lb = hi - (hi - lo) * (0.25 + 0.75 * Math.sqrt(b.life));
            Render3D.quad(c, layer, a.at(la), b.at(lb), b.at(hi), a.at(hi), low.at(a, i), low.at(b, i + 1), high.at(b, i + 1), high.at(a, i));
        }
    }

    private static void line(Render3D.Ctx c, List<Edge> l, double h, double core, double glow, Shade s) {
        Vec3d[] p = new Vec3d[l.size()];
        for (int i = 0; i < p.length; i++) p[i] = l.get(i).at(h);
        Lines3D.path(c, p, core, glow, false, i -> s.at(l.get(i), i));
    }

    private void trail(Render3D.Ctx c, List<Edge> l, double k) {
        var glow = Render3D.GLOW;
        double time = System.nanoTime() / 1e9 % 1000;
        switch (mode.get()) {
            case "Fire" -> {
                strip(c, l, glow, 0.15, 0.75, (e, i) -> fixed(0xFFB3200E, 0), (e, i) -> fixed(0xFFFF5A1E, 0.55 * e.life));
                strip(c, l, glow, 0.6, 1, (e, i) -> fixed(0xFFFF8A2A, 0.15 * e.life), (e, i) -> fixed(0xFFFFD766, 0.95 * e.life));
                // tongues licking outwards from the edge
                for (int i = 2; i + 2 < l.size(); i += 2) {
                    Edge a = l.get(i - 2), e = l.get(i), b = l.get(i + 2);
                    double wave = 0.5 + 0.5 * Math.sin(i * 2.3 + time * 21), h = (0.12 + 0.30 * wave) * Math.min(1, (1 - e.life) * 3 + 0.2);
                    Vec3d top = e.tip.add(e.tip.subtract(e.low).multiply(h)).add(0, 0.10 * k * (1 - e.life), 0);
                    int foot = fixed(0xFFFF9A2E, 0.7 * e.life), end = fixed(0xFFE0301A, 0);
                    Render3D.quad(c, glow, a.at(0.97), e.at(0.97), top, top, foot, foot, end, end);
                    Render3D.quad(c, glow, e.at(0.97), b.at(0.97), top, top, foot, foot, end, end);
                }
                line(c, l, 1, 0.006 * k, 0.05 * k, (e, i) -> fixed(0xFFFFF0B0, e.life));
            }
            case "Lightning" -> {
                strip(c, l, glow, 0.3, 1, (e, i) -> col(0, 0), (e, i) -> col(i * 0.01, 0.22 * e.life));
                long beat = System.nanoTime() / 45_000_000L;
                for (int b = 0; b < 3; b++) {
                    int band = b;
                    Vec3d[] p = new Vec3d[(l.size() + 1) / 2];
                    for (int i = 0; i < p.length; i++) {
                        Edge e = l.get(i * 2);
                        double n = HatModel.noise(i, band, (int) beat) - 0.5;
                        p[i] = e.at((band == 0 ? 0.97 : band == 1 ? 0.68 : 0.42) + n * 0.26);
                    }
                    Lines3D.path(c, p, (band == 0 ? 0.008 : 0.005) * k, (band == 0 ? 0.06 : 0.035) * k, false, i -> {
                        double a = l.get(Math.min(l.size() - 1, i * 2)).life;
                        return i % 3 == 0 ? fixed(0xFFFFFFFF, a) : col(0.3 * band, a);
                    });
                }
                for (int i = 4; i < l.size(); i += 7) {
                    Edge e = l.get(i);
                    if (HatModel.noise(i, 7, (int) beat) > 0.55f) Fx.bolt(c, e.at(0.4), e.at(1.15), 5, 0.05 * k, beat * 31 + i, 0.004 * k, 0.03 * k, fixed(0xFFFFFFFF, 0.8 * e.life));
                }
            }
            case "Frost" -> {
                strip(c, l, glow, 0.2, 1, (e, i) -> fixed(0xFF3C8FD8, 0.04 * e.life), (e, i) -> fixed(0xFF9FE4FF, 0.60 * e.life));
                line(c, l, 1, 0.007 * k, 0.045 * k, (e, i) -> fixed(0xFFF2FCFF, e.life));
                // thorns of ice along the edge
                for (int i = 3; i + 1 < l.size(); i += 4) {
                    Edge a = l.get(i - 1), e = l.get(i), b = l.get(i + 1);
                    double h = 0.10 + 0.20 * HatModel.noise(i, 3, 5);
                    Vec3d top = e.at(1 + h);
                    int foot = fixed(0xFFD8F5FF, 0.85 * e.life), end = fixed(0xFF8FD8FF, 0.35 * e.life);
                    Render3D.quad(c, glow, a.tip, b.tip, top, top, foot, foot, end, end);
                }
            }
            case "Petals" -> {
                strip(c, l, glow, 0.35, 1, (e, i) -> fixed(0xFFFF6FA8, 0), (e, i) -> fixed(0xFFFF9EC4, 0.38 * e.life));
                line(c, l, 1, 0.005 * k, 0.035 * k, (e, i) -> fixed(0xFFFFE3EE, 0.9 * e.life));
                line(c, l, 0.7, 0.003 * k, 0.02 * k, (e, i) -> fixed(0xFFFF9EC4, 0.6 * e.life));
            }
            case "Shadow" -> {
                strip(c, l, Render3D.QUADS, 0.1, 1.04, (e, i) -> (int) (40 * e.life) << 24 | 0x0B0712, (e, i) -> (int) (225 * Math.min(1, e.life * 1.3)) << 24 | 0x08040E);
                line(c, l, 1.05, 0.006 * k, 0.07 * k, (e, i) -> col(i * 0.01, 0.95 * e.life));
                line(c, l, 0.62 + 0.04 * Math.sin(time * 9), 0.003 * k, 0.03 * k, (e, i) -> col(0.6, 0.5 * e.life));
            }
            case "Squares" -> {
                // whole squares that go out one by one
                int rows = 7;
                for (int i = 0; i + 2 < l.size(); i += 2) {
                    Edge a = l.get(i), b = l.get(i + 2);
                    for (int r = 0; r < rows; r++) {
                        double n = HatModel.noise(i, r, 9), lo = 0.25 + r * 0.8 / rows, hi = lo + 0.8 / rows * 0.86;
                        if (n > a.life * 1.25 * (0.35 + 0.65 * r / rows) + 0.05) continue;
                        Vec3d e0 = a.at(lo), e1 = b.at(lo).lerp(e0, 0.14), e3 = a.at(hi), e2 = b.at(hi).lerp(e3, 0.14);
                        int q = n < 0.12 ? fixed(0xFFFFFFFF, 0.9 * a.life) : col(r * 0.15, (0.35 + 0.55 * r / rows) * Math.min(1, a.life * 1.6));
                        Render3D.quad(c, glow, e0, e1, e2, e3, q, q, q, q);
                    }
                }
            }
            case "Rainbow" -> {
                for (int b = 0; b < 6; b++) {
                    int rgb = RAINBOW[5 - b];
                    double lo = 0.28 + b * 0.12;
                    for (int i = 0; i + 1 < l.size(); i++) {
                        Edge a = l.get(i), e = l.get(i + 1);
                        int ca = fixed(rgb, 0.72 * Math.min(1, a.life * 1.5)), ce = fixed(rgb, 0.72 * Math.min(1, e.life * 1.5));
                        Render3D.quad(c, glow, a.at(lo), e.at(lo), e.at(lo + 0.12), a.at(lo + 0.12), ca, ce, ce, ca);
                    }
                }
                line(c, l, 1, 0.004 * k, 0.03 * k, (e, i) -> fixed(0xFFFFFFFF, 0.8 * e.life));
            }
            default -> {
                strip(c, l, glow, 0.05, 1, (e, i) -> col(i * 0.012, 0), (e, i) -> col(i * 0.012, 0.50 * e.life));
                strip(c, l, glow, 0.72, 1, (e, i) -> col(i * 0.012, 0), (e, i) -> fixed(0xFFFFFFFF, 0.55 * e.life * e.life));
                line(c, l, 1, 0.007 * k, 0.055 * k, (e, i) -> ColorUtil.lerp(col(i * 0.012, e.life), fixed(0xFFFFFFFF, e.life), 0.6f));
            }
        }
    }

    /** Petals, embers and the like leave the blade by the way it has gone, not by the frame. */
    private void scatter(Swing s, List<Edge> l, GlowParticles dust, double k) {
        double every = switch (mode.get()) { case "Petals" -> 0.10; case "Fire" -> 0.12; case "Frost" -> 0.14; case "Lightning", "Squares" -> 0.30; default -> 0; } * k;
        if (every == 0) return;
        var r = ThreadLocalRandom.current();
        Edge e = l.getLast(), b = l.get(Math.max(0, l.size() - 1 - FINE));
        if (s.last != null) s.dust += Math.min(e.tip.distanceTo(s.last), every * 6);
        s.last = e.tip;
        Vec3d way = e.tip.subtract(b.tip).normalize();
        boolean petals = mode.is("Petals") || mode.is("Frost");
        for (int i = 0; s.dust > every && i < 6; i++) {
            s.dust -= every;
            Vec3d v = way.multiply((0.4 + r.nextDouble() * 0.9) * k).add(new Vec3d(r.nextGaussian(), r.nextGaussian() + 0.3, r.nextGaussian()).multiply(0.35 * k));
            dust.spawn(b.tip.lerp(e.tip, r.nextDouble()).lerp(e.low, r.nextDouble() * 0.4), v, petals ? 0.9f : 0.45f, (float) ((petals ? 0.030 : 0.045) * k), r.nextFloat());
        }
    }
}
