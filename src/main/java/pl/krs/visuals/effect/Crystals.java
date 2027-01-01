package pl.krs.visuals.effect;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.client.render.entity.state.EndCrystalEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.GlowParticles;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.render.Vtx;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/** End crystals with another look and another explosion. Only the picture: their place, their hitbox and the blow stay the game's. */
public class Crystals extends Module {
    private static final String GAME = "From the game";
    private final ModeSetting kind = add(new ModeSetting("Kind", "Laser", "Minecraft", "Laser"));
    private final ModeSetting laser = add(new ModeSetting("Laser crystal", "Tesseract", "Tesseract", "Prism", "Gyroscope", "Atom", "Black hole", "Plasma ball", "Star of light", "Hologram", "Double helix").when(() -> kind.is("Laser")));
    private final ModeSetting model = add(new ModeSetting("Crystal model", "Royal crystal", modes()).when(() -> kind.is("Minecraft")));
    private final NumberSetting size = add(new NumberSetting("Size", 1, 0.3, 1.5, 0.05));
    private final NumberSetting spin = add(new NumberSetting("Spin", 1, 0, 4, 0.1).when(this::own));
    private final NumberSetting bounce = add(new NumberSetting("Float height", 1, 0, 1.5, 0.05).when(this::own));
    private final NumberSetting small = add(new NumberSetting("Small crystals", 3, 0, 6, 1).when(this::own));
    private final BoolSetting ground = add(new BoolSetting("Light on the ground", true).when(this::own));
    private final ModeSetting laserBoom = add(new ModeSetting("Laser explosion", "Shockwave", "Shockwave", "Rays", "Spiral", "Implosion", "Lightning", GAME).when(() -> kind.is("Laser")));
    private final ModeSetting modelBoom = add(new ModeSetting("Model explosion", "Crystal pieces", "Crystal pieces", "Pixel fire", "Hearts", "Stars", "Snowflakes", "Big skull", GAME).when(() -> kind.is("Minecraft")));
    private final NumberSetting boomSize = add(new NumberSetting("Explosion size", 1, 0.4, 2, 0.05).when(() -> !what().equals(GAME)));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFFC45CFF, true));

    private static String[] modes() {
        String[] all = java.util.Arrays.copyOf(CrystalModels.NAMES, CrystalModels.NAMES.length + 1);
        all[all.length - 1] = GAME;
        return all;
    }

    private static final class Seen { double x, y, z; float age; int light; boolean base; }
    private static final class Boom { Vec3d at, floor; long start = System.nanoTime(), seed = ThreadLocalRandom.current().nextLong(); String what; int step; final List<Debris.Piece> fire = new ArrayList<>(); }

    /** Crystals of this frame, handed over by the game's own renderer, so what the game leaves out is left out here as well. */
    private static final List<Seen> SEEN = new ArrayList<>();
    private static int count;
    /** Where crystals stood lately: the game may take one away before it tells about the explosion. */
    private static final double[][] PLACES = new double[64][4];
    private static int place;

    private final List<Boom> booms = new ArrayList<>();
    private final GlowParticles glow = new GlowParticles();
    private final Debris debris = new Debris();
    private final Quaternionf q = new Quaternionf(), turned = new Quaternionf();

    @Override public void leaveWorld() { super.leaveWorld(); world = null; onDisable(); }

    public Crystals() { super("Crystals", "End crystals with a new look and a new explosion.", Category.COMBAT); }

    public static void init() {
        ClientEntityEvents.ENTITY_UNLOAD.register((e, w) -> { if (e instanceof EndCrystalEntity) remember(e.getX(), e.getY(), e.getZ()); });
    }

    private static void remember(double x, double y, double z) {
        double[] p = PLACES[place++ & 63];
        p[0] = x; p[1] = y; p[2] = z; p[3] = System.nanoTime() / 1e9;
    }

    /** For scenes: crystals in a row show the looks one after another, from this number on. */
    public static int demo = -1;
    private static int shown;
    private static String row(ModeSetting m) { return demo < 0 ? m.get() : m.getModes().get((demo + shown) % (m.getModes().size() - (m.getModes().contains(GAME) ? 1 : 0))); }

    private boolean own() { return kind.is("Laser") || !model.is(GAME); }
    private String what() { return kind.is("Laser") ? laserBoom.get() : modelBoom.get(); }
    private int col(double phase, double alpha) { return VisualUtil.color(useTheme.isOn(), color, (float) (phase - Math.floor(phase)), (float) alpha); }

    private net.minecraft.world.World world;

    @Override
    public void onTick() {
        if (world == mc.world) return;
        world = mc.world;
        onDisable();
        for (double[] p : PLACES) p[3] = 0;
    }

    @Override
    protected void onDisable() { booms.clear(); glow.clear(); debris.clear(); count = 0; }

    // ------------------------------------------------------------------ taken over from the game

    /** True when this crystal is drawn here; otherwise the game draws its own, in the chosen size. */
    public static boolean take(EndCrystalEntityRenderState s, MatrixStack m) {
        Crystals c = ModuleManager.get(Crystals.class);
        // one that glows through a potion or a command keeps the outline of the game
        if (c == null || !c.isEnabled()) return false;
        float k = c.size.getFloat();
        if (!c.own() || s.outlineColor != 0) {
            if (k != 1) { m.translate(0, 0.5f * (1 - k), 0); m.scale(k, k, k); }
            return false;
        }
        if (count == SEEN.size()) { if (count >= 200) return false; SEEN.add(new Seen()); }
        Seen o = SEEN.get(count++);
        o.x = s.x; o.y = s.y; o.z = s.z; o.age = s.age; o.light = s.light; o.base = s.baseVisible;
        return true;
    }

    /** True when an explosion of a crystal is shown here instead of the smoke of the game. */
    public static boolean explode(Vec3d at) {
        Crystals c = ModuleManager.get(Crystals.class);
        if (c == null || !c.isEnabled() || c.what().equals(GAME)) return false;
        double now = System.nanoTime() / 1e9;
        // still standing, or taken away a moment ago; anything else exploding at that spot keeps the look of the game
        boolean crystal = mc.world != null && !mc.world.getEntitiesByClass(EndCrystalEntity.class, Box.of(at, 1.2, 1.2, 1.2), e -> e.squaredDistanceTo(at) < 1).isEmpty();
        for (double[] p : PLACES) {
            if (crystal) break;
            if (p[3] == 0 || now - p[3] > 1 || Math.abs(p[0] - at.x) > 0.6 || Math.abs(p[1] - at.y) > 0.6 || Math.abs(p[2] - at.z) > 0.6) continue;
            crystal = true;
        }
        if (crystal) c.boom(at);
        return crystal;
    }

    /** For the preview, where nothing really explodes. */
    public static void onStage(Vec3d at) {
        Crystals c = ModuleManager.get(Crystals.class);
        if (c != null && c.isEnabled() && !c.what().equals(GAME)) c.boom(at);
    }

    private void boom(Vec3d at) {
        Boom b = new Boom();
        b.at = at.add(0, 0.8, 0);
        b.floor = Fx.ground(at.add(0, 0.2, 0));
        b.what = what();
        if (booms.size() >= 8) booms.remove(0);
        booms.add(b);
        // several at once share the pieces, so a chain of explosions stays cheap
        int crowd = Math.max(1, booms.size() - 1), accent = col(0, 1);
        double k = boomSize.get();
        Random r = new Random(b.seed);
        switch (b.what) {
            case "Crystal pieces" -> {
                CrystalModels.Look look = own() && kind.is("Minecraft") ? CrystalModels.of(row(model)) : null;
                for (int i = 0, n = 34 / crowd; i < n; i++) {
                    Debris.Piece p = debris.add(b.at.add(r.nextGaussian() * .2, r.nextGaussian() * .2, r.nextGaussian() * .2), debris.direction(0.45).multiply((3.5 + r.nextDouble() * 5.5) * k), (0.045 + r.nextDouble() * 0.035) * k, 0.7 + r.nextDouble() * 0.7);
                    p.model = i % 3 == 0 ? CrystalModels.BAR : CrystalModels.CHIP;
                    p.accent = look != null && look.light() != 0 ? look.light() | 0xFF000000 : accent;
                    p.glowing = i % 3 != 0;
                    p.drag = 0.35f;
                }
            }
            case "Hearts", "Stars", "Snowflakes" -> {
                HatModel m = b.what.equals("Hearts") ? Shapes.HEART : b.what.equals("Stars") ? Shapes.STAR : Shapes.FLAKE;
                for (int i = 0, n = 26 / crowd; i < n; i++) {
                    double y = 1 - 2 * (i + .5) / n, a = i * 2.39996, w = Math.sqrt(1 - y * y);
                    Debris.Piece p = debris.add(b.at, new Vec3d(Math.cos(a) * w, y * .8 + .35, Math.sin(a) * w).multiply((3.6 + r.nextDouble() * 2.2) * k), (0.046 + r.nextDouble() * 0.024) * k, 0.8 + r.nextDouble() * 0.6);
                    p.model = m;
                    p.glowing = true;
                    p.gravity = b.what.equals("Snowflakes") ? 1.5f : 6;
                    p.drag = 0.18f;
                    p.spin *= .6f;
                }
            }
            case "Pixel fire" -> {
                for (int i = 0, n = 64 / crowd; i < n; i++) {
                    Debris.Piece p = debris.add(b.at.add(r.nextGaussian() * .25, r.nextGaussian() * .25, r.nextGaussian() * .25), debris.direction(0.25).multiply((1.5 + r.nextDouble() * 6) * k), (0.14 + r.nextDouble() * 0.22) * k, 0.45 + r.nextDouble() * 0.6);
                    p.gravity = -2.2f;
                    p.drag = 0.04f;
                    p.spin *= .35f;
                    b.fire.add(p);
                }
            }
            case "Rays" -> glow.burst(b.at, 26 / crowd, 7 * k, 0.5f, (float) (0.08 * k));
            case "Lightning" -> glow.burst(b.at, 20 / crowd, 5 * k, 0.6f, (float) (0.07 * k));
            case "Shockwave" -> glow.burst(b.at, 18 / crowd, 4.5 * k, 0.7f, (float) (0.07 * k));
            default -> {}
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        int n = count;
        count = 0;
        for (int i = 0; i < n; i++) {
            Seen s = SEEN.get(i);
            shown = Math.max(0, (int) Math.round((s.x + 3.3) / 1.9));
            double dx = s.x - c.camera.x, dy = s.y - c.camera.y, dz = s.z - c.camera.z;
            if (Vtx.behind(dx, dy + 1, dz, 2.4)) continue;
            crystal(c, s, dx * dx + dy * dy + dz * dz < 48 * 48);
        }
        debris.render(c);
        glow.render(c, 1.5, 0.08, this::col);
        if (booms.isEmpty()) return;
        long now = System.nanoTime();
        for (Boom b : booms) boom(c, b, (now - b.start) / 1e9);
        booms.removeIf(b -> now - b.start > 1_300_000_000L);
    }

    /** The same way of turning as in the game: every part turns in the one around it. */
    private Quaternionf turn(int depth, float degrees) {
        float a = (float) Math.toRadians(degrees % 360);
        q.identity().rotateY(a);
        for (int i = 0; i <= depth; i++) {
            if (i > 0) q.rotateY(0);
            q.rotateAxis(1.0471976f, 0.70710677f, 0, 0.70710677f);
            if (i > 0) q.rotateY(a);
        }
        return q;
    }

    private void crystal(Render3D.Ctx c, Seen s, boolean close) {
        double k = size.get(), wave = Math.sin(s.age * 0.2) / 2 + 0.5, up = 1 + (((wave * wave + wave) * 0.4) - 0.4) * bounce.get();
        float degrees = s.age * 3 * spin.getFloat();
        Vec3d at = new Vec3d(s.x, s.y + up, s.z);
        if (s.base) Fx.model(c, CrystalModels.BASE, new Vec3d(s.x, s.y - 1, s.z), turned.identity(), 0.125, s.light, -1, 255);
        if (ground.isOn() && close) light(c, s, k, up);
        if (kind.is("Laser")) laser(c, at, k, degrees, s.age / 20.0);
        else model(c, s, at, k, degrees);
        if (close) orbit(c, s, at, k, s.age / 20.0 * Math.max(0.35, spin.get()));
    }

    /** A soft pool of light under the crystal, weaker the higher it floats. */
    private void light(Render3D.Ctx c, Seen s, double k, double up) {
        int own = kind.is("Minecraft") ? CrystalModels.of(row(model)).light() : 0;
        float a = (float) (0.42 - 0.12 * up);
        Render3D.band(c, s.x, s.y + 0.012, s.z, 0, 0.95 * k, a, 0, 20, i -> own != 0 ? own | 0xFF000000 : col(i / 1000.0, 1));
    }

    private void model(Render3D.Ctx c, Seen s, Vec3d at, double k, float degrees) {
        CrystalModels.Look l = CrystalModels.of(row(model));
        double u = k / 11;
        int accent = col(0, 1) | 0xFF000000;
        boolean planet = row(model).equals("Planet"), slime = row(model).equals("Slime");
        if (l.core() != null) {
            double beat = 1;
            if (row(model).equals("Heart")) { double t = s.age / 20.0 * 1.25 % 1; beat = 1 + 0.16 * Math.exp(-t * 9) + 0.10 * Math.exp(-Math.abs(t - .22) * 16); }
            Quaternionf way;
            if (l.faces()) {
                // the ones with a face look at the player, swaying a little
                double fx = c.camera.x - at.x, fz = c.camera.z - at.z, fy = c.camera.y - at.y;
                way = turned.identity().rotateY((float) (Math.atan2(fx, fz) + Math.PI + 0.22 * Math.sin(s.age * 0.09))).rotateX((float) (Math.atan2(fy, Math.hypot(fx, fz)) * (slime ? 0.4 : 0.85)));
            } else if (planet) way = turned.identity().rotateZ(0.41f).rotateY((float) Math.toRadians(degrees));
            else way = turned.set(turn(2, degrees));
            Fx.model(c, l.core(), at, way, u * 0.78 * l.size() * beat, l.glows() ? Fx.FULL : Math.max(s.light, 0x700070), accent, 255);
        }
        if (planet) { Fx.model(c, l.outer(), at, turned.identity().rotateZ(0.41f).rotateX(0.12f).rotateY((float) Math.toRadians(degrees * 0.4)), u * 0.86, Math.max(s.light, 0x700070), accent, 255); return; }
        if (l.inner() != null && !slime) Fx.model(c, l.inner(), at, turned.set(turn(1, degrees)), u * 0.84, s.light, accent, 255);
        if (l.outer() != null) Fx.model(c, l.outer(), at, turned.set(turn(0, degrees)), u, s.light, accent, 255);
        if (slime) {
            // jelly: it gives way when it comes down
            float squash = (float) (1 + 0.13 * Math.sin(s.age * 0.2 + 0.9) * Math.min(1, bounce.get()));
            c.matrices.push();
            c.matrices.translate(at.x - c.camera.x, at.y - c.camera.y, at.z - c.camera.z);
            c.matrices.multiply(turned);
            c.matrices.scale((float) u / squash, (float) u * squash, (float) u / squash);
            l.inner().draw(c.matrices, c.buffer(Fx.clear()), s.light, accent, 150);
            c.matrices.pop();
        }
    }

    private void orbit(Render3D.Ctx c, Seen s, Vec3d at, double k, double t) {
        int n = small.getInt();
        if (n == 0) return;
        boolean light = kind.is("Laser");
        LaserPen pen = light ? LaserPen.of(c) : null;
        CrystalModels.Look l = light ? null : CrystalModels.of(row(model));
        // from afar nobody can tell the little ones apart, and all of their cubes would cost as much as the crystal
        boolean plain = !light && (row(model).equals("Planet") || row(model).equals("Slime") || row(model).equals("Amethyst") || at.squaredDistanceTo(c.camera) > 14 * 14);
        for (int i = 0; i < n; i++) {
            double a = t * 1.5 + Math.PI * 2 * i / n, tilt = 0.5 * Math.sin(i * 2.4 + 1), r = 0.98 * k;
            double x = at.x + Math.cos(a) * r, y = at.y + Math.sin(a + i) * tilt * r * 0.6, z = at.z + Math.sin(a) * r;
            if (light) {
                pen.at.translation((float) (x - c.camera.x), (float) (y - c.camera.y), (float) (z - c.camera.z)).rotateY((float) (t * 2 + i)).scale((float) (0.085 * k));
                pen.wire(LaserPen.GEM, LaserPen.GEM_EDGES, (float) (0.006 * k), (float) (0.02 * k), col(i / (double) n, 1), col(i / (double) n + .3, 1));
                pen.faces(LaserPen.GEM, LaserPen.GEM_FACES, col(i / (double) n, .35), col(i / (double) n + .3, .12));
            } else {
                HatModel m = plain ? CrystalModels.CHIP : l.core();
                int tone = l.light() != 0 ? l.light() | 0xFF000000 : col(i / (double) n, 1) | 0xFF000000;
                Fx.model(c, m, new Vec3d(x, y, z), turned.identity().rotateY((float) (t * 2 + i)).rotateX(0.35f), (m == CrystalModels.CHIP ? 0.034 : 0.021) * k, Fx.FULL, tone, 255);
            }
        }
    }

    private void laser(Render3D.Ctx c, Vec3d at, double k, float degrees, double t) {
        LaserPen pen = LaserPen.of(c);
        float x = (float) (at.x - c.camera.x), y = (float) (at.y - c.camera.y), z = (float) (at.z - c.camera.z), h = (float) (k / 2);
        // from afar thin threads would vanish between the pixels
        float far = Math.max(1, (float) Math.sqrt(x * x + y * y + z * z) / 14), core = 0.011f * h * 2 * far, soft = 0.05f * h * 2 * Math.min(far, 2);
        int a = col(0, 1), b = col(.35, 1), white = 0xF0FFFFFF;
        switch (row(laser)) {
            case "Prism" -> {
                pen.at.translation(x, y, z).rotateY((float) Math.toRadians(degrees)).scale(h * 1.05f);
                pen.faces(LaserPen.GEM, LaserPen.GEM_FACES, col(.1, .34), col(.5, .10));
                pen.wire(LaserPen.GEM, LaserPen.GEM_EDGES, core, soft, a, b);
                pen.at.translation(x, y, z).rotateY((float) Math.toRadians(-degrees * 1.4)).scale(h * 0.5f);
                pen.faces(LaserPen.GEM, LaserPen.GEM_FACES, col(.6, .55), col(.8, .3));
                pen.wire(LaserPen.GEM, LaserPen.GEM_EDGES, core * .7f, soft * .6f, white, b);
            }
            case "Gyroscope" -> {
                for (int i = 0; i < 3; i++) {
                    float w = (float) Math.toRadians(degrees * (1 - i * .22) * (i % 2 == 0 ? 1 : -1));
                    pen.at.translation(x, y, z).rotate(turned.identity().rotateAxis(w, i == 0 ? 1 : .3f, i == 1 ? 1 : .2f, i == 2 ? 1 : .4f).rotateX(i * 1.05f));
                    pen.arc(h * (1.05f - i * .24f), 0, 1, 32, core * (1.4f - i * .2f), soft, col(i / 3.0, 1), col(i / 3.0 + .3, 1), false);
                }
                Render3D.glowDot(c, at.x, at.y, at.z, h * .62, col(.2, .75));
                Render3D.glowDot(c, at.x, at.y, at.z, h * .22, white);
            }
            case "Atom" -> {
                for (int i = 0; i < 3; i++) {
                    float turn = (float) (t * spin.get() * .55 + i / 3.0) % 1;
                    pen.at.translation(x, y, z).rotateY((float) Math.toRadians(degrees * .3) + i * 1.0472f).rotateX(1.12f);
                    pen.arc(h * 1.08f, 0, 1, 28, core * .6f, soft * .5f, col(i / 3.0, .45), col(i / 3.0 + .2, .45), false);
                    pen.arc(h * 1.08f, turn - .32f, turn, 12, core * 1.4f, soft, col(i / 3.0, 1), col(i / 3.0, 1), true);
                    double w = turn * Math.PI * 2;
                    org.joml.Vector3f e = pen.at.transformPosition(new org.joml.Vector3f((float) Math.cos(w) * h * 1.08f, 0, (float) Math.sin(w) * h * 1.08f));
                    Render3D.glowDot(c, e.x + c.camera.x, e.y + c.camera.y, e.z + c.camera.z, h * .2, col(i / 3.0, 1));
                    Render3D.glowDot(c, e.x + c.camera.x, e.y + c.camera.y, e.z + c.camera.z, h * .08, white);
                }
                Render3D.glowDot(c, at.x, at.y, at.z, h * (.5 + .05 * Math.sin(t * 4)), col(.5, .9));
                Render3D.glowDot(c, at.x, at.y, at.z, h * .2, white);
            }
            case "Black hole" -> {
                Fx.model(c, Shapes.VOID, at, turned.identity().rotateY((float) Math.toRadians(degrees)), h * .082, Fx.FULL, -1, 255);
                pen = LaserPen.of(c);
                for (int ring = 0; ring < 5; ring++) {
                    pen.at.translation(x, y, z).rotateZ(.34f).rotateX(.18f).rotateY((float) Math.toRadians(degrees * (2.2 - ring * .3)));
                    pen.arc(h * (.62f + ring * .13f), 0, .86f, 26, core * (1.9f - ring * .25f), soft * 1.1f, col(ring * .12, .95 - ring * .15), col(ring * .12 + .4, .5 - ring * .07), false);
                }
                Render3D.glowRingFacing(c, at.x, at.y, at.z, h * .50, core * 1.1, soft * 1.5, white & 0xFFFFFF | 0xB0000000);
            }
            case "Plasma ball" -> {
                Render3D.glowRingFacing(c, at.x, at.y, at.z, h * .98, core, soft * 2.2, col(.1, .8));
                Render3D.glowDot(c, at.x, at.y, at.z, h * .95, col(.4, .22));
                long flash = (long) (t * 14);
                pen.at.translation(x, y, z).rotateY((float) Math.toRadians(degrees * .5));
                Random r = new Random(1);
                for (int i = 0; i < 7; i++) {
                    // the ends wander slowly over the glass, the threads between them jump
                    double u = Math.sin(t * .7 + i * 2.1) * .9, w = i * 2.39996 + t * (.35 + .1 * (i % 3)), f = Math.sqrt(1 - u * u);
                    float ex = (float) (Math.cos(w) * f) * h * .95f, ey = (float) u * h * .95f, ez = (float) (Math.sin(w) * f) * h * .95f, px = 0, py = 0, pz = 0;
                    r.setSeed(flash * 31 + i * 977);
                    for (int j = 1; j <= 5; j++) {
                        float v = j / 5f, wild = j == 5 ? 0 : h * .16f;
                        float nx = ex * v + (r.nextFloat() - .5f) * wild, ny = ey * v + (r.nextFloat() - .5f) * wild, nz = ez * v + (r.nextFloat() - .5f) * wild;
                        pen.edge(px, py, pz, nx, ny, nz, core * (1.2f - v * .6f), soft * .8f, col(i / 7.0, 1), col(i / 7.0 + .2, .85));
                        px = nx; py = ny; pz = nz;
                    }
                }
                Render3D.glowDot(c, at.x, at.y, at.z, h * .3, white);
            }
            case "Star of light" -> {
                for (int i = 0; i < 2; i++) {
                    pen.at.translation(x, y, z).rotate(turn(0, i == 0 ? degrees : degrees + 180)).scale(h * .66f * (i == 0 ? 1 : -1));
                    pen.faces(FOUR, FOUR_FACES, col(i * .5, .30), col(i * .5 + .2, .10));
                    pen.wire(FOUR, FOUR_EDGES, core, soft, i == 0 ? a : b, i == 0 ? b : a);
                }
                Render3D.glowDot(c, at.x, at.y, at.z, h * .34, col(.2, .9));
                Render3D.glowDot(c, at.x, at.y, at.z, h * .14, white);
            }
            case "Hologram" -> {
                double scan = t * .55 % 1;
                for (int i = 0; i < 9; i++) {
                    double v = i / 8.0 * 2 - 1, r = h * (1 - Math.abs(v)) * .95 + h * .03, near = Math.max(0, 1 - Math.abs((v + 1) / 2 - scan) * 5);
                    pen.at.translation(x, y + (float) (v * h * 1.25), z).rotateY((float) Math.toRadians(degrees * (i % 2 == 0 ? 1 : -1)));
                    pen.arc((float) r, 0, i % 2 == 0 ? 1 : .8f, 4 + (i % 2 == 0 ? 0 : 8), core * (float) (.8 + near), soft * (float) (.7 + near * .6), col(i / 9.0, .55 + .45 * near), col(i / 9.0 + .2, .55 + .45 * near), false);
                }
                // the light that paints it comes from below
                double low = at.y - h * 1.9;
                Render3D.glowWall(c, at.x, low, at.y - h * .2, at.z, h * .62, .20f, 0, 20, i -> col(i / 1000.0, 1));
            }
            case "Double helix" -> {
                for (int arm = 0; arm < 2; arm++) {
                    pen.at.translation(x, y, z).rotateY((float) Math.toRadians(degrees * 1.4) + arm * (float) Math.PI);
                    float px = 0, py = 0, pz = 0;
                    pen.curve();
                    for (int i = 0; i <= 26; i++) {
                        float v = i / 26f * 2 - 1, w = v * 5.2f, r = h * .72f * (float) Math.sqrt(1 - v * v * .82f), nx = (float) Math.cos(w) * r, ny = v * h * 1.25f, nz = (float) Math.sin(w) * r;
                        int one = col(i / 26.0 + arm * .5, 1);
                        if (i > 0) pen.edge(px, py, pz, nx, ny, nz, core * 1.2f, soft, one, one);
                        px = nx; py = ny; pz = nz;
                    }
                    pen.done();
                    if (arm == 0) for (int i = 1; i <= 26; i += 3) {
                        float v = i / 26f * 2 - 1, w = v * 5.2f, r = h * .72f * (float) Math.sqrt(1 - v * v * .82f), nx = (float) Math.cos(w) * r, ny = v * h * 1.25f, nz = (float) Math.sin(w) * r;
                        pen.edge(nx, ny, nz, -nx, ny, -nz, core * .6f, soft * .5f, col(i / 26.0, .56), col(i / 26.0 + .5, .56));
                    }
                }
            }
            default -> {
                // a cube in a cube, their corners joined
                pen.at.translation(x, y, z).rotate(turn(0, degrees)).scale(h);
                pen.wire(LaserPen.CUBE, LaserPen.CUBE_EDGES, core, soft, a, b);
                float in = .5f + .06f * (float) Math.sin(t * 2.4);
                for (int i = 0; i < 24; i += 3) pen.edge(LaserPen.CUBE[i], LaserPen.CUBE[i + 1], LaserPen.CUBE[i + 2], LaserPen.CUBE[i] * in, LaserPen.CUBE[i + 1] * in, LaserPen.CUBE[i + 2] * in, core * .6f, soft * .6f, col(i / 24.0, .8), col(i / 24.0 + .3, .5));
                pen.at.scale(in);
                pen.faces(LaserPen.CUBE, LaserPen.CUBE_FACES, col(.2, .30), col(.6, .14));
                pen.wire(LaserPen.CUBE, LaserPen.CUBE_EDGES, core * .9f, soft * .8f, white, b);
                Render3D.glowDot(c, at.x, at.y, at.z, h * .4, col(.4, .7));
            }
        }
    }

    private static final float[] FOUR = {1, 1, 1, 1, -1, -1, -1, 1, -1, -1, -1, 1};
    private static final int[] FOUR_EDGES = {0, 1, 0, 2, 0, 3, 1, 2, 2, 3, 3, 1}, FOUR_FACES = {0, 1, 2, 2, 0, 2, 3, 3, 0, 3, 1, 1, 1, 2, 3, 3};

    // ------------------------------------------------------------------ the explosion

    private void boom(Render3D.Ctx c, Boom b, double t) {
        double k = boomSize.get();
        // one before the very eyes must not cover the fight
        double near = Fx.part(b.at.distanceTo(c.camera), 0.8, 3.2);
        double flash = near * Math.pow(1 - Fx.clamp(t / 0.28), 2);
        int own = kind.is("Minecraft") ? CrystalModels.of(model.is(GAME) ? "Royal crystal" : row(model)).light() : 0;
        if (flash > 0.01) Render3D.glowDot(c, b.at.x, b.at.y, b.at.z, (0.8 + t * 5) * k, own != 0 ? ColorUtil.withAlpha(own, (int) (170 * flash)) : col(0, .66 * flash));
        switch (b.what) {
            case "Shockwave" -> {
                double u = t / 0.55;
                if (u < 1) {
                    double f = near * (1 - u) * (1 - u);
                    Render3D.glowRingFacing(c, b.at.x, b.at.y, b.at.z, 3.2 * k * Fx.out(u), 0.05 * (1 - u), 0.4 * (1 - u) + .05, col(.1, f));
                    Render3D.glowRingFacing(c, b.at.x, b.at.y, b.at.z, 2.0 * k * Fx.out(u), 0.03 * (1 - u), 0.25, col(.5, f * .8));
                }
                for (int i = 0; i < 2; i++) { double shift = i * .35; Fx.shockwave(c, b.floor, (4.2 - i * 1.2) * k, (t - i * .10) / .65, .7 * k, j -> col(j / 1000.0 + shift, near)); }
            }
            case "Rays" -> {
                double u = t / 0.5;
                if (u >= 1) return;
                LaserPen pen = LaserPen.of(c);
                pen.at.translation((float) (b.at.x - c.camera.x), (float) (b.at.y - c.camera.y), (float) (b.at.z - c.camera.z));
                Random r = new Random(b.seed);
                for (int i = 0; i < 30; i++) {
                    double y = 1 - 2 * (i + .5) / 30, a = i * 2.39996 + r.nextDouble() * .5, w = Math.sqrt(1 - y * y), len = (2.2 + r.nextDouble() * 2.2) * k, head = len * Fx.out(u), tail = len * Fx.in(Math.min(1, u * 1.15));
                    float dx = (float) (Math.cos(a) * w), dy = (float) y, dz = (float) (Math.sin(a) * w);
                    pen.edge(dx * (float) tail, dy * (float) tail, dz * (float) tail, dx * (float) head, dy * (float) head, dz * (float) head, (float) (.022 * k * (1 - u)), (float) (.09 * k * (1 - u)), col(i / 30.0, 0), col(i / 30.0, near));
                }
                Fx.shockwave(c, b.floor, 3 * k, u, .3, j -> col(j / 1000.0, near));
            }
            case "Spiral" -> {
                double u = t / 0.75;
                if (u >= 1) return;
                LaserPen pen = LaserPen.of(c);
                double f = near * (1 - u * u);
                Fx.shockwave(c, b.floor, 3.4 * k, u, .35, j -> col(j / 1000.0, near));
                for (int arm = 0; arm < 7; arm++) {
                    pen.at.translation((float) (b.at.x - c.camera.x), (float) (b.at.y - c.camera.y + (arm - 3) * .16 * k * (1 + u)), (float) (b.at.z - c.camera.z)).rotateY((float) (arm * .8976 - u * 7)).rotateX(.12f * (arm - 3));
                    float px = 0, pz = 0;
                    pen.curve();
                    for (int i = 1; i <= 22; i++) {
                        float p = (i - 1) / 22f, v = i / 22f, r = (float) (3.1 * k * Fx.out(u) * v), w = v * 3.1f, nx = (float) Math.cos(w) * r, nz = (float) Math.sin(w) * r;
                        pen.edge(px, 0, pz, nx, 0, nz, (float) (.036 * k), (float) (.10 * k), col(arm / 7.0 + p * .3, f * p * Math.min(1, (1 - p) * 5)), col(arm / 7.0 + v * .3, f * v * Math.min(1, (1 - v) * 5)));
                        px = nx; pz = nz;
                    }
                    pen.done();
                }
            }
            case "Implosion" -> {
                if (t < 0.16) {
                    double u = t / 0.16;
                    Render3D.glowRingFacing(c, b.at.x, b.at.y, b.at.z, 2.2 * k * (1 - Fx.in(u)), .03, .25, col(.2, near * u));
                    return;
                }
                if (b.step == 0) { b.step = 1; glow.burst(b.at, 34, 8 * k, .6f, (float) (.09 * k)); }
                double u = (t - .16) / .45;
                if (u >= 1) return;
                Render3D.glowDot(c, b.at.x, b.at.y, b.at.z, 1.7 * k * (1 - u), col(.1, near * .7 * (1 - u)));
                Render3D.glowRingFacing(c, b.at.x, b.at.y, b.at.z, 3.4 * k * Fx.out(u), .05 * (1 - u), .4, col(.4, near * (1 - u) * (1 - u)));
                Fx.shockwave(c, b.floor, 3.6 * k, u, .5, j -> col(j / 1000.0, near));
            }
            case "Lightning" -> {
                double u = t / 0.5;
                if (u >= 1) return;
                Random r = new Random(b.seed);
                long shape = b.seed + (long) (t * 22);
                for (int i = 0; i < 11; i++) {
                    double a = i * .571 + r.nextDouble() * .5, len = (2 + r.nextDouble() * 1.8) * k * Fx.out(u * 2);
                    Vec3d end = b.at.add(Math.cos(a) * len, (r.nextDouble() - .22) * 3.4 * k, Math.sin(a) * len);
                    Fx.bolt(c, b.at, end, 7, .22 * k, shape + i * 71, .024 * k * (1 - u * .6), .13 * k, col(i / 11.0, near * (1 - u)));
                }
                Fx.shockwave(c, b.floor, 3.2 * k, u, .4, j -> col(j / 1000.0, near));
            }
            case "Pixel fire" -> {
                for (Debris.Piece p : b.fire) {
                    float v = p.age / p.life;
                    p.glowing = v < .55f;
                    p.rgb = v < .18f ? HatModel.mix(0xFFF9D6, 0xFFD23E, v / .18) : v < .42f ? HatModel.mix(0xFFD23E, 0xF2701D, (v - .18) / .24) : v < .65f ? HatModel.mix(0xF2701D, 0x7A2A1C, (v - .42) / .23) : HatModel.mix(0x5A4644, 0x2E2C30, (v - .65) / .35);
                }
            }
            case "Big skull" -> {
                double u = t / 1.05;
                if (u >= 1) return;
                double grow = Fx.pop(t / .22);
                int alpha = (int) (235 * near * (1 - Fx.part(u, .45, 1)));
                Vec3d at = b.at.add(0, .3 + u * 1.1, 0);
                Quaternionf way = turned.identity().rotateY((float) (Math.atan2(c.camera.x - at.x, c.camera.z - at.z) + Math.PI + .25 * Math.sin(t * 9) * (1 - u)));
                Fx.model(c, CrystalModels.of("Skull").core(), at, way, .17 * k * grow, Fx.FULL, col(0, 1), alpha);
                Render3D.glowDot(c, at.x, at.y, at.z, 1.7 * k * grow, 0x58E6F5 | (int) (alpha * .35) << 24);
            }
            default -> { if (t < .5) Fx.shockwave(c, b.floor, 2.8 * k, t / .5, .3, j -> own != 0 ? ColorUtil.withAlpha(own, (int) (200 * near)) : col(j / 1000.0, near)); }
        }
    }
}
