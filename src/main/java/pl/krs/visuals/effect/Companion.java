package pl.krs.visuals.effect;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.GlowParticles;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** A small pet flying beside the player. It follows with a spring, looks around and does tricks. The kinds are in {@link Pets}. */
public class Companion extends Module {
    private static final double PX = 0.026; // blocks per model pixel at size 1
    private static final double VIEW = 3.1; // blocks from the eyes in first person

    private final ModeSetting pet = add(new ModeSetting("Pet", "Ghost", Pets.NAMES));
    private final NumberSetting size = add(new NumberSetting("Size", 1, 0.5, 2, 0.05));
    private final ModeSetting side = add(new ModeSetting("Pet side", "Right", "Right", "Left"));
    private final ModeSetting tricks = add(new ModeSetting("Tricks", "Often", "Often", "Rarely", "Never"));
    private final BoolSetting glowDust = add(new BoolSetting("Glow dust", true));
    private final BoolSetting fpShown = add(new BoolSetting("First person", true));
    private final ModeSetting appear = add(new ModeSetting("In view", "When called", "When called", "When you stand", "Always").when(fpShown::isOn));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6, true));

    private Vec3d pos, vel = Vec3d.ZERO, prevFeet, lastTarget, targetVel = Vec3d.ZERO;
    private long lastNanos;
    private Object seenWorld;
    private boolean yawInit, camInit;
    private double viewYaw, viewFar = VIEW, near = 1, followYaw, petYaw, camYawSm, idleTime, orbitPhase, playerSpeed, headYawRel, headPitchRel, dustAcc;
    private final GlowParticles dust = new GlowParticles();
    private static boolean called;
    private double shown;

    /** For the showcase: this trick again and again, or "sleep". */
    public static String demo;
    private static final List<String> STANDING = List.of("look", "tilt", "hop", "wiggle", "spin", "flip", "shake", "wave", "own", "own", "own"), FLYING = List.of("flip", "roll", "spin", "hop");
    private static final Set<String> HANDS = Set.of("Ghost", "Cat", "Penguin", "Panda", "Robot");
    private final Pets.Pose pose = new Pets.Pose();
    private String act = "", lastAct = "", lastPet = "";
    private double actAt, actTime = 1, nextAct = 1.5, beat, run, lag, lift, sleep, yawWas;
    private boolean groundWas = true, hurtWas, arrived;

    @Override public void leaveWorld() { super.leaveWorld(); onDisable(); }

    public Companion() { super("Companion", "A small pet flying beside you.", Category.PLAYER); }

    public static List<String> names() { return List.of(Pets.NAMES); }

    /** The key: the pet flies into the view, or goes away. */
    public static void call() { called = !called; }

    @Override protected void onDisable() {
        shown = 0;
        pos = lastTarget = null; vel = targetVel = Vec3d.ZERO; prevFeet = null; seenWorld = null; lastNanos = 0; yawInit = camInit = false;
        idleTime = orbitPhase = headYawRel = headPitchRel = dustAcc = playerSpeed = 0; dust.clear();
        act = ""; nextAct = 1.5; run = lag = lift = sleep = 0; arrived = false;
    }

    @Override public void onWorldRender(Render3D.Ctx c) {
        if (mc == null || mc.player == null || mc.world == null) return;
        PlayerEntity p = me();
        if (p.isRemoved() || p.isInvisible() || p.isSpectator()) { lastNanos = 0; return; }
        boolean fp = !foreign() && VisualUtil.firstPerson();
        if (fp && !fpShown.isOn()) { lastNanos = 0; prevFeet = null; yawInit = camInit = false; return; }
        long nowNanos = System.nanoTime();
        double dt = lastNanos == 0 ? 0 : clamp((nowNanos - lastNanos) / 1e9, 0, 0.05);
        lastNanos = nowNanos;
        double t = nowNanos / 1e9 % 3600;
        Vec3d feet = Render3D.lerpPos(p, c.tickDelta).add(Ride.aside(p, c.tickDelta));
        if (prevFeet != null && dt > 0.001) playerSpeed += (feet.distanceTo(prevFeet) / dt - playerSpeed) * (1 - Math.exp(-dt * 3));
        prevFeet = feet;
        if (playerSpeed < 0.3) idleTime += dt; else idleTime = 0;
        // where the player looks, not where the body points: the pet must never get between the face and what it looks at
        double bodyYawL = MathHelper.lerpAngleDegrees(c.tickDelta, p.lastHeadYaw, p.headYaw);
        if (!yawInit) { followYaw = petYaw = bodyYawL; yawInit = true; }
        else followYaw += wrap(bodyYawL - followYaw) * (1 - Math.exp(-dt * 7));
        followYaw = bodyYawL + clamp(wrap(followYaw - bodyYawL), -45, 45);
        boolean want = !fp || appear.is("Always") || (appear.is("When called") ? called : idleTime > 1.5);
        shown = fp ? clamp(shown + (want ? dt * 1.6 : -dt * 2.2), 0, 1) : 1;
        if (shown <= 0) { pos = null; act = ""; arrived = false; dust.clear(); return; }
        if (fp) {
            double cy = camYaw();
            if (!camInit) { camYawSm = cy; viewYaw = 1e9; camInit = true; } else camYawSm += wrap(cy - camYawSm) * (1 - Math.exp(-dt * 14));
        } else camInit = false;
        boolean worldChanged = seenWorld != mc.world;
        seenWorld = mc.world;
        near = 1;
        Vec3d target = fp ? inView(c.camera, c.tickDelta, dt) : outOfBlocks(targetPos(feet, t, dt), feet.add(0, 1.5, 0));
        if (fp) {
            pos = target;
            vel = vel.lerp(p.getVelocity().multiply(20, 0, 20), 1 - Math.exp(-dt * 6));
            targetVel = Vec3d.ZERO;
            if (worldChanged) petYaw = camYawSm + 180;
        }
        else if (pos == null || worldChanged) { pos = target; vel = Vec3d.ZERO; petYaw = followYaw; }
        else if (pos.distanceTo(target) > 12) { pos = target; vel = Vec3d.ZERO; dust.burst(target, 14, 1.1, 0.45f, 0.07f); }
        else spring(target, dt);
        lastTarget = target;
        double desired;
        if (fp) desired = camYawSm + 180;
        else if (idleTime > 4) desired = yawFromDir(feet.x - pos.x, feet.z - pos.z);
        else if (vel.horizontalLength() > 0.6) desired = yawFromDir(vel.x, vel.z);
        else desired = followYaw;
        if (dt > 0) petYaw += wrap(desired - petYaw) * (1 - Math.exp(-dt * 5));
        updateHead(p, c, feet, fp, t, dt);
        double sizeSet = size.get();
        double scale = PX * sizeSet * near * (foreign() ? 1 : 1 + Bridges.MUSIC.pet());
        // wing beats and gaits add up, so a change of speed never makes them jump
        double flown = vel.length();
        run += (Pets.soft((vel.horizontalLength() - 1) / 4) - run) * (1 - Math.exp(-dt * 5));
        lift += (clamp(vel.y / 4, -1, 1) - lift) * (1 - Math.exp(-dt * 7));
        if (dt > 0.001) lag += (clamp(wrap(petYaw - yawWas) / dt / 320, -1, 1) - lag) * (1 - Math.exp(-dt * 7));
        yawWas = petYaw;
        beat += dt * (1.15 + 0.32 * Math.min(6, flown)) * (1 - 0.5 * sleep);
        boolean asleep = idleTime > 45 || !foreign() && "sleep".equals(demo);
        if (sleep > 0.7 && !asleep) start("shake", 0.8);
        sleep += clamp((asleep ? 1 : 0) - sleep, -dt * 2.5, dt * 0.6);
        tricks(p, dt);
        Vec3d at = pos.add(0, (Math.sin(t * 2.9) * 0.035 * (1 - 0.6 * sleep) - 0.16 * Pets.soft(sleep)) * sizeSet * near, 0);
        double pitchDeg = clamp(vel.dotProduct(dirFromYaw(petYaw)) * 4, -8, 20);
        double rollDeg = clamp(-vel.dotProduct(rightFromYaw(petYaw)) * 5, -24, 24);
        if (glowDust.isOn()) {
            dustAcc += dt * 4;
            while (dustAcc >= 1) {
                dustAcc -= 1;
                var r = ThreadLocalRandom.current();
                dust.spawn(at.add((r.nextDouble() - .5) * .3 * sizeSet, (r.nextDouble() - .5) * .3 * sizeSet, (r.nextDouble() - .5) * .3 * sizeSet),
                        new Vec3d((r.nextDouble() - .5) * .2, .25 + r.nextDouble() * .2, (r.nextDouble() - .5) * .2), 1.1f, 0.055f * (float) (sizeSet * near), r.nextFloat());
            }
        }
        dust.render(c, -0.12, 0.55, (phase, a) -> VisualUtil.color(useTheme.isOn(), color, phase, a * 0.75f));
        Matrix4f m = new Matrix4f().translate((float) (at.x - c.camera.x), (float) (at.y - c.camera.y), (float) (at.z - c.camera.z)).rotate(Fx.facing((float) petYaw))
                .rotateX((float) Math.toRadians(-pitchDeg)).rotateZ((float) Math.toRadians(rollDeg)).scale((float) scale);
        pose.c = c;
        pose.t = t;
        pose.beat = beat;
        pose.run = run;
        pose.lag = lag;
        pose.lift = lift;
        pose.sleep = Pets.soft(sleep);
        pose.pixel = scale;
        pose.headYaw = -Math.toRadians(headYawRel) * (1 - pose.sleep);
        pose.headPitch = -Math.toRadians(headPitchRel) * (1 - pose.sleep) - 0.3 * pose.sleep;
        pose.headRoll = 0;
        pose.trick = act.equals("own") ? actAt : -1;
        pose.wave = 0;
        pose.eyes = sleep > 0.4 || blink(t) ? 1 : 0;
        pose.light = minLight(at);
        pose.accent = VisualUtil.color(useTheme.isOn(), color, 0f, 1f);
        pose.tint = (phase, alpha) -> VisualUtil.color(useTheme.isOn(), color, (float) (phase - Math.floor(phase)), (float) alpha);
        Pets.draw(pet.get(), pose, move(m));
    }

    // ------------------------------------------------------------------ tricks

    private void start(String what, double seconds) { act = lastAct = what; actAt = 0; actTime = seconds; }

    /** Something new every few seconds, never the same twice; it also answers what the player does. */
    private void tricks(PlayerEntity p, double dt) {
        if (!pet.get().equals(lastPet)) { lastPet = pet.get(); act = ""; nextAct = 0.9; }
        boolean jumped = groundWas && !p.isOnGround() && p.getVelocity().y > 0.2, hurt = p.hurtTime > 0;
        groundWas = p.isOnGround();
        boolean struck = hurt && !hurtWas;
        hurtWas = hurt;
        if (!act.isEmpty()) {
            actAt += dt / actTime;
            if (actAt >= 1) { act = ""; nextAct = tricks.is("Rarely") ? 8 + 8 * Math.random() : 2.2 + 3 * Math.random(); }
            return;
        }
        if (sleep > 0.05) return;
        if (struck) { start("shake", 0.7); return; }
        if (demo != null && !foreign()) { if ((nextAct -= dt * 4) <= 0) start(demo, time(demo)); return; }
        if (tricks.is("Never")) return;
        if (!arrived && shown >= 1) { arrived = true; if (!foreign() && VisualUtil.firstPerson()) { start(HANDS.contains(pet.get()) ? "wave" : "wiggle", 1.8); return; } }
        if (jumped && run < 0.6) { start("hop", 0.7); return; }
        if ((nextAct -= dt) > 0) return;
        List<String> from = run > 0.4 ? FLYING : STANDING;
        String next = lastAct;
        for (int i = 0; i < 12 && next.equals(lastAct); i++) {
            next = from.get(ThreadLocalRandom.current().nextInt(from.size()));
            if (next.equals("wave") && !HANDS.contains(pet.get())) next = "wiggle";
        }
        start(next, time(next));
    }

    private double time(String what) {
        return switch (what) { case "own" -> Pets.trickTime(pet.get()); case "look" -> 2.6; case "tilt", "wave" -> 1.9; case "wiggle" -> 1.5; case "hop" -> 1.1; case "shake" -> 0.8; default -> 1.0; };
    }

    /** The tricks every pet knows. Each begins and ends in the plain pose. */
    private Matrix4f move(Matrix4f m) {
        if (act.isEmpty() || act.equals("own")) return m;
        double k = actAt, s = Pets.soft(k), bell = Math.sin(Math.PI * k), hold = Pets.soft(k / 0.2) * Pets.soft((1 - k) / 0.2);
        switch (act) {
            case "flip" -> { m.translate(0, (float) (7 * bell), 0).rotateX((float) (-Math.PI * 2 * s)); pose.eyes = 2; }
            case "roll" -> m.rotateZ((float) (Math.PI * 2 * s * (side.is("Right") ? -1 : 1)));
            case "spin" -> { m.translate(0, (float) (4 * bell), 0).rotateY((float) (Math.PI * 2 * s)); pose.eyes = 2; }
            case "hop" -> {
                double up = Math.abs(Math.sin(Math.PI * 2 * k)), flat = 0.14 * bell * Math.cos(Math.PI * 4 * k);
                m.translate(0, (float) (5 * up * (1 - 0.35 * k)), 0).scale((float) (1 + flat * 0.5), (float) (1 - flat), (float) (1 + flat * 0.5));
                pose.eyes = 2;
            }
            case "shake" -> { m.rotateY((float) (0.4 * Math.sin(k * 34) * bell)); pose.headRoll = 0.25 * Math.sin(k * 34 + 1) * bell; pose.eyes = 1; }
            case "wiggle" -> { m.rotateZ((float) (0.22 * Math.sin(Math.PI * 6 * k) * hold)).translate((float) (1.5 * Math.sin(Math.PI * 6 * k) * hold), 0, 0); pose.eyes = 2; }
            case "look" -> { pose.headYaw = pose.headYaw * (1 - hold) + 0.8 * Math.sin(Math.PI * 2 * k) * hold; pose.headPitch += 0.22 * Math.sin(Math.PI * 4 * k) * hold; }
            case "tilt" -> pose.headRoll = 0.42 * hold * (side.is("Right") ? 1 : -1);
            case "wave" -> { pose.wave = hold; pose.headRoll = -0.15 * hold; pose.eyes = 2; }
            default -> {}
        }
        return m;
    }

    /**
     * First person: at the edge of the picture, whatever its shape and field of view. Turning may carry the pet out of the view, never towards the crosshair.
     * By a wall it comes closer and gets smaller, so it looks the same.
     */
    private Vec3d inView(Vec3d eye, float tickDelta, double dt) {
        double sign = side.is("Right") ? 1 : -1, cam = camYaw(), half = 0.24 * size.get() / VIEW;
        // a sprint widens the view; a zoom narrows it and leaves the pet outside
        double fov = Math.max(mc.options.getFov().getValue(), ((pl.krs.visuals.mixin.GameRendererAccessor) mc.gameRenderer).krs$fov(mc.gameRenderer.getCamera(), tickDelta, true));
        double wide = Math.tan(Math.toRadians(Math.min(130, fov) / 2)) * mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getFramebufferHeight());
        double edge = Math.max(25, Math.toDegrees(Math.atan(wide) - Math.atan(half)));
        // comes from outside the picture and leaves the same way
        double gone = 1 - shown * shown * (3 - 2 * shown);
        edge += gone * 45;
        if (viewYaw > 1e8) { viewYaw = cam + sign * edge; viewFar = VIEW; }
        viewYaw += wrap(cam + sign * edge - viewYaw) * (1 - Math.exp(-dt * 9));
        viewYaw = cam + sign * clamp(wrap(viewYaw - cam) * sign, edge - 2, Math.max(edge, 60) + 40);
        Vec3d way = dirFromYaw(viewYaw);
        var hit = mc.world.raycast(new RaycastContext(eye, eye.add(way.multiply(VIEW + 0.4)), RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, mc.player));
        double free = hit.getType() == HitResult.Type.MISS ? VIEW : Math.min(VIEW, hit.getPos().distanceTo(eye) * 0.86);
        viewFar = Math.max(0.2, free < viewFar ? free : viewFar + (free - viewFar) * (1 - Math.exp(-dt * 4)));
        near = viewFar / VIEW;
        return eye.add(way.multiply(viewFar)).add(0, 0.05 * near + 0.5 * gone, 0);
    }

    /** Seen from outside: beside the shoulder. A bored pet wanders and makes loops, but only on its own side: not before the face, nor between the player and the camera. */
    private Vec3d targetPos(Vec3d feet, double t, double dt) {
        double sideSign = side.is("Right") ? 1 : -1, sizeSet = size.get();
        Vec3d target = feet.add(rightFromYaw(followYaw).multiply(sideSign * (0.85 + 0.35 * Math.max(0, sizeSet - 1)))).add(dirFromYaw(followYaw).multiply(-0.35))
                .add(0, 1.55 + Math.sin(t * 2.3) * 0.045 * sizeSet, 0);
        Ride.Around ride = Ride.around(me(), 1);
        if (ride != null) {
            // beside the vehicle and behind its rider, further off in a trick, low and flat at speed
            double k = ride.how(), f = Math.min(1, ride.fast());
            Vec3d out = feet.add(rightFromYaw(followYaw).multiply(sideSign * (ride.wide() + 0.55 + 0.35 * Math.max(0, sizeSet - 1) + 0.7 * ride.trick())))
                    .add(dirFromYaw(followYaw).multiply(-0.35 - 0.75 * f - 0.3 * ride.trick())).add(0, ride.lift() + Math.max(1.15, ride.tall() * 0.80) - 0.15 * f + 0.4 * ride.trick() + Math.sin(t * 2.3) * 0.045, 0);
            return target.lerp(out, k);
        }
        if (idleTime > 3.2) {
            orbitPhase += dt * 0.45 * (1 - sleep);
            Vec3d orbit = feet.add(dirFromYaw(followYaw + sideSign * (100 + 26 * Math.sin(orbitPhase * 1.7))).multiply(1.15 + 0.35 * Math.max(0, sizeSet - 1))).add(0, 1.5 + Math.sin(t * 1.3) * 0.15, 0);
            double loopT = t % 11;
            if (idleTime > 4 && loopT < 1.4 && act.isEmpty() && sleep <= 0) {
                double a = loopT / 1.4 * Math.PI * 2;
                orbit = orbit.add(rightFromYaw(followYaw).multiply(sideSign * (1 - Math.cos(a)) * 0.3)).add(0, Math.sin(a) * 0.35, 0);
            }
            double b = clamp((idleTime - 4) / 1.5, 0, 1);
            target = target.lerp(orbit, b * b * (3 - 2 * b));
        }
        return target;
    }
    /** Critically damped spring; stiffer when far behind so it never trails more than a few blocks. */
    private void spring(Vec3d target, double dt) {
        if (dt <= 0) return;
        double dist = pos.distanceTo(target), k = dist > 2.5 ? Math.min(240, 24 + (dist - 2.5) * 36) : 32, damp = 2 * Math.sqrt(k);
        // most of the target's own speed is taken over, so it lags only a little in a run
        if (lastTarget != null && dt > 0.0005) targetVel = targetVel.lerp(target.subtract(lastTarget).multiply(1 / dt), 1 - Math.exp(-dt * 14));
        int steps = Math.max(1, (int) Math.ceil(dt / 0.008));
        double h = dt / steps;
        for (int i = 0; i < steps; i++) {
            vel = vel.add(target.subtract(pos).multiply(k).subtract(vel.subtract(targetVel.multiply(0.9)).multiply(damp)).multiply(h));
            double sp = vel.length();
            if (sp > 20) vel = vel.multiply(20 / sp);
            pos = pos.add(vel.multiply(h));
        }
    }
    private Vec3d outOfBlocks(Vec3d target, Vec3d head) {
        for (int i = 0; i < 7 && inside(target); i++) target = target.lerp(head, 0.35);
        return target;
    }
    private boolean inside(Vec3d v) {
        BlockPos bp = BlockPos.ofFloored(v);
        var shape = mc.world.getBlockState(bp).getCollisionShape(mc.world, bp);
        if (shape.isEmpty()) return false;
        Box b = shape.getBoundingBox();
        double lx = v.x - bp.getX(), ly = v.y - bp.getY(), lz = v.z - bp.getZ();
        return lx >= b.minX && lx <= b.maxX && ly >= b.minY && ly <= b.maxY && lz >= b.minZ && lz <= b.maxZ;
    }
    private double camYaw() {
        return mc.gameRenderer != null && mc.gameRenderer.getCamera() != null ? mc.gameRenderer.getCamera().getYaw() : followYaw;
    }
    private void updateHead(PlayerEntity p, Render3D.Ctx c, Vec3d feet, boolean fp, double t, double dt) {
        Vec3d eye = feet.add(0, 1.62, 0), look;
        if (fp || idleTime > 4) {
            look = eye;
            if (!fp) look = look.add(rightFromYaw(followYaw).multiply(Math.sin(t * 0.45) * 2.2));
        } else {
            double hy = Math.toRadians(MathHelper.lerpAngleDegrees(c.tickDelta, p.lastHeadYaw, p.headYaw)), hp = Math.toRadians(p.getLerpedPitch(c.tickDelta));
            look = eye.add(new Vec3d(-Math.sin(hy) * Math.cos(hp), -Math.sin(hp), Math.cos(hy) * Math.cos(hp)).multiply(7));
        }
        Vec3d d = look.subtract(pos);
        double relYaw = clamp(wrap(yawFromDir(d.x, d.z) - petYaw), -58, 58);
        double relPitch = clamp(Math.toDegrees(Math.atan2(-d.y, Math.hypot(d.x, d.z))), -30, 40);
        if (dt > 0) {
            double f = 1 - Math.exp(-dt * 6);
            headYawRel += wrap(relYaw - headYawRel) * f;
            headPitchRel += (relPitch - headPitchRel) * f;
        }
    }
    private static boolean blink(double t) { double b = t % 3.41; return b < 0.12 || b > 1.7 && b < 1.8; }
    private int minLight(Vec3d p) {
        int l = Fx.light(p);
        return ((l >> 4) & 15) < 7 ? (l & ~0xF0) | (7 << 4) : l;
    }
    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
    private static double wrap(double a) { a %= 360; if (a > 180) a -= 360; if (a < -180) a += 360; return a; }
    private static double yawFromDir(double dx, double dz) { return Math.toDegrees(Math.atan2(-dx, dz)); } // forward = (-sin yaw, cos yaw)
    private static Vec3d dirFromYaw(double yawDeg) { double r = Math.toRadians(yawDeg); return new Vec3d(-Math.sin(r), 0, Math.cos(r)); }
    private static Vec3d rightFromYaw(double yawDeg) { double r = Math.toRadians(yawDeg); return new Vec3d(-Math.cos(r), 0, -Math.sin(r)); }
}
