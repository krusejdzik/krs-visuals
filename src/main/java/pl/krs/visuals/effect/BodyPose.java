package pl.krs.visuals.effect;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;

/**
 * Where a player's back and head are in the world this frame, so cosmetics stay attached while turning and sneaking.
 * Distances are blocks. Standing: neck 1.41 above the feet, back surface about 0.13 behind the body centre.
 */
final class BodyPose {
    private static final Vec3d UP = new Vec3d(0, 1, 0);

    /** Unit vectors of the torso: player's right, along the spine towards the head, out of the back. */
    final Vec3d right, up, back, neck;
    /** Unit vectors of the head: right, out of the crown, behind the head; and the middle of the crown. */
    final Vec3d headUp, headBack, headRight, crown;
    final boolean sneaking;

    private BodyPose(PlayerEntity p, float td) {
        Vec3d feet = Render3D.lerpPos(p, td);
        Dance.Body moved = Dance.body(p);
        sneaking = p.isInSneakingPose() && !(moved != null && moved.riding());
        double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(td, p.lastBodyYaw, p.bodyYaw));
        Vec3d flatBack = new Vec3d(Math.sin(yaw), 0, -Math.cos(yaw));
        DancePose d = moved == null ? null : moved.pose;
        double k = moved == null ? 0 : moved.amount, pitch = sneaking ? 0.5 : d == null ? 0 : d.pitch[DancePose.BODY] * k;
        Vec3d r = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d b = flatBack.multiply(Math.cos(pitch)).add(UP.multiply(Math.sin(pitch)));
        Vec3d u = UP.multiply(Math.cos(pitch)).subtract(flatBack.multiply(Math.sin(pitch)));
        Vec3d n = new Vec3d(0, sneaking ? 1.10 : 1.406, 0);

        double hy = Math.toRadians(MathHelper.lerpAngleDegrees(td, p.lastHeadYaw, p.headYaw)), hp = Math.toRadians(p.getLerpedPitch(td));
        if (d != null && moved.looks()) { hp += d.pitch[DancePose.HEAD] * k; hy += d.yaw[DancePose.HEAD] * k; }
        else if (d != null) {
            hy = yaw + MathHelper.wrapDegrees(Math.toDegrees(hy - yaw)) * Math.PI / 180 * (1 - k) + d.yaw[DancePose.HEAD] * k;
            hp = hp * (1 - k) + d.pitch[DancePose.HEAD] * k;
        }
        Vec3d hBack = new Vec3d(Math.sin(hy), 0, -Math.cos(hy));
        Vec3d hRight = new Vec3d(-Math.cos(hy), 0, -Math.sin(hy));
        // looking down (positive pitch) tips the crown forward
        Vec3d hUp = UP.multiply(Math.cos(hp)).subtract(hBack.multiply(Math.sin(hp)));
        hBack = hBack.multiply(Math.cos(hp)).add(UP.multiply(Math.sin(hp)));
        if (d != null) {
            double tilt = d.roll[DancePose.HEAD] * k, c = Math.cos(tilt), s = Math.sin(tilt);
            Vec3d was = hUp;
            hUp = hUp.multiply(c).subtract(hRight.multiply(s));
            hRight = hRight.multiply(c).add(was.multiply(s));
        }
        Vec3d top = new Vec3d(0, sneaking ? 1.04 : 1.406, 0).add(hUp.multiply(0.47));
        if (d != null) {
            // jumps, turns and flips move the whole body around the feet
            Matrix4f all = new Matrix4f().rotationY((float) (Math.PI - yaw)).mul(moved.whole(1)).rotateY((float) (yaw - Math.PI));
            r = turn(all, r); u = turn(all, u); b = turn(all, b);
            hUp = turn(all, hUp); hBack = turn(all, hBack); hRight = turn(all, hRight);
            n = move(all, n); top = move(all, top);
        }
        right = r; up = u; back = b; neck = feet.add(n);
        headUp = hUp; headBack = hBack; headRight = hRight; crown = feet.add(top);
    }

    private static Vec3d turn(Matrix4f m, Vec3d v) { return new Vec3d(m.transformDirection(v.toVector3f())); }
    private static Vec3d move(Matrix4f m, Vec3d v) { return new Vec3d(m.transformPosition(v.toVector3f())); }

    /** Null when cosmetics should not be drawn: invisible, swimming, gliding, sleeping, or your own first-person view. */
    static BodyPose of(PlayerEntity p, float tickDelta) {
        if (p == null || p.isRemoved() || p.isDead() || p.isInvisible() || p.isSpectator()) return null; // nothing hangs in the air over a fallen body
        if (p == MinecraftClient.getInstance().player && VisualUtil.firstPerson()) return null;
        EntityPose pose = p.getPose();
        if (pose != EntityPose.STANDING && pose != EntityPose.CROUCHING && !Ride.steady(p)) return null;
        return new BodyPose(p, tickDelta);
    }

    /** Point on the torso: blocks to the player's right, down from the neck along the spine, and out of the back. */
    Vec3d torso(double toRight, double down, double outOfBack) {
        return neck.add(right.multiply(toRight)).subtract(up.multiply(down)).add(back.multiply(outOfBack));
    }

    /** Point relative to the crown of the head. */
    Vec3d head(double toRight, double above, double behind) {
        return crown.add(headRight.multiply(toRight)).add(headUp.multiply(above)).add(headBack.multiply(behind));
    }
}
