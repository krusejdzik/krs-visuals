package pl.krs.visuals.effect;

import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Water particles and their motion; drawing is deliberately kept elsewhere. */
final class WaterLife {
    static final int DROP = 0, BUBBLE = 2;
    static final int MOST = 900;
    static final int TOUCHES = 64;

    private static final double TAU = Math.PI * 2;
    private static final int STREAMS = 12;

    /** Particle data in flat arrays, no object per particle. */
    int count;
    final float[] size = new float[MOST], age = new float[MOST], life = new float[MOST], seed = new float[MOST];
    final byte[] kind = new byte[MOST];
    final double[] x = new double[MOST], y = new double[MOST], z = new double[MOST];
    final double[] vx = new double[MOST], vy = new double[MOST], vz = new double[MOST];

    /** What has touched the surface since somebody took it: place, radius and depth of the push (up when positive), radius and amount of foam. */
    int touches;
    final double[] touchX = new double[TOUCHES], touchY = new double[TOUCHES], touchZ = new double[TOUCHES];
    final float[] touchWide = new float[TOUCHES], touchPush = new float[TOUCHES], foamWide = new float[TOUCHES], foam = new float[TOUCHES];

    /** Feet of the waterfalls around: place of the still water below and when it was seen. */
    private final Map<Long, Integer> falls = new HashMap<>();
    private final float[] base = new float[MOST];
    private final byte[] probe = new byte[MOST];
    private final double[] level = new double[MOST];
    private final BlockPos.Mutable pos = new BlockPos.Mutable();
    private final Random random = new Random();
    private final Map<Integer, Track> tracks = new HashMap<>();

    private final double[] streamX = new double[STREAMS], streamY = new double[STREAMS], streamZ = new double[STREAMS];
    private final float[] streamWait = new float[STREAMS];
    private final int[] streamLeft = new int[STREAMS];

    private double time;
    private float density = 1;
    private int stamp;

    private static final class Track {
        int seen;
        double x, z, vy, nextBreath;
        double columnX, columnY, columnZ, columnPower;
        float drip, column;
        boolean wet;
    }

    void clear() {
        count = touches = stamp = 0;
        falls.clear();
        time = 0;
        density = 1;
        tracks.clear();
        for (int i = 0; i < STREAMS; i++) streamLeft[i] = 0;
    }

    /** Twenty calls per second: only decides what appears. */
    void tick(ClientWorld w, Vec3d camera, boolean submerged, boolean splashes, boolean bubbles, float amount) {
        density = amount > 0 ? Math.min(1, amount) : 0;
        stamp++;
        for (Entity e : w.getEntities()) {
            if (!watched(e, camera)) continue;
            double top = entitySurface(w, e);
            boolean wet = !Double.isNaN(top) && top > e.getY() + 0.015;
            Vec3d velocity = e.getVelocity();
            Track t = tracks.get(e.getId());
            if (t == null) {
                t = new Track();
                t.seen = stamp;
                t.x = e.getX();
                t.z = e.getZ();
                t.vy = velocity.y;
                t.wet = wet;
                t.nextBreath = 2 + random.nextDouble() * 2;
                tracks.put(e.getId(), t);
                continue;
            }
            t.seen = stamp;

            if (t.column > 0) {
                t.column -= 0.05f;
                if (t.column <= 0 && splashes) pillar(t);
            }

            double dx = e.getX() - t.x, dz = e.getZ() - t.z;
            double distance = Math.sqrt(dx * dx + dz * dz), speed = distance * 20;
            boolean jumped = distance > 2;
            boolean entered = !t.wet && wet;
            if (entered) {
                double fall = Math.max(0, -Math.min(velocity.y, t.vy) * 20);
                splash(e, t, top, fall, splashes, bubbles);
                t.drip = 0;
            } else if (t.wet && !wet) {
                t.drip = 1.5f;
            }

            if (t.drip > 0) {
                t.drip = Math.max(0, t.drip - 0.05f);
                if (splashes && random.nextFloat() < 0.18f * density) drip(e, velocity);
            }
            if (!entered && (e instanceof LivingEntity || e instanceof AbstractBoatEntity)) {
                surfaceMotion(e, top, jumped ? 0 : distance, jumped ? 0 : speed, dx, dz, splashes);
                if (splashes && !jumped) wade(e, top, speed, velocity.y * 20);
            }

            if (bubbles && e instanceof LivingEntity living) {
                if (living.isSubmergedInWater()) {
                    t.nextBreath -= 0.05;
                    if (t.nextBreath <= 0) {
                        breath(living);
                        t.nextBreath = 2 + random.nextDouble() * 2;
                    }
                } else {
                    t.nextBreath = Math.max(0.4, t.nextBreath);
                }
                if (wet && living.isSwimming() && speed > 3.5 && distance > 0.001 && random.nextFloat() < 0.2f * density) {
                    double back = living.getWidth() * 0.45;
                    bubble(living.getX() - dx / distance * back, living.getY() + living.getHeight() * 0.55,
                            living.getZ() - dz / distance * back, 0.05);
                }
            }

            t.x = e.getX();
            t.z = e.getZ();
            t.vy = velocity.y;
            t.wet = wet;
        }
        tracks.values().removeIf(t -> t.seen != stamp);
        if (splashes) falls(w, camera);

        if (!bubbles || !submerged || density <= 0) {
            for (int i = 0; i < STREAMS; i++) streamLeft[i] = 0;
        } else {
            streams(w, camera);
        }
    }

    private static boolean watched(Entity e, Vec3d camera) {
        return (e instanceof LivingEntity || e instanceof ItemEntity || e instanceof AbstractBoatEntity)
                && e.isAlive() && !e.isInvisible() && !e.isSpectator() && e.squaredDistanceTo(camera) <= 32 * 32;
    }

    private double entitySurface(ClientWorld w, Entity e) {
        double top = surface(w, e.getX(), e.getY() + 0.06, e.getZ(), pos);
        if (Double.isNaN(top)) top = surface(w, e.getX(), e.getY() - 0.12, e.getZ(), pos);
        return top;
    }

    private void splash(Entity e, Track t, double top, double fall, boolean splashes, boolean bubbles) {
        float force = (float) MathHelper.clamp(0.12 + fall / 11 + e.getWidth() * 0.12, 0.12, 1);
        if (splashes) {
            int drops = scaled(Math.round(60 + 170 * force));
            double radius = e.getWidth() * 0.5 + 0.035;
            for (int i = 0; i < drops; i++) {
                double angle = TAU * (i + random.nextDouble() * 0.25) / Math.max(1, drops);
                double out = (0.8 + 2.8 * force) * (0.65 + random.nextDouble() * 0.7);
                double up = Math.min(6.2, 1.1 + fall * 0.22) * (0.65 + random.nextDouble() * 0.55);
                drop(e.getX() + Math.cos(angle) * radius, top + 0.025, e.getZ() + Math.sin(angle) * radius,
                        Math.cos(angle) * out, up, Math.sin(angle) * out);
            }
            // the body pushes the water aside; what comes back up from the middle follows a moment later
            touch(e.getX(), top, e.getZ(), e.getWidth() * 0.55f + 0.06f, -0.05f - 0.10f * force, e.getWidth() * 0.75f + 0.25f + 0.55f * force, 0.60f + 0.40f * force);
            if (force > 0.58) {
                t.column = 0.15f;
                t.columnX = e.getX();
                t.columnY = top;
                t.columnZ = e.getZ();
                t.columnPower = force;
            }
        }
        if (bubbles) {
            int cloud = scaled(10 + Math.round(18 * force));
            for (int i = 0; i < cloud; i++) {
                double angle = random.nextDouble() * TAU, r = Math.sqrt(random.nextDouble()) * radius(e);
                double depth = 0.12 + random.nextDouble() * Math.min(1.1, e.getHeight() + 0.25);
                bubble(e.getX() + Math.cos(angle) * r, top - depth, e.getZ() + Math.sin(angle) * r, 0.08);
            }
        }
    }

    private static double radius(Entity e) { return e.getWidth() * 0.45 + 0.03; }

    private void pillar(Track t) {
        touch(t.columnX, t.columnY, t.columnZ, 0.20f, 0.05f + 0.05f * (float) t.columnPower, 0.40f, 0.70f);
        int drops = scaled(14 + (int) (t.columnPower * 26));
        for (int i = 0; i < drops; i++) {
            double angle = random.nextDouble() * TAU, out = 0.08 + random.nextDouble() * 0.35;
            drop(t.columnX + (random.nextDouble() - 0.5) * 0.12, t.columnY + 0.025,
                    t.columnZ + (random.nextDouble() - 0.5) * 0.12,
                    Math.cos(angle) * out, 2.4 + 3.2 * t.columnPower + random.nextDouble(), Math.sin(angle) * out);
        }
    }

    private void surfaceMotion(Entity e, double top, double distance, double speed, double dx, double dz, boolean splashes) {
        if (Double.isNaN(top) || top < e.getY() - 0.3 || top > e.getY() + e.getHeight() + 0.2) {
            return;
        }
        if (!splashes || speed <= 2.2 || distance <= 0.001) return;
        if (random.nextFloat() < Math.min(0.65, (speed - 2.2) * 0.09) * density) {
            double side = random.nextDouble() - 0.5;
            drop(e.getX() - dx / distance * e.getWidth() * 0.45, top + 0.02,
                    e.getZ() - dz / distance * e.getWidth() * 0.45,
                    -dx / distance * 0.4 + side, 1.1 + random.nextDouble() * 1.4, -dz / distance * 0.4 - side);
        }
    }

    private void drip(Entity e, Vec3d velocity) {
        double px = e.getX() + (random.nextDouble() - 0.5) * e.getWidth() * 0.8;
        double pz = e.getZ() + (random.nextDouble() - 0.5) * e.getWidth() * 0.8;
        drop(px, e.getY() + e.getHeight() * (0.3 + random.nextDouble() * 0.65), pz,
                velocity.x * 20, -0.15, velocity.z * 20);
    }

    private void breath(LivingEntity e) {
        int bubbles = scaled(3 + random.nextInt(4));
        double yaw = Math.toRadians(e.getYaw()), forward = e.getWidth() * 0.38;
        double px = e.getX() - Math.sin(yaw) * forward, pz = e.getZ() + Math.cos(yaw) * forward;
        for (int i = 0; i < bubbles; i++) {
            bubble(px + (random.nextDouble() - 0.5) * 0.08, e.getEyeY() - 0.12 + random.nextDouble() * 0.05,
                    pz + (random.nextDouble() - 0.5) * 0.08, 0.08 + i * 0.015);
        }
    }

    private int scaled(int wanted) {
        double n = wanted * density;
        int whole = (int) n;
        return whole + (random.nextFloat() < n - whole ? 1 : 0);
    }

    private void drop(double x, double y, double z, double vx, double vy, double vz) {
        spawn(DROP, x, y, z, vx, vy, vz, 0.004f + 0.017f * (float) Math.pow(random.nextFloat(), 2.8), 1.9f + random.nextFloat() * 0.8f);
    }

    private void bubble(double x, double y, double z, double up) {
        spawn(BUBBLE, x, y, z, 0, up, 0, 0.010f + 0.045f * (float) Math.pow(random.nextFloat(), 2), 5 + random.nextFloat() * 4);
    }

    /** Small package-private entry point also used by the array tests. */
    void spawn(int type, double px, double py, double pz, double dx, double dy, double dz, float particleSize, float seconds) {
        if (count >= MOST) return;
        int i = count++;
        kind[i] = (byte) type;
        x[i] = px;
        y[i] = py;
        z[i] = pz;
        vx[i] = dx;
        vy[i] = dy;
        vz[i] = dz;
        size[i] = base[i] = particleSize;
        age[i] = 0;
        life[i] = seconds;
        seed[i] = (float) (random.nextDouble() * TAU);
        probe[i] = (byte) (2 + random.nextInt(3));
        level[i] = Double.NaN;
    }

    /** Remembers a touch of the surface for the moving water; when there are too many, the small ones are lost. */
    void touch(double x, double y, double z, float wide, float push, float white, float amount) {
        int i = touches;
        if (i >= TOUCHES) {
            i = 0;
            for (int k = 1; k < TOUCHES; k++) if (weight(k) < weight(i)) i = k;
            if (Math.abs(push) + amount <= weight(i)) return;
        } else touches++;
        touchX[i] = x;
        touchY[i] = y;
        touchZ[i] = z;
        touchWide[i] = wide;
        touchPush[i] = push;
        foamWide[i] = white;
        foam[i] = amount;
    }

    private float weight(int i) { return Math.abs(touchPush[i]) + foam[i]; }

    /** Somebody in the water: a wake behind, and water that goes up and down with the body. */
    private void wade(Entity e, double top, double speed, double rise) {
        if (Double.isNaN(top) || top < e.getY() - 0.1 || top > e.getY() + e.getHeight() + 0.1) return;
        float wide = e.getWidth() * 0.5f + 0.04f, push = -(float) Math.min(0.014, speed * 0.0026) + (float) MathHelper.clamp(rise * 0.0045, -0.03, 0.03);
        float white = speed > 2.8 ? (float) Math.min(0.42, (speed - 2.8) * 0.10) : 0;
        if (Math.abs(rise) > 2) white = Math.max(white, (float) Math.min(0.65, (Math.abs(rise) - 1) * 0.14));
        if (Math.abs(push) > 0.0008f) touch(e.getX(), top, e.getZ(), wide, push, white > 0 ? wide + 0.22f : 0, white);
    }

    /** Where falling water meets still water it foams and never rests. */
    private void falls(ClientWorld w, Vec3d camera) {
        for (int i = 0; i < 24; i++) {
            int px = MathHelper.floor(camera.x) + random.nextInt(31) - 15, pz = MathHelper.floor(camera.z) + random.nextInt(31) - 15, py = MathHelper.floor(camera.y) + 3;
            boolean falling = false;
            for (int down = 0; down < 22; down++) {
                FluidState f = w.getFluidState(pos.set(px, py - down, pz));
                boolean water = f.isIn(FluidTags.WATER);
                if (falling && water && f.isStill()) falls.put(BlockPos.asLong(px, py - down, pz), stamp);
                if (water && f.isStill()) break;
                falling = water && f.contains(Properties.FALLING) && f.get(Properties.FALLING);
            }
        }
        falls.values().removeIf(seen -> stamp - seen > 200);
        int n = 0;
        for (long at : falls.keySet()) {
            double fx = BlockPos.unpackLongX(at) + 0.5, fy = BlockPos.unpackLongY(at) + 0.889, fz = BlockPos.unpackLongZ(at) + 0.5;
            if (++n > 20) break;
            touch(fx + random.nextDouble() - 0.5, fy, fz + random.nextDouble() - 0.5, 0.16f + 0.14f * random.nextFloat(), (random.nextFloat() - 0.6f) * 0.03f, 1.3f, 1);
            if (random.nextFloat() < 0.5f * density) {
                double a = random.nextDouble() * TAU, out = 0.5 + random.nextDouble();
                drop(fx + Math.cos(a) * 0.55, fy + 0.03, fz + Math.sin(a) * 0.55, Math.cos(a) * out, 0.8 + random.nextDouble() * 1.6, Math.sin(a) * out);
            }
        }
    }

    /** Every frame: moves everything, frame-rate independent and without allocations. */
    void step(ClientWorld w, double dt) {
        if (!(dt > 0)) return;
        dt = Math.min(0.1, dt);
        time += dt;
        int i = 0;
        while (i < count) {
            age[i] = (float) (age[i] + dt);
            if (age[i] >= life[i]) {
                remove(i);
                continue;
            }
            boolean keep = switch (kind[i]) {
                case DROP -> moveDrop(w, i, dt);
                case BUBBLE -> moveBubble(w, i, dt);
                default -> false;
            };
            if (!keep) remove(i);
            else i++;
        }
    }

    private boolean moveDrop(ClientWorld w, int i, double dt) {
        double drag = Math.exp(-0.45 * dt), travel = (1 - drag) / 0.45, gravity = 14 / 0.45;
        x[i] += vx[i] * travel;
        y[i] += (vy[i] + gravity) * travel - gravity * dt;
        z[i] += vz[i] * travel;
        vx[i] *= drag;
        vy[i] = (vy[i] + gravity) * drag - gravity;
        vz[i] *= drag;

        double top = surface(w, x[i], y[i], z[i], pos);
        if (!Double.isNaN(top) && y[i] <= top) {
            touch(x[i], top, z[i], 0.07f, -0.0035f - 0.10f * size[i], 0, 0);
            return false;
        }
        pos.set(x[i], y[i], z[i]);
        return w.getBlockState(pos).getCollisionShape(w, pos).isEmpty();
    }

    private boolean moveBubble(ClientWorld w, int i, double dt) {
        float unit = unit(i);
        double target = 0.45 + 0.75 * Math.min(1, base[i] / 0.07f), oldVy = vy[i], drag = Math.exp(-2.8 * dt);
        vy[i] = target + (oldVy - target) * drag;
        vx[i] = Math.sin(time * (2.4 + unit * 1.8) + seed[i]) * 0.08;
        vz[i] = Math.cos(time * (2.1 + unit * 1.5) + seed[i] * 1.7) * 0.06;
        x[i] += vx[i] * dt;
        y[i] += target * dt + (oldVy - target) * (1 - drag) / 2.8;
        z[i] += vz[i] * dt;
        size[i] = Math.min(0.07f, (float) (base[i] * (1 + 0.18 * age[i] / life[i])));

        if (--probe[i] <= 0) {
            probe[i] = 3;
            double top = surface(w, x[i], y[i], z[i], pos);
            if (Double.isNaN(top)) top = surface(w, x[i], y[i] - 0.35, z[i], pos);
            level[i] = top;
            pos.set(x[i], y[i], z[i]);
            if (!w.getBlockState(pos).getCollisionShape(w, pos).isEmpty()) return false;
        }
        if (!Double.isNaN(level[i]) && y[i] + size[i] * 0.5 >= level[i]) {
            touch(x[i], level[i], z[i], 0.07f, 0.004f, 0.05f + size[i], 0.16f);
            return false;
        }
        return true;
    }

    private float unit(int i) { return (float) (seed[i] / TAU); }

    /** Swap-removal keeps all flat arrays packed. */
    void remove(int i) {
        int last = --count;
        if (i == last) return;
        kind[i] = kind[last];
        size[i] = size[last];
        age[i] = age[last];
        life[i] = life[last];
        seed[i] = seed[last];
        base[i] = base[last];
        probe[i] = probe[last];
        level[i] = level[last];
        x[i] = x[last];
        y[i] = y[last];
        z[i] = z[last];
        vx[i] = vx[last];
        vy[i] = vy[last];
        vz[i] = vz[last];
    }

    private void streams(ClientWorld w, Vec3d camera) {
        for (int i = 0; i < STREAMS; i++) {
            if (streamLeft[i] <= 0) continue;
            streamWait[i] -= 0.05f;
            if (streamWait[i] <= 0) {
                bubble(streamX[i], streamY[i], streamZ[i], 0.04);
                streamLeft[i]--;
                streamWait[i] = 0.10f + random.nextFloat() * 0.08f;
            }
        }
        if (random.nextFloat() >= 0.025f) return;
        int slot = -1;
        for (int i = 0; i < STREAMS; i++) if (streamLeft[i] <= 0) { slot = i; break; }
        if (slot < 0) return;
        for (int attempt = 0; attempt < 6; attempt++) {
            double angle = random.nextDouble() * TAU, distance = 3 + random.nextDouble() * 9;
            double sx = camera.x + Math.cos(angle) * distance, sz = camera.z + Math.sin(angle) * distance;
            double sy = bottom(w, camera, sx, sz);
            if (Double.isNaN(sy)) continue;
            int left = scaled(4 + random.nextInt(6));
            if (left == 0) return;
            streamX[slot] = sx;
            streamY[slot] = sy;
            streamZ[slot] = sz;
            streamLeft[slot] = left;
            streamWait[slot] = 0;
            return;
        }
    }

    /** Top of a full block with water directly above it. */
    private double bottom(ClientWorld w, Vec3d camera, double sx, double sz) {
        int bx = (int) Math.floor(sx), bz = (int) Math.floor(sz), start = (int) Math.floor(camera.y) + 1;
        for (int by = start; by >= start - 14; by--) {
            pos.set(bx, by, bz);
            BlockState state = w.getBlockState(pos);
            if (!state.isSideSolidFullSquare(w, pos, Direction.UP)) continue;
            pos.set(bx, by + 1, bz);
            if (!w.getFluidState(pos).isIn(FluidTags.WATER)) break;
            double sy = by + 1.03, top = surface(w, sx, sy, sz, pos);
            return !Double.isNaN(top) && top > sy + 0.1 ? sy : Double.NaN;
        }
        return Double.NaN;
    }

    /** Height of the contiguous water surface, searching upwards through at most 48 blocks. */
    static double surface(BlockView w, double x, double y, double z) {
        return surface(w, x, y, z, new BlockPos.Mutable());
    }

    private static double surface(BlockView w, double x, double y, double z, BlockPos.Mutable at) {
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        at.set(bx, by, bz);
        FluidState fluid = w.getFluidState(at);
        if (!fluid.isIn(FluidTags.WATER)) return Double.NaN;
        double top = by + fluid.getHeight(w, at);
        for (int up = 1; up < 48; up++) {
            at.set(bx, by + up, bz);
            fluid = w.getFluidState(at);
            if (!fluid.isIn(FluidTags.WATER)) break;
            top = by + up + fluid.getHeight(w, at);
        }
        return top;
    }
}
