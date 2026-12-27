package pl.krs.visuals.render;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Direction;
import pl.krs.visuals.mixin.ModelPartChildrenAccessor;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Elbows and knees for one figure of the game. Each limb is a straight box twelve pixels long; while a joint is bent, two halves
 * with the same skin are drawn in its place. The halves are made once, when the figure bends for the first time.
 */
public final class Joints {
    /** Figures bent now. One model draws many players and the hand in first person, so it has to be straight again after use. */
    private static final Set<Joints> BENT = new HashSet<>();
    private static final Set<Direction> ROUND = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);

    /** Right arm, left arm, right leg, left leg. */
    private final Limb[] limbs = new Limb[4];

    public Joints(ModelPart rightArm, ModelPart leftArm, ModelPart rightLeg, ModelPart leftLeg) {
        limbs[0] = new Limb(rightArm, true); limbs[1] = new Limb(leftArm, true);
        limbs[2] = new Limb(rightLeg, false); limbs[3] = new Limb(leftLeg, false);
    }

    /** Radians, 0 is straight: an elbow brings the hand forward, a knee takes the foot back. swell makes the upper arm thicker. */
    public void bend(int limb, float angle, float swell) {
        limbs[limb].bend(angle, swell);
        boolean any = false;
        for (Limb l : limbs) any |= l.bent;
        if (any) BENT.add(this); else BENT.remove(this);
    }

    public static void straighten() {
        if (BENT.isEmpty()) return;
        for (Joints j : BENT) for (Limb l : j.limbs) l.bend(0, 0);
        BENT.clear();
    }

    /** What the hand holds follows the elbow. */
    public void hold(boolean right, MatrixStack matrices) {
        Limb l = limbs[right ? 0 : 1];
        if (!l.bent) return;
        matrices.translate(0, 4 / 16f, 2 / 16f);
        matrices.peek().rotate(new org.joml.Quaternionf().rotationX(-l.angle));
        matrices.translate(0, -4 / 16f, -2 / 16f);
    }

    private static final class Limb {
        private final List<ModelPart> whole = new ArrayList<>(), upper = new ArrayList<>(), lower = new ArrayList<>();
        private final boolean arm;
        private boolean bent;
        private float angle;

        Limb(ModelPart part, boolean arm) {
            this.arm = arm;
            for (ModelPart p : part.traverse()) if (!p.isEmpty()) cut(p);
        }

        private void cut(ModelPart part) {
            float top = arm ? -2 : 0, middle = top + 6, edge = arm ? 2 : -2;
            List<ModelPart.Cuboid> up = new ArrayList<>(), down = new ArrayList<>();
            for (ModelPart.Cuboid c : ((ModelPartChildrenAccessor) (Object) part).krs$cuboids()) {
                if (c.minY != top || c.maxY != top + 12 || c.sides.length != 6) return; // not the usual limb: it stays straight
                Skin s = new Skin(c);
                // the lower half is a hair thinner, so the faces of both never lie in one plane
                float e = s.extra, thin = e - 0.02f;
                up.add(s.box(0, c.minX, top - e / 2, c.minZ, 6, e, e / 2, ROUND));
                up.add(s.box(0, c.minX, top, c.minZ, 12, e, e, EnumSet.of(Direction.DOWN)));
                up.add(s.box(6, c.minX, middle - 6.02f, c.minZ, 6, e, 0, EnumSet.of(Direction.UP)));
                down.add(s.box(6, c.minX, e / 2, c.minZ - edge, 6, thin, e / 2, ROUND));
                down.add(s.box(0, c.minX, top - middle, c.minZ - edge, 12, thin, e, EnumSet.of(Direction.UP)));
                down.add(s.box(6, c.minX, 0, c.minZ - edge, 6, thin, 0, EnumSet.of(Direction.DOWN)));
            }
            ModelPart u = new ModelPart(up, Map.of()), d = new ModelPart(down, Map.of());
            d.setOrigin(0, middle, edge);
            u.visible = d.visible = false;
            var children = ((ModelPartChildrenAccessor) (Object) part).krs$children();
            children.put("krs_upper", u);
            children.put("krs_lower", d);
            whole.add(part); upper.add(u); lower.add(d);
        }

        void bend(float a, float swell) {
            boolean now = a > 0.02f;
            angle = a;
            if (!now && !bent) return;
            bent = now;
            for (int i = 0; i < whole.size(); i++) {
                ModelPart u = upper.get(i), d = lower.get(i);
                whole.get(i).hidden = now;
                u.visible = d.visible = now;
                d.pitch = arm ? -a : a;
                u.xScale = u.zScale = 1 + swell;
            }
        }
    }

    /** Where a box takes its pixels from, read back from its corners. */
    private static final class Skin {
        final float extra, wide, deep, width, height;
        final int u, v;
        final boolean mirror;

        Skin(ModelPart.Cuboid c) {
            float x = -99, u0 = 9, u1 = -9, v0 = 9, v1 = -9;
            for (ModelPart.Quad q : c.sides) for (ModelPart.Vertex p : q.vertices()) {
                x = Math.max(x, p.x());
                u0 = Math.min(u0, p.u()); u1 = Math.max(u1, p.u());
                v0 = Math.min(v0, p.v()); v1 = Math.max(v1, p.v());
            }
            extra = x - c.maxX;
            wide = c.maxX - c.minX;
            deep = c.maxZ - c.minZ;
            width = Math.round(2 * (wide + deep) / (u1 - u0));
            height = Math.round((c.maxY - c.minY + deep) / (v1 - v0));
            u = Math.round(u0 * width);
            v = Math.round(v0 * height);
            // on the front the pixels run with x, unless the box is mirrored
            boolean m = false;
            for (ModelPart.Quad q : c.sides) if (q.direction().z() < -0.5f) {
                ModelPart.Vertex a = q.vertices()[0], b = q.vertices()[1];
                m = (a.x() - b.x()) * (a.u() - b.u()) < 0;
            }
            mirror = m;
        }

        ModelPart.Cuboid box(int row, float x, float y, float z, float tall, float side, float ends, Set<Direction> faces) {
            return new ModelPart.Cuboid(u, v + row, x, y, z, wide, tall, deep, side, ends, side, mirror, width, height, faces);
        }
    }
}
