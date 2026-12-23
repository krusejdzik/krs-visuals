package pl.krs.visuals.render;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.function.IntUnaryOperator;

/** Glowing box drawn with the neon layers. colorFn takes 0..1000, running from the bottom corner to the top one. */
public final class Box3D {
    private Box3D() {}

    private static final int[][] EDGES = {{0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
    private static final int[][] FACES = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};

    private static Vec3d corner(Box b, int i) {
        return new Vec3d((i & 1) == 0 ? b.minX : b.maxX, (i & 4) == 0 ? b.minY : b.maxY, (i & 2) == 0 ? b.minZ : b.maxZ);
    }

    private static int phase(int i) { return ((i & 1) + (i >> 1 & 1) + (i >> 2 & 1)) * 333; }

    public static void edges(Render3D.Ctx c, Box b, double core, double glow, IntUnaryOperator colorFn) {
        for (int[] e : EDGES) {
            Lines3D.line(c, corner(b, e[0]), corner(b, e[1]), core, glow, colorFn.applyAsInt(phase(e[0])), colorFn.applyAsInt(phase(e[1])));
        }
    }

    public static void faces(Render3D.Ctx c, Box b, IntUnaryOperator colorFn) {
        for (int[] f : FACES) {
            Render3D.quad(c, Render3D.GLOW, corner(b, f[0]), corner(b, f[1]), corner(b, f[2]), corner(b, f[3]),
                    colorFn.applyAsInt(phase(f[0])), colorFn.applyAsInt(phase(f[1])), colorFn.applyAsInt(phase(f[2])), colorFn.applyAsInt(phase(f[3])));
        }
    }
}
