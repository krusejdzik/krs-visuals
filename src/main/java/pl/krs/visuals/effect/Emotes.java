package pl.krs.visuals.effect;

import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.krs.visuals.gui.EmoteScreen;
import pl.krs.visuals.gui.EmoteWheel;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.ActionSetting;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.TextSetting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static pl.krs.visuals.effect.EmoteMoves.*;

/** Emotes chosen from a wheel. Only the picture of the own figure moves: the player stands where it stood, nothing is pressed or sent, so nobody else sees them. */
public class Emotes extends Module {
    private static final String FIRST = "Wave,Clap,Cheer,Laugh,Love,Cry,Sit,Disco";
    /** The slots of the first page, chosen by the player. */
    private final TextSetting wheel = add(new TextSetting("Wheel", FIRST, 400));
    private final ActionSetting choose = add(new ActionSetting("Emotes on the wheel", "Choose", () -> mc.setScreen(new EmoteScreen(new SettingsScreen()))));
    private final ModeSetting view = add(new ModeSetting("View during an emote", "From the front", "From the front", "From behind", "Unchanged"));
    private final BoolSetting extras = add(new BoolSetting("Extras", true));
    private final BoolSetting hide = add(new BoolSetting("Put items away", true));

    private int now = -1, last = -1;
    private long from, frame;
    private double k, blend = 1;
    private final DancePose pose = new DancePose(), old = new DancePose();
    private Perspective mine, set;
    private int shown, at;

    public Emotes() { super("Emotes", "A wheel of emotes under a key.", Category.PLAYER); }

    private static Emotes get() { return ModuleManager.get(Emotes.class); }

    // ------------------------------------------------------------------ choosing

    /** The key of the wheel. It switches the effect on when it was off. */
    public static void open() {
        Emotes m = get();
        if (m == null || mc.currentScreen != null || mc.player == null) return;
        if (!m.isEnabled()) m.setEnabled(true);
        mc.setScreen(new EmoteWheel());
    }

    /** The eight emotes of the player's own page; -1 is an empty slot. */
    public static int[] own() {
        String all = get().wheel.get();
        if (!all.equals(read)) { read = all; slots = read(all); }
        return slots.clone();
    }
    private static String read;
    private static int[] slots;
    private static int[] read(String all) {
        int[] out = new int[EACH];
        String[] names = all.split(",", -1);
        for (int i = 0; i < EACH; i++) out[i] = i < names.length ? find(names[i]) : -1;
        return out;
    }
    public static void own(int[] slots) { get().wheel.set(String.join(",", Arrays.stream(slots).mapToObj(i -> i < 0 ? "" : ALL.get(i).name()).toList())); }
    public static void ownAgain() { get().wheel.set(FIRST); }

    /** Whether the player may do it now; a vehicle and the live edit have the figure for themselves. */
    public static boolean free() {
        return mc.player != null && stands(mc.player) && !Dance.riding() && !LiveEdit.active();
    }
    private static boolean stands(net.minecraft.entity.player.PlayerEntity p) {
        return p.isAlive() && !p.isSpectator() && !p.hasVehicle() && !p.isGliding() && (p.getPose() == EntityPose.STANDING || p.getPose() == EntityPose.CROUCHING);
    }

    public static void play(int which) {
        Emotes m = get();
        if (m == null || which < 0 || which >= ALL.size() || !free()) return;
        m.begin(which);
        m.started = which;
        m.turn = (int) (System.currentTimeMillis() / 1000 % 1_000_000);
        if (m.view.is("Unchanged")) return;
        Perspective want = m.view.is("From behind") ? Perspective.THIRD_PERSON_BACK : Perspective.THIRD_PERSON_FRONT;
        if (m.set == null) m.mine = mc.options.getPerspective();
        if (mc.options.getPerspective() != want) mc.options.setPerspective(want);
        m.set = want;
    }

    private void begin(int which) {
        old.copy(pose);
        blend = k > 0.05 ? 0 : 1;
        now = last = which;
        from = System.nanoTime();
        burst = 0;
    }

    private void end() {
        now = -1;
        if (foreign()) return;
        // back to the player's own view, unless it was changed in the meantime
        if (set != null && mc.options.getPerspective() == set) mc.options.setPerspective(mine);
        set = null;
    }

    // ------------------------------------------------------------------ for the others

    private int turn;
    /** What this player does now, for the others; null when nothing. A short emote stays for a few seconds, so that everybody hears of it. */
    static com.google.gson.JsonObject shared() {
        Emotes m = get();
        if (m == null || !m.isEnabled() || m.started < 0 || m.now < 0 && (System.nanoTime() - m.from) / 1e9 > 6 || m.now < 0 && ALL.get(m.started).lasts() <= 0) return null;
        var o = new com.google.gson.JsonObject();
        o.addProperty("Emote", ALL.get(m.started).name());
        o.addProperty("Turn", m.turn);
        o.addProperty(m.extras.getName(), m.extras.isOn());
        o.addProperty(m.hide.getName(), m.hide.isOn());
        return o;
    }
    private int started = -1;

    /** Another player does this; the same turn is the same emote, heard of again. */
    void mimic(com.google.gson.JsonObject o) {
        if (o == null) { if (now >= 0 && ALL.get(now).lasts() <= 0) now = -1; return; }
        int which = find(o.get("Emote").getAsString()), t = o.get("Turn").getAsInt();
        if (which < 0 || t == turn) return;
        turn = t;
        begin(which);
    }

    private Vec3d stood;
    private void follow() {
        var p = me();
        Vec3d at = p.getEntityPos();
        boolean moves = stood != null && (at.subtract(stood).horizontalLengthSquared() > 0.0025 || Math.abs(at.y - stood.y) > 0.1);
        stood = at;
        if (now < 0) return;
        if (!stands(p) || Dance.body(p) instanceof Dance.Body b && b.riding() || p.hurtTime > 0 || p.handSwinging || p.isUsingItem() || moves && !ALL.get(now).walk()) { now = -1; return; }
        p.bodyYaw += MathHelper.wrapDegrees(p.headYaw - p.bodyYaw) * 0.35f;
    }

    private Dance.Body body() { return foreign() ? SharedEffects.body(me().getId()) : Dance.MINE; }
    private void show(DancePose p, double how, boolean hands, boolean near) { Dance.Body b = body(); if (b != null) b.emote(p, how, hands, near); }

    @Override
    protected void onDisable() {
        if (!ModuleManager.onStage() && set != null) end();
        now = last = -1;
        k = 0;
        bits.clear();
        show(null, 0, false, false);
    }

    // ------------------------------------------------------------------ playing

    @Override
    public void onTick() {
        if (foreign()) { follow(); return; }
        if (!ModuleManager.onStage()) EmoteWheel.prepare();
        if (ModuleManager.onStage()) { // the preview goes through the wheel
            if (shown-- <= 0) {
                int[] own = own();
                int tries = 0;
                do at = (at + 1) % EACH; while (own[at] < 0 && ++tries < EACH);
                if (own[at] >= 0) begin(own[at]);
                shown = 76;
            } else if (shown == 10) now = -1;
            return;
        }
        if (now < 0) { if (k <= 0) show(null, 0, false, false); return; }
        var p = mc.player;
        var o = mc.options;
        // the figure turns to where the player looks, so the view from the front shows its front; the game never sends this angle
        p.bodyYaw += MathHelper.wrapDegrees(p.headYaw - p.bodyYaw) * 0.35f;
        boolean moves = o.forwardKey.isPressed() || o.backKey.isPressed() || o.leftKey.isPressed() || o.rightKey.isPressed() || o.jumpKey.isPressed() || o.sneakKey.isPressed() || !p.isOnGround()
                || p.getVelocity().horizontalLengthSquared() > 0.004;
        if (!free() || p.hurtTime > 0 || o.attackKey.isPressed() || o.useKey.isPressed() || p.handSwinging || moves && !ALL.get(now).walk()) end();
        // nobody runs looking into his own face
        else if (moves && set == Perspective.THIRD_PERSON_FRONT && mc.options.getPerspective() == set) mc.options.setPerspective(set = Perspective.THIRD_PERSON_BACK);
    }

    /** For the showcase: this emote at this moment. */
    static int demo = -1;
    static double demoTime = -1;
    public static void demo(int which, double t) { demo = which; demoTime = t; }

    private double time() { return demo >= 0 && demoTime >= 0 && !foreign() ? demoTime : (System.nanoTime() - from) / 1e9; }

    /** Once per frame, whoever asks first. */
    private void frame() {
        long t = System.nanoTime();
        double dt = Math.min(0.1, (t - frame) / 1e9);
        if (dt < 0.0005) return;
        frame = t;
        if (demo >= 0 && !foreign()) { now = last = demo; k = 1; }
        if (last < 0) return;
        if (!foreign() && Dance.riding()) { now = last = -1; k = 0; return; } // the vehicle has the figure
        double at = time(), lasts = ALL.get(last).lasts();
        if (now >= 0 && (demo < 0 || foreign()) && lasts > 0 && at > lasts) { if (ModuleManager.onStage()) now = -1; else end(); }
        k = MathHelper.clamp(k + (now >= 0 ? dt / 0.22 : -dt / 0.30), 0, 1);
        if (k <= 0 && now < 0) { last = -1; show(null, 0, false, false); return; }
        pose(last, at, pose);
        if (blend < 1) {
            blend = Math.min(1, blend + dt / 0.30);
            old.mix(pose, (float) RapMoves.smooth(blend));
            pose.copy(old);
        }
        show(pose, RapMoves.smooth(k), ALL.get(last).walk(), nearFace(last));
        if (extras.isOn() && now >= 0) extras(at, dt);
    }

    /** Called right before the figure of a player is drawn. */
    public static void before(PlayerEntityRenderState s) {
        if (mc.player == null) return;
        Emotes m;
        if (s.id == mc.player.getId()) {
            m = get();
            if (m == null || !m.isEnabled() || LiveEdit.active() || Dance.riding()) return;
        } else {
            m = SharedEffects.emotes(s.id);
            if (m == null || m.body() == null || m.body().riding()) return;
        }
        m.frame();
        if (m.last >= 0 && m.k > 0.35 && m.hide.isOn()) { s.rightHandItemState.clear(); s.leftHandItemState.clear(); }
        if (m.last == LIE && m.k > 0.2) s.capeVisible = false;
    }

    // ------------------------------------------------------------------ small things around it

    private static final HatModel TEAR = new HatModel().box(-1, -1.5, -1, 1, 1.5, 1, (s, u, v, w, h) -> v == 0 ? 0xFFD6F1FF : 0xFF6CC0F5),
            PUFF = new HatModel().box(-1.5, -1.5, -1.5, 1.5, 1.5, 1.5, (s, u, v, w, h) -> HatModel.shade(0xF2F4F8, 0.90f + 0.12f * HatModel.noise(u, v, s.ordinal()))),
            DUST = new HatModel().box(-1, -1, -1, 1, 1, 1, HatModel.grain(0x9A8F80)),
            PAPER = new HatModel().box(-1.4, -0.3, -1, 1.4, 0.3, 1, (s, u, v, w, h) -> HatModel.accent(255)),
            BUBBLE = HatModel.solid(4, -4, 4, 4, (x, y, z) -> x * x + y * y + z * z + x + y + z > 14.5 ? 0 : y > 1 && x > 0 ? 0xFFFFFFFF : 0xFFBFE6FF);
    private static final int[] PARTY = {0xFF8B5CF6, 0xFF06B6D4, 0xFFF59E0B, 0xFFEC4899, 0xFF34D399, 0xFFF1F5F9};
    private static final Random RND = new Random();

    private static final class Bit {
        HatModel model; Vec3d pos, vel; double age, life, size, gravity, spin; int color; Quaternionf turn;
    }
    private final List<Bit> bits = new ArrayList<>();
    private double burst;
    private double sum;

    private Bit bit(HatModel m, Vec3d at, Vec3d vel, double life, double size, double gravity) {
        Bit b = new Bit();
        b.model = m; b.pos = at; b.vel = vel; b.life = life; b.size = size; b.gravity = gravity;
        b.turn = new Quaternionf().rotationXYZ(RND.nextFloat() * 6, RND.nextFloat() * 6, RND.nextFloat() * 6);
        b.color = PARTY[RND.nextInt(PARTY.length)];
        if (bits.size() < 160) bits.add(b);
        return b;
    }

    /** A point given as right, up, ahead of the feet, moved with the whole figure. */
    private Vec3d world(double right, double up, double ahead) {
        Vector3f v = body().whole(1).transformPosition(new Vector3f((float) right, (float) up, (float) -ahead));
        return place(v.x, v.y, -v.z);
    }
    private Vec3d place(double right, double up, double ahead) {
        float td = mc.getRenderTickCounter().getTickProgress(true);
        double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(td, me().lastBodyYaw, me().bodyYaw));
        return Render3D.lerpPos(me(), td).add(-Math.cos(yaw) * right - Math.sin(yaw) * ahead, up, -Math.sin(yaw) * right + Math.cos(yaw) * ahead);
    }
    private Vec3d hand(int side) { Vector3f h = body().hand(side); return place(h.x, h.y, h.z); }
    private static double some(double k) { return (RND.nextDouble() - 0.5) * 2 * k; }

    /** True when the moment a of an emote has just been passed. */
    private boolean passed(double t, double a) { return burst < a && t >= a; }

    private void extras(double t, double dt) {
        sum += dt;
        boolean drop = sum > 0.09;
        if (drop) sum = 0;
        switch (last) {
            case LOVE -> {
                if (passed(t, 1.85)) for (int i = 0; i < 7; i++) heart(place(some(0.35), 1.3 + some(0.2), 0.75), new Vec3d(some(0.5), 0.55 + RND.nextDouble() * 0.5, some(0.5)), 0.010 + 0.012 * RND.nextDouble(), 1.6);
            }
            case KISS -> { if (passed(t, 1.12)) for (int i = 0; i < 3; i++) { Vec3d ahead = place(some(0.1), 0, 1).subtract(place(0, 0, 0)); heart(hand(0), ahead.multiply(1.5 - 0.3 * i).add(0, 0.35 + 0.2 * i, 0), 0.022 - 0.005 * i, 1.7); } }
            case HUG -> { if (passed(t, 1.5) || passed(t, 2.2)) heart(place(0, 2.05, 0), new Vec3d(some(0.15), 0.5, some(0.15)), 0.026, 1.5); }
            case CRY, LAUGH -> {
                if (drop && (last == CRY || t > 1.0 && RND.nextInt(4) == 0)) {
                    double side = RND.nextBoolean() ? 1 : -1;
                    Vec3d out = place(side, 0, 0.6).subtract(place(0, 0, 0));
                    Bit b = bit(TEAR, world(side * 0.14, 1.62, 0.30), out.multiply(0.55 + RND.nextDouble() * 0.4).add(0, 1.1 + RND.nextDouble() * 0.5, 0), 0.95, 0.022, 6.5);
                    b.turn.identity();
                }
            }
            case ANGRY -> {
                double beat = 1 / 2.6;
                if (Math.floor(t / beat - 0.8) != Math.floor(burst / beat - 0.8)) {
                    double side = Math.floorMod((long) Math.floor(t / beat), 2L) == 0 ? 0.12 : -0.12;
                    for (int i = 0; i < 6; i++) bit(DUST, place(side, 0.05, 0.1), new Vec3d(some(1.3), 0.7 + RND.nextDouble(), some(1.3)), 0.5, 0.026, 6);
                    for (int s = -1; s <= 1; s += 2) { Vec3d out = place(s, 0.25, 0).subtract(place(0, 0, 0)); bit(PUFF, world(s * 0.30, 1.72, 0.0), out.multiply(1.1), 0.6, 0.030, -0.8); }
                }
            }
            case SAD -> { // now and then a tear that only falls
                if (Math.floor(t / 2.3) != Math.floor(burst / 2.3) && t > 2) { Bit b = bit(TEAR, world(RND.nextBoolean() ? 0.11 : -0.11, 1.42, 0.36), Vec3d.ZERO, 0.6, 0.020, 3.2); b.turn.identity(); }
            }
            case SCARED -> { if (drop && RND.nextInt(3) == 0) { Bit b = bit(TEAR, world(some(0.26), 1.95, some(0.1)), new Vec3d(some(0.7), 1.0, some(0.7)), 0.7, 0.018, 5); b.turn.identity(); } }
            case VICTORY, CHEER -> {
                if (last == VICTORY ? passed(t, 0.95) : passed(t, 0.2) || passed(t, 1.55)) for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 16; i++) {
                    Bit b = bit(PAPER, place(s * 0.5, 0.9, 0.1), place(s * 0.5, 0, 0).subtract(place(0, 0, 0)).add(some(0.9), 3.6 + RND.nextDouble() * 1.7, some(0.9)), 1.9, 0.026, 4.2);
                    b.spin = 5 + RND.nextDouble() * 6;
                }
            }
            case BACKFLIP -> { if (passed(t, 1.04)) for (int i = 0; i < 10; i++) bit(DUST, place(some(0.2), 0.05, some(0.2)), new Vec3d(some(1.6), 0.4 + 0.6 * RND.nextDouble(), some(1.6)), 0.5, 0.024, 5); }
            default -> {}
        }
        burst = t;
    }

    private void heart(Vec3d at, Vec3d vel, double size, double life) { Bit b = bit(Shapes.HEART, at, vel, life, size, 0); b.turn = null; }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        frame();
        double dt = c.tickDelta < 0 ? 0 : step();
        for (int i = bits.size() - 1; i >= 0; i--) {
            Bit b = bits.get(i);
            b.age += dt;
            if (b.age >= b.life) { bits.remove(i); continue; }
            double drag = b.model == PAPER ? Math.exp(-dt * 1.8) : b.gravity == 0 ? Math.exp(-dt * 1.2) : 1;
            b.vel = new Vec3d(b.vel.x * drag, b.vel.y * (b.model == PAPER && b.vel.y < 0 ? Math.exp(-dt * 4) : drag) - b.gravity * dt, b.vel.z * drag);
            b.pos = b.pos.add(b.vel.multiply(dt));
            double q = b.age / b.life, size = b.size * Fx.pop(Math.min(1, b.age / 0.18)) * (b.model == PUFF ? 0.7 + 1.2 * q : 1);
            Quaternionf turn = b.turn == null ? facing(c, b) : b.spin == 0 ? b.turn : new Quaternionf(b.turn).rotateX((float) (b.age * b.spin)).rotateY((float) (b.age * b.spin * 0.6));
            Fx.model(c, b.model, b.pos, turn, size, Fx.light(b.pos), b.color, (int) (255 * (1 - RapMoves.smooth((q - 0.7) / 0.3))));
        }
        if (last < 0 || k < 0.3 || !extras.isOn() || !foreign() && VisualUtil.firstPerson() || body() == null) return;
        double t = time(), all = RapMoves.smooth((k - 0.3) / 0.7);
        if (last == SLEEP) { // a bubble at the nose, in the rhythm of the breath
            double big = 0.35 + 0.65 * (0.5 + 0.5 * Math.sin(t * 1.9 - 0.6));
            Vec3d nose = world(0, 1.60, 0.29 + 0.11 * big);
            Fx.model(c, BUBBLE, nose, new Quaternionf(), 0.030 * big * all, Fx.light(nose), 0xFFFFFFFF, 150);
        }
        if (last == MEDITATE) { // quiet light below, and motes that go round
            Vec3d feet = Render3D.lerpPos(me(), c.tickDelta);
            double up = RapMoves.smooth(t / 1.6);
            for (int i = 0; i < 2; i++) {
                int n = i;
                Render3D.glowRing(c, feet.x, feet.y + 0.04, feet.z, (0.62 + 0.26 * i + 0.03 * Math.sin(t * 1.3 + i)) * up, 0.018, 0.16, 56, j -> VisualUtil.color(true, null, j / 56f + n * 0.3f, (float) (all * (0.75 - 0.35 * n))));
            }
            for (int i = 0; i < 9; i++) {
                double a = t * 0.7 + i * Math.PI * 2 / 9, h = (t * 0.22 + i * 0.37) % 1;
                Render3D.glowDot(c, feet.x + Math.cos(a) * 0.85, feet.y + 0.15 + h * 1.5, feet.z + Math.sin(a) * 0.85, 0.045, VisualUtil.color(true, null, i / 9f, (float) (all * Math.sin(Math.PI * h) * 0.9)));
            }
        }
    }

    private long stepped;
    private double step() {
        long t = System.nanoTime();
        double dt = Math.min(0.05, (t - stepped) / 1e9);
        stepped = t;
        return dt;
    }

    /** Hearts turn to the viewer and rock a little. */
    private static Quaternionf facing(Render3D.Ctx c, Bit b) {
        Vec3d to = c.camera.subtract(b.pos);
        return new Quaternionf().rotationY((float) (Math.atan2(to.x, to.z) + 0.35 * Math.sin(b.age * 5))).rotateZ((float) (0.15 * Math.sin(b.age * 4)));
    }
}
