package pl.krs.visuals.effect;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import pl.krs.visuals.bridge.Bridges;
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
import java.util.List;
import java.util.Random;

/**
 * A short scene played in place of a defeated player's body. Purely a picture on this computer: nothing is sent to the server, the camera
 * and the controls stay free. Other people with this mod see a scene too, because their own game notices the same death; with "Random"
 * the choice depends only on the victim and the world's clock, so it is normally the same one for everybody.
 */
public class Fatality extends Module {
    private static final String[] ALL = {"Giant sword", "Anvil", "Jaws", "Meteor", "Ice prison", "Black hole", "Thunderstorm", "Ascension", "Limb ripper", "Heart ripper", "Head ripper", "Split in half", "Thousand cuts", "Torn by chains",
            "Hellfire", "Spinning blade", "Dragon bite", "Two shadows", "Spike pit", "Bone breaker", "Giant fist", "Meat grinder", "Kraken", "Guillotine"};
    /** The ones with the coloured splash; they need more time. */
    private static final java.util.Set<String> BRUTAL = java.util.Set.copyOf(java.util.List.of(ALL).subList(8, ALL.length));
    /** The scenes are written for this many seconds and stretched to the chosen length. */
    private static final double LENGTH = 3.2;

    private final ModeSetting mode = add(new ModeSetting("Fatality", "Random", java.util.stream.Stream.concat(java.util.stream.Stream.of("Random"), java.util.Arrays.stream(ALL)).toArray(String[]::new)));
    private final ModeSetting who = add(new ModeSetting("Whose kills", "Everyone nearby", "Everyone nearby", "Only mine"));
    private final BoolSetting mobs = add(new BoolSetting("Mobs too", false).when(() -> Deaths.MOBS));
    private final NumberSetting size = add(new NumberSetting("Size", 1, 0.6, 1.8, 0.05));
    private final NumberSetting duration = add(new NumberSetting("Duration", 3.2, 2, 6, 0.1));
    private final NumberSetting volume = add(new NumberSetting("Volume", 0.6, 0, 1, 0.05));
    private final ColorSetting splash = add(new ColorSetting("Splash colour", 0xFFC4122A).when(() -> mode.is("Random") || BRUTAL.contains(mode.get())));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6, true));

    private final Finishers brutal = new Carnage(this);
    private final List<Show> shows = new ArrayList<>();
    private final GlowParticles glow = new GlowParticles(), fire = new GlowParticles();
    private final Debris debris = new Debris();

    static final class Show {
        String kind;
        Vec3d feet;
        float yaw;
        double height, width;
        Figure figure, killer;
        Look look;
        int light;
        long start = System.nanoTime(), seed;
        double before;
        int step;
    }

    public Fatality() {
        super("Fatality", "A scene in place of a defeated player. Only a picture, nothing is sent to the server.", Category.COMBAT);
    }

    @Override
    protected void onDisable() {
        shows.clear();
        glow.clear();
        fire.clear();
        debris.clear();
    }

    /** True when a scene plays, so the ordinary defeat effect stays quiet. */
    static boolean onDeath(LivingEntity e, boolean mine) {
        Fatality m = ModuleManager.get(Fatality.class);
        if (m == null || !m.isEnabled()) return false;
        boolean player = Figure.fits(e); // a mannequin too
        if (!mine && (!player || m.who.is("Only mine")) || !player && !(Deaths.MOBS && m.mobs.isOn())) return false;
        if (e.squaredDistanceTo(mc.player) > 64 * 64) return false;
        m.play(e, mine);
        return true;
    }

    /** The scene of another player, in their colours; only the volume is that of whoever watches. */
    void playFor(LivingEntity e) {
        Fatality own = ModuleManager.get(Fatality.class);
        if (own != null) volume.set(own.volume.get());
        play(e, false);
    }

    private void play(LivingEntity e, boolean mine) {
        Show s = new Show();
        // the same victim at the same time gives the same scene in every game that runs this mod
        s.seed = e.getUuid().getLeastSignificantBits() * 31 + mc.world.getTime() / 100;
        s.kind = mode.is("Random") ? ALL[new Random(s.seed * 0x9E3779B97F4A7C15L).nextInt(ALL.length)] : mode.get();
        s.feet = Fx.ground(e.getEntityPos());
        s.yaw = e.bodyYaw;
        // turned so that neither of the two stands in front of the other for whoever watches
        double turn = switch (s.kind) { case "Heart ripper" -> 68; case "Head ripper" -> 38; case "Split in half" -> 14; case "Thousand cuts", "Torn by chains", "Two shadows" -> 0; case "Hellfire" -> 54; case "Spike pit" -> 74; case "Dragon bite" -> 70; case "Spinning blade" -> 118; case "Bone breaker" -> 30; case "Giant fist" -> 28; case "Meat grinder" -> 16; case "Kraken" -> 20; case "Guillotine" -> 12; default -> -1; };
        if (turn >= 0) {
            Vec3d eye = mc.gameRenderer.getCamera().getCameraPos();
            s.yaw = (float) (Math.toDegrees(Math.atan2(s.feet.x - eye.x, eye.z - s.feet.z)) + turn);
        }
        s.height = e.getHeight();
        s.width = e.getWidth();
        s.look = Look.of(e);
        if (Figure.fits(e)) { s.figure = new Figure(e); s.figure.yaw = s.yaw; s.height = 1.85; }
        var source = e.getRecentDamageSource();
        if (mine) s.killer = new Figure(mc.player);
        else if (source != null && source.getAttacker() instanceof AbstractClientPlayerEntity k && !k.isInvisible()) s.killer = new Figure(k);
        Deaths.hide(e);
        if (shows.size() >= 5) shows.remove(0);
        shows.add(s);
    }

    int col(double phase, double alpha) { return VisualUtil.color(useTheme.isOn(), color, (float) phase, (float) alpha); }
    int accent() { return useTheme.isOn() ? Bridges.STYLE.accent(0) : color.get(0); }
    private static int white(int c, double k) { return ColorUtil.lerp(c, ColorUtil.withAlpha(0xFFFFFF, c >>> 24), (float) k); }
    void sound(Show s, net.minecraft.sound.SoundEvent e, double v, double pitch) { Fx.sound(s.feet, e, v * volume.get(), pitch); }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        debris.render(c);
        shows.removeIf(s -> time(s) > LENGTH);
        for (Show s : shows) {
            double t = time(s), k = size.get();
            s.light = bright(Fx.light(s.feet.add(0, 0.6, 0)));
            switch (s.kind) {
                case "Anvil" -> anvil(c, s, t, k);
                case "Jaws" -> jaws(c, s, t, k);
                case "Meteor" -> meteor(c, s, t, k);
                case "Ice prison" -> ice(c, s, t, k);
                case "Black hole" -> hole(c, s, t, k);
                case "Thunderstorm" -> storm(c, s, t, k);
                case "Ascension" -> ascension(c, s, t, k);
                case "Limb ripper" -> limbs(c, s, t, k);
                case "Heart ripper" -> brutal.heart(c, s, t, k);
                case "Head ripper" -> brutal.head(c, s, t, k);
                case "Split in half" -> brutal.split(c, s, t, k);
                case "Thousand cuts" -> brutal.cuts(c, s, t, k);
                case "Torn by chains" -> brutal.chains(c, s, t, k);
                case "Hellfire", "Spinning blade", "Dragon bite", "Two shadows", "Spike pit", "Bone breaker", "Giant fist", "Meat grinder", "Kraken", "Guillotine" -> brutal.play(c, s, t, k);
                default -> sword(c, s, t, k);
            }
            s.before = t;
        }
        glow.render(c, 2.5, 0.2, (ph, a) -> col(ph, a));
        fire.render(c, -0.6, 0.12, (ph, a) -> ColorUtil.withAlpha(ph < 0.5f ? ColorUtil.lerp(0xFFFFE08A, 0xFFFF9A2E, ph * 2) : ColorUtil.lerp(0xFFFF9A2E, 0xFFD8331A, ph * 2 - 1), a));
    }

    // ------------------------------------------------------------------ shared pieces

    /** Position in the scene; the one with three pulls needs more time. */
    private double time(Show s) { return (System.nanoTime() - s.start) / 1e9 * LENGTH / duration.get() / (BRUTAL.contains(s.kind) ? 1.4 : 1); }

    /** Enough light to follow the scene at night. */
    private static int bright(int light) { return Math.max(light & 0xFFFF, 0xA0) | light & 0xFFFF0000; }

    /** True once, in the first frame after this moment. */
    static boolean at(Show s, double t, double moment) { return s.before < moment && t >= moment; }

    /** The figure, or cubes in the colours of a mob. */
    void body(Render3D.Ctx c, Show s, Vec3d feet, Figure.Warp warp) {
        if (s.figure != null) { s.figure.draw(c, feet, 1, s.light, warp); return; }
        // a mob has no skin to cut up, so a block in its colours takes its place
        Random r = new Random(s.seed);
        double w = Math.max(0.5, s.width) / 4, h = s.height / Math.max(4, Math.round(s.height / w));
        int rows = (int) Math.round(s.height / h);
        for (int y = 0; y < rows; y++) for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) {
            int rgb = s.look.colors()[r.nextInt(s.look.colors().length)];
            if (x > 0 && x < 3 && z > 0 && z < 3 && y > 0 && y < rows - 1) continue;
            Figure.Move v = new Figure.Move();
            v.k = 1;
            if (warp != null) {
                Figure.Cell cell = new Figure.Cell();
                cell.x = (float) ((x - 1.5) * w / Figure.PIXEL); cell.y = (float) ((y + 0.5) * h / Figure.PIXEL); cell.z = (float) ((z - 1.5) * w / Figure.PIXEL);
                cell.rnd = r.nextFloat();
                warp.at(cell, v);
            }
            if (v.k <= 0.02) continue;
            Vec3d off = new Vec3d((x - 1.5) * w, (y + 0.5) * h, (z - 1.5) * w).add(new Vec3d(v.x, v.y, v.z).multiply(Figure.PIXEL));
            Fx.model(c, PLAIN, feet.add(off), new Quaternionf(), Math.max(w, h) * v.k, s.light, rgb, 255);
        }
    }

    static final HatModel PLAIN = new HatModel().box(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5, (d, u, v, w, h) -> HatModel.accent(255));

    void shatter(Show s, Vec3d feet, double speed, double up, double life, int tint) {
        if (s.figure != null) { s.figure.shatter(debris, feet, 1, speed, up, life, tint); return; }
        Random r = new Random();
        for (int i = 0; i < 110; i++) {
            Vec3d at = feet.add((r.nextDouble() - 0.5) * s.width, r.nextDouble() * s.height, (r.nextDouble() - 0.5) * s.width);
            Vec3d v = at.subtract(feet).multiply(1.6, 0, 1.6).add(0, up, 0).add(debris.direction(0.1).multiply(0.7)).multiply(speed * (0.5 + r.nextDouble()));
            Debris.Piece p = s.look.dress(debris.add(at, v, 0.09 + r.nextDouble() * 0.08, life * (0.6 + r.nextDouble() * 0.8)), r);
            if (tint != 0xFFFFFF) p.rgb = ColorUtil.lerp(p.rgb, tint | 0xFF000000, 0.6f);
        }
    }

    private void rocks(Show s, int n, double speed, double spread, int... colors) {
        Random r = new Random();
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2, q = spread * (0.4 + r.nextDouble() * 0.6);
            Vec3d v = new Vec3d(Math.cos(a) * speed * 0.6, speed * (0.6 + r.nextDouble() * 0.7), Math.sin(a) * speed * 0.6).multiply(0.5 + r.nextDouble() * 0.6);
            debris.add(s.feet.add(Math.cos(a) * q, 0.1, Math.sin(a) * q), v, 0.07 + r.nextDouble() * 0.13, 1 + r.nextDouble()).rgb = colors[r.nextInt(colors.length)];
        }
    }

    /** Low puffs rolling outwards over the ground. */
    void dust(Show s, int n, double speed, int rgb) {
        Random r = new Random();
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n + r.nextDouble() * 0.3;
            Debris.Piece p = debris.add(s.feet.add(Math.cos(a) * 0.4, 0.1 + r.nextDouble() * 0.15, Math.sin(a) * 0.4),
                    new Vec3d(Math.cos(a), 0.12 + r.nextDouble() * 0.25, Math.sin(a)).multiply(speed * (0.6 + r.nextDouble() * 0.6)), 0.13 + r.nextDouble() * 0.16, 0.6 + r.nextDouble() * 0.5);
            p.gravity = 0; p.drag = 0.02f; p.spin *= 0.3f;
            p.rgb = HatModel.shade(rgb, 0.85f + r.nextFloat() * 0.3f);
        }
    }

    private static void shake(Figure f, double t, double strength) {
        f.tiltZ[Figure.BODY] = 0;
        f.tiltX[Figure.RIGHT_ARM] = (float) (Math.sin(t * 46) * 7 * strength);
        f.tiltX[Figure.LEFT_ARM] = (float) (Math.sin(t * 46 + 2) * 7 * strength);
        f.tiltZ[Figure.HEAD] = (float) (Math.sin(t * 39) * 4 * strength);
    }

    /** The stand-in looks up and raises its arms against what is coming. */
    private static void lookUp(Figure f, double k) {
        f.tiltX[Figure.HEAD] = (float) (28 * k);
        f.tiltX[Figure.RIGHT_ARM] += (float) (128 * k);
        f.tiltX[Figure.LEFT_ARM] += (float) (118 * k);
        f.tiltZ[Figure.RIGHT_ARM] = (float) (14 * k);
        f.tiltZ[Figure.LEFT_ARM] = (float) (-14 * k);
    }

    // ------------------------------------------------------------------ scenes

    private void sword(Render3D.Ctx c, Show s, double t, double k) {
        double hit = 0.95, scale = 0.125 * k, fall = Fx.in(Fx.part(t, 0.72, hit)), end = Fx.part(t, 2.45, 3.15);
        // the tip ends up in the ground
        double y = 16.5 * scale - 0.5 * k + (1 - fall) * (5.2 * k + 0.12 * Math.sin(t * 4)) + Fx.in(end) * 2.5;
        double ring = Fx.out(t / 0.5) * (1 - Fx.part(t, 1, 1.5));
        if (ring > 0) {
            Render3D.glowRing(c, s.feet.x, s.feet.y + 0.04, s.feet.z, 1.15 * k * ring, 0.02, 0.12, 48, i -> col(i / 1000.0 + t * 0.4, ring));
            Render3D.glowRing(c, s.feet.x, s.feet.y + 0.05, s.feet.z, 0.75 * k * ring * (1 - 0.3 * Fx.part(t, 0.4, hit)), 0.012, 0.08, 40, i -> col(i / 1000.0 - t * 0.4, ring));
        }
        if (t < hit) {
            if (s.figure != null) { shake(s.figure, t, Fx.part(t, 0.1, 0.5)); lookUp(s.figure, Fx.out(Fx.part(t, 0.25, 0.6))); }
            body(c, s, s.feet, null);
        }
        if (at(s, t, 0.05)) sound(s, SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.7, 1.3);
        if (at(s, t, hit)) {
            shatter(s, s.feet, 3.2, 0.9, 1.6, 0xFFFFFF);
            rocks(s, 34, 4.5, 0.8 * k, 0xFF6B6E76, 0xFF4E5159, 0xFF85888F);
            dust(s, 26, 5, 0xB9BDC6);
            glow.burst(s.feet.add(0, 0.5, 0), 50, 6, 1.1f, 0.12f);
            sound(s, SoundEvents.ITEM_TRIDENT_THUNDER.value(), 0.35, 1.5);
            sound(s, SoundEvents.BLOCK_ANVIL_LAND, 0.6, 0.6);
        }
        double trail = Fx.part(t, 0.72, hit) * (1 - Fx.part(t, hit, 1.35));
        if (trail > 0) Lines3D.line(c, s.feet.add(0, 0.2, 0), s.feet.add(0, 9 * k, 0), 0.03 * trail, 0.55 * k * trail, col(0, trail), col(0.4, 0));
        Fx.shockwave(c, s.feet, 4 * k, (t - hit) / 0.7, 0.8 * k, i -> col(i / 1000.0, 1));
        double shiver = t > hit ? Math.exp(-(t - hit) * 6) * Math.sin(t * 60) * 0.06 : 0;
        int alpha = (int) (255 * Math.min(Fx.part(t, 0.1, 0.5), 1 - end));
        Quaternionf q = new Quaternionf().rotationY((float) Math.toRadians(180 - s.yaw)).rotateZ((float) (Math.PI + shiver));
        Vec3d at = s.feet.add(0, y, 0);
        Fx.model(c, Shapes.GREAT_SWORD, at, q, scale, Fx.FULL, accent(), alpha);
        Render3D.glowDot(c, at.x, at.y + 2 * scale, at.z, 1.5 * k, col(0, 0.22 * alpha / 255.0));
        if (t > hit + 0.1 && t < 3 && (int) (t * 26) != (int) (s.before * 26)) glow.spawn(s.feet.add(debris.direction(0).multiply(0.5 * k)).add(0, 0.8 * k, 0), new Vec3d(0, 1.8 + end * 3, 0), 0.9f, 0.07f, (float) Math.random());
    }

    private void anvil(Render3D.Ctx c, Show s, double t, double k) {
        double hit = 0.8, fall = Fx.part(t, 0.3, hit), scale = 0.085 * k;
        fall *= fall;
        double shade = Fx.part(t, 0.05, hit);
        // a shadow growing around the victim
        if (t < hit) Render3D.ring(c, Render3D.QUADS, s.feet.x, s.feet.y + 0.02, s.feet.z, 0, 0.75 * k * shade, 28, i -> (int) (130 * shade) << 24);
        double flat = Fx.part(t, hit, hit + 0.05), pop = Fx.part(t, 2.5, 2.6);
        if (pop < 1) {
            if (s.figure != null) {
                Figure f = s.figure;
                if (t < hit) { f.tiltX[Figure.HEAD] = (float) (30 * Fx.out(Fx.part(t, 0.35, 0.65))); shake(f, t, 0.3); }
                else { java.util.Arrays.fill(f.tiltX, 0); f.tiltZ[Figure.RIGHT_ARM] = f.tiltZ[Figure.LEFT_ARM] = 0; f.tiltZ[Figure.HEAD] = 0; }
                f.tall = (float) (1 - 0.94 * flat);
                f.broad = (float) (1 + 1.1 * flat);
                f.draw(c, s.feet, 1, s.light, null);
            } else {
                body(c, s, s.feet, flat == 0 ? null : (q, m) -> { m.y = -q.y * 0.95f * (float) flat; m.x = q.x * (float) flat; m.z = q.z * (float) flat; });
            }
        }
        if (at(s, t, hit)) {
            dust(s, 34, 6.5, 0xC9C4BA);
            rocks(s, 18, 3.4, 0.8 * k, 0xFF6B6E76, 0xFF4E5159);
            sound(s, SoundEvents.BLOCK_ANVIL_LAND, 1, 0.8);
        }
        Fx.shockwave(c, s.feet, 2.8 * k, (t - hit) / 0.5, 0.3, i -> col(i / 1000.0, 0.9));
        double b = t - hit, bounce = b > 0 ? Math.abs(Math.sin(b * 9)) * 0.35 * Math.exp(-b * 5) : 0, tilt = b > 0 ? Math.exp(-b * 3.5) * Math.sin(b * 16) * 0.16 : 0;
        double leave = Fx.part(t, 2.5, 2.75);
        Vec3d at = s.feet.add(0, (1 - fall) * 7.5 * k + bounce + 0.1 * flat, 0);
        Quaternionf q = Fx.facing(s.yaw + 78).rotateZ((float) (tilt + (1 - fall) * 0.12));
        if (t > 0.25 && leave < 1) Fx.model(c, Shapes.ANVIL, at, q, scale * (1 - Fx.in(leave)), s.light, -1, 255);
        // dizzy little stars
        double seen = Fx.pop(Fx.part(t, 1.1, 1.3)) * (1 - Fx.part(t, 2.35, 2.5));
        if (seen > 0.02) for (int i = 0; i < 5; i++) {
            double a = t * 4.5 + i * Math.PI * 2 / 5;
            Vec3d p = s.feet.add(Math.cos(a) * 0.75 * k, 16 * scale + 0.3 + 0.07 * Math.sin(t * 7 + i * 2), Math.sin(a) * 0.75 * k);
            Fx.model(c, Shapes.STAR, p, new Quaternionf().rotationY((float) (-a + t * 3)), 0.034 * k * seen, Fx.FULL, -1, 255);
        }
        if (at(s, t, 2.55)) { glow.burst(s.feet.add(0, 0.6, 0), 45, 4, 1, 0.1f); dust(s, 22, 3.4, 0xE6E2DA); shatter(s, s.feet, 1.8, 1.5, 0.8, 0xFFFFFF); sound(s, SoundEvents.ENTITY_ITEM_PICKUP, 0.8, 0.6); }
    }

    private void jaws(Render3D.Ctx c, Show s, double t, double k) {
        double bite = 0.92, scale = 0.082 * k, up = Fx.pop(Fx.part(t, 0.15, 0.6)), down = Fx.in(Fx.part(t, 2.3, 2.95));
        double open = 46;
        if (t > 0.72) open = 46 + 10 * Fx.part(t, 0.72, 0.84) - 60 * Fx.in(Fx.part(t, 0.84, bite));
        // chews twice more
        for (double m : new double[]{1.3, 1.75}) open += 20 * Math.sin(Math.PI * Fx.part(t, m - 0.2, m + 0.06));
        if (at(s, t, 0.12)) { rocks(s, 30, 3.6, 1.1 * k, 0xFF6B6E76, 0xFF4E5159, 0xFF3B2B4A); dust(s, 20, 3, 0x9A96A0); sound(s, SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, 0.8, 0.6); }
        if (t < bite) {
            if (s.figure != null) { shake(s.figure, t, 1); s.figure.tiltX[Figure.HEAD] = -20; }
            body(c, s, s.feet, null);
        }
        if (at(s, t, bite)) {
            shatter(s, s.feet, 2.1, 1.7, 1.5, 0xFFFFFF);
            glow.burst(s.feet.add(0, 1.2 * k, 0), 40, 5, 0.9f, 0.1f);
            sound(s, SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, 1, 0.6);
        }
        for (double m : new double[]{1.36, 1.81}) if (at(s, t, m)) { shatter(s, s.feet.add(0, 0.6, 0), 1.3, 1.6, 0.8, 0xFFFFFF); sound(s, SoundEvents.ENTITY_GENERIC_EAT.value(), 0.9, 0.6); }
        if (at(s, t, 2.35)) { sound(s, SoundEvents.ENTITY_PLAYER_BURP, 0.9, 0.7); dust(s, 22, 2.6, 0x9A96A0); }
        Render3D.glowRing(c, s.feet.x, s.feet.y + 0.04, s.feet.z, 1.25 * k * Math.min(1, up), 0.03, 0.25, 48, i -> col(i / 1000.0 + t * 0.3, (1 - down) * Math.min(1, up)));
        double squash = up - down;
        if (squash <= 0.01) return;
        for (int i = 0; i < 2; i++) {
            Quaternionf q = Fx.facing(s.yaw).rotateY((float) (Math.PI / 2 + i * Math.PI)).rotateX((float) Math.toRadians(open));
            double a = Math.toRadians(180 - s.yaw) + Math.PI / 2 + i * Math.PI;
            // the hinge stands behind the half that faces the victim
            Vec3d at = s.feet.add(Math.sin(a) * 0.5 * k, (squash - 1) * 27 * scale, Math.cos(a) * 0.5 * k);
            Fx.model(c, Shapes.JAW, at, q, scale, s.light, accent(), 255);
        }
    }

    private void meteor(Render3D.Ctx c, Show s, double t, double k) {
        double hit = 1.05, u = Fx.part(t, 0, hit), a = Math.toRadians(s.yaw) + 0.9, scale = 0.15 * k;
        Vec3d from = new Vec3d(Math.cos(a) * 8, 13, Math.sin(a) * 8).multiply(k), at = s.feet.add(from.multiply(1 - u * u)).add(0, 0.5 * k, 0);
        if (t < hit) {
            if (s.figure != null) { lookUp(s.figure, Fx.out(Fx.part(t, 0.2, 0.55))); }
            body(c, s, s.feet, null);
            double warn = 0.5 + 0.5 * Math.sin(t * 22);
            Render3D.glowRing(c, s.feet.x, s.feet.y + 0.04, s.feet.z, 1.5 * k * (1.2 - 0.2 * u), 0.02, 0.14, 48, i -> ColorUtil.withAlpha(0xFF5A2A, (float) (u * (0.45 + 0.55 * warn))));
            Vec3d back = from.normalize();
            Lines3D.line(c, at, at.add(back.multiply(5 * k)), 0.2 * k, 0.75 * k, 0xCCFF9A2E, 0x00D8331A);
            Lines3D.line(c, at, at.add(back.multiply(3 * k)), 0.1 * k, 0.4 * k, 0xFFFFE9A8, 0x00FF9A2E);
            Render3D.glowDot(c, at.x, at.y, at.z, 1.9 * k, 0x80FF7A2A);
            for (int i = 0; i < 3; i++) fire.spawn(at.add(debris.direction(0).multiply(0.6 * k)), back.multiply(3).add(debris.direction(0).multiply(0.8)), 0.6f, (float) (0.2 * k), (float) Math.random());
        }
        if (at(s, t, 0.03)) sound(s, SoundEvents.ENTITY_BLAZE_SHOOT, 0.8, 0.5);
        if (at(s, t, hit)) {
            shatter(s, s.feet, 4.2, 1.5, 1.5, 0xB08A78);
            rocks(s, 60, 6.5, 1 * k, 0xFF3D3235, 0xFF57484A, 0xFFE8541A, 0xFFFFB02E, 0xFF6A5A5A);
            dust(s, 40, 8, 0x6B5F5C);
            fire.burst(s.feet.add(0, 0.6, 0), 130, 8, 1.3f, 0.3f);
            sound(s, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1, 0.7);
        }
        double b = t - hit;
        if (b > 0) {
            double flash = 1 - Fx.part(b, 0, 0.35);
            if (flash > 0) Render3D.glowDot(c, s.feet.x, s.feet.y + 0.8, s.feet.z, 4.5 * k * (1.2 - flash * 0.4), ColorUtil.withAlpha(0xFFE9B0, (float) (flash * flash)));
            Fx.shockwave(c, s.feet, 5.5 * k, b / 0.7, 1.2 * k, i -> 0xFFFF8A35);
            Fx.shockwave(c, s.feet, 3.6 * k, (b - 0.12) / 0.7, 0.6 * k, i -> col(i / 1000.0, 1));
            double cool = 1 - Fx.part(b, 0.9, 2), sink = Fx.in(Fx.part(t, 2.65, 3.15));
            // a crater rim of broken slabs, and the half-buried core
            Random r = new Random(s.seed);
            for (int i = 0; i < 11; i++) {
                double q = i * Math.PI * 2 / 11 + r.nextDouble() * 0.2, rad = (1.15 + r.nextDouble() * 0.25) * k;
                Quaternionf rot = new Quaternionf().rotationY((float) -q).rotateZ((float) (-0.5 - r.nextDouble() * 0.5)).rotateX((float) (r.nextDouble() - 0.5));
                Fx.model(c, Shapes.ROCK, s.feet.add(Math.cos(q) * rad, (Fx.pop(b / 0.2) - 1) * 0.4 - sink * 0.6, Math.sin(q) * rad), rot, 0.052 * k * (0.7 + r.nextDouble() * 0.6), s.light, -1, 255);
            }
            Fx.model(c, Shapes.METEOR, s.feet.add(0, 0.12 * k - sink * 1.1 * k, 0), new Quaternionf().rotationXYZ(0.5f, 0.9f, 0.3f), scale * 0.75, cool > 0.3 ? Fx.FULL : s.light, -1, 255);
            Render3D.band(c, s.feet.x, s.feet.y + 0.03, s.feet.z, 0, 1.3 * k, 0.75f * (float) cool, 0f, 40, i -> 0xFFFF6A24);
            if (cool > 0 && (int) (t * 30) != (int) (s.before * 30)) fire.spawn(s.feet.add(debris.direction(0).multiply(0.8 * k)).add(0, 0.3, 0), new Vec3d(0, 1.6, 0), 0.9f, 0.12f, (float) Math.random());
        } else Fx.model(c, Shapes.METEOR, at, new Quaternionf().rotationXYZ((float) (t * 5), (float) (t * 3), 0), scale, Fx.FULL, -1, 255);
    }

    private void ice(Render3D.Ctx c, Show s, double t, double k) {
        double burst = 2.35, cold = Fx.part(t, 0.15, 0.95);
        if (at(s, t, 0.05)) sound(s, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1, 0.6);
        if (at(s, t, 0.5)) sound(s, SoundEvents.BLOCK_GLASS_PLACE, 1, 0.6);
        if (at(s, t, 1.75) || at(s, t, 2.05)) sound(s, SoundEvents.BLOCK_GLASS_HIT, 1, 1.4);
        if (t < burst) {
            double crack = Fx.part(t, 1.7, burst);
            Render3D.band(c, s.feet.x, s.feet.y + 0.03, s.feet.z, 0, 1.9 * k * Fx.out(cold), 0.55f, 0.05f, 48, i -> 0xFF9ADCFF);
            if (s.figure != null) {
                s.figure.tint = ColorUtil.lerp(0xFFFFFFFF, 0xFF6FB4F0, (float) cold) & 0xFFFFFF;
                shake(s.figure, t, 1 - Fx.part(t, 0.4, 0.85));
                if (cold < 1) s.figure.tiltX[Figure.HEAD] = (float) (-18 * cold);
            }
            double jitter = crack * 0.03;
            Vec3d at = s.feet.add((Math.random() - 0.5) * jitter, 0, (Math.random() - 0.5) * jitter);
            body(c, s, at, null);
            Random r = new Random(s.seed);
            for (int i = 0; i < 9; i++) {
                double a = i * Math.PI * 2 / 9 + r.nextDouble() * 0.4, rad = 0.62 * k * Math.max(1, s.width / 0.7), g = Fx.pop(Fx.part(t, 0.15 + i * 0.035, 0.6 + i * 0.035));
                if (g <= 0) continue;
                Quaternionf q = new Quaternionf().rotationY((float) -a).rotateZ((float) (-0.35 - r.nextDouble() * 0.35));
                Fx.model(c, Shapes.ICE_SPIKE, at.add(Math.cos(a) * rad, -0.1, Math.sin(a) * rad), q, 0.052 * k * g * (0.7 + r.nextDouble() * 0.7), s.light, -1, 255);
            }
            double g = Fx.out(Fx.part(t, 0.55, 1.05));
            if (g > 0) {
                c.matrices.push();
                Vec3d o = at.subtract(c.camera);
                c.matrices.translate(o.x, o.y, o.z);
                c.matrices.multiply(Fx.facing(s.yaw));
                float w = (float) (Figure.PIXEL * Math.max(1, s.width / 0.6)), h = (float) (s.height / 32 * g);
                c.matrices.scale(w, h, w);
                Shapes.ICE_BLOCK.draw(c.matrices, c.buffer(Fx.clear()), Math.max(s.light, 0x900090), -1, 120);
                c.matrices.pop();
            }
            // light running along the cracks
            if (crack > 0) for (int i = 0; i < 7; i++) {
                if (crack < i / 8.0) break;
                double a = i * 2.4, y = 0.3 + (i * 0.37 % 1) * 1.4;
                Vec3d p = s.feet.add(Math.cos(a) * 0.62, y, Math.sin(a) * 0.5), q = s.feet.add(Math.cos(a + 0.9) * 0.62, y + 0.45 * ((i & 1) == 0 ? 1 : -1), Math.sin(a + 0.9) * 0.5);
                Fx.bolt(c, p, q, 6, 0.07, s.seed + i, 0.008, 0.05, 0xFFE8FAFF);
            }
            if ((int) (t * 24) != (int) (s.before * 24)) {
                Debris.Piece p = debris.add(s.feet.add(debris.direction(0).multiply(1.1 * k)).add(0, 2.1 * k, 0), new Vec3d(0, -0.4, 0), 0.016, 1.6);
                p.model = Shapes.FLAKE; p.gravity = 0.4f; p.spin = 2; p.drag = 0.4f;
            }
            return;
        }
        if (at(s, t, burst)) {
            shatter(s, s.feet, 3.4, 1.1, 1.2, 0x6FB4F0);
            rocks(s, 70, 4.6, 0.7 * k, 0xFFDDF4FF, 0xFFA9DBF8, 0xFF8CCBF5, 0xFFFFFFFF);
            Random r = new Random();
            for (int i = 0; i < 40; i++) debris.add(s.feet.add((r.nextDouble() - 0.5) * 1.1, r.nextDouble() * s.height, (r.nextDouble() - 0.5) * 0.9), debris.direction(0.4).multiply(2 + r.nextDouble() * 4), 0.08 + r.nextDouble() * 0.15, 0.7 + r.nextDouble() * 0.6).rgb = r.nextBoolean() ? 0xFFC4E9FF : 0xFF8CCBF5;
            glow.burst(s.feet.add(0, 1, 0), 50, 6, 1, 0.1f);
            sound(s, SoundEvents.BLOCK_GLASS_BREAK, 1, 0.7);
            sound(s, SoundEvents.BLOCK_GLASS_BREAK, 0.8, 1.2);
        }
        double b = t - burst, f = 1 - Fx.part(b, 0, 0.3);
        if (f > 0) Render3D.glowDot(c, s.feet.x, s.feet.y + 1, s.feet.z, 2.6 * k, ColorUtil.withAlpha(0xCFF1FF, (float) (f * f)));
        Fx.shockwave(c, s.feet, 3.8 * k, b / 0.7, 0.7, i -> 0xFF9ADCFF);
    }

    private void hole(Render3D.Ctx c, Show s, double t, double k) {
        double grow = Fx.pop(Fx.part(t, 0.1, 0.6)), end = Fx.in(Fx.part(t, 2.35, 2.6)), r = 0.5 * k * grow * (1 - end);
        double high = s.height + 1.15 * k;
        Vec3d o = s.feet.add(0, high, 0);
        if (at(s, t, 0.08)) sound(s, SoundEvents.BLOCK_PORTAL_TRIGGER, 0.5, 1.4);
        if (t < 2.35) {
            float top = (float) (high / Figure.PIXEL);
            if (s.figure != null) {
                double lift = Fx.part(t, 0.4, 1.1);
                s.figure.tiltX[Figure.HEAD] = (float) (30 * lift);
                s.figure.tiltZ[Figure.RIGHT_ARM] = (float) (115 * lift + Math.sin(t * 20) * 5);
                s.figure.tiltZ[Figure.LEFT_ARM] = (float) (-115 * lift + Math.sin(t * 20 + 1) * 5);
                s.figure.tiltX[Figure.RIGHT_LEG] = (float) (Math.sin(t * 11) * 14 * lift);
                s.figure.tiltX[Figure.LEFT_LEG] = (float) (-Math.sin(t * 11) * 14 * lift);
            }
            double rise = 0.35 * Fx.part(t, 0.5, 1.2), tall = s.height / Figure.PIXEL;
            // tiles peel off from the head down and spiral in
            body(c, s, s.feet.add(0, rise, 0), (q, m) -> {
                double u = Fx.part(t, 0.75 + (1 - q.y / tall) * 0.95 + q.rnd * 0.18, 1.3 + (1 - q.y / tall) * 0.95 + q.rnd * 0.18);
                if (u <= 0) return;
                double e = u * u, a = e * 5.5, far = (1 - e) * (1 + 1.6 * Math.sin(Math.PI * u)), x = q.x + (q.rnd - 0.5) * 12 * u, z = q.z + (0.5 - q.rnd) * 12 * u;
                m.x = (float) ((x * Math.cos(a) - z * Math.sin(a)) * far - q.x);
                m.z = (float) ((x * Math.sin(a) + z * Math.cos(a)) * far - q.z);
                m.y = (float) ((top - rise / Figure.PIXEL - q.y) * e);
                m.k = (float) (1 - 0.8 * e) * (u >= 1 ? 0 : 1);
            });
        }
        if (r > 0.01) {
            Fx.model(c, Shapes.VOID, o, new Quaternionf().rotationXYZ((float) t, (float) (t * 1.4), 0), r / 5.2, 0, -1, 255);
            Render3D.glowRingFacing(c, o.x, o.y, o.z, r * 1.16, 0.02 * k, 0.16 * k, white(col(0, 1), 0.45));
            // the disc: tilted, brighter towards the hole, its stripes run around it
            double tilt = 0.6;
            int n = 64;
            double[] rad = {1.3, 1.7, 2.3, 3.1};
            float[] al = {0.95f, 0.75f, 0.35f, 0};
            for (int j = 0; j < 3; j++) for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
                double w0 = 0.55 + 0.45 * Math.sin(a * 3 - t * 9 + j * 1.3), w1 = 0.55 + 0.45 * Math.sin(b * 3 - t * 9 + j * 1.3);
                double w2 = 0.55 + 0.45 * Math.sin(a * 3 - t * 9 + (j + 1) * 1.3), w3 = 0.55 + 0.45 * Math.sin(b * 3 - t * 9 + (j + 1) * 1.3);
                Render3D.quad(c, Render3D.GLOW, disc(o, a, r * rad[j], tilt), disc(o, b, r * rad[j], tilt), disc(o, b, r * rad[j + 1], tilt), disc(o, a, r * rad[j + 1], tilt),
                        white(col(i / 64.0, al[j] * w0), 0.4 - j * 0.15), white(col((i + 1) / 64.0, al[j] * w1), 0.4 - j * 0.15), col((i + 1) / 64.0, al[j + 1] * w3), col(i / 64.0, al[j + 1] * w2));
            }
            for (int i = 0; i < 16; i++) {
                double u = (t * 0.9 + i / 16.0) % 1, a = i * 2.4 + u * 4, far = (1 - u * u) * 2.4 * k;
                Vec3d p = o.add(Math.cos(a) * far, Math.sin(i * 1.9) * far * 0.6, Math.sin(a) * far), q = p.lerp(o, 0.12);
                Lines3D.line(c, p, q, 0.006, 0.03, col(i * 0.06, 0), col(i * 0.06, grow * Math.min(1, u * 3) * (1 - end)));
            }
        }
        if (at(s, t, 2.6)) { glow.burst(o, 110, 7 * k, 1, 0.13f); sound(s, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 0.6, 1.3); }
        double b = Fx.part(t, 2.6, 3.15);
        if (b > 0 && b < 1) {
            Render3D.glowDot(c, o.x, o.y, o.z, 2.6 * k * (1 - b), white(col(0, (1 - b) * (1 - b)), 0.6));
            Render3D.glowRingFacing(c, o.x, o.y, o.z, 3.4 * k * Fx.out(b), 0.03 * (1 - b), 0.35, col(0.3, (1 - b) * (1 - b)));
        }
    }

    private static Vec3d disc(Vec3d o, double a, double r, double tilt) {
        double z = Math.sin(a) * r;
        return o.add(Math.cos(a) * r, z * Math.sin(tilt), z * Math.cos(tilt));
    }

    private void storm(Render3D.Ctx c, Show s, double t, double k) {
        double in = Fx.out(Fx.part(t, 0, 0.5)), gone = Fx.part(t, 2.5, 3.1), high = s.height + 2.9 * k;
        Vec3d sky = s.feet.add(0, high, 0);
        double[] strikes = {0.65, 1.05, 1.5};
        double flash = 0;
        for (int i = 0; i < 3; i++) {
            if (at(s, t, strikes[i])) {
                s.step = i + 1;
                glow.burst(s.feet.add(0, 0.1, 0), 24 + i * 12, 4.5 + i, 0.8f, 0.09f);
                sound(s, i == 2 ? SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER : SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, i == 2 ? 0.6 : 0.8, 1 + i * 0.1);
                if (i == 2) rocks(s, 22, 3.6, 0.6 * k, 0xFF3A3A40, 0xFF55565E);
            }
            double b = (t - strikes[i]) / 0.3;
            if (b < 0 || b > 1) continue;
            flash = Math.max(flash, 1 - b);
            double a = (1 - b) * (((int) (b * 9) & 1) == 0 ? 1 : 0.4);
            long seed = s.seed + i * 17 + (int) (b * 4);
            Vec3d top = sky.add(0.5 * Math.cos(i * 2.3), 0.2, 0.5 * Math.sin(i * 2.3)), low = s.feet.add(0, 0.05, 0);
            Fx.bolt(c, top, low, 13, 0.24 * k, seed, 0.035 * k * (1 + i * 0.3), 0.26 * k, white(col(i * 0.2, a), 0.6));
            for (int q = 0; q < 3 + i; q++) {
                Vec3d p = top.lerp(low, 0.25 + q * 0.14);
                Fx.bolt(c, p, p.add(Math.cos(q * 2.4 + i) * 1.1 * k, -0.9 * k, Math.sin(q * 2.4 + i) * 1.1 * k), 6, 0.13 * k, seed + q * 5 + 1, 0.011 * k, 0.1 * k, white(col(i * 0.2, a * 0.8), 0.4));
            }
            Fx.shockwave(c, s.feet, (2 + i * 0.8) * k, b, 0.3, q -> col(q / 1000.0, 1));
            Render3D.glowDot(c, s.feet.x, s.feet.y + 0.9, s.feet.z, 1.9 * k, white(col(0, a * 0.6), 0.5));
        }
        double burnt = Fx.part(t, 0.65, 1.6);
        if (t < 2.75) {
            if (s.figure != null) {
                Figure f = s.figure;
                f.flash = (float) (flash * 0.9);
                f.tint = ColorUtil.lerp(0xFFFFFFFF, 0xFF26242A, (float) burnt) & 0xFFFFFF;
                double stiff = Fx.part(t, 0.6, 0.75) * (1 - Fx.part(t, 1.85, 2.1));
                f.tiltZ[Figure.RIGHT_ARM] = (float) (70 * stiff + (flash > 0 ? Math.sin(t * 90) * 12 : 0));
                f.tiltZ[Figure.LEFT_ARM] = (float) (-70 * stiff + (flash > 0 ? Math.sin(t * 80) * 12 : 0));
                f.tiltX[Figure.HEAD] = (float) (25 * stiff);
            }
            double tall = s.height / Figure.PIXEL;
            // ash: falls apart from the top and slides down
            body(c, s, s.feet, t < 1.9 ? null : (q, m) -> {
                double u = Fx.part(t, 1.9 + (1 - q.y / tall) * 0.4 + q.rnd * 0.15, 2.25 + (1 - q.y / tall) * 0.4 + q.rnd * 0.15);
                m.y = (float) (-q.y * u * u);
                m.x = (float) (q.x * u * 0.9 + (q.rnd - 0.5) * 8 * u);
                m.z = (float) (q.z * u * 1.6 + (0.5 - q.rnd) * 8 * u);
                m.k = (float) (1 - u * u);
            });
            if (t > 1.9 && (int) (t * 40) != (int) (s.before * 40)) {
                Debris.Piece p = debris.add(s.feet.add(debris.direction(0).multiply(0.3)).add(0, s.height * (1 - Fx.part(t, 1.9, 2.5)) + 0.1, 0), debris.direction(0.2).multiply(0.7), 0.06 + Math.random() * 0.06, 1);
                p.gravity = 5;
                p.rgb = HatModel.shade(0x3A3740, 0.7f + (float) Math.random() * 0.6f);
            }
        }
        int light = flash > 0.2 ? Fx.FULL : bright(Fx.light(sky));
        for (int i = 0; i < 5; i++) {
            double a = i * Math.PI * 2 / 5 + t * 0.35, far = (i == 0 ? 0 : 0.95) * k * (0.4 + 0.6 * in);
            Vec3d p = sky.add(Math.cos(a) * far, 0.35 * k + (i % 2) * 0.22 * k, Math.sin(a) * far);
            Fx.model(c, Shapes.CLOUD, p, new Quaternionf().rotationY((float) (i * 1.3 + t * 0.15)), 0.058 * k * Fx.pop(in) * (1 - Fx.in(gone)), light, -1, 255);
        }
    }

    private void ascension(Render3D.Ctx c, Show s, double t, double k) {
        double in = Fx.out(Fx.part(t, 0, 0.5)), end = Fx.part(t, 2.55, 3.1), rise = 4.2 * k * Math.pow(Fx.part(t, 0.5, 2.8), 1.6), a = in * (1 - end);
        float al = (float) a;
        if (at(s, t, 0.05)) sound(s, SoundEvents.BLOCK_BEACON_ACTIVATE, 0.9, 1.2);
        Render3D.glowWall(c, s.feet.x, s.feet.y, s.feet.y + 11 * k, s.feet.z, 0.95 * k * in, 0.32f * al, 0f, 44, i -> 0xFFFFE9B0);
        Render3D.glowWall(c, s.feet.x, s.feet.y, s.feet.y + 9 * k, s.feet.z, 0.6 * k * in, 0.16f * al, 0f, 40, i -> col(i / 1000.0, 1));
        Render3D.glowRing(c, s.feet.x, s.feet.y + 0.04, s.feet.z, 0.95 * k * in, 0.025, 0.2, 48, i -> ColorUtil.withAlpha(0xFFE9B0, al));
        for (int i = 0; i < 3; i++) {
            double u = (t * 0.55 + i / 3.0) % 1;
            Render3D.glowRing(c, s.feet.x, s.feet.y + u * 6 * k, s.feet.z, 0.95 * k * (1 - u * 0.25), 0.01, 0.08, 44, q -> ColorUtil.withAlpha(0xFFE9B0, (float) (a * (1 - u) * 0.8)));
        }
        Vec3d at = s.feet.add(0, rise + 0.05 * Math.sin(t * 4), 0);
        double open = Fx.pop(Fx.part(t, 0.55, 1.05)), gone = Fx.part(t, 2.5, 2.9);
        if (gone < 1) {
            if (s.figure != null) {
                Figure f = s.figure;
                f.tiltX[Figure.HEAD] = (float) (16 * open);
                f.tiltZ[Figure.RIGHT_ARM] = (float) (48 * open);
                f.tiltZ[Figure.LEFT_ARM] = (float) (-48 * open);
                f.tiltX[Figure.RIGHT_LEG] = (float) (-9 * open);
                f.flash = (float) (0.15 * in + gone * 0.8);
            }
            double tall = s.height / Figure.PIXEL;
            body(c, s, at, gone <= 0 ? null : (q, m) -> { double u = Fx.part(gone, q.y / tall * 0.6, q.y / tall * 0.6 + 0.4); m.y = (float) (u * 9); m.k = (float) (1 - u); });
        }
        // wings of light unfold from the back; the halo hangs above the head
        double yaw = Math.toRadians(s.yaw), alpha = Math.min(1, open) * (1 - gone);
        Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw)), back = new Vec3d(Math.sin(yaw), 0, -Math.cos(yaw));
        if (alpha > 0.01) {
            Vec3d root = at.add(0, s.height * 0.72, 0).add(back.multiply(0.2 + s.width * 0.1));
            double flap = 0.18 * Math.sin(t * 5);
            for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 9; i++) {
                double u = i / 8.0, an = 1.15 - u * 1.75 + flap * (1 - u * 0.4), len = (1.75 - 0.95 * u) * k * open;
                Vec3d[] q = new Vec3d[9];
                for (int j = 0; j < 9; j++) {
                    double v = j / 8.0, bend = an - v * v * 0.75;
                    q[j] = root.add(right.multiply(side * Math.cos(bend) * len * v)).add(0, Math.sin(bend) * len * v - u * 0.12, 0).add(back.multiply(0.28 * v * len));
                }
                int line = white(ColorUtil.lerp(0xFFFFE9B0, col(u * 0.4, 1), (float) u * 0.7f), 0.2);
                Lines3D.path(c, q, 0.02 * k, 0.1 * k, false, j -> ColorUtil.withAlpha(line, (float) (alpha * Math.min(1, (8 - j) / 3.0 + 0.1) * 0.85)));
            }
            Render3D.glowRing(c, at.x, at.y + s.height + 0.22, at.z, 0.27, 0.025, 0.1, 36, i -> ColorUtil.withAlpha(0xFFE9B0, (float) alpha));
        }
        if (a > 0.1 && (int) (t * 34) != (int) (s.before * 34)) {
            double q = Math.random() * Math.PI * 2, r = 0.9 * k * Math.sqrt(Math.random());
            glow.spawn(s.feet.add(Math.cos(q) * r, 0.1 + Math.random() * 2, Math.sin(q) * r), new Vec3d(0, 3.5, 0), 1.1f, 0.07f, (float) Math.random());
        }
        if (at(s, t, 2.75)) { glow.burst(at.add(0, 1, 0), 90, 6, 1.2f, 0.12f); sound(s, SoundEvents.ENTITY_PLAYER_LEVELUP, 0.6, 1.2); }
        double b = Fx.part(t, 2.7, 3.15);
        if (b > 0 && b < 1) Render3D.glowDot(c, at.x, at.y + 1, at.z, 2.4 * k * (1 - b), ColorUtil.withAlpha(0xFFF3D0, (float) ((1 - b) * (1 - b))));
    }

    /** Blocky splashes in the chosen colour, thrown mostly one way. */
    void splash(Vec3d from, Vec3d way, int n, double speed) {
        Random r = new Random();
        for (int i = 0; i < n; i++) {
            Vec3d v = way.multiply(speed * (0.35 + r.nextDouble())).add(debris.direction(0.4).multiply(speed * 0.4));
            debris.add(from, v, 0.035 + r.nextDouble() * 0.06, 0.8 + r.nextDouble() * 0.9).rgb = HatModel.shade(splash.get(), 0.6f + r.nextFloat() * 0.55f);
        }
    }

    /**
     * A double of the winner tears off the arms and a leg. It is a separate drawing with the winner's skin:
     * the real player does not move and no swing is sent.
     */
    /** Flat pixels spreading on the ground. */
    void pool(Render3D.Ctx c, Show s, double t, double k, int n, double from) {
        Random r = new Random(s.seed);
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2, far = Math.sqrt(r.nextDouble()) * 0.95 * k, size = 0.1 + r.nextDouble() * 0.17, when = from + i * 1.56 / n, tone = r.nextDouble();
            double g = Fx.pop(Fx.part(t, when, when + 0.15)) * (1 - Fx.part(t, 3, 3.18));
            if (t < when || g <= 0) continue;
            Fx.model(c, SPLAT, s.feet.add(Math.cos(a) * far, 0.006 + i * 0.0004, Math.sin(a) * far), Fx.facing(s.yaw), size * g, s.light, HatModel.shade(splash.get(), 0.5f + 0.35f * (float) tone), 255);
        }
    }

    int splashColor() { return splash.get(); }
    void flame(Vec3d at, Vec3d way, double life, double size) { fire.spawn(at, way, (float) life, (float) size, (float) Math.random()); }
    void chips(Vec3d at, Vec3d way, int n, double speed, double size, int color) {
        for (int i = 0; i < n; i++) debris.add(at.add(debris.direction(0).multiply(0.15)), way.add(debris.direction(0.3).multiply(0.6)).multiply(speed * (0.4 + Math.random())), size * (0.6 + Math.random() * 0.8), 0.8 + Math.random() * 0.8).rgb = HatModel.shade(color, 0.75f + (float) Math.random() * 0.35f);
    }
    void sparkle(Vec3d at, int n, double speed) { glow.burst(at, n, speed, 0.8f, 0.09f); }

    private void limbs(Render3D.Ctx c, Show s, double t, double k) {
        double yaw = Math.toRadians(s.yaw), px = Figure.PIXEL;
        Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw)), front = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        double[] rip = {0.85, 1.6, 2.2};
        int[] part = {Figure.RIGHT_ARM, Figure.LEFT_ARM, Figure.RIGHT_LEG}, side = {1, -1, 1};
        double[] jointX = {5, -5, 2}, jointY = {22, 22, 12};
        double fall = Fx.in(Fx.part(t, 2.22, 2.6)), over = 2.95;

        // pools of flat pixels under the victim
        pool(c, s, t, k, 26, 0.95);

        Figure f = s.figure;
        double pull = 0; // the body leans towards whoever pulls
        for (int i = 0; i < 3; i++) {
            double grab = rip[i] - 0.4, strain = Fx.part(t, grab, rip[i]), b = t - rip[i];
            Vec3d joint = s.feet.add(right.multiply(jointX[i] * px)).add(0, jointY[i] * px * (i < 2 ? 1 - 0.5 * fall : 1 - fall * 0.8), 0), away = right.multiply(side[i]);
            if (b < 0) pull += side[i] * strain * 5;
            if (at(s, t, grab + 0.12)) sound(s, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.6, 0.7);
            if (at(s, t, rip[i])) {
                splash(joint, away.add(0, 0.5, 0), 75, 3.6);
                splash(joint, new Vec3d(0, 1, 0), 25, 3);
                sound(s, SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0.35, 1.6);
                sound(s, SoundEvents.BLOCK_SLIME_BLOCK_BREAK, 1, 0.7);
            }
            // the stump keeps spurting in beats
            if (b > 0 && t < over && (int) (t * 50) != (int) (s.before * 50)) {
                double beat = Math.max(0, Math.sin(b * 13)) * Math.max(0.25, 1 - b);
                if (beat > 0.1) splash(joint, away.add(front.multiply(0.25)).add(0, 0.75, 0), (int) (2 + beat * 5), 1.4 + 2.4 * beat);
            }
            if (f == null) continue;
            int p = part[i];
            double raise = Fx.out(Fx.part(t, grab - 0.1, grab + 0.12)), shiver = strain > 0 && b < 0 ? Math.sin(t * 70) * 3 * strain : 0;
            f.tiltZ[p] = (float) (side[i] * (i < 2 ? 84 : 62) * raise + shiver);
            if (b < 0) f.shift[p][0] = (float) (side[i] * strain * 1.2);
            else {
                // first held by the double, then thrown over its shoulder
                double held = Math.min(b, 0.22), u = Math.max(0, b - 0.22), floor = 2 - jointY[i];
                double x = 1.2 + 9 * Fx.out(held / 0.22) + u * 34, y = (i < 2 ? 2 : 5) * (held / 0.22) + u * 62 - u * u * 190;
                boolean lies = y < floor;
                if (lies) {
                    double hit = (62 + Math.sqrt(62 * 62 + 4 * 190 * ((i < 2 ? 2 : 5) - floor))) / 380;
                    x = 10.2 + hit * 34 + 3 * Fx.out((u - hit) * 3);
                    y = floor;
                    u = hit;
                }
                f.shift[p][0] = (float) (side[i] * x);
                f.shift[p][1] = (float) y;
                f.shift[p][2] = (float) (u * 12);
                f.tiltZ[p] = lies ? side[i] * 90 : (float) (side[i] * (84 - u * 620));
            }
        }
        double alive = t < 2.22 ? 1 : 0;
        if (t < over) {
            if (f != null) {
                f.tiltX[Figure.HEAD] = (float) (-18 * Math.abs(Math.sin(t * 7)) * alive + 24 * Fx.part(t, 0.4, 0.8) * alive);
                f.tiltZ[Figure.HEAD] = (float) (Math.sin(t * 31) * 9 * Fx.part(t, 0.4, 0.8) * alive);
                // without a leg the rest drops straight down, rocks and lies still
                for (int p : new int[]{Figure.HEAD, Figure.BODY}) {
                    f.shift[p][0] = (float) (pull * (p == Figure.HEAD ? 0.6 : 0.35));
                    f.shift[p][1] = (float) (-11.5 * fall + (fall >= 1 ? Math.abs(Math.sin((t - 2.6) * 14)) * 1.6 * Math.exp(-(t - 2.6) * 7) : 0));
                }
                f.tiltX[Figure.LEFT_LEG] = (float) (88 * fall);
                f.shift[Figure.LEFT_LEG][1] = (float) (-10 * fall);
                f.draw(c, s.feet, 1, s.light, null);
            } else body(c, s, s.feet, (q, m) -> m.x = (float) (Math.sin(t * 60) * 0.8));
        }
        if (at(s, t, over)) {
            if (f != null) { f.tall = 0.55f; f.broad = 1.5f; }
            shatter(s, s.feet, 2, 1.3, 0.9, 0xFFFFFF);
            splash(s.feet.add(0, 0.5, 0), new Vec3d(0, 1, 0), 70, 3.4);
            sound(s, SoundEvents.BLOCK_SLIME_BLOCK_BREAK, 1, 0.5);
        }

        Figure d = s.killer;
        if (d == null) return;
        // the double: right side, left side (running round the back), right side again
        double go1 = smooth(Fx.part(t, 1.02, 1.28)), go2 = smooth(Fx.part(t, 1.74, 1.96)), turn = Math.PI * (go1 - go2);
        int now = t < 1.12 ? 0 : t < 1.82 ? 1 : 2;
        double b = t - rip[now], reach = Fx.out(Fx.part(t, rip[now] - 0.45, rip[now] - 0.28)), recoil = Fx.out(b / 0.2) * (1 - Fx.part(b, 0.25, 0.4));
        double far = ((now == 2 ? 24 : 27) + 8 * recoil + (1 - reach) * 3) * px + s.width * 0.1;
        Vec3d at = s.feet.add(right.multiply(Math.cos(turn) * far)).add(front.multiply(-Math.abs(Math.sin(turn)) * far * 0.8));
        Vec3d look = s.feet.subtract(at);
        d.yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        boolean runs = go1 > 0 && go1 < 1 || go2 > 0 && go2 < 1;
        double in = Fx.part(t, 0.05, 0.3), out = Fx.part(t, 2.65, 2.9), stride = runs ? Math.sin(t * 32) * 48 : 0, strain = b < 0 ? Fx.part(t, rip[now] - 0.28, rip[now]) : 0;
        double thrown = b > 0 ? Fx.part(b, 0.12, 0.3) : 0, arms = (now == 2 ? 48 : 88) * reach + Math.sin(t * 64) * 3 * strain + 85 * thrown * (runs ? 0 : 1);
        d.tiltX[Figure.RIGHT_ARM] = (float) (runs ? -stride : arms);
        d.tiltX[Figure.LEFT_ARM] = (float) (runs ? stride : arms);
        d.tiltX[Figure.RIGHT_LEG] = (float) (runs ? stride : -24 * strain - 16 * recoil);
        d.tiltX[Figure.LEFT_LEG] = (float) (runs ? -stride : 24 * strain + 16 * recoil);
        d.tiltX[Figure.HEAD] = (float) (-8 * strain + 18 * thrown);
        d.flash = (float) Math.max(1 - in, out);
        if (at(s, t, 0.05) || at(s, t, 2.88)) glow.burst(at.add(0, 1, 0), 30, 3, 0.8f, 0.09f);
        if (in > 0 && out < 1) d.draw(c, at, 1, s.light, (q, m) -> m.k = (float) Math.min(Fx.part(in, q.rnd * 0.7, q.rnd * 0.7 + 0.3), 1 - Fx.part(out, q.rnd * 0.7, q.rnd * 0.7 + 0.3)));
    }

    static double smooth(double t) { return t * t * (3 - 2 * t); }

    private static final HatModel SPLAT = new HatModel().box(-0.5, 0, -0.5, 0.5, 0.02, 0.5, (d, u, v, w, h) -> HatModel.accent(255));
}
