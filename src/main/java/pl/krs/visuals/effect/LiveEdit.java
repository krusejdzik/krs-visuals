package pl.krs.visuals.effect;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.ScreenPass;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

import java.util.Random;

/**
 * A music edit made live, hands off: the player dances, a film camera cuts and speeds up on the beat, light runs over the ground, the walls and the sky.
 * Only the picture changes. The real player stands still and nothing is sent; as soon as somebody plays, or gets hurt, the normal view comes back.
 */
public class LiveEdit extends Module {
    private static final RenderPipeline PIPELINE = ScreenPass.pipeline("live_edit");
    private static final double FAR = 4; // as far as the game's own third-person view

    public record Shot(Vec3d pos, float yaw, float pitch, float roll) {}

    private final NumberSetting power = add(new NumberSetting("Intensity", 1.0, 0.4, 1.5, 0.1));
    private final BoolSetting dance = add(new BoolSetting("Dance", true));
    private final ModeSetting style = add(new ModeSetting("Dance style", "Mixed", "Mixed", "Emotional", "Hip-hop", "Hard rap", "Street story", "King of pop").when(dance::isOn));
    private final NumberSetting shake = add(new NumberSetting("Camera shake", 0.7, 0, 1.5, 0.1));
    private final NumberSetting screen = add(new NumberSetting("Picture effects", 0.8, 0, 1.5, 0.1));
    private final NumberSetting flashes = add(new NumberSetting("Flashes", 0.4, 0, 1, 0.1));
    private final BoolSetting stage = add(new BoolSetting("Light on ground and walls", true));
    private final BoolSetting sky = add(new BoolSetting("Sky show", true));
    private final BoolSetting ghosts = add(new BoolSetting("Afterimages", true));
    private final BoolSetting bars = add(new BoolSetting("Film bars", true));
    private final BoolSetting card = add(new BoolSetting("Song card", true));
    private final BoolSetting cleanView = add(new BoolSetting("Hide hotbar", true));
    private final BoolSetting giveWay = add(new BoolSetting("Stop when you play", true));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6));

    private final Stage show = new Stage(this);
    private final Random rnd = new Random();
    /** For the showcase: the camera stays in one place. */
    public static boolean demoStill;
    private boolean on;
    private Perspective mine;
    private long restUntil = System.nanoTime();
    private float lastYaw, lastPitch, looked;

    // the film
    /** 1 for a sad, floating song: long shots, few colours, light that breathes; 0 for dance music. */
    private double soft;
    private long ghostAt = System.nanoTime();
    private long last, cutAt, flashAt, dropAt;
    private double beat, film, shotFrom, shotLasts = 8, push, whip, flash, impact, kick, lively, fov = 70, clear = 1;
    private int beats, drops, notes, kind = 1;
    private double angle, spin = 1, tilt;
    private Shot now;

    public LiveEdit() { super("LiveEdit", "A music edit made live: your character dances, the camera and the world follow the beat. Hands off.", Category.WORLD); }

    private static LiveEdit running() { LiveEdit m = ModuleManager.get(LiveEdit.class); return m != null && m.isEnabled() && m.on ? m : null; }
    public static boolean active() { return running() != null; }
    public static boolean hidesHotbar() { LiveEdit m = running(); return m != null && m.cleanView.isOn(); }

    @Override
    protected void onEnable() { restUntil = System.nanoTime(); drops = Bridges.MUSIC.drops(); }

    @Override
    protected void onDisable() { end(); }

    @Override
    public void onTick() {
        Bridges.MUSIC.want();
        var p = mc.player;
        boolean free = mc.currentScreen == null || mc.currentScreen instanceof ChatScreen;
        boolean fit = free && p.isAlive() && p.hurtTime == 0 && !p.isSpectator() && !p.isInvisible() && !p.hasVehicle() && p.getPose() == EntityPose.STANDING && p.isOnGround();
        if (!fit) rest(p.hurtTime > 0 ? 5 : free ? 0.6 : 0.2);
        if (giveWay.isOn()) {
            var o = mc.options;
            if (o.forwardKey.isPressed() || o.backKey.isPressed() || o.leftKey.isPressed() || o.rightKey.isPressed() || o.jumpKey.isPressed() || o.sneakKey.isPressed()
                    || o.attackKey.isPressed() || o.useKey.isPressed()) rest(2.5);
            looked = looked * 0.9f + Math.abs(MathHelper.wrapDegrees(p.getYaw() - lastYaw)) + Math.abs(p.getPitch() - lastPitch);
            if (looked > 12) rest(2.5);
        } else if (p.getVelocity().horizontalLengthSquared() > 0.003) rest(1);
        lastYaw = p.getYaw();
        lastPitch = p.getPitch();
        // the player changed the view with the game's own key
        if (on && mc.options.getPerspective() != Perspective.THIRD_PERSON_BACK) { mine = mc.options.getPerspective(); rest(4); }
        boolean go = System.nanoTime() >= restUntil;
        if (go && !on) begin(); else if (!go && on) end();
        if (on) show.tick();
    }

    private void rest(double seconds) { restUntil = Math.max(restUntil, System.nanoTime() + (long) (seconds * 1e9)); }

    private void begin() {
        on = true;
        mine = mc.options.getPerspective();
        mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        last = 0;
        looked = 0;
        drops = Bridges.MUSIC.drops();
        beat = Bridges.MUSIC.beat();
        beats = (int) Math.floor(beat);
        notes = Bridges.MUSIC.notes();
        show.begin();
        cut(true);
        if (dance.isOn() && Dance.riding()) { Ride.leap(); kind = 1; angle = spin * 30; shotLasts = Bridges.MUSIC.period() < 0.45 ? 4 : 3; } // the jump off the vehicle is seen whole
    }

    private void end() {
        if (!on) return;
        on = false;
        now = null;
        if (mine != null) mc.options.setPerspective(mine);
        Dance.stop();
        show.end();
        Bridges.SCREEN.cameraCut();
        Bridges.MUSIC.cameraCut();
    }

    // ------------------------------------------------------------------ once per frame, before anything is drawn

    public static Shot camera(Entity e, boolean third, float td) {
        LiveEdit m = running();
        if (m == null || e != mc.player || !third) return null;
        m.frame(td);
        return m.now;
    }

    private void frame(float td) {
        long t = System.nanoTime();
        double dt = last == 0 ? 0 : Math.min(0.1, (t - last) / 1e9), period = Bridges.MUSIC.period();
        last = t;
        kick = Bridges.MUSIC.kick();
        lively += (Bridges.MUSIC.lively() - lively) * (1 - Math.exp(-dt * 1.5));
        soft += (Bridges.MUSIC.feel() - soft) * (1 - Math.exp(-dt * 0.8));
        double was = beat;
        beat = Bridges.MUSIC.beat();
        // right after a drop everything slows down, then it bursts ahead
        double since = (t - dropAt) / 1e9 / period, rate = dropAt == 0 || since > 5 ? 1 : since < 1.6 ? 0.22 : since < 3 ? 2.2 : 1;
        film += (Dance.flow(beat) - Dance.flow(was)) * rate * (0.5 + 1.0 * lively) * (1 - 0.5 * soft);
        int n = (int) Math.floor(beat);
        if (Bridges.MUSIC.drops() != drops) { drops = Bridges.MUSIC.drops(); drop(t); }
        else if (n != beats) beat(n);
        beats = n;
        if (Bridges.MUSIC.notes() != notes) {
            notes = Bridges.MUSIC.notes();
            if (soft > 0.3 && Bridges.MUSIC.sounds()) show.note(soft);
            if (soft > 0.5 && ghosts.isOn() && lively > 0.35 && t - ghostAt > 900_000_000L) { ghostAt = t; show.ghost(); }
        }
        push *= Math.exp(-dt * 6);
        whip *= Math.exp(-dt * 11);
        flash *= Math.exp(-dt * 9);
        impact = Math.max(0, impact - dt / 0.10);
        Dance.wide = show.wide;
        Dance.high = show.high;
        if (dance.isOn()) Dance.frame(beat, lively, power.get() * (0.55 + 0.55 * lively), dt, style.get()); else Dance.stop();
        now = film(td, dt);
    }

    private void beat(int n) {
        boolean strong = Bridges.MUSIC.sounds() && lively > 0.3;
        if (strong) {
            show.beat(n, lively);
            if (ghosts.isOn() && soft < 0.5 && (lively > 0.6 || n % 2 == 0)) show.ghost();
            if (n % 32 == 0 && Bridges.MUSIC.club() > 0.5 && lively > 0.55 && dance.isOn() && !Dance.tricking(beat)) Dance.trick(beat, Bridges.MUSIC.period() < 0.42 ? 4 : 2);
        }
        if (beat - shotFrom >= shotLasts - 0.5) cut(strong);
    }

    private void drop(long t) {
        dropAt = t;
        if (dance.isOn()) Dance.trick(beat, Bridges.MUSIC.period() < 0.42 ? 4 : 3);
        push = 1.6;
        impact = 1;
        flash(1, t);
        show.drop();
        cut(true);
        shotLasts = 4;
    }

    /** At most two flashes in a second, however fast the song is. */
    private void flash(double how, long t) {
        if (flashAt != 0 && t - flashAt < 500_000_000L) return;
        flashAt = t;
        flash = how;
    }

    // ------------------------------------------------------------------ camera

    /** angle around the player (0 = in front), height, distance, the height it looks at, field of view. */
    private double[] place(int k, double s) {
        double a = angle, d = spin;
        return switch (k) {
            case 0 -> new double[]{a * 0.5 + d * s * 4, 0.28, 2.5 - 0.10 * s, 1.15, 78};           // low, like a hero
            case 1 -> new double[]{a + d * s * 17, 1.35 + 0.25 * Math.sin(s * 0.5), 3.6, 0.95, 72}; // around
            case 2 -> new double[]{a * 0.35 + d * s * 3, 1.62, 1.35 + 0.05 * s, 1.55, 62};          // face
            case 3 -> new double[]{a + d * s * 10, 3.6, 1.0, 0.7, 80};                              // from above
            case 4 -> new double[]{90 * d + d * s * 5, 0.95, 3.0, 0.95, 70};                        // from the side
            case 5 -> new double[]{180 + a * 0.4 + d * s * 4, 0.35, 2.9, 1.75, 88};                 // behind, with the sky
            case 6 -> new double[]{a * 0.6, 1.25, Math.max(1.5, 4.0 - 0.45 * s), 1.2, 74};          // closer and closer
            case 7 -> { double q = Fx.part(s, 0, 6); yield new double[]{a * 0.4, 1.3, 1.5 + 2.4 * q, 1.2, 108 - 58 * q}; } // the background runs away
            case 8 -> new double[]{a + d * s * 42, 0.3 + 0.35 * Math.min(6, s), 3.3, 1.0, 82};      // spiral
            default -> new double[]{a * 0.7 + d * s * 6, 0.22, 2.4, 0.80, 80};                      // feet
        };
    }

    private void cut(boolean quick) {
        int[] from = soft > 0.5 ? new int[]{1, 2, 6, 0, 5, 1, 4} : lively < 0.3 ? new int[]{1, 2, 5, 6, 0, 1} : lively < 0.68 ? new int[]{0, 1, 2, 4, 5, 6, 7, 9} : new int[]{0, 1, 3, 4, 5, 7, 8, 9, 2};
        Vec3d feet = mc.player.getEntityPos();
        int best = 1;
        double most = -1;
        // the shot with room for it; in a tight place that is the one that gets closest to what it wants
        for (int i = 0; i < 6 && most < 0.92; i++) {
            int k = from[rnd.nextInt(from.length)];
            if (k == kind) continue;
            double a = angle, d = spin;
            angle = (rnd.nextDouble() - 0.5) * 120;
            spin = rnd.nextBoolean() ? 1 : -1;
            double room = room(feet.add(0, 1, 0), point(feet, place(k, 1)));
            if (room > most) { most = room; best = k; } else { angle = a; spin = d; }
        }
        kind = best;
        shotFrom = Math.floor(beat);
        shotLasts = !Bridges.MUSIC.sounds() ? 12 : lively < 0.3 ? 8 : lively < 0.6 ? 4 : kind == 9 || kind == 3 ? 2 : new int[]{1, 2, 2, 4, 4}[rnd.nextInt(5)];
        if (soft > 0.5 && Bridges.MUSIC.sounds()) shotLasts = lively < 0.4 ? 16 : lively < 0.7 ? 8 : rnd.nextBoolean() ? 8 : 4;
        film = 0;
        tilt = (rnd.nextDouble() - 0.5) * 2 * (4 + 9 * lively * (1 - 0.6 * soft));
        cutAt = System.nanoTime();
        if (quick && lively > 0.3 && soft < 0.6) {
            whip = rnd.nextInt(3) == 0 ? rnd.nextBoolean() ? 1 : -1 : 0;
            push = Math.max(push, 0.7);
            if (lively > 0.6) flash(0.45, cutAt);
        }
        clear = 1;
        Bridges.SCREEN.cameraCut();
        Bridges.MUSIC.cameraCut();
    }

    /** Never further from the player than the game's own view from outside. */
    private Vec3d point(Vec3d feet, double[] q) {
        double a = Math.toRadians(mc.player.bodyYaw + q[0]), flat = Math.min(FAR, q[2]);
        return feet.add(-Math.sin(a) * flat, q[1], Math.cos(a) * flat);
    }

    /** The part of the way from one point to the other that is free, 0-1. */
    private double room(Vec3d from, Vec3d to) {
        double len = from.distanceTo(to), free = 1;
        for (int i = 0; i < 5; i++) {
            Vec3d off = i == 0 ? Vec3d.ZERO : new Vec3d(i < 3 ? 0.12 : -0.12, i % 2 == 0 ? 0.12 : -0.12, i < 3 ? -0.12 : 0.12);
            HitResult h = mc.world.raycast(new RaycastContext(from.add(off), to.add(off), RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, mc.player));
            if (h.getType() != HitResult.Type.MISS) free = Math.min(free, Math.max(0, h.getPos().distanceTo(from.add(off)) - 0.15) / len);
        }
        return free;
    }

    private Shot film(float td, double dt) {
        Vec3d feet = Render3D.lerpPos(mc.player, td);
        DancePose d = Dance.pose();
        double k = Dance.amount(), time = System.nanoTime() % 1_000_000_000_000L / 1e9, s = film;
        double[] q = demoStill ? new double[]{28, 1.25, 3.9, 0.95, 62} : place(kind, s);
        double yaw = Math.toRadians(mc.player.bodyYaw);
        Vec3d front = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        // the camera goes along with the steps and half of every jump
        Vec3d body = feet.add(right.multiply(d.side * k * 0.6)).add(front.multiply(d.ahead * k * 0.6));
        Vec3d chest = body.add(0, 1, 0), want = point(body, q), aim = body.add(0, q[3] + d.up * k * 0.7, 0);
        double free = room(chest, want);
        // it gets out of a wall at once and moves back slowly
        clear = free < clear ? free : clear + (free - clear) * (1 - Math.exp(-dt * 3));
        Vec3d pos = chest.lerp(want, clear);
        double hard = shake.get() * power.get() * (1 - 0.65 * soft), jolt = hard * (kick * (0.25 + 0.75 * lively) + push * 0.5);
        Vec3d way = aim.subtract(pos).normalize();
        float y = (float) Math.toDegrees(Math.atan2(-way.x, way.z)), p = (float) -Math.toDegrees(Math.asin(MathHelper.clamp(way.y, -1, 1)));
        y += (float) (noise(time * 17, 1) * 1.7 * jolt + noise(time * 0.7, 2) * 1.5 + whip * 38);
        p += (float) (noise(time * 17, 3) * 1.4 * jolt + noise(time * 0.6, 4));
        float roll = (float) (tilt * (0.4 + 0.6 * Math.cos(s * 0.4)) + noise(time * 15, 5) * 2.2 * jolt + (beats % 2 == 0 ? 1 : -1) * kick * 1.6 * hard * lively + (kind == 3 ? s * 14 * spin : 0));
        double wide = q[4] + (clear < 0.7 ? (0.7 - clear) * 30 : 0);
        fov = MathHelper.clamp(wide * (1 - 0.07 * power.get() * kick * (0.3 + lively) - 0.16 * Math.min(1.5, push)), 30, 115);
        return new Shot(pos, y, MathHelper.clamp(p, -89, 89), roll);
    }

    /** Smooth noise from -1 to 1. */
    private static double noise(double t, int which) { return 0.6 * Math.sin(t + which * 11.3) + 0.4 * Math.sin(t * 1.83 + which * 5.7); }

    public static float fov(float usual) { LiveEdit m = running(); return m == null || m.now == null ? usual : (float) m.fov; }

    /** Half of the height of the picture in degrees; the film bars take some of it. */
    static double half(double usual) {
        LiveEdit m = running();
        return m == null || m.now == null ? usual : Math.toDegrees(Math.atan(Math.tan(Math.toRadians(Math.min(m.fov, 100) / 2)) * (m.bars.isOn() ? 0.80 : 1)));
    }
    /** How high the dancer is above the ground. */
    static double lifted() { return Math.max(0, Dance.pose().up * Dance.amount()); }

    // ------------------------------------------------------------------ light in the world, and the finished picture

    net.minecraft.entity.player.PlayerEntity dancer() { return mc.player; }
    int tint(double offset, double alpha) { return VisualUtil.color(useTheme.isOn(), color, (float) (offset * (1 - 0.75 * soft)), (float) alpha); }
    double power() { return power.get(); }
    double lively() { return lively; }
    double soft() { return soft; }
    double beatClock() { return beat; }
    double kick() { return kick; }

    @Override
    public void onWorldRender(Render3D.Ctx c) { if (on && now != null) show.render(c, stage.isOn(), sky.isOn()); }

    @Override
    public void onHudRender(DrawContext ctx, float td) {
        if (on && card.isOn()) Bridges.MUSIC.extraPanel(ctx, td);
    }

    public static void draw(ScreenPass.View view) {
        LiveEdit m = running();
        if (m != null && m.now != null) m.picture(view);
    }

    private final Matrix4f parameters = new Matrix4f().zero();
    private final Vector4f column = new Vector4f();
    private final Vector3f offset = new Vector3f();

    private void picture(ScreenPass.View view) {
        double s = screen.get(), hit = kick * (0.2 + 0.8 * lively) * power.get(), snare = Bridges.MUSIC.snare() * lively, shove = Math.min(1, push);
        float time = (float) (System.nanoTime() % 100_000_000_000L / 1e9);
        int rgb = tint(beat * 0.06 % 1, 1);
        parameters.setColumn(0, column.set(bars.isOn() ? (float) (0.085 + 0.02 * hit) : 0, (float) (1 + s * ((0.18 * lively + 0.25 * hit) * (1 - soft) - 0.30 * soft)), (float) (1 + s * (0.06 + 0.10 * hit)), time));
        parameters.setColumn(1, column.set(ColorUtil.red(rgb) / 255f, ColorUtil.green(rgb) / 255f, ColorUtil.blue(rgb) / 255f, (float) (s * (0.05 + 0.14 * hit))));
        parameters.setColumn(2, column.set((float) (whip * 0.16 * Math.min(1, s)), 0, (float) (s * (push > 0.9 ? 0.5 : 0) + s * 0.22 * snare), (float) (0.35 + 0.35 * hit + 0.20 * soft)));
        // the middle of the dancer, for the frame where only the shape is left
        Vec3d body = Render3D.lerpPos(mc.player, mc.getRenderTickCounter().getTickProgress(true)).add(0, 0.95 + Dance.pose().up * Dance.amount(), 0).subtract(view.camera());
        boolean inverted = impact > 0 && flashes.get() > 0 && s > 0;
        ScreenPass.draw(PIPELINE, parameters, column.set((float) (flash * 0.75 * flashes.get()), inverted ? 1 : 0, (float) (s * (0.0015 + 0.008 * hit + 0.010 * shove)), (float) (s * (0.05 * hit * lively + 0.16 * shove))),
                offset.set((float) body.x, (float) body.y, (float) body.z), view.toSpace());
    }
}
