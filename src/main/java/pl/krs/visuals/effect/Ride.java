package pl.krs.visuals.effect;

import net.minecraft.block.BlockState;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.GlowParticles;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static pl.krs.visuals.effect.DancePose.*;
import static pl.krs.visuals.effect.Vehicles.*;

/**
 * The player seems to ride a scooter, a motorcycle, a car or one of a dozen other vehicles. Only the picture on this computer: the real player walks and jumps exactly as always,
 * nothing is sent and no key is changed; the jump key is only looked at to choose a trick. The models are in {@link Vehicles}.
 */
public class Ride extends Module {
    private static final double TAU = Math.PI * 2;
    // what is remembered from tick to tick, and drawn in between
    private static final int YAW = 0, STEER = 1, LEAN = 2, NOSE = 3, LIFT = 4, FRONT = 5, REAR = 6, SQUASH = 7, SHOWN = 8, WHEELIE = 9, DRIFT = 10, SPUN = 11, TRICK = 12, HANDS = 13, BRAKE = 14, DIVE = 15, FOOT = 16, HOP = 17, HOLD = 18, SLOPE = 19,
            SEATED = 20, SIDE = 21, WATER = 22, FAST = 23, COUNT = 24;
    private static final int WHIP = 0, FULL = 1, BARS = 2, SUPERMAN = 3, BACKFLIP = 4, DOUBLE = 5, KICKFLIP = 6, TREFLIP = 7, GRAB = 8, ROLL = 9, CORK = 10;
    // done the same way by every vehicle, see more()
    private static final int FRONTFLIP = 11, FLAIR = 12, TWICE = 13, TUCK = 14, NAC = 15, HEEL = 16, TAIL = 17, UNDER = 18, SHOVE = 19, IMPOSSIBLE = 20, METHOD = 21, SCREW = 22, TWISTER = 23, KICK = 24, LOOP = 25;
    private static final String[] NAMES = {"Electric scooter", "Motorcycle", "Car", "Drift coupe", "Quad", "Drift trike", "BMX", "Skateboard", "Electric wheel", "Hoverboard", "Light bike", "Snowboard"};
    private static final int[] KINDS = {SCOOTER, BIKE, CAR, COUPE, QUAD, TRIKE, BMX, BOARD, UNI, HOVER, NEON, SNOW};
    // by kind, in the order of Vehicles
    private static final double[] RADIUS_FRONT = {0.165, 0.33, 0.29, 0.12, 0.26, 0.28, 1, 1, 0.30, 0.30, 0.375, 0.35, 1, 1, 1}, RADIUS_REAR = {0.165, 0.33, 0.29, 0.12, 0.26, 0.28, 1, 1, 0.30, 0.20, 0.375, 0.35, 1, 1, 1},
            LEANS = {0.38, 0.62, 0, 0.34, 0.55, 0.45, 0.50, 0.55, 0.12, 0, 0.75, 0, 0.42, 0.7, 0.5}, LEAN_FAST = {0.05, 0.075, 0, 0.05, 0.07, 0.06, 0.06, 0.07, 0.02, 0, 0.085, 0, 0.06, 0.09, 0.07};
    /** Half of the width and of the length, and the height of the vehicle with its rider. */
    private static final double[][] BOX = {{0.35, 0.7, 2.0}, {0.45, 1.0, 1.75}, {0.75, 1.6, 1.45}, {0.35, 0.5, 2.05}, {0.42, 0.8, 2.1}, {0.42, 0.4, 2.05}, {0.40, 0.6, 2.35}, {0.35, 0.75, 1.95}, {0.60, 1.05, 1.95}, {0.60, 1.05, 1.5}, {0.40, 1.15, 1.6}, {0.90, 1.95, 1.45}, {0.45, 1.1, 1.7}, {2.4, 1.2, 1.9}, {0.5, 0.5, 1.8}};
    /** Wheels on the ground: x, z, half of the width, column of the tread picture. x other than 0 stands for both sides. */
    private static final double[][][] WHEELS = {{{0, -0.60, 0.045, 0}, {0, 0.54, 0.045, 0}}, {{0, -0.82, 0.065, 0}, {0, 0.65, 0.08, 0}}, {{0.57, -0.96, 0.10, 0}, {0.58, 0.92, 0.12, 0}}, {{0.13, 0, 0.03, 2}}, {{0, -0.54, 0.035, 1}, {0, 0.50, 0.035, 1}}, {{0, 0, 0.065, 1}}, {}, {{0, 0, 0.15, 3}},
            {{0.45, -0.60, 0.13, 1}, {0.45, 0.57, 0.13, 1}}, {{0, -1.0, 0.035, 0}, {0.42, 0.60, 0.10, 0}}, {{0, -0.72, 0.07, 0}, {0, 0.72, 0.07, 0}}, {{0.70, -1.20, 0.11, 0}, {0.70, 1.10, 0.13, 0}}, {}, {}, {}};

    private final ModeSetting vehicle = add(new ModeSetting("Vehicle", "Electric scooter", NAMES));
    private final ModeSetting paint = add(new ModeSetting("Paint", "Plain", HatModel.Painted.PAINTS));
    private final ColorSetting secondColor = add(new ColorSetting("Second colour", 0xFFF1F3F7).when(() -> !paint.is("Plain") && !paint.is("Carbon")));
    private final ModeSetting rims = add(new ModeSetting("Rims", "As the vehicle", "As the vehicle", "Silver", "Gold", "Black", "White"));
    private final ModeSetting under = add(new ModeSetting("Light underneath", "Vehicle colour", "Off", "Vehicle colour", "White", "Rainbow"));
    private final BoolSetting garageOn = add(new BoolSetting("Garage", true));
    private final BoolSetting tricks = add(new BoolSetting("Tricks on jump key", true));
    private final BoolSetting smoke = add(new BoolSetting("Smoke and tyre marks", true));
    private final NumberSetting trackTime = add(new NumberSetting("Tracks on soft ground", 14, 0, 40, 1));
    private final NumberSetting sound = add(new NumberSetting("Engine volume", 0.4, 0, 1, 0.05));
    private final BoolSetting lights = add(new BoolSetting("Vehicle lights", true));
    private final BoolSetting water = add(new BoolSetting("Water scooter on water", true));
    private final BoolSetting onSnow = add(new BoolSetting("Snowboard on snow", true));
    private final ModeSetting flight = add(new ModeSetting("In flight", "Hang glider", "Hang glider", "Jet pack", "Nothing"));
    private final BoolSetting items = add(new BoolSetting("Held items", true));
    private final BoolSetting fpShown = add(new BoolSetting("First person", true));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6));

    private double[] old = new double[COUNT], now = new double[COUNT];
    private final Random rnd = new Random();
    private final DancePose pose = new DancePose();
    private final Vehicles.State state = new Vehicles.State();
    private final Matrix4f seat = new Matrix4f();
    private Vec3d last;
    private double lastY, groundY, speed, push, turn, swingSpeed, side = 1;
    private int pressed, trick = -1, standing, age, kind = -1;
    /** The last three, so nothing comes back soon. */
    private final int[] done = {-1, -1, -1};
    private boolean ground = true, tapped;
    private Object world;

    private static boolean away;
    /** For the showcase: the key is "held". */
    public static boolean demoHold;
    /** For the showcase: this trick every time; -1 any. */
    public static int demoTrick = -1;

    private record Mark(Vec3d a, Vec3d b, Vec3d c, Vec3d d, long from, long life, int color, float v0, float v1, int tread, int light, BlockPos floor) {}
    /** The last edge of a line a wheel draws. */
    private static final class Line { Vec3d a, b; double v; int color; }
    private final Line[] prints = new Line[8];
    private Garage garage;
    private Boarding board;
    private boolean fetch, slid;
    private int chosen = -1, snowy, wet;
    // the jump out of the vehicle when a live edit begins, and where the vehicle stands meanwhile
    private static long leapAt;
    private static int leapKind;
    private static final DancePose leapFrom = new DancePose(), leapPose = new DancePose();
    private static boolean leapt;
    private Vec3d parked, parkFrom, parkWay;
    private double parkYaw, parkTurn;
    private int parkAge;
    private record Glow(Vec3d at, Vec3d side, long time) {}
    private final ArrayDeque<Glow> ribbon = new ArrayDeque<>();
    private static final class Puff { Vec3d at, was, vel; double size, life, age, rot, spin; int grey; }
    private final ArrayDeque<Mark> marks = new ArrayDeque<>();
    private final List<Puff> puffs = new ArrayList<>();
    private final GlowParticles sparks = new GlowParticles();
    private final Vec3d[][] tracks = new Vec3d[2][];

    @Override public void leaveWorld() { super.leaveWorld(); world = null; marks.clear(); garage = null; parked = null; }

    public Ride() { super("Ride", "You seem to ride a vehicle of your choice. The jump key does tricks. You walk as fast as always.", Category.PLAYER); }

    /** The key: gets on or off. */
    public static void call() {
        away = !away;
        Ride m = ModuleManager.get(Ride.class);
        if (m != null && !away) m.fetch = true;
    }

    /** Whether the others should see it: chosen, and not sent away with the key. */
    static boolean shared() { Ride m = ModuleManager.get(Ride.class); return m != null && m.isEnabled() && !away; }

    /** What this player rides, null when nothing: the player of this computer, or somebody who shares their effects. */
    private static Ride of(PlayerEntity p) {
        if (p == mc.player) { Ride m = ModuleManager.get(Ride.class); return m != null && m.isEnabled() && m.last != null ? m : null; }
        Ride m = p == null ? null : SharedEffects.ride(p.getId());
        return m != null && m.last != null ? m : null;
    }
    private static Ride of(PlayerEntityRenderState s) {
        if (mc.player == null) return null;
        if (s.id == mc.player.getId()) return of(mc.player);
        Ride m = SharedEffects.ride(s.id);
        return m != null && m.last != null ? m : null;
    }
    /** The live edit has the figure of this player for itself. */
    private boolean edit() { return !foreign() && LiveEdit.active(); }
    private Dance.Body body() { return foreign() ? SharedEffects.body(me().getId()) : Dance.MINE; }
    private final Hops hops = new Hops();

    @Override protected void onEnable() { fetch = true; }
    @Override protected void onDisable() { reset(); garage = null; parked = null; chosen = -1; RideSound.stop(); Dance.MINE.ride(null, null, 0, 0); }

    private void reset() {
        old = new double[COUNT];
        now = new double[COUNT];
        last = null;
        trick = -1;
        board = null;
        dropped = null;
        puffs.clear();
        sparks.clear();
        tracks[0] = tracks[1] = null;
        java.util.Arrays.fill(prints, null);
        ribbon.clear();
        turn = push = speed = swingSpeed = lifting = 0;
    }

    private int chosenKind() { for (int i = 0; i < NAMES.length; i++) if (vehicle.is(NAMES[i])) return KINDS[i]; return SCOOTER; }
    private static boolean flies(int k) { return k == GLIDER || k == PACK; }
    /** The rider stands sideways on it. */
    private static boolean plank(int k) { return k == BOARD || k == SNOW || k == HOVER; }
    private static boolean slides(int k) { return k == CAR || k == COUPE || k == TRIKE; }

    /** Water, snow and the air have vehicles of their own. */
    private int kind(PlayerEntity p, boolean stage) {
        int mine = chosenKind();
        if (stage) return mine;
        if (p.isGliding()) return flight.is("Hang glider") ? GLIDER : flight.is("Jet pack") ? PACK : mine;
        double top = water.isOn() && p.isTouchingWater() ? surface(p) : Double.NaN;
        // hopping over the waves is still the water; only the ground takes the jet ski away
        if (!Double.isNaN(top) && top - p.getY() > 0.4) wet = 8;
        else if (wet > 0 && p.isOnGround()) wet--;
        if (wet > 0 && water.isOn()) return JET;
        if (onSnow.isOn()) {
            if (p.isOnGround()) snowy = snow(p) ? Math.min(12, snowy + 2) : Math.max(0, snowy - 1);
            if (snowy > (kind == SNOW ? 0 : 5)) return SNOW;
        } else snowy = 0;
        return mine;
    }

    private static boolean snow(PlayerEntity p) {
        for (double down : new double[]{-0.02, 0.2}) {
            BlockState b = mc.world.getBlockState(BlockPos.ofFloored(p.getX(), p.getY() - down, p.getZ()));
            if (b.isOf(net.minecraft.block.Blocks.SNOW) || b.isOf(net.minecraft.block.Blocks.SNOW_BLOCK) || b.isOf(net.minecraft.block.Blocks.POWDER_SNOW)) return true;
        }
        return false;
    }

    /** The top of the water at the player, NaN when it is too far above. */
    private static double surface(PlayerEntity p) {
        BlockPos.Mutable b = new BlockPos.Mutable();
        double top = Double.NaN;
        for (int i = -1; i <= 2; i++) {
            b.set(MathHelper.floor(p.getX()), MathHelper.floor(p.getY()) + i, MathHelper.floor(p.getZ()));
            var f = mc.world.getFluidState(b);
            if (f.isIn(net.minecraft.registry.tag.FluidTags.WATER)) top = b.getY() + f.getHeight(mc.world, b);
            else if (!Double.isNaN(top)) return top;
        }
        return Double.NaN;
    }

    private boolean fits(PlayerEntity p, int kind) {
        if (!p.isAlive() || p.isRemoved() || p.isSpectator() || p.isInvisible() || p.hasVehicle() || p.isSleeping() || p.getAbilities().flying || p.isInLava()) return false;
        if (p.isGliding()) return flies(kind);
        if (p.isClimbing()) return false;
        var pose = p.getPose();
        if (kind == JET) return pose == net.minecraft.entity.EntityPose.STANDING || pose == net.minecraft.entity.EntityPose.CROUCHING || pose == net.minecraft.entity.EntityPose.SWIMMING;
        return (pose == net.minecraft.entity.EntityPose.STANDING || pose == net.minecraft.entity.EntityPose.CROUCHING) && p.getFluidHeight(net.minecraft.registry.tag.FluidTags.WATER) < 0.45;
    }

    /** In first person the hands are on the handlebar, so no bare hand floats beside it; whatever is held stays in sight, and a hand comes back for every blow and use. */
    public static boolean hidesHand(net.minecraft.item.ItemStack held) {
        Ride m = ModuleManager.get(Ride.class);
        var p = net.minecraft.client.MinecraftClient.getInstance().player;
        return rides() && p != null && m.fpShown.isOn() && m.now[HANDS] > 0.6 && !p.handSwinging && !p.isUsingItem() && (!m.items.isOn() || held.isEmpty());
    }
    /** Whether somebody on a vehicle leaves no footprints. */
    static boolean rides() { Ride m = ModuleManager.get(Ride.class); return m != null && m.isEnabled() && m.now[SHOWN] > 0.5; }

    // what the other effects on the player have to know

    /** How a rider changes the things around him: half of the width and length and the height of all of it, how high he stands, how fast he goes (1 a sprint) and how far a trick has got (0-1-0). */
    record Around(int kind, double wide, double deep, double tall, double lift, double fast, double trick, double yaw, double how) {}
    static Around around(PlayerEntity p, double td) {
        Ride m = of(p);
        if (m == null || m.now[SEATED] <= 0.01) return null;
        double[] b = BOX[m.kind];
        double lift = m.at(LIFT, td) + (plank(m.kind) || m.kind == SCOOTER || m.kind == UNI ? m.seat.m31() * 0.8 : 0);
        return new Around(m.kind, b[0], b[1], b[2], lift, Math.min(1.2, m.at(FAST, td)), m.trick < 0 ? 0 : bell(m.at(TRICK, td)), MathHelper.lerpAngleDegrees((float) td, (float) m.old[YAW], (float) m.now[YAW]), smooth(m.at(SEATED, td)));
    }
    /** How wings sit on this vehicle: turned to the back (radians), higher, further back, how far they open to the sides (1 = as always), size. Under a roof they fold away completely. */
    static double[] wings(PlayerEntity p, double td) {
        Ride m = of(p);
        if (m == null || m.edit()) return null;
        // somebody getting in folds them on the way to the door
        double how = smooth(m.board != null ? m.board.folds(td) : m.at(SEATED, td) * 1.6);
        if (how <= 0.001) return null;
        double f = Math.min(1.2, m.at(FAST, td));
        f = Math.min(1, f);
        double[] w = switch (m.kind) {
            case CAR -> new double[]{0.12 + 0.10 * f, 0.30, 0.03, 0.50, 0.62};
            case COUPE -> new double[]{0.25, 0.10, 0, 0.30, 0};
            case TRIKE -> new double[]{0.12 + 0.12 * f, 0.26, 0.03, 0.60, 0.70};
            case NEON -> new double[]{-0.45 - 0.10 * f, 0.02, 0.06, 0.9, 0.9};
            case BIKE, JET -> new double[]{0.25 + 0.45 * f, 0.06, 0.04, 0.85, 0.88};
            case QUAD, BMX -> new double[]{0.20 + 0.35 * f, 0.03, 0.02, 0.9, 0.92};
            default -> new double[]{0.10 + 0.25 * f, 0, 0, 1, 1};
        };
        for (int i = 0; i < 3; i++) w[i] *= how;
        for (int i = 3; i < 5; i++) w[i] = 1 + (w[i] - 1) * how;
        return w;
    }
    /** Somebody sits under a roof. */
    static boolean inside(PlayerEntity p) { Ride m = of(p); return m != null && m.kind == COUPE && m.now[SEATED] > 0.5 && !m.edit(); }

    // ------------------------------------------------------------------ once per tick

    private static double wrap(double a) { return MathHelper.wrapDegrees(a); }
    private static double clamp(double v, double a, double b) { return Math.max(a, Math.min(b, v)); }
    private void to(int i, double v, double k) { now[i] += (v - now[i]) * k; }

    @Override
    public void onTick() {
        var p = me();
        if (p == null || mc.world == null) return;
        if (foreign()) hops.tick(p);
        boolean stage = ModuleManager.onStage(), fp = !stage && !foreign() && VisualUtil.firstPerson(), edit = edit();
        if (world != mc.world) { world = mc.world; reset(); marks.clear(); garage = null; parked = null; ground = true; kind = -1; fetch = chosen >= 0 && fetch; }
        int next = kind(p, stage);
        if (chosen != chosenKind()) { if (chosen >= 0 && next == chosenKind()) fetch = true; chosen = chosenKind(); }
        if (kind != next && garage == null) {
            // another vehicle comes
            boolean flew = flies(kind);
            if (kind >= 0) for (int i = 0; i < 8 && now[SHOWN] > 0.5; i++) puff(p.getEntityPos().add((rnd.nextDouble() - 0.5) * 1.2, 0.3 * rnd.nextDouble(), (rnd.nextDouble() - 0.5) * 1.6), Vec3d.ZERO, 0.24, 0.6, 225);
            kind = next;
            reset();
            if (flew) ground = true;
        }
        age++;
        Vec3d at = p.getEntityPos();
        boolean fits = fits(p, kind) && !(foreign() && hops.floats && !flies(kind)), want = fits && (stage || foreign() || !away) && !edit;
        if (!stage && Duel.fights(p)) { // in a fight everybody has to see where the player really stands
            if (want && !fp && board == null && now[SEATED] > 0.5) drop(at);
            want = false;
        }
        if (dropped != null && ++dropAge > DROP) { vanish(dropped.add(dropWay)); dropped = null; }
        if (edit && !slid && now[SEATED] > 0.6) { park(board == null ? at : board.vehicle(at, 1)); board = null; }
        slid = edit;
        if (parked != null) {
            parking();
            if (!edit) { // it comes back for its rider
                if (want && at.squaredDistanceTo(parked) < 100) { garage = Garage.from(parked, parkYaw, BOX[kind][1] + Boarding.GAP); now[SHOWN] = old[SHOWN] = 0; }
                else for (int i = 0; i < 10; i++) puff(parked.add((rnd.nextDouble() - 0.5) * 1.4, 0.4 * rnd.nextDouble(), (rnd.nextDouble() - 0.5) * 1.8), Vec3d.ZERO, 0.28, 0.7, 225);
                parked = null;
                fetch = false;
            }
        }
        // another player is never moved from their real place, so nobody gets in: the vehicle comes in a cloud
        if (stage || foreign()) { fetch = false; garage = null; }
        if (away || !isEnabled()) fetch = false;
        if (fetch && want && garage == null) {
            if (!garageOn.isOn()) fetch = false;
            else if (mc.currentScreen == null && p.isOnGround()) {
                fetch = false;
                if (!flies(kind) && kind != JET) garage = Garage.place(at, p.getYaw(), BOX[kind][1] + Boarding.GAP);
                if (garage != null) { now = new double[COUNT]; if (kind == COUPE) MoreVehicles.warm(); }
            } else want = false;
        }
        if (garage != null) {
            boolean came = garage.here;
            garage.tick(at, sound.get());
            if (garage.dusty() && smoke.isOn()) for (int i = 0; i < 5; i++) puff(garage.edge(rnd), new Vec3d(rnd.nextGaussian() * 0.02, 0.02, rnd.nextGaussian() * 0.02), 0.16 + 0.12 * rnd.nextDouble(), 0.9, 196);
            if (!garage.here) {
                want = false;
                if (away || garage.lost(at) || !fits && !p.isOnGround() && age % 20 == 0 && p.getAbilities().flying) garage = null;
                else if (garage.rolls()) RideSound.run(kind, sound.get() * 0.9, garage.speed() / 0.28, 0, false);
            } else if (!came) { // it waits before the player, who gets in
                Vec3d spot = garage.pos(1);
                board = fp ? null : Boarding.start(kind, spot, garage.yaw(1), at, p.bodyYaw, BOX[kind][0], BOX[kind][1]);
                last = board == null ? at : spot;
                lastY = groundY = at.y;
                double yaw = garage.yaw(1);
                now[YAW] = old[YAW] = yaw;
                now[SHOWN] = old[SHOWN] = board == null ? 0 : 1;
                if (board == null) vanish(spot);
                now[SEATED] = old[SEATED] = 0;
                now[FRONT] = now[REAR] = -garage.travelled(1) / RADIUS_FRONT[kind];
                swingSpeed = 0.05;
            }
            if (garage != null && garage.done()) garage = null;
        }
        Vec3d me = at;
        if (board != null) {
            // before the player's own eyes nothing drives through the head, and nobody has to wait for an end he cannot see
            if (fp || !want || board.vehicle(at, 1).squaredDistanceTo(at) > 64) { vanish(board.vehicle(at, 1)); board = null; now[SHOWN] = now[SEATED] = 0; last = at; }
            else {
                board.tick(at);
                if (garage != null && board.rolls(1) < 0.5) garage.hold();
                if (board.shuts()) Fx.sound(board.vehicle(at, 1), net.minecraft.sound.SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, 0.8 * sound.get(), 0.75);
                if (board.done()) board = null; else at = board.vehicle(at, 1);
            }
        }
        if (last == null || last.squaredDistanceTo(at) > 25) {
            last = at;
            lastY = groundY = at.y;
            now[YAW] = p.bodyYaw;
            System.arraycopy(now, 0, old, 0, COUNT);
        }
        System.arraycopy(now, 0, old, 0, COUNT);
        double shown = now[SHOWN];
        now[SHOWN] = clamp(shown + (want ? 0.11 : -0.16), 0, 1);
        now[SEATED] = board != null ? board.seated(1) : want ? Math.min(now[SHOWN], now[SEATED] + 0.13) : Math.min(now[SEATED], now[SHOWN]);
        if (now[SHOWN] <= 0) { if (dropped != null) now[SEATED] = Math.max(0, old[SEATED] - 0.17); now[YAW] = p.bodyYaw; last = at; lastY = at.y; ground = p.isOnGround(); trick = -1; if (!foreign() && (garage == null || !garage.rolls() || garage.here)) RideSound.stop(); move(); return; }
        if (shown == 0 && want) { now[YAW] = old[YAW] = p.bodyYaw; for (int i = 0; i < 10; i++) puff(at.add((rnd.nextDouble() - 0.5) * 1.2, 0.1, (rnd.nextDouble() - 0.5) * 1.6), Vec3d.ZERO, 0.22, 0.6, 225); }
        if (shown > 0.99 && !want) for (int i = 0; i < 12; i++) puff(at.add((rnd.nextDouble() - 0.5) * 1.2, 0.2 + 0.4 * rnd.nextDouble(), (rnd.nextDouble() - 0.5) * 1.6), Vec3d.ZERO, 0.26, 0.7, 225);

        double dx = at.x - last.x, dz = at.z - last.z, dy = at.y - lastY, v = Math.hypot(dx, dz);
        last = at;
        lastY = at.y;
        boolean on = p.isOnGround() || kind == JET, jumped = foreign() ? hops.jumped : ground && !on && dy > 0.12, landed = !ground && on;
        ground = on;
        // the front points where the player goes; when he walks backwards the vehicle reverses
        double way = 1, target = now[YAW];
        if (board != null && board.rolls(1) < 0.55) { if (board.rolls(1) > 0) target = board.heading(me); }
        else if (v > 0.03 && board == null) {
            target = Math.toDegrees(Math.atan2(-dx, dz));
            if (Math.abs(wrap(target - p.getYaw())) > 100) { target += 180; way = -1; }
        } else {
            double off = wrap(p.getYaw() - now[YAW]);
            double free = fp ? 12 : 50;
            if (Math.abs(off) > free) target = now[YAW] + off - Math.signum(off) * free;
        }
        if (flies(kind)) { target = p.getYaw(); way = 1; }
        double by = clamp(wrap(target - now[YAW]) * 0.34, -17, 17);
        turn += (by - turn) * 0.6;
        now[YAW] += by;
        double accel = v * way - speed;
        speed = v * way;
        push += (accel - push) * 0.35;
        standing = v < 0.02 ? standing + 1 : 0;

        // the key: a tap is a trick in the air, holding it is something else on every vehicle
        boolean key = stage ? kind == SCOOTER ? jumped : age % 190 > 60 && age % 190 < 140 || age % 95 == 30 
                : foreign() ? hops.held || jumped // another player's key is not known: a jump is a tap, hops without a break are the key held
                : demoHold || mc.options.jumpKey.isPressed() && mc.currentScreen == null;
        if (!tricks.isOn() || board != null) key = false;
        int held = pressed;
        pressed = key ? pressed + 1 : 0;
        if (jumped) tapped = false;
        boolean hold = kind != SCOOTER && pressed > 4;
        if (trick < 0 && tricks.isOn() && !tapped) {
            if (kind == SCOOTER ? jumped && (key || held > 0) : !key && held > 0 && held <= 4 && (!on || jumped || kind == JET)) { begin(); tapped = true; }
        }
        if (trick >= 0) {
            now[TRICK] += (on && !jumped ? 0.17 : 0) + (trick == TWICE || trick == TWISTER || trick == FLAIR || trick == SCREW ? 1 / 12.5 : kind == SCOOTER ? 1 / 11.0 : 1 / 10.0);
            if (now[TRICK] >= 1) { now[TRICK] = old[TRICK] = 0; trick = -1; }
        }
        to(HOLD, hold ? 1 : 0, 0.35);
        // while the key is held the wheels stay on the ground, although the player hops
        if (on) groundY = at.y;
        to(HOP, hold && !fp && !foreign() && !flies(kind) && kind != JET ? 1 : 0, 0.30);
        double hop = Math.max(0, at.y - groundY);
        if (hop > 1.6) hop = 0;
        // steps and slabs are taken softly
        if (kind == JET) {
            double top = surface(p);
            // it floats on the water, whatever the swimmer below does
            if (!Double.isNaN(top)) now[WATER] += (top - at.y - 0.02 + 0.03 * Math.sin(age * 0.17) - now[WATER]) * (shown < 0.3 ? 1 : 0.35);
        } else now[WATER] = 0;
        now[SLOPE] = kind != JET && !flies(kind) && on && Math.abs(dy) > 0.05 && Math.abs(dy) < 0.8 && !landed ? now[SLOPE] - dy : now[SLOPE] * 0.55;
        now[LIFT] = -hop * now[HOP] + now[SLOPE] + now[WATER];
        to(FAST, v / 0.28, 0.3);

        double sharp = Math.min(1, v / 0.22);
        to(STEER, Math.toRadians(clamp(by * 3.4, -38, 38)), 0.4);
        to(LEAN, LEANS[kind] == 0 ? -clamp(turn * sharp * 0.012, -0.10, 0.10) : clamp(turn * sharp * LEAN_FAST[kind], -LEANS[kind], LEANS[kind]), 0.28);
        double air = on || now[HOP] > 0.5 || flies(kind) ? 0 : clamp(dy * 0.5, -0.20, 0.20);
        to(NOSE, clamp(push * 1.5, -0.10, 0.12) + air + (on ? clamp(dy * 1.1, -0.35, 0.35) : 0), 0.35);
        to(DIVE, clamp(-push * 0.9, -0.03, 0.08), 0.4);
        to(BRAKE, speed > 0.02 && push < -0.012 || p.isSneaking() ? 1 : 0, 0.6);
        to(FOOT, kind == BIKE && standing > 5 && !hold ? 1 : 0, 0.25);
        to(HANDS, p.handSwinging || p.isUsingItem() ? 0 : 1, 0.4);
        // a spring under everything: it sinks after a landing and comes back
        swingSpeed += -now[SQUASH] * 0.42 + (landed && now[HOP] < 0.5 ? 0.075 : 0) + (jumped && now[HOP] < 0.5 ? -0.03 : 0);
        swingSpeed *= 0.66;
        now[SQUASH] = clamp(now[SQUASH] + swingSpeed, -0.05, 0.12);
        if (landed && now[HOP] < 0.5) dust(at, 7);

        double radius = RADIUS_REAR[kind];
        now[FRONT] -= speed / RADIUS_FRONT[kind];
        boolean slides = hold && on(at), free = false, moving = v > 0.07, drifts = false;
        switch (kind) {
            case BIKE, BMX, BOARD, NEON, JET -> {
                double most = kind == BIKE ? 0.82 : kind == BMX ? 0.72 : kind == BOARD ? 0.30 : kind == NEON ? 0.30 : 0.38;
                boolean stands = kind == BMX || kind == BOARD; // these balance on the rear wheel at a stop as well
                boolean rail = kind == BOARD && hold && moving && on && edge(at);
                double goal = hold && !rail && (moving || stands) ? fp ? Math.min(0.20, most) : most + 0.06 * Math.sin(age * 0.23) : 0;
                wheel(goal, fp);
                free = hold && !moving && !stands;
                if (kind == BIKE) { // standing: the front brake holds, the rear wheel burns and swings the tail
                    to(SPUN, free ? 0.34 * Math.sin(age * 0.22) : 0, 0.25);
                    if (free) push += 0.004;
                } else if (free) now[SPUN] += side * 0.30;
                else settle();
                to(DRIFT, rail ? side * 1.45 : 0, 0.35);
                if (rail && smoke.isOn()) for (int i = 0; i < 3; i++) spark(world(at, new Vector3f((float) (rnd.nextDouble() - 0.5) * 0.7f, 0.10f, 0)), 1.6);
            }
            case QUAD -> {
                if (pressed == 5) side = Math.abs(turn) > 1 ? -Math.signum(turn) : rnd.nextBoolean() ? 1 : -1;
                free = hold && !moving;
                to(SIDE, hold && moving ? fp ? 0.18 : 0.62 + 0.07 * Math.sin(age * 0.21) : 0, hold ? 0.16 : 0.24);
                to(SPUN, free ? 0.22 * Math.sin(age * 0.25) : 0, 0.25);
                drifts = free;
            }
            case CAR, COUPE, TRIKE, SNOW, HOVER, UNI -> {
                if (pressed == 5) side = Math.abs(turn) > 1 ? Math.signum(turn) : rnd.nextBoolean() ? 1 : -1;
                if (hold && Math.abs(turn) > 3.5) side = Math.signum(turn);
                double most = kind == TRIKE ? 1.12 : kind == COUPE ? 0.95 : kind == SNOW ? 0.95 : kind == HOVER ? 0.8 : kind == UNI ? 0 : 0.86;
                to(DRIFT, hold && moving ? side * (most + 0.08 * Math.sin(age * 0.19)) : 0, 0.20);
                free = hold && !moving;
                if (free) now[SPUN] += side * (kind == UNI ? 0.45 : 0.33);
                else settle();
                if (hold && LEANS[kind] == 0) to(STEER, -now[DRIFT] * 0.62 + (free ? side * 0.6 : 0), 0.6);
                if (hold && moving && LEANS[kind] == 0) to(LEAN, -side * 0.10, 0.3);
                if (hold && moving && kind == UNI) to(LEAN, 0.42 * Math.sin(age * 0.35), 0.4);
                if (hold && moving && (kind == SNOW || kind == HOVER)) to(LEAN, side * 0.42, 0.3);
                drifts = LEANS[kind] == 0;
            }
            default -> settle();
        }
        now[REAR] -= free && kind != UNI && kind != BOARD ? 1.9 : slides && drifts ? speed / radius * 1.9 + 0.4 : speed / radius;
        // smoke and black lines where the tyres slide
        boolean burns = slides && (kind == BIKE && free || drifts && (free || Math.abs(now[DRIFT]) > 0.25));
        // it swings round to where the player looks
        if (board != null && board.rolls(1) > 0.55 && slides(kind) && Math.abs(by) > 5) burns = true;
        tyres(at, burns);
        if (!burns) prints(at, on);
        if (kind == TRIKE && burns && age % 2 == 0) for (int i = -1; i <= 1; i += 2) spark(world(at, new Vector3f(0.42f * i, 0.04f, 0.7f)), 1.5);
        if ((kind == SNOW || kind == JET) && smoke.isOn() && v > 0.05) {
            // snow thrown by the edge, water by the jet
            double much = kind == JET ? 2 + v * 14 + (hold ? 4 : 0) : Math.abs(now[LEAN]) * 10 + (hold ? 5 : 0);
            for (int i = 0; i < much; i++) {
                Vec3d from = world(at, kind == JET ? new Vector3f((float) (rnd.nextGaussian() * 0.12), 0.05f, 1.05f) : new Vector3f((float) (rnd.nextGaussian() * 0.10), 0.03f, (float) (rnd.nextDouble() - 0.3) * 0.7f));
                double a = Math.toRadians(now[YAW]), out = kind == SNOW ? -Math.signum(now[LEAN] == 0 ? 1 : now[LEAN]) * 0.09 : rnd.nextGaussian() * 0.05;
                puff(from, new Vec3d(Math.sin(a) * v * (kind == JET ? 0.5 : -0.5) - Math.cos(a) * out, 0.05 + 0.07 * rnd.nextDouble(), -Math.cos(a) * v * (kind == JET ? 0.5 : -0.5) - Math.sin(a) * out), 0.07 + 0.06 * rnd.nextDouble(), 0.5 + 0.3 * rnd.nextDouble(), 244);
            }
        }
        if (kind == QUAD && burns && smoke.isOn()) { int c = Footprints.track(at); if (c != 0) for (int i = 0; i < 2; i++) mud(world(at, new Vector3f(i == 0 ? 0.45f : -0.45f, 0.15f, 0.8f)), c); }
        if ((kind == BIKE || kind == BMX) && now[WHEELIE] > (kind == BIKE ? 0.78 : 9) && speed > 0.1 && age % 2 == 0) for (int i = 0; i < 3; i++) spark(world(at, new Vector3f(0, 0.06f, 0.95f)), 1.4);
        if ((kind == SCOOTER || kind == BOARD || kind == BMX) && landed) for (int i = 0; i < 9; i++) spark(world(at, new Vector3f((float) (rnd.nextDouble() - 0.5) * 0.3f, 0.10f, 0.35f)), 1.7);
        if ((kind == NEON || kind == HOVER) && lights.isOn()) {
            Vec3d back = world(at, new Vector3f(0, 0, kind == NEON ? 1.05f : 0.5f));
            if (ribbon.isEmpty() || ribbon.peekLast().at.squaredDistanceTo(back) > 0.01) { double a = Math.toRadians(now[YAW]); ribbon.add(new Glow(back, new Vec3d(-Math.cos(a), 0, -Math.sin(a)), System.nanoTime())); }
        }
        if (stage) RideSound.stop();
        else if (!foreign()) RideSound.run(kind, sound.get() * now[SHOWN], v / 0.28, burns ? 1 : kind == SNOW && hold && moving ? 0.8 : 0, hold);
        move();
        p.bodyYaw = (float) (board != null && board.seated(1) < 1 ? board.face() : now[YAW]);
    }

    // ------------------------------------------------------------------ out of the way of a fight

    private static final int DROP = 13;
    private Vec3d dropped, dropWay = Vec3d.ZERO;
    private double dropYaw;
    private int dropAge;

    /** The rider hops off where he stands and the vehicle rolls away from under him, to the side of whoever watches, and is gone in a moment. */
    private void drop(Vec3d at) {
        trick = -1;
        now[SHOWN] = old[SHOWN] = 0;
        if (flies(kind)) { vanish(at); now[SEATED] = 0; return; }
        dropped = at.add(0, at(LIFT, 1), 0);
        dropAge = 0;
        dropYaw = now[YAW];
        Vec3d to = at.subtract(mc.gameRenderer.getCamera().getCameraPos()), ahead = Boarding.ahead(dropYaw), aside = new Vec3d(-to.z, 0, to.x);
        aside = aside.lengthSquared() < 0.01 ? ahead : aside.normalize();
        if (aside.dotProduct(ahead) < 0) aside = aside.multiply(-1);
        Vec3d way = aside.add(ahead.multiply(0.5)).normalize();
        double free = 0;
        for (double d = 0.4; d <= 3.4 + BOX[kind][1]; d += 0.4) {
            BlockPos b = BlockPos.ofFloored(at.add(way.multiply(d)).add(0, 0.5, 0));
            if (!mc.world.getBlockState(b).getCollisionShape(mc.world, b).isEmpty()) break;
            free = d;
        }
        dropWay = way.multiply(Math.max(0, free - BOX[kind][1]));
    }

    private void dropping(Render3D.Ctx c, double td) {
        double k = Fx.clamp((dropAge + td) / DROP), e = Fx.out(k), side = dropWay.dotProduct(Boarding.ahead(dropYaw + 90)) < 0 ? 1 : -1;
        idle(c, dropped.add(dropWay.multiply(e)), dropYaw, td, 2 * e, 1, 1, stands(kind) ? side * 1.2 * smooth(k) : 0, 1 - smooth((k - 0.6) / 0.4));
    }

    /** The vehicle goes in a cloud. */
    private void vanish(Vec3d at) { for (int i = 0; i < 14; i++) puff(at.add((rnd.nextDouble() - 0.5) * 1.4, 0.5 * rnd.nextDouble(), (rnd.nextDouble() - 0.5) * 1.8), Vec3d.ZERO, 0.28, 0.7, 225); }

    /** A whole number of turns, so it ends as it began. */
    private void settle() {
        if (now[SPUN] == 0) return;
        double full = Math.rint(now[SPUN] / TAU + side * 0.25) * TAU;
        now[SPUN] += (full - now[SPUN]) * 0.25;
        if (Math.abs(full - now[SPUN]) < 0.02) now[SPUN] = old[SPUN] = 0;
    }

    /** The ground ends beside the player: something to slide along. */
    private static boolean edge(Vec3d at) {
        for (double[] d : new double[][]{{0.7, 0}, {-0.7, 0}, {0, 0.7}, {0, -0.7}}) {
            BlockPos b = BlockPos.ofFloored(at.x + d[0], at.y - 0.3, at.z + d[1]);
            if (mc.world.getBlockState(b).getCollisionShape(mc.world, b).isEmpty()) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ into a live edit and back

    /** The rider jumps off and the vehicle slides on without him, to a free place beside the scene. */
    private void park(Vec3d at) {
        leap();
        parkFrom = at;
        parkYaw = now[YAW];
        parkAge = 0;
        Vec3d best = null;
        double most = 0;
        for (double off : new double[]{-55, 55, 0, 110, -110, 180}) {
            double a = Math.toRadians(now[YAW] + off);
            Vec3d way = new Vec3d(-Math.sin(a), 0, Math.cos(a));
            double free = 0;
            for (double d = 0.6; d <= 9.6; d += 0.4) {
                Vec3d q = at.add(way.multiply(d)), floor = Fx.ground(q.add(0, 0.3, 0));
                BlockPos b = BlockPos.ofFloored(q.x, at.y + 0.5, q.z);
                if (Math.abs(floor.y - at.y) > 0.2 || !mc.world.getBlockState(b).getCollisionShape(mc.world, b).isEmpty()) break;
                free = d;
            }
            if (free > most + 0.3) { most = free; best = way.multiply(Math.min(5.0 + BOX[kind][1], free - 1.2)); }
        }
        parkTurn = rnd.nextBoolean() ? 1 : -1;
        parkWay = best == null || most < 5 + BOX[kind][1] ? null : best;
        if (parkWay == null) { for (int i = 0; i < 16; i++) puff(at.add((rnd.nextDouble() - 0.5) * 1.4, 0.5 * rnd.nextDouble(), (rnd.nextDouble() - 0.5) * 1.8), Vec3d.ZERO, 0.30, 0.8, 225); parked = null; }
        else parked = at;
        now[SHOWN] = old[SHOWN] = 0;
        now[SEATED] = old[SEATED] = 0;
        trick = -1;
    }

    private void parking() {
        double k = Fx.out(Math.min(1, ++parkAge / 17.0));
        if (parkAge < 15 && parkWay != null) {
            parked = parkFrom.add(parkWay.multiply(k));
            for (int i = 0; i < 3 && smoke.isOn(); i++) puff(parked.add(rnd.nextGaussian() * 0.3, 0.08, rnd.nextGaussian() * 0.3), new Vec3d(rnd.nextGaussian() * 0.015, 0.02, rnd.nextGaussian() * 0.015), 0.16, 1.0, 220);
            if (parkAge == 1 && !ModuleManager.onStage()) RideSound.once("skid", parkFrom, sound.get(), 1.05);
        }
    }

    /** Remembers the seat, so the figure starts from it. */
    static void leap() {
        Ride m = ModuleManager.get(Ride.class);
        if (m == null || m.now[SEATED] < 0.6 || System.nanoTime() - leapAt < 2_000_000_000L) return;
        leapAt = System.nanoTime();
        leapKind = m.kind;
        leapt = false;
        leapFrom.copy(m.pose);
        leapFrom.up = m.seat.m31();
    }
    static boolean leaping() { return System.nanoTime() - leapAt < 1_500_000_000L; }

    /** The jump, laid over the dance: out of the seat, a turn in the air, down on one hand, and into the first move. */
    static void leap(DancePose dance) {
        double t = (System.nanoTime() - leapAt) / 1.45e9;
        if (t < 0 || t >= 1) return;
        DancePose q = leapPose;
        q.clear();
        double u = Fx.part(t, 0.10, 0.62), tuck = bell(u), land = Fx.part(t, 0.58, 0.68) * (1 - smooth(Fx.part(t, 0.78, 1)));
        boolean roof = leapKind == CAR || leapKind == COUPE || leapKind == TRIKE;
        q.up = (float) (leapFrom.up * (1 - Fx.part(t, 0.1, 0.3)) + (roof ? 1.35 : 1.15) * 4 * u * (1 - u) * 0.95);
        if (roof) { q.turn = (float) (-TAU * smooth(u)); q.lean = (float) (0.5 * tuck); }
        else q.flip = (float) ((leapKind == SCOOTER || plank(leapKind) ? 1 : -1) * TAU * smooth(u));
        for (int i = 0; i < 2; i++) {
            int a = i == 0 ? RIGHT_ARM : LEFT_ARM, l = i == 0 ? RIGHT_LEG : LEFT_LEG, w = i == 0 ? 1 : -1;
            q.set(a, -0.6 * tuck - 0.2, 0, w * (0.4 + (roof ? 1.5 : 0.9) * tuck));
            q.set(l, (roof ? (i == 0 ? -1.3 : 0.5) : -1.35) * tuck, 0, w * 0.12 * tuck);
        }
        // the seat first, then the air
        float from = (float) (1 - smooth(Fx.part(t, 0.04, 0.24)));
        for (int i = 0; i < 6; i++) { q.pitch[i] += (leapFrom.pitch[i] - q.pitch[i]) * from; q.yaw[i] += (leapFrom.yaw[i] - q.yaw[i]) * from; q.roll[i] += (leapFrom.roll[i] - q.roll[i]) * from; }
        if (land > 0) {
            float k = (float) land;
            q.up += -0.17f * k;
            q.pitch[BODY] += 0.55f * k; q.pitch[HEAD] += -0.35f * k;
            q.pitch[RIGHT_ARM] += (0.25f - q.pitch[RIGHT_ARM]) * k; q.roll[RIGHT_ARM] += (0.15f - q.roll[RIGHT_ARM]) * k;
            q.pitch[LEFT_ARM] += (0.9f - q.pitch[LEFT_ARM]) * k; q.roll[LEFT_ARM] += (-0.9f - q.roll[LEFT_ARM]) * k;
            q.pitch[RIGHT_LEG] += (0.75f - q.pitch[RIGHT_LEG]) * k; q.pitch[LEFT_LEG] += (-0.85f - q.pitch[LEFT_LEG]) * k; q.roll[LEFT_LEG] -= 0.25f * k; q.roll[RIGHT_LEG] += 0.15f * k;
        }
        float mix = (float) (1 - smooth(Fx.part(t, 0.80, 1)));
        double full = Math.PI * 2;
        dance.turn -= (float) (Math.rint((dance.turn - q.turn) / full) * full);
        dance.flip -= (float) (Math.rint((dance.flip - q.flip) / full) * full);
        dance.mix(q, mix);
    }

    private void begin() {
        int[] from = switch (kind) {
            case SCOOTER -> new int[]{WHIP, FULL, BARS, SUPERMAN, BACKFLIP, DOUBLE, FRONTFLIP, FLAIR, TUCK, UNDER, TWISTER};
            case BIKE -> new int[]{WHIP, SUPERMAN, BACKFLIP, FRONTFLIP, TWICE, TUCK, NAC, HEEL, TAIL, UNDER, FLAIR};
            case QUAD -> new int[]{WHIP, SUPERMAN, BACKFLIP, FRONTFLIP, TUCK, NAC, HEEL, UNDER, SCREW};
            case BMX -> new int[]{WHIP, SUPERMAN, BACKFLIP, FULL, BARS, FRONTFLIP, TWICE, TUCK, NAC, TAIL, UNDER, FLAIR, TWISTER};
            case CAR, COUPE -> new int[]{ROLL, FULL, SCREW, LOOP, FRONTFLIP, TWISTER};
            case TRIKE -> new int[]{FULL, GRAB, ROLL, SCREW, LOOP};
            case UNI -> new int[]{FULL, GRAB, KICK, TWISTER, FRONTFLIP, LOOP};
            case BOARD -> new int[]{KICKFLIP, TREFLIP, FULL, GRAB, SHOVE, IMPOSSIBLE, METHOD, TWISTER, LOOP};
            case HOVER -> new int[]{KICKFLIP, FULL, BACKFLIP, GRAB, SHOVE, IMPOSSIBLE, METHOD, FLAIR, TWISTER};
            case SNOW -> new int[]{FULL, GRAB, BACKFLIP, CORK, METHOD, FRONTFLIP, TWICE, FLAIR, TWISTER};
            case NEON -> new int[]{FULL, BACKFLIP, ROLL, FRONTFLIP, SCREW, TWICE, TUCK};
            case JET -> new int[]{FULL, BACKFLIP, WHIP, FRONTFLIP, SCREW, TUCK, HEEL};
            default -> new int[]{ROLL, LOOP, SCREW};
        };
        do trick = from[rnd.nextInt(from.length)]; while (from.length > 3 ? trick == done[0] || trick == done[1] || trick == done[2] : trick == done[0]);
        if (demoTrick >= 100) trick = from[demoTrick++ % from.length];
        else if (demoTrick >= 0) trick = demoTrick;
        done[2] = done[1]; done[1] = done[0]; done[0] = trick;
        side = rnd.nextBoolean() ? 1 : -1;
        now[TRICK] = old[TRICK] = 0;
    }

    private double lifting;
    /** The front wheel goes up on a spring and falls back by its weight. */
    private void wheel(double goal, boolean fp) {
        if (goal > 0) lifting = (lifting + (goal - now[WHEELIE]) * 0.13) * 0.70;
        else lifting -= 0.030;
        now[WHEELIE] += lifting;
        if (now[WHEELIE] > 0) return;
        if (lifting < -0.06) { swingSpeed += 0.05; dust(last, 5); }
        now[WHEELIE] = 0;
        lifting = 0;
    }

    private boolean on(Vec3d at) { return at.y - groundY < 1.6; }

    /** A point of the vehicle in the world, as it stands at the end of this tick. */
    private Vec3d world(Vec3d at, Vector3f p) {
        place(1, false);
        new Matrix4f().rotationY((float) Math.toRadians(180 - now[YAW])).mul(new Matrix4f().translation(0, (float) now[LIFT], 0)).mul(state.all).transformPosition(p);
        return at.add(p.x, p.y, p.z);
    }

    private final Debris dirt = new Debris();
    private void mud(Vec3d at, int color) {
        double a = Math.toRadians(now[YAW]);
        Debris.Piece q = dirt.add(at, new Vec3d(Math.sin(a) * 2.2 + rnd.nextGaussian() * 0.8, 1.8 + rnd.nextDouble() * 1.8, -Math.cos(a) * 2.2 + rnd.nextGaussian() * 0.8), 0.03 + 0.04 * rnd.nextDouble(), 0.8 + 0.4 * rnd.nextDouble());
        q.rgb = 0xFF000000 | color;
    }

    /** Lines pressed into soft ground, one for every wheel. */
    private void prints(Vec3d at, boolean on) {
        double[][] wheels = WHEELS[kind];
        long life = (long) (trackTime.get() * 1e9);
        if (!on || life == 0 || wheels.length == 0 || now[SHOWN] < 1 || now[HOP] > 0.5 && at.y - groundY > 1.6) { java.util.Arrays.fill(prints, null); return; }
        int n = 0;
        for (double[] w : wheels) for (int q = w[0] == 0 ? 1 : -1; q <= 1; q += 2, n++) {
            boolean lifted = w[1] < 0 && now[WHEELIE] > 0.06 || kind == QUAD && now[SIDE] > 0.12 && q != (int) -Math.signum(side);
            Vec3d a = world(at, new Vector3f((float) (w[0] * q - w[2]), 0, (float) w[1])), b = world(at, new Vector3f((float) (w[0] * q + w[2]), 0, (float) w[1]));
            Vec3d mid = new Vec3d((a.x + b.x) / 2, groundY, (a.z + b.z) / 2);
            Line l = prints[n];
            // a short piece at a time: few enough to cost nothing
            double moved = l == null ? 0 : l.a.lerp(l.b, 0.5).squaredDistanceTo(new Vec3d(mid.x, l.a.y, mid.z));
            if (l != null && moved < 0.09 && !lifted) continue;
            int color = lifted ? 0 : Footprints.track(mid);
            if (color == 0) { prints[n] = null; continue; }
            Vec3d floor = Fx.ground(mid.add(0, 0.3, 0));
            a = new Vec3d(a.x, floor.y + 0.008 + 0.0006 * n, a.z);
            b = new Vec3d(b.x, floor.y + 0.008 + 0.0006 * n, b.z);
            Line fresh = new Line();
            fresh.a = a; fresh.b = b; fresh.color = color;
            if (l != null && moved < 2.2 && Math.abs(l.a.y - a.y) < 0.02) {
                fresh.v = l.v + Math.sqrt(moved) / (w[2] * 4);
                marks.add(new Mark(l.a, l.b, b, a, System.nanoTime(), life, ColorUtil.withAlpha(color, kind == SNOW ? 170 : 205), (float) l.v, (float) fresh.v, (int) w[3], Fx.light(a.add(0, 0.2, 0)), BlockPos.ofFloored(mid.x, floor.y - 0.05, mid.z)));
                fresh.v %= 64;
            }
            prints[n] = fresh;
        }
        while (marks.size() > 800) marks.poll();
    }

    private void tyres(Vec3d at, boolean burns) {
        if (!burns || !smoke.isOn()) { tracks[0] = tracks[1] = null; return; }
        double[] w = WHEELS[kind][1];
        double z = w[1], half = w[2];
        boolean two = w[0] != 0;
        for (int i = 0; i < (two ? 2 : 1); i++) {
            double x = i == 0 ? w[0] : -w[0];
            Vec3d a = world(at, new Vector3f((float) (x - half), 0, (float) z)), b = world(at, new Vector3f((float) (x + half), 0, (float) z)), mid = a.lerp(b, 0.5);
            Vec3d floor = Fx.ground(mid.add(0, 0.3, 0));
            boolean lies = Math.abs(floor.y - mid.y) < 0.45;
            Vec3d[] was = tracks[i];
            if (lies) {
                a = new Vec3d(a.x, floor.y + 0.012, a.z);
                b = new Vec3d(b.x, floor.y + 0.012, b.z);
                if (was != null && was[0].squaredDistanceTo(a) < 1 && Math.abs(was[0].y - a.y) < 0.02) marks.add(new Mark(was[0], was[1], b, a, System.nanoTime(), 6_000_000_000L, 0x9E141416, 0, 1, 4, Fx.light(a.add(0, 0.2, 0)), BlockPos.ofFloored(mid.x, floor.y - 0.05, mid.z)));
                if (was == null || was[0].squaredDistanceTo(a) > 0.0004) tracks[i] = new Vec3d[]{a, b};
                Vec3d back = new Vec3d(rnd.nextGaussian() * 0.012, 0.022 + 0.02 * rnd.nextDouble(), rnd.nextGaussian() * 0.012);
                for (int k = 0; k < (two ? 2 : 3); k++) puff(mid.add(rnd.nextGaussian() * 0.10, 0.08, rnd.nextGaussian() * 0.10), back.multiply(0.6 + rnd.nextDouble()), 0.11 + 0.09 * rnd.nextDouble(), 1.1 + 0.5 * rnd.nextDouble(), 205 + rnd.nextInt(45));
            } else tracks[i] = null;
        }
        while (marks.size() > 800) marks.poll();
    }

    private void dust(Vec3d at, int count) {
        if (!smoke.isOn()) return;
        for (int i = 0; i < count; i++) { double a = rnd.nextDouble() * TAU; puff(at.add(Math.cos(a) * 0.35, 0.06, Math.sin(a) * 0.35), new Vec3d(Math.cos(a) * 0.035, 0.008, Math.sin(a) * 0.035), 0.12 + 0.06 * rnd.nextDouble(), 0.5 + 0.2 * rnd.nextDouble(), 214); }
    }

    private void puff(Vec3d at, Vec3d vel, double size, double life, int grey) {
        if (puffs.size() > 150) return;
        Puff f = new Puff();
        f.at = f.was = at; f.vel = vel; f.size = size; f.life = life * 20; f.grey = grey;
        f.rot = rnd.nextDouble() * TAU; f.spin = (rnd.nextDouble() - 0.5) * 0.12;
        puffs.add(f);
    }

    private void spark(Vec3d at, double fast) {
        double yaw = Math.toRadians(now[YAW]);
        sparks.spawn(at, new Vec3d(Math.sin(yaw) * fast + rnd.nextGaussian() * 0.6, 0.6 + 1.1 * rnd.nextDouble(), -Math.cos(yaw) * fast + rnd.nextGaussian() * 0.6), 0.45f, 0.035f, rnd.nextFloat());
    }

    private void move() {
        puffs.removeIf(f -> ++f.age >= f.life);
        for (Puff f : puffs) { f.was = f.at; f.at = f.at.add(f.vel); f.vel = f.vel.multiply(0.93, 0.95, 0.93); f.rot += f.spin; }
        long time = System.nanoTime();
        // on a dug out block nothing is left of them
        if (age % 10 == 0 && !marks.isEmpty()) marks.removeIf(k -> time - k.from > k.life || mc.world.getBlockState(k.floor).isAir());
        while (!ribbon.isEmpty() && time - ribbon.peekFirst().time > 1_600_000_000L) ribbon.poll();
    }

    // ------------------------------------------------------------------ once per picture

    private double at(int i, double td) { return old[i] + (now[i] - old[i]) * td; }
    private static double smooth(double t) { t = Fx.clamp(t); return t * t * (3 - 2 * t); }
    private static double bell(double t) { return Math.sin(Math.PI * Fx.clamp(t)); }
    private static void about(Matrix4f m, double x, double y, double z, java.util.function.Consumer<Matrix4f> turn) {
        m.translate((float) x, (float) y, (float) z);
        turn.accept(m);
        m.translate((float) -x, (float) -y, (float) -z);
    }

    /** Works out how the vehicle stands and how its rider sits. fp keeps it calm before the player's own eyes. */
    private void place(double td, boolean fp) {
        Vehicles.State s = state;
        double seconds = (age + td) / 20, t = trick < 0 ? 0 : smooth(at(TRICK, td)), up = bell(at(TRICK, td)), lean = at(LEAN, td) * (fp ? 0.6 : 1), nose = at(NOSE, td) * (fp ? 0.4 : 1), squash = at(SQUASH, td), wheelie = at(WHEELIE, td);
        double spun = at(SPUN, td), drift = at(DRIFT, td), foot = at(FOOT, td), hold = at(HOLD, td);
        s.front = at(FRONT, td) % TAU; s.rear = at(REAR, td) % (TAU * 50); s.steer = at(STEER, td); s.squash = squash; s.dive = at(DIVE, td); s.brake = at(BRAKE, td);
        s.spin = 0;
        s.door = board == null ? 0 : board.door(td);
        s.deck.identity();
        Matrix4f m = s.all.identity(), sit = new Matrix4f();
        double shake = kind != BIKE && kind != CAR && kind != COUPE && kind != QUAD && kind != TRIKE ? 0 : Math.sin(seconds * 95) * (0.0012 + 0.003 * hold);
        m.translate(0, (float) (shake - squash * (kind == SCOOTER ? 0.35 : 0)), 0);
        if (board != null && stands(kind)) m.rotateZ((float) (0.10 * (1 - smooth(board.seated(td)))));
        if (fp) { t = slides(kind) || flies(kind) || trick == BACKFLIP || trick == SUPERMAN || trick == ROLL || trick == CORK ? 0 : t; }
        // the newer ones come after the vehicle has been put in its place
        double extra = trick > CORK && (!fp || trick == SHOVE || trick == IMPOSSIBLE || trick == TAIL) ? t : 0;
        if (trick > CORK) t = 0;
        double arms = 1, reach = 0;
        switch (kind) {
            case SCOOTER -> {
                m.rotateZ((float) -lean);
                about(m, 0, 0.16, 0.54, q -> q.rotateX((float) nose1(at(NOSE, td), fp)));
                if (t > 0) switch (trick) {
                    case WHIP, DOUBLE -> { // the deck flies around under the feet
                        double round = side * t * TAU * (trick == DOUBLE ? 2 : 1);
                        about(s.deck, 0, 0.16, -0.60, q -> q.rotateX((float) Vehicles.SCOOTER_RAKE).rotateY((float) round).rotateX((float) -Vehicles.SCOOTER_RAKE));
                        reach = up;
                    }
                    case FULL -> { double k = t; m.rotateY((float) (-side * k * TAU)); }
                    case BARS -> { s.spin = side * t * TAU; arms = 1 - up; }
                    case SUPERMAN -> { double k = up; about(sit, 0, 1.15, -0.1, q -> q.rotateX((float) (-1.25 * k))); reach = up; }
                    default -> { double k = t; m.translate(0, (float) (0.35 * up), 0); about(m, 0, 0.8, 0, q -> q.rotateX((float) (k * TAU))); }
                }
                sit.translate(0, (float) (0.26 + 0.05 * reach), 0.04f);
                about(sit, 0, 0.70, 0, q -> q.rotateX((float) (-0.12 - 2.2 * Math.max(0, squash) - 0.25 * Math.min(1, Math.abs(speed) * 2.5))));
            }
            case BIKE -> {
                double tail = spun, w = fp ? Math.min(wheelie, 0.2) : wheelie, tilt = lean - 0.10 * foot;
                about(m, 0, 0, -0.82, q -> q.rotateY((float) tail));
                m.rotateZ((float) -tilt);
                about(m, 0, 0.325, 0.65, q -> q.rotateX((float) w));
                double n = nose;
                about(m, 0, 0.3, 0.65, q -> q.rotateX((float) (n * 0.7)));
                if (t > 0) switch (trick) {
                    case WHIP -> { double k = up; about(m, 0, 0.7, 0, q -> q.rotateY((float) (-side * 0.75 * k)).rotateZ((float) (-side * 0.85 * k))); }
                    case SUPERMAN -> { arms = 1 - up; reach = up; }
                    default -> { double k = t; m.translate(0, (float) (0.45 * up), 0); about(m, 0, 0.75, 0, q -> q.rotateX((float) (k * TAU))); }
                }
                sit.translate(0, (float) (0.12 - squash * 0.9), 0.02f);
                double down = 0.20 + 0.35 * Math.min(1, Math.abs(speed) * 2.4) * (1 - Math.min(1, w * 1.2)) - 0.15 * Math.min(1, w);
                about(sit, 0, 0.70, 0, q -> q.rotateX((float) -down));
            }
            case CAR, COUPE, TRIKE -> {
                m.rotateY((float) -(drift + spun));
                about(m, 0, 0.35, 0, q -> q.rotateZ((float) -at(LEAN, td)).rotateX((float) (nose1(at(NOSE, td), fp) * 0.6)));
                if (t > 0) { double k = t; m.translate(0, (float) ((kind == COUPE ? 0.55 : 0.40) * up), 0); if (trick == FULL) m.rotateY((float) (-side * k * TAU)).rotateX((float) (0.18 * up)); else if (trick == GRAB) about(m, 0, 0.2, 0.6, q -> q.rotateX((float) (0.7 * up))); else about(m, 0, 0.6, 0, q -> q.rotateZ((float) (-side * k * TAU))); }
                if (kind == TRIKE) {
                    sit.translate(0, (float) (-0.37 - squash * 0.4), 0.24f);
                    // leans out of the bend against the slide
                    about(sit, 0, 0.70, 0, q -> q.rotateX(0.10f).rotateZ((float) (drift * 0.22)));
                } else {
                    sit.translate(0, (float) ((kind == COUPE ? -0.56 : -0.40) - squash * 0.2), kind == COUPE ? 0.22f : 0.10f);
                    about(sit, 0, 0.70, 0, q -> q.rotateX(0.16f));
                }
            }
            case BMX -> {
                m.rotateZ((float) -lean);
                double w = fp ? Math.min(wheelie, 0.2) : wheelie;
                about(m, 0, 0.26, 0.50, q -> q.rotateX((float) (w + nose * 0.6)));
                if (t > 0) switch (trick) {
                    case WHIP -> { double k = up; about(m, 0, 0.8, 0, q -> q.rotateY((float) (-side * 0.6 * k)).rotateZ((float) (-side * 1.15 * k))); }
                    case FULL -> { double k = t; m.rotateY((float) (-side * k * TAU)); }
                    case BARS -> { s.spin = side * t * TAU; arms = 1 - up; }
                    case SUPERMAN -> { double k = up; about(sit, 0, 1.2, -0.1, q -> q.rotateX((float) (-1.1 * k))); reach = up; }
                    default -> { double k = t; m.translate(0, (float) (0.45 * up), 0); about(m, 0, 0.8, 0, q -> q.rotateX((float) (k * TAU))); }
                }
                double fast = Math.min(1, Math.abs(speed) * 2.6);
                sit.translate(0, (float) (0.30 + 0.05 * reach - squash * 0.6), (float) (0.08 + 0.16 * w));
                about(sit, 0, 0.70, 0, q -> q.rotateX((float) (-0.22 - 0.24 * fast - 1.6 * Math.max(0, squash) + 0.25 * w)));
            }
            case UNI -> {
                m.rotateY((float) -spun);
                double fast = clamp(speed * 0.75, -0.12, 0.24);
                m.rotateX((float) (-fast + nose * 0.5)).rotateZ((float) -lean);
                if (t > 0) { double k = t; if (trick == FULL) m.rotateY((float) (-side * k * TAU)); m.translate(0, (float) (0.25 * up), 0); }
                sit.translate(0, (float) (0.17 - squash * 0.5), 0);
                about(sit, 0, 0.70, 0, q -> q.rotateX((float) (-0.06 - 1.4 * Math.max(0, squash) - 0.5 * hold * (Math.abs(speed) < 0.05 ? 1 : 0.3))));
            }
            case BOARD, SNOW, HOVER -> {
                double high = kind == BOARD ? 0.17 : kind == SNOW ? 0.055 : 0.40 + 0.022 * Math.sin(seconds * 2.6), stance = -1.13;
                if (kind == HOVER) m.translate(0, (float) (0.02 * Math.sin(seconds * 2.6)), 0);
                m.rotateY((float) -(drift + spun)).rotateZ((float) -lean);
                double w = fp ? Math.min(wheelie, 0.12) : wheelie;
                about(m, 0, 0.05, 0.26, q -> q.rotateX((float) (w + nose * (kind == SNOW ? 1.0 : 0.6))));
                double air = 0;
                if (t > 0) switch (trick) {
                    case KICKFLIP, TREFLIP -> { // the board turns under the feet
                        double k = t; air = up;
                        s.deck.translate(0, (float) (0.16 * up), 0);
                        about(s.deck, 0, high * 0.7, 0, q -> { if (trick == TREFLIP) q.rotateY((float) (-side * k * TAU)); q.rotateZ((float) (side * k * TAU * (kind == HOVER ? 1 : trick == TREFLIP ? 1 : 2))); });
                    }
                    case GRAB -> { double k = up; air = -up; m.rotateY((float) (-side * 0.5 * k)).rotateZ((float) (side * 0.30 * k)).translate(0, (float) (0.12 * k), 0); }
                    case BACKFLIP -> { double k = t; m.translate(0, (float) (0.45 * up), 0); about(m, 0, 0.9, 0, q -> q.rotateX((float) (k * TAU))); }
                    case CORK -> { double k = t; m.translate(0, (float) (0.45 * up), 0); about(m, 0, 0.9, 0, q -> q.rotateY((float) (-side * k * TAU * 2)).rotateX((float) (0.9 * bell(k)))); }
                    default -> { double k = t; m.rotateY((float) (-side * k * TAU)); }
                }
                double crouch = 0.05 + 0.10 * Math.min(1, Math.abs(speed) * 3) + squash + 0.10 * hold + 0.16 * Math.max(0, -air), rise = 0.30 * Math.max(0, air);
                sit.translate(0, (float) (high + rise - crouch * 0.55), 0).rotateY((float) stance);
                about(sit, 0, 0.70, 0, q -> q.rotateX((float) (-crouch * 1.5)));
                reach = Math.max(0, air) * 0.6;
            }
            case QUAD -> {
                double tip = at(SIDE, td) * Math.signum(side);
                m.rotateY((float) -spun).rotateZ((float) (-lean * 0.4));
                about(m, -0.55 * Math.signum(side), 0.05, 0, q -> q.rotateZ((float) tip));
                about(m, 0, 0.3, 0.57, q -> q.rotateX((float) nose1(at(NOSE, td), fp)));
                if (t > 0) switch (trick) {
                    case WHIP -> { double k = up; about(m, 0, 0.6, 0, q -> q.rotateY((float) (-side * 0.6 * k)).rotateZ((float) (-side * 0.6 * k))); }
                    case SUPERMAN -> { arms = 1 - up; reach = up; }
                    default -> { double k = t; m.translate(0, (float) (0.50 * up), 0); about(m, 0, 0.7, 0, q -> q.rotateX((float) (k * TAU))); }
                }
                // stands up on the pegs when it gets rough
                double stand = Math.max(hold, up) * 0.20;
                sit.translate(0, (float) (0.13 + stand - squash * 0.9), (float) (0.30 - stand * 0.5));
                about(sit, 0, 0.70, 0, q -> q.rotateX((float) (-0.24 - 0.12 * Math.min(1, Math.abs(speed) * 3))).rotateZ((float) (-tip * 0.55)));
            }
            case NEON -> {
                double w = fp ? 0 : wheelie;
                m.rotateY((float) -spun).rotateZ((float) -lean);
                about(m, 0, 0.375, 0.72, q -> q.rotateX((float) (w + nose1(at(NOSE, td), fp) * 0.6)));
                if (t > 0) { double k = t; m.translate(0, (float) (0.40 * up), 0); if (trick == FULL) m.rotateY((float) (-side * k * TAU)); else if (trick == ROLL) about(m, 0, 0.7, 0, q -> q.rotateZ((float) (-side * k * TAU))); else about(m, 0, 0.7, 0, q -> q.rotateX((float) (k * TAU))); }
                sit.translate(0, (float) (0.14 - squash * 0.4), 0.36f);
                about(sit, 0, 0.70, 0, q -> q.rotateX((float) (-0.86 - 0.22 * Math.min(1, Math.abs(speed) * 3))));
            }
            case JET -> {
                double wave = 0.035 * Math.sin(seconds * 2.1), w = fp ? wheelie * 0.4 : wheelie;
                m.rotateY((float) -spun).rotateZ((float) (-lean + wave));
                about(m, 0, 0.1, 0.8, q -> q.rotateX((float) (w + 0.05 * Math.sin(seconds * 1.7 + 1) + 0.10 * Math.min(1, Math.abs(speed) * 4))));
                if (t > 0) { double k = t; m.translate(0, (float) (0.75 * up), 0); if (trick == FULL) m.rotateY((float) (-side * k * TAU)); else if (trick == WHIP) about(m, 0, 0.6, 0, q -> q.rotateY((float) (-side * 0.8 * up)).rotateZ((float) (-side * 0.8 * up))); else about(m, 0, 0.7, 0, q -> q.rotateX((float) (k * TAU))); }
                double stand = hold * 0.22;
                sit.translate(0, (float) (-0.22 + stand), (float) (0.18 - stand * 0.3));
                about(sit, 0, 0.70, 0, q -> q.rotateX((float) (-0.22 - 0.15 * Math.min(1, Math.abs(speed) * 4))));
            }
            default -> { // in the air the body lies under the sail, or hangs on the pack
                double look = me() == null ? 0 : Math.toRadians(me().getLerpedPitch((float) td)), sway = 0.03 * Math.sin(seconds * 1.6);
                m.translate(0, -0.70f, 0);
                about(m, 0, 1.0, 0, q -> q.rotateZ((float) (-lean + sway)).rotateX((float) (kind == GLIDER ? -look * 0.9 : 0)));
                if (t > 0) { double k = t; about(m, 0, 1.0, 0, q -> q.rotateZ((float) (-side * k * TAU))); }
                if (kind == GLIDER) about(sit, 0, 1.0, 0, q -> q.rotateX(-1.42f));
                else about(sit, 0, 1.0, 0, q -> q.rotateX((float) (-0.75 - clamp(look, -1, 0.7) * 0.8)));
                s.deck.set(sit);
            }
        }
        if (extra > 0) {
            more(m, s, sit, extra, up);
            if (trick == TUCK || trick == HEEL || trick == UNDER) arms = 1 - smooth(up * 1.4);
            if (trick == TAIL || trick == UNDER) reach = up;
            if (trick == IMPOSSIBLE || trick == SHOVE) reach = up * 0.6;
        }
        seat.set(m).mul(sit);
        // hands and feet reach for their places
        pose.clear();
        Matrix4f back = new Matrix4f(sit).invert();
        for (int i = 0; i < 2; i++) limb(pose, i == 0 ? RIGHT_ARM : LEFT_ARM, back.transformPosition(Vehicles.hold(kind, i, s)), i == 0 ? 0.293 : -0.293, 1.289, false);
        for (int i = 0; i < 2; i++) limb(pose, i == 0 ? RIGHT_LEG : LEFT_LEG, back.transformPosition(Vehicles.hold(kind, 2 + i, s)), i == 0 ? 0.111 : -0.111, 0.703, kind == SCOOTER);
        if (plank(kind) || kind == UNI) balance(seconds, lean, up, td);
        if (kind == GLIDER || kind == PACK) for (int i = 0; i < 2; i++) { int l = i == 0 ? RIGHT_LEG : LEFT_LEG; pose.set(l, 0.10 + 0.10 * Math.sin(seconds * 2 + i * 2.4), 0, (i == 0 ? 1 : -1) * 0.07); }
        double wave = 1 - arms;
        if (wave > 0) for (int i = 0; i < 2; i++) { // lets go of the bars
            int a = i == 0 ? RIGHT_ARM : LEFT_ARM, q = i == 0 ? 1 : -1;
            pose.pitch[a] += (float) ((-0.35 - pose.pitch[a]) * wave); pose.yaw[a] *= (float) (1 - wave); pose.roll[a] += (float) ((q * 1.75 - pose.roll[a]) * wave);
        }
        if (reach > 0) { // legs away from the deck
            boolean flat = trick == SUPERMAN && (kind == SCOOTER || kind == BMX);
            for (int i = 0; i < 2; i++) { int a = i == 0 ? RIGHT_LEG : LEFT_LEG, q = i == 0 ? 1 : -1; double pitch = flat ? 0.10 : kind == BIKE || kind == QUAD ? -1.2 : plank(kind) ? -0.55 : -0.75 + 0.5 * i, roll = kind == BIKE || kind == QUAD ? 0.95 : flat ? 0.12 : 0.30;
                pose.pitch[a] += (float) ((pitch - pose.pitch[a]) * reach); pose.yaw[a] *= (float) (1 - reach); pose.roll[a] += (float) ((q * roll - pose.roll[a]) * reach); }
        }
        if (extra > 0) legs(up);
        if (foot > 0) { // one foot on the ground at a stop
            pose.pitch[LEFT_LEG] += (float) ((-0.15 - pose.pitch[LEFT_LEG]) * foot); pose.yaw[LEFT_LEG] *= (float) (1 - foot); pose.roll[LEFT_LEG] += (float) ((-0.42 - pose.roll[LEFT_LEG]) * foot);
        }
        // the face stays level although the body leans
        Vector3f face = seat.transformDirection(new Vector3f(0, 0, -1));
        if (plank(kind)) { pose.yaw[HEAD] = 1.05f; pose.pitch[HEAD] = 0.10f; }
        else if (!flips() && !slides(kind)) pose.pitch[HEAD] = (float) (-clamp(Math.asin(clamp(-face.y, -1, 1)), -1, 1) * 0.85);
        else if (slides(kind)) pose.pitch[HEAD] = 0.12f;
        pose.roll[HEAD] = (float) (-lean * 0.45);
    }

    /** Free arms that keep the balance, and feet that stand still. */
    private void balance(double seconds, double lean, double up, double td) {
        double fast = Math.min(1, Math.abs(speed) * 3), hold = at(HOLD, td), sway = 0.10 * Math.sin(seconds * 1.9), open = 0.42 + 0.30 * fast + 0.55 * hold + 0.8 * up;
        for (int i = 0; i < 2; i++) {
            int q = i == 0 ? 1 : -1;
            pose.set(i == 0 ? RIGHT_ARM : LEFT_ARM, -0.22 - 0.25 * up + 0.15 * q * Math.sin(seconds * 1.4), 0, q * (open + q * (sway + lean * 0.9)));
            if (plank(kind)) pose.set(i == 0 ? RIGHT_LEG : LEFT_LEG, 0, 0, q * 0.33);
        }
        if ((trick == GRAB || trick == METHOD) && up > 0) for (int i = 0; i < 2; i++) { // one hand at the edge of the board
            int a = i == 0 ? RIGHT_ARM : LEFT_ARM;
            boolean down = i == 0 == side > 0;
            pose.pitch[a] += (float) (((down ? -0.55 : -0.3) - pose.pitch[a]) * up); pose.roll[a] += (float) (((down ? (i == 0 ? 0.25 : -0.25) : (i == 0 ? 2.3 : -2.3)) - pose.roll[a]) * up);
        }
    }
    /** Head over heels: the head goes with the body. */
    private boolean flips() { return trick == BACKFLIP || trick == LOOP || trick == FRONTFLIP || trick == TWICE || trick == FLAIR || trick == SCREW; }

    /** The vehicle turns under a rider who stays where he is. */
    private static void under(Matrix4f m, Matrix4f sit, double x, double y, double z, java.util.function.Consumer<Matrix4f> turn) {
        Matrix4f r = new Matrix4f();
        about(r, x, y, z, turn);
        m.mul(r);
        sit.set(r.invert().mul(sit));
    }

    /** Tricks that are the same movement on every vehicle. t goes from 0 to 1, up to the middle and back. */
    private void more(Matrix4f m, Vehicles.State s, Matrix4f sit, double t, double up) {
        double middle = flies(kind) ? 1.0 : plank(kind) ? 0.9 : slides(kind) ? 0.55 : kind == SCOOTER || kind == BMX ? 0.8 : 0.72, round = t * TAU;
        switch (trick) {
            case FRONTFLIP, LOOP -> { m.translate(0, (float) (0.50 * up), 0); about(m, 0, middle, 0, q -> q.rotateX((float) (trick == LOOP ? round : -round))); }
            case TWICE -> { m.translate(0, (float) (0.75 * up), 0); about(m, 0, middle, 0, q -> q.rotateX((float) (2 * round))); }
            case FLAIR -> { m.translate(0, (float) (0.60 * up), 0); about(m, 0, middle, 0, q -> q.rotateY((float) (-side * round)).rotateX((float) round)); }
            case SCREW -> { m.translate(0, (float) (0.60 * up), 0); about(m, 0, middle, 0, q -> q.rotateY((float) (-side * round)).rotateZ((float) (-side * round))); }
            case TWISTER -> { m.translate(0, (float) (0.20 * up), 0); m.rotateY((float) (-side * 2 * round)); about(m, 0, middle, 0, q -> q.rotateX((float) (0.22 * up)).rotateZ((float) (side * 0.25 * up))); }
            case TUCK -> { about(m, 0, middle, 0, q -> q.rotateX((float) (0.38 * up))); sit.translate(0, (float) (0.10 * up), (float) (0.10 * up)); about(sit, 0, 0.70, 0, q -> q.rotateX((float) (0.30 * up))); }
            case NAC -> { about(m, 0, middle, 0, q -> q.rotateY((float) (side * 0.55 * up)).rotateZ((float) (side * 0.42 * up)).rotateX((float) (0.15 * up))); sit.translate(0, (float) (0.16 * up), 0); about(sit, 0, 0.70, 0, q -> q.rotateY((float) (-side * 0.35 * up)).rotateZ((float) (-side * 0.20 * up))); }
            case HEEL -> { about(m, 0, middle, 0, q -> q.rotateX((float) (0.30 * up))); sit.translate(0, (float) (0.20 * up), 0.10f * (float) up); about(sit, 0, 0.70, 0, q -> q.rotateX((float) (0.25 * up))); }
            case TAIL -> { // round the fork while the hands hold the bars still
                double y = kind == BIKE ? 0.325 : 0.26, z = kind == BIKE ? -0.825 : -0.54, rake = kind == BIKE ? Vehicles.BIKE_RAKE : 0.28;
                m.translate(0, (float) (0.25 * up), 0);
                under(m, sit, 0, y, z, q -> q.rotateX((float) rake).rotateY((float) (side * round)).rotateX((float) -rake));
                s.spin = -side * round;
                sit.translate(0, (float) (0.16 * up), 0);
            }
            case UNDER -> { // it rolls over below him
                m.translate(0, (float) (0.10 * up), 0);
                under(m, sit, 0, kind == SCOOTER ? 0.55 : 0.50, 0, q -> q.rotateZ((float) (side * round)));
                Matrix4f lift = new Matrix4f().translation(0, (float) (0.62 * up), 0);
                // up as the rider sees it, not as the vehicle under him does
                Matrix4f back = new Matrix4f();
                about(back, 0, kind == SCOOTER ? 0.55 : 0.50, 0, q -> q.rotateZ((float) (-side * round)));
                sit.set(new Matrix4f(back).mul(lift).mul(new Matrix4f(back).invert()).mul(sit));
            }
            case SHOVE -> { s.deck.translate(0, (float) (0.10 * up), 0).rotateY((float) (-side * round)); sit.translate(0, (float) (0.30 * up), 0); }
            case IMPOSSIBLE -> { s.deck.translate(0, (float) (0.24 * up), 0); about(s.deck, 0, 0.12, 0, q -> q.rotateX((float) round)); sit.translate(0, (float) (0.44 * up), 0); }
            case METHOD -> { m.translate(0, (float) (0.22 * up), 0); about(m, 0, middle, 0, q -> q.rotateY((float) (side * 0.55 * up)).rotateZ((float) (-side * 0.62 * up)).rotateX((float) (0.30 * up))); about(sit, 0, 0.70, 0, q -> q.rotateX((float) (0.45 * up))); }
            case KICK -> about(m, 0, middle, 0, q -> q.rotateZ((float) (side * 0.30 * up)).rotateY((float) (-side * 0.40 * up)));
            default -> {}
        }
    }

    /** Where the legs go in the tricks that take them off the vehicle. */
    private void legs(double up) {
        int free = side > 0 ? RIGHT_LEG : LEFT_LEG;
        switch (trick) {
            case NAC -> toward(free, 0.75, 0, -side * 0.55, up); // over the back to the other side
            case HEEL -> { // round the arms, and the heels meet before the bars
                double meet = smooth((up - 0.72) / 0.28);
                for (int i = 0; i < 2; i++) toward(i == 0 ? RIGHT_LEG : LEFT_LEG, -1.75, 0, (i == 0 ? 1 : -1) * (0.50 - 0.42 * meet), smooth(up * 1.5));
            }
            case KICK -> toward(free, -1.05, 0, side * 0.55, up);
            default -> {}
        }
    }
    private void toward(int part, double pitch, double yaw, double roll, double k) {
        pose.pitch[part] += (float) ((pitch - pose.pitch[part]) * k); pose.yaw[part] += (float) ((yaw - pose.yaw[part]) * k); pose.roll[part] += (float) ((roll - pose.roll[part]) * k);
    }
    private static double nose1(double v, boolean fp) { return fp ? v * 0.4 : v; }

    /** Turns a limb of the figure from its joint towards a point. */
    private static void limb(DancePose p, int part, Vector3f to, double x, double y, boolean stands) {
        double a = -(to.x - x), b = -(to.y - y), c = to.z, len = Math.max(1e-4, Math.sqrt(a * a + b * b + c * c));
        a /= len; b /= len; c /= len;
        if (stands) p.set(part, Math.asin(clamp(c, -1, 1)), 0, Math.atan2(-a, b));
        else p.set(part, -Math.acos(clamp(b, -1, 1)), Math.atan2(-a, -c), 0);
    }

    /** Called right before the figure of a player is drawn. */
    public static void before(PlayerEntityRenderState s) {
        Ride m = of(s);
        if (m == null || m.board == null && m.now[SEATED] <= 0 && m.old[SEATED] <= 0 || m.edit()) {
            Dance.Body b = mc.player != null && s.id == mc.player.getId() ? Dance.MINE : SharedEffects.body(s.id);
            if (b != null) b.ride(null, null, 0, 0);
            return;
        }
        if (m.body() == null) return;
        m.sit(clamp(s.age - m.me().age, 0, 1));
        if (m.board != null) s.shadowPieces.clear();
        if ((!m.items.isOn() || inside(m.me())) && m.now[HANDS] > 0.6 && (m.board == null || m.now[SEATED] > 0.3)) { s.rightHandItemState.clear(); s.leftHandItemState.clear(); }
    }

    /** Before the game turns the figure: a swimmer or somebody gliding sits or hangs on the vehicle instead, and nothing of cloth cuts through it. */
    public static void calm(PlayerEntityRenderState s) {
        Ride m = of(s);
        if (m == null || m.now[SEATED] <= 0 || m.edit()) return;
        if (m.kind == JET) { s.leaningPitch = 0; s.isSwimming = false; s.touchingWater = false; }
        if (flies(m.kind)) {
            s.isGliding = false; s.glidingTicks = 0; s.applyFlyingRotation = false; s.leaningPitch = 0;
            if (s.equippedChestStack.isOf(net.minecraft.item.Items.ELYTRA)) s.equippedChestStack = net.minecraft.item.ItemStack.EMPTY;
        }
        if (slides(m.kind) || m.kind == NEON || flies(m.kind)) s.capeVisible = false;
        s.isInSneakingPose = false;
    }
    /** The figure stands on something although the game lets it swim or glide. */
    static boolean steady(PlayerEntity p) { Ride m = of(p); return m != null && m.kind == JET && m.now[SEATED] > 0.5 && !m.edit(); }

    private void sit(double td) {
        double k = smooth(at(SEATED, td) * (kind == COUPE ? 1.7 : 1)), hop = dropped != null ? 0.40 * bell(at(SEATED, td)) : now[SEATED] > old[SEATED] && kind != COUPE ? 0.45 * bell(at(SEATED, td)) : 0;
        place(td, false);
        var p = me();
        double body = MathHelper.lerpAngleDegrees((float) td, p.lastBodyYaw, p.bodyYaw), look = wrap(MathHelper.lerpAngleDegrees((float) td, p.lastHeadYaw, p.headYaw) - body);
        if (board != null) {
            Vec3d me = Render3D.lerpPos(p, (float) td), car = board.vehicle(me, td).subtract(me);
            double yaw = MathHelper.lerpAngleDegrees((float) td, (float) old[YAW], (float) now[YAW]);
            Matrix4f end = new Matrix4f().translation((float) car.x, (float) (car.y + at(LIFT, td)), (float) car.z).rotateY((float) Math.toRadians(180 - yaw)).mul(seat);
            Matrix4f where = board.figure(me, body, end, pose, td);
            // the head looks after the player's view only as far as a neck turns
            double turned = Math.toDegrees(Math.atan2(where.m20(), where.m22()));
            double rel = wrap(look + turned);
            pose.yaw[HEAD] += (float) Math.toRadians(clamp(rel, -70, 70) - look);
            body().ride(pose, where, board.how(td), at(HANDS, td));
            return;
        }
        if (!plank(kind)) pose.yaw[HEAD] += (float) Math.toRadians(clamp(look, -85, 85) - look);
        Matrix4f where = new Matrix4f().translation(0, (float) (at(LIFT, td) + hop), 0).mul(seat);
        body().ride(pose, new Matrix4f().lerp(where, (float) k), k, at(HANDS, td));
    }

    /** How far beside the player the figure is while it gets in; things that float around it follow. */
    static Vec3d aside(PlayerEntity p, double td) {
        Ride m = of(p);
        return m == null || m.board == null || m.edit() ? Vec3d.ZERO : m.board.aside();
    }

    /** How far the view from outside goes down with the vehicle while the player hops with the key held. */
    public static double drop(float td) {
        Ride m = ModuleManager.get(Ride.class);
        if (m == null || !m.isEnabled() || m.last == null || m.now[HOP] < 0.01 && m.old[HOP] < 0.01) return 0;
        double lift = m.at(LIFT, td) - m.at(SLOPE, td) - m.at(WATER, td);
        return Math.min(0, lift) * m.at(SHOWN, td);
    }

    /** The same place, or a little higher when the ground is in the way. */
    public static Vec3d lower(Vec3d camera, double by) {
        var h = mc.world.raycast(new RaycastContext(camera, camera.add(0, by - 0.2, 0), RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, mc.player));
        return h.getType() == HitResult.Type.MISS ? camera.add(0, by, 0) : camera.add(0, Math.min(0, h.getPos().y + 0.2 - camera.y), 0);
    }

    private int paint(double a) { return VisualUtil.color(useTheme.isOn(), color, 0, (float) a); }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        render(c, true);
    }

    /** seen is false when only what was left behind can be in the picture. */
    void render(Render3D.Ctx c, boolean seen) {
        var p = me();
        if (p == null || last == null) return;
        boolean fp = !foreign() && VisualUtil.firstPerson();
        float td = c.tickDelta;
        black(c);
        dirt.render(c);
        light(c);
        if (garage != null) {
            garage.draw(c, td, paint(1) | 0xFF000000);
            if (!garage.here) idle(c, garage.pos(td), garage.yaw(td), td, garage.travelled(td), garage.brake(td), garage.house && !garage.rolls() ? 0 : 1);
        }
        if (parked != null && edit()) {
            double k = Math.min(17, parkAge + td - 1) / 17.0, e = Fx.out(Math.max(0, k));
            idle(c, parkFrom.add(parkWay.multiply(Math.min(1, e))), parkYaw - Math.toDegrees(parkTurn * 2.5 * e), td, -3 * e, 1 - k * 0.6, 1);
            if (parkAge == 17) parkYaw -= Math.toDegrees(0);
        }
        if (dropped != null && seen) dropping(c, td);
        jump(c);
        double shown = at(SHOWN, td);
        if (seen && shown > 0.01 && (!fp || fpShown.isOn()) && !edit()) {
            place(td, fp);
            Vec3d feet = Render3D.lerpPos(p, td);
            feet = (board == null ? feet : board.vehicle(feet, td)).add(0, at(LIFT, td), 0);
            double yaw = Math.toRadians(180 - MathHelper.lerpAngleDegrees(td, (float) old[YAW], (float) now[YAW])), size = Math.max(0.01, now[SHOWN] >= old[SHOWN] ? Fx.pop(shown) : smooth(shown));
            Matrix4f base = new Matrix4f().translation((float) (feet.x - c.camera.x), (float) (feet.y - c.camera.y), (float) (feet.z - c.camera.z)).rotateY((float) yaw).scale((float) size);
            state.light = Fx.light(feet.add(0, 0.6, 0));
            state.accent = paint(1) | 0xFF000000;
            dress(td);
            Vehicles.draw(kind, c, base, state);
            MoreVehicles.glass(kind, c, base, state);
            underneath(c, base, size);
            if (kind == PACK) thrust(c, new Matrix4f(base).mul(state.all).mul(state.deck));
            if (kind == HOVER && p.isTouchingWater()) ripples(c, feet);
            if (lights.isOn()) shine(c, new Matrix4f(base).mul(state.all), feet, fp, size);
            if ((kind == CAR || kind == COUPE) && (trick >= 0 || Math.abs(at(DRIFT, td)) > 0.3 && age % 7 < 2)) flames(c, new Matrix4f(base).mul(state.all));
        }
        smoke(c, td);
        sparks.render(c, 7, 0.4, (phase, a) -> ColorUtil.withAlpha(phase < 0.4f ? 0xFFFFE9B0 : 0xFFFF9A3C, Math.round(255 * a)));
    }

    private void dress(double td) {
        state.lights = lights.isOn();
        state.time = (age + td) / 20;
        state.paint = Math.max(0, java.util.Arrays.asList(HatModel.Painted.PAINTS).indexOf(paint.get()));
        state.rims = switch (rims.get()) { case "Silver" -> 0xFFD5DAE3; case "Gold" -> 0xFFE2AE46; case "Black" -> 0xFF2E3138; case "White" -> 0xFFF6F7FA; default -> 0; };
        HatModel.second = secondColor.get(0) | 0xFF000000;
    }

    /** The vehicle without a rider: on the way out of the garage, or parked beside a live edit. */
    private void idle(Render3D.Ctx c, Vec3d at, double yaw, double td, double travelled, double brake, double on) { idle(c, at, yaw, td, travelled, brake, on, 0, 1); }

    private void idle(Render3D.Ctx c, Vec3d at, double yaw, double td, double travelled, double brake, double on, double falls, double size) {
        if (size <= 0.01) return;
        Vehicles.State s = state;
        s.all.identity(); s.deck.identity();
        s.front = -travelled / RADIUS_FRONT[kind]; s.rear = -travelled / RADIUS_REAR[kind];
        s.steer = s.spin = s.squash = s.dive = s.door = 0;
        if (garage != null) s.dive = garage.dive(td);
        s.brake = brake;
        double shake = kind == BIKE || slides(kind) || kind == QUAD ? 0.0014 * Math.sin((age + td) * 4.7) : 0;
        if (stands(kind)) s.all.rotateZ((float) (falls != 0 ? falls : 0.10 * (garage == null ? 1 : garage.rest(td)))); // on its stand
        Matrix4f base = new Matrix4f().translation((float) (at.x - c.camera.x), (float) (at.y - c.camera.y + shake), (float) (at.z - c.camera.z)).rotateY((float) Math.toRadians(180 - yaw)).scale((float) size);
        s.light = Fx.light(at.add(0, 0.6, 0));
        if (garage != null && garage.house) s.light = Math.max(s.light & 0xFFFF, 11 << 4) | s.light & 0xFFFF0000;
        s.accent = paint(1) | 0xFF000000;
        dress(td);
        s.lights &= on > 0;
        Vehicles.draw(kind, c, base, s);
        MoreVehicles.glass(kind, c, base, s);
        if (s.lights) { underneath(c, base, size); shine(c, new Matrix4f(base).mul(s.all), at, false, size); }
    }

    private static boolean stands(int k) { return k == BIKE || k == SCOOTER || k == BMX || k == UNI; }

    /** Light lying on the ground under the vehicle. */
    private void underneath(Render3D.Ctx c, Matrix4f base, double size) {
        if (under.is("Off") || !lights.isOn() || kind == SCOOTER || kind == SNOW || kind == JET || flies(kind)) return;
        double dark = 1 - 0.55 * c.daylight, long1 = BOX[kind][1], wide = BOX[kind][0] + 0.22;
        int n = long1 > 1.3 ? 3 : long1 > 0.7 ? 2 : 1;
        for (int i = 0; i < n; i++) {
            double z = n == 1 ? 0 : (i / (n - 1.0) * 2 - 1) * Math.max(0, long1 - wide * 0.8);
            Vec3d at = out(c, base, new Vector3f(0, 0, (float) z));
            int col = under.is("White") ? 0xFFFFFFFF : under.is("Rainbow") ? 0xFF000000 | java.awt.Color.HSBtoRGB((float) ((state.time * 0.15 + i * 0.12) % 1), 0.8f, 1) : paint(1);
            Render3D.band(c, at.x, at.y + 0.02, at.z, 0, wide * 1.25 * size, (float) (0.50 * dark), 0, 20, a -> col);
        }
    }

    private void thrust(Render3D.Ctx c, Matrix4f m) {
        for (Vector3f f : MoreVehicles.FLAMES) for (int i = 0; i < 7; i++) {
            double k = i / 7.0, beat = 0.02 * Math.sin(state.time * 40 + i * 1.7 + f.x * 9);
            Vec3d at = out(c, m, new Vector3f(f.x + (float) beat, f.y - 0.10f * i, f.z));
            Render3D.glowDot(c, at.x, at.y, at.z, 0.15 * (1 - 0.55 * k), ColorUtil.withAlpha(i == 0 ? 0xFFE8F6FF : i < 3 ? 0xFFFFD680 : 0xFFFF7A2A, (int) (235 * (1 - 0.8 * k))));
        }
    }

    private void ripples(Render3D.Ctx c, Vec3d feet) {
        double top = surface(me());
        if (Double.isNaN(top)) return;
        for (int i = 0; i < 3; i++) { double k = (state.time * 0.7 + i / 3.0) % 1; int col = ColorUtil.withAlpha(0xFFDDF4FF, (int) (120 * (1 - k))); Render3D.glowRing(c, feet.x, top + 0.02, feet.z, 0.3 + 1.3 * k, 0.012, 0.07, 36, a -> col); }
    }

    /** The line of light behind a light bike or a hoverboard. */
    private void light(Render3D.Ctx c) {
        if (ribbon.size() < 2) return;
        long t = System.nanoTime();
        Glow b = null;
        boolean bike = kind == NEON;
        for (Glow g : ribbon) {
            if (b != null) {
                double k0 = 1 - (t - b.time) / 1.6e9, k1 = 1 - (t - g.time) / 1.6e9;
                if (k1 > 0 && b.at.squaredDistanceTo(g.at) < 4) {
                    k0 = Math.max(0, k0);
                    int lo0 = paint(0.65 * k0), lo1 = paint(0.65 * k1), hi0 = paint(0.10 * k0), hi1 = paint(0.10 * k1);
                    if (bike) {
                        Render3D.wallQuad(c, b.at.x, b.at.y + 0.10, b.at.y + 0.62, b.at.z, g.at.x, g.at.y + 0.10, g.at.y + 0.62, g.at.z, lo0, hi0, lo1, hi1);
                        int e0 = paint(k0), e1 = paint(k1);
                        Render3D.wallQuad(c, b.at.x, b.at.y + 0.60, b.at.y + 0.64, b.at.z, g.at.x, g.at.y + 0.60, g.at.y + 0.64, g.at.z, e0, e0, e1, e1);
                    } else for (int q = -1; q <= 1; q += 2) {
                        Vec3d x = b.at.add(b.side.multiply(0.13 * q)), y = g.at.add(g.side.multiply(0.13 * q));
                        Render3D.wallQuad(c, x.x, x.y + 0.22, x.y + 0.28, x.z, y.x, y.y + 0.22, y.y + 0.28, y.z, lo0, lo0, lo1, lo1);
                    }
                }
            }
            b = g;
        }
    }

    /** Light and dust where the rider lands after jumping off. */
    private void jump(Render3D.Ctx c) {
        double t = (System.nanoTime() - leapAt) / 1.45e9;
        if (t < 0.6 || t > 1.4 || !edit()) return;
        if (!leapt) { leapt = true; dust(mc.player.getEntityPos(), 12); }
        int col = paint(1);
        Fx.shockwave(c, mc.player.getEntityPos(), 2.6, (t - 0.6) / 0.5, 0.35, i -> col);
    }

    private static Vec3d out(Render3D.Ctx c, Matrix4f m, Vector3f p) { Vector3f q = m.transformPosition(new Vector3f(p)); return new Vec3d(q.x + c.camera.x, q.y + c.camera.y, q.z + c.camera.z); }

    /** Lamps, their light on the road and the red one behind. */
    private void shine(Render3D.Ctx c, Matrix4f m, Vec3d feet, boolean fp, double size) {
        double dark = 1 - 0.65 * c.daylight, road = Math.pow(1 - c.daylight, 1.5) + 0.06;
        Vector3f[] lamps = Vehicles.lamps(kind, state);
        for (Vector3f l : lamps) {
            Vec3d at = out(c, m, l);
            Render3D.glowDot(c, at.x, at.y, at.z, 0.20 * size, ColorUtil.withAlpha(0xFFFFF3D0, (int) (210 * dark)));
            // a beam that lies down on the ground before the vehicle
            Vector3f way = m.transformDirection(new Vector3f(0, 0, -1)).normalize();
            if (way.y > 0.35 || fp) continue;
            double flat = Math.hypot(way.x, way.z), wx = way.x / flat, wz = way.z / flat, near = 0.5, far = 5.2;
            Vec3d a = new Vec3d(at.x + wx * near, feet.y + 0.03, at.z + wz * near), b = new Vec3d(at.x + wx * far, feet.y + 0.03, at.z + wz * far);
            int bright = ColorUtil.withAlpha(0xFFFFF0C8, (int) (120 * road * (1 - Math.max(0, way.y) / 0.35))), none = 0x00FFF0C8;
            // bright in the middle, nothing at the edges
            for (int q = -1; q <= 1; q += 2) {
                Vec3d a1 = a.add(-wz * 0.22 * q, 0, wx * 0.22 * q), b1 = b.add(-wz * 1.5 * q, 0, wx * 1.5 * q);
                Render3D.quad(c, Render3D.GLOW, a, a1, b1, b, bright, none, none, none);
            }
        }
        double brake = 0.35 + 0.65 * state.brake;
        for (Vector3f l : Vehicles.tails(kind, state)) { Vec3d at = out(c, m, l); Render3D.glowDot(c, at.x, at.y, at.z, (0.12 + 0.12 * state.brake) * size, ColorUtil.withAlpha(0xFFFF2A2A, (int) (190 * brake * dark))); }
        if (kind == SCOOTER) for (int q = -1; q <= 1; q += 2) { // light under the deck
            Vec3d a = out(c, m, state.deck.transformPosition(new Vector3f(0.26f * q, 0.13f, -0.26f))), b = out(c, m, state.deck.transformPosition(new Vector3f(0.26f * q, 0.13f, 0.26f)));
            Vec3d mid = a.lerp(b, 0.5);
            Render3D.glowDot(c, mid.x, mid.y - 0.05, mid.z, 0.34 * size, paint(0.35 * dark));
        }
    }

    private void flames(Render3D.Ctx c, Matrix4f m) {
        for (int q = -1; q <= 1; q += 2) for (int i = 0; i < 4; i++) {
            double k = i / 4.0;
            Vec3d at = out(c, m, new Vector3f(0.125f * q, 0.29f, (float) (1.62 + 0.13 * i + 0.03 * Math.sin(age * 2.1 + i))));
            Render3D.glowDot(c, at.x, at.y, at.z, 0.12 * (1 - 0.6 * k), ColorUtil.withAlpha(i == 0 ? 0xFFBFE3FF : i == 1 ? 0xFFFFD070 : 0xFFFF7A2A, (int) (230 * (1 - 0.7 * k))));
        }
    }

    private void smoke(Render3D.Ctx c, float td) {
        for (Puff f : puffs) {
            double t = (f.age + td) / f.life, a = Math.min(1, t * 9) * (1 - t) * (1 - t);
            if (t >= 1 || a < 0.02) continue;
            Vec3d at = f.was.lerp(f.at, td);
            double grow = f.size * (0.6 + 1.7 * Fx.out(t));
            Fx.model(c, Voxels.WHITE, at, new Quaternionf().rotationYXZ((float) (f.rot + f.spin * td), (float) (f.rot * 0.7), 0), grow, Fx.light(at.add(0, 0.2, 0)), 0xFF000000 | f.grey * 0x010101, (int) (150 * a));
        }
    }

    private void black(Render3D.Ctx c) {
        if (marks.isEmpty()) return;
        VertexConsumer vc = c.buffer(tread());
        long t = System.nanoTime();
        var m = c.matrices.peek();
        for (Mark k : marks) {
            double old = (t - k.from) / (double) k.life;
            if (old >= 1 || k.a.squaredDistanceTo(c.camera) > 2500) continue;
            int col = ColorUtil.withAlpha(k.color, (int) ((k.color >>> 24) * (1 - Fx.part(old, 0.5, 1))));
            float u0 = (k.tread * 16 + 0.2f) / 80f, u1 = (k.tread * 16 + 15.8f) / 80f;
            corner(vc, m, c, k.a, col, u0, k.v0, k.light); corner(vc, m, c, k.b, col, u1, k.v0, k.light); corner(vc, m, c, k.c, col, u1, k.v1, k.light); corner(vc, m, c, k.d, col, u0, k.v1, k.light);
        }
    }
    private static void corner(VertexConsumer vc, net.minecraft.client.util.math.MatrixStack.Entry m, Render3D.Ctx c, Vec3d v, int col, float u, float w, int light) {
        pl.krs.visuals.render.Vtx.put(vc, m, (float) (v.x - c.camera.x), (float) (v.y - c.camera.y), (float) (v.z - c.camera.z), col, u, w, OverlayTexture.DEFAULT_UV, light, 0, 1, 0);
    }
    private static net.minecraft.client.render.RenderLayer tread;
    private static net.minecraft.client.render.RenderLayer tread() { return tread == null ? tread = net.minecraft.client.render.RenderLayers.entityTranslucent(net.minecraft.util.Identifier.of("krsvisuals", "textures/tread.png")) : tread; }
}
