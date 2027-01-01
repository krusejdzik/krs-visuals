package pl.krs.visuals.effect;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.util.ColorUtil;

import java.util.HashMap;
import java.util.Map;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.mix;
import static pl.krs.visuals.effect.HatModel.shade;
import static pl.krs.visuals.effect.HatModel.solid;

/** What a totem may look like: a little figure from somebody's skin, a carved model or a drawing of light. One pixel is a sixteenth of the item, the front is at negative z. */
public final class TotemModels {
    public static final String[] MODELS = {"Golden idol", "Obsidian idol", "Frost idol", "Magma idol", "Angel", "Skull king", "Creeper idol", "Winged heart"};
    public static final String[] LASERS = {"Neon totem", "Phoenix", "Crystal heart", "Skull of light", "Rune", "Prism"};

    /** kind is Skin, Minecraft or Laser; skin is null for the last two. */
    record Look(String kind, String design, Identifier skin, boolean slim) {}

    /** Where a part of the picture goes: a queue for items, or straight to a buffer in the world. */
    interface Out { void draw(RenderLayer layer, OrderedRenderCommandQueue.Custom part); }

    private static final Map<String, HatModel> MADE = new HashMap<>();
    private static final Map<Identifier, Figure> FIGURES = new HashMap<>();

    private TotemModels() {}

    // ------------------------------------------------------------------ carved ones

    private record Paint(int body, int dark, int eye, int gem, HatModel.Cell vein) {}

    /** The figure every idol shares: a heavy head with a brow and a nose, arms held out, a body narrowing down to a plinth. */
    private static int idol(int x, int y, int z, Paint p) {
        int ax = Math.abs(x), az = Math.abs(z);
        float g = Voxels.grain(x, y, z, 12) * .14f;
        int vein = p.vein == null ? 0 : p.vein.at(x, y, z);
        int skin = vein != 0 ? vein : shade(mix(p.dark, p.body, (y + 9) / 15.0), 1 + g);
        if (y >= 1 && y <= 7) {
            if (z == -5) return ax == 0 && y >= 1 && y <= 3 ? shade(p.body, 1.06f) : 0;
            if (z == -4) return ax <= 4 && y == 5 || ax <= 1 && y >= 1 && y <= 4 ? shade(p.body, 1.1f) : 0;
            if (ax <= 4 && az <= 3 && !(ax == 4 && az == 3) && !(y == 7 && (ax == 4 || az == 3))) {
                if (z == -3 && y == 4 && (ax == 2 || ax == 3)) return p.eye;
                if (z == -3 && y == 3 && (ax == 2 || ax == 3)) return shade(p.eye & 0xFFFFFF, .72f);
                if (z == -3 && y == 1 && ax <= 3) return shade(p.dark, .8f);
                return skin;
            }
        }
        // the arms droop a little towards the hands
        if (ax >= 3 && ax <= 8 && az <= 1) {
            int mid = ax < 5 ? 0 : ax < 7 ? -1 : -2;
            if (y <= mid && y >= mid - 2 && !(ax == 8 && y == mid)) return ax >= 7 ? shade(p.dark, 1.05f + g) : skin;
        }
        if (y <= 0 && y >= -6 && ax <= (y > -4 ? 3 : 2) && az <= 2 && !(ax == 3 && az == 2)) {
            if (z == -2 && ax + Math.abs(y + 2) <= 1) return p.gem;
            return y == -4 ? shade(p.dark, .95f + g) : skin;
        }
        if (y == -7 && ax <= 3 && az <= 3 || y == -8 && ax <= 4 && az <= 3) return shade(y == -8 ? p.dark : p.body, .96f + g);
        return 0;
    }

    private static HatModel.Cell cracks(double wide, int bright, int soft, int seed) {
        return (x, y, z) -> {
            double f = Math.abs(Voxels.field(x, y, z, .55, seed));
            return f < wide ? bright : f < wide * 2 ? soft : 0;
        };
    }

    private static HatModel make(String name) {
        Paint gold = new Paint(0xFFDB5A, 0xB97A1E, 0xFF3BE07A, 0xFF2FD46A, null);
        return switch (name) {
            case "Obsidian idol" -> { Paint p = new Paint(0x3A2A58, 0x150E22, 0xFFFF6BF2, 0xFFD94BFF, cracks(.09, 0xFFC06BFF, 0xFF6A35A8, 3)); yield solid(8, -8, 7, 5, (x, y, z) -> idol(x, y, z, p)); }
            case "Magma idol" -> { Paint p = new Paint(0x4A3A3C, 0x221B1F, 0xFFFFF08A, 0xFFFFD24A, cracks(.13, 0xFFFFD257, 0xFFF2701D, 7)); yield solid(8, -8, 7, 5, (x, y, z) -> idol(x, y, z, p)); }
            case "Frost idol" -> {
                Paint p = new Paint(0xDDF5FF, 0x6DB4E6, 0xFF2A7CFF, 0xFFFFFFFF, cracks(.07, 0xFFFFFFFF, 0xFFBDE8FF, 5));
                yield solid(8, -8, 12, 5, (x, y, z) -> {
                    int ax = Math.abs(x), az = Math.abs(z);
                    int spike = ax == 0 ? 12 : ax == 2 ? 10 : ax == 4 ? 9 : 0;
                    if (y > 6 && y <= spike && az <= (y > spike - 2 ? 0 : 1)) return shade(mix(0xA9DFFF, 0xFFFFFF, (y - 6) / 5.0), 1);
                    return idol(x, y, z, p);
                });
            }
            case "Angel" -> {
                Paint p = new Paint(0xFFFDF6, 0xD9CFBE, 0xFF6FD0FF, 0xFFFFD75A, null);
                yield solid(10, -8, 11, 6, (x, y, z) -> {
                    int ax = Math.abs(x);
                    double r = Math.hypot(x, z);
                    if (y == 10 && r > 2.6 && r < 4.1) return shade(0xFFDC5E, 1.05f + Voxels.grain(x, 0, z, 3) * .2f);
                    if (z == 4 || z == 5) {
                        // feathers in three rows, longer towards the outside
                        double top = 1 + (ax - 2) * .95, low = -5 + Math.pow(Math.abs(ax - 6), 1.4) * .5;
                        if (ax >= 2 && ax <= 10 && y <= Math.min(8, top + 2) && y >= low + (ax % 2)) return z == 5 && (y + ax) % 3 == 0 ? shade(0xCFDCEB, 1) : shade(mix(0xDCE8F5, 0xFFFFFF, (y + 5) / 10.0), 1);
                        return z == 4 && ax <= 1 && y <= 0 && y > -4 ? shade(0xE9E2D4, 1) : 0;
                    }
                    return idol(x, y, z, p);
                });
            }
            case "Skull king" -> {
                HatModel.Cell bone = CrystalModels.skullCell();
                yield solid(5, -7, 8, 5, (x, y, z) -> {
                    int ax = Math.abs(x), az = Math.abs(z), edge = Math.max(ax, az);
                    if (y >= 3 && y <= 8 && edge == 5 && ax + az < 10) {
                        boolean tooth = (ax == 5 ? az : ax) % 4 == 0;
                        if (y <= 5 || y <= 7 && tooth || y == 8 && tooth && (ax == 0 || az == 0)) return y == 4 && tooth ? (ax == 0 || az == 0 ? 0xFFE8364E : 0xFF36B6FF) : y == 8 ? 0xFFFFF6C8 : shade(0xF6C443, 1 + (y - 5) * .06f + Voxels.grain(x, y, z, 2) * .2f);
                        return 0;
                    }
                    return ax <= 4 && az <= 4 ? bone.at(x, y + 1, z) : 0;
                });
            }
            case "Creeper idol" -> solid(5, -8, 8, 4, (x, y, z) -> {
                int ax = Math.abs(x), az = Math.abs(z);
                float n = HatModel.noise(x * 5 + z * 3 + 40, y * 7 + z * 5 + 40, 6);
                int leaf = shade(n > .72f ? 0xB9E8A8 : n > .4f ? 0x5FBF4C : 0x3E9A34, 1);
                if (y >= 0) {
                    if (ax > 4 || az > 4) return 0;
                    if (z == -4 && ((y == 4 || y == 5) && (ax == 2 || ax == 3) || (y == 2 || y == 3) && ax <= 1 || (y == 1 || y == 2) && ax <= 2 && ax > 0 || y == 0 && ax == 2)) return y == 5 && ax == 3 ? 0xFF1E3A1A : 0xFF0B140A;
                    return leaf;
                }
                if (y > -6) return ax <= 2 && az <= 1 ? leaf : 0;
                return ax <= 3 && ax > 0 && az >= 1 && az <= 3 ? y == -8 ? 0xFF2C6B25 : leaf : 0;
            });
            case "Winged heart" -> solid(10, -7, 7, 3, (x, y, z) -> {
                double X = x / 4.55, Y = (y + .2) / 4.4, Z = z / 3.1, q = X * X + Y * Y + Z * Z * .9 - 1;
                if (q * q * q - X * X * Y * Y * Y - .08 * Z * Z * Y * Y * Y <= 0) {
                    if (z < 0 && y >= 1 && y <= 3 && (x == -3 && y <= 2 || x == -2 && y >= 2)) return 0xFFFFE9EC;
                    return shade(mix(0x9A1022, 0xF53B4C, (y + 5) / 8.0), 1 + Voxels.grain(x, y, z, 2) * .06f);
                }
                int ax = Math.abs(x);
                if (ax < 4 || z < 0 || z > 1) return 0;
                double top = 2 + Math.sqrt((ax - 3) * 3.2), low = -1 + (ax - 4) * .55 + (ax % 2);
                return y <= Math.min(7, top) && y >= low ? shade(mix(0xD5E2F0, 0xFFFFFF, (y - low) / 5), 1) : 0;
            });
            default -> solid(8, -8, 7, 5, (x, y, z) -> idol(x, y, z, gold));
        };
    }

    static HatModel model(String name) { return MADE.computeIfAbsent(name, TotemModels::make); }

    /** Few cubes, for the ones that fly out by the dozen. */
    static final HatModel TINY = HatModel.carve(3, -3, 4, 1, (x, y, z) -> {
        int ax = Math.abs(x);
        if (y >= 1 && y <= 3 && ax <= 1) return z == -1 && y == 2 && ax == 1 ? 0xFF35E07A : shade(0xFFDB5A, 1 + y * .03f);
        if (y == 0 && z == 0) return shade(0xE9B23C, 1);
        return y < 0 && ax <= (y == -3 ? 1 : 0) && z == 0 ? shade(0xC98C28, 1) : 0;
    });
    private static final HatModel PLINTH = new HatModel().box(-5, -1.6, -4, 5, 0, 4, HatModel.grain(0xE9B23C)).box(-6, -3, -5, 6, -1.6, 5, HatModel.grain(0xB97A1E));

    // ------------------------------------------------------------------ drawings of light

    private static final float[][] TOTEM = {
            {0, 8, 3, 8, 4.5f, 6.5f, 4.5f, 2, 3, .8f, 8, -.6f, 8, -3, 6.4f, -3.6f, 3.4f, -2, 3, -5, 4, -8, 0, -8}, {1.4f, 5.2f, 3.6f, 5.2f, 3.6f, 3.8f, 1.4f, 3.8f, 1.4f, 5.2f}, {0, 4.6f, 1, 2, 0, 1.6f}, {0, -1, 1.2f, -2.4f, 0, -3.8f}};
    private static final float[][] WINGS = {
            {0, 7, 1.4f, 5.6f, 1, 3, 2, 1, 1.4f, -3, 0, -8}, {1, 3, 4, 6.4f, 8.6f, 8, 7.4f, 5, 8, 3.6f, 6.4f, 2, 6.6f, .4f, 4.6f, -.4f, 4.4f, -2, 2, -1.4f}, {2, 1, 5, 3.6f, 7.4f, 5}, {2, 0, 4.4f, 1.6f, 6.4f, 2}, {1.4f, -3, 3.4f, -7.6f, 1.6f, -5.6f, 0, -8}, {0, 5.4f, .8f, 4.6f, 0, 3.8f}};
    private static final float[][] HEART = {
            {0, 3.4f, 1.4f, 5.6f, 3.6f, 6.6f, 6, 5.8f, 7.2f, 3.4f, 6.6f, .4f, 4, -3.4f, 0, -7.4f}, {0, 3.4f, 2.4f, 1.6f, 0, -7.4f}, {2.4f, 1.6f, 3.6f, 6.6f}, {2.4f, 1.6f, 7.2f, 3.4f}, {2.4f, 1.6f, 4, -3.4f}};
    private static final float[][] SKULL = {
            {0, 7.4f, 3.6f, 6.8f, 5.8f, 4.4f, 5.8f, .8f, 4.4f, -1.6f, 3.4f, -2.2f, 3.4f, -6, 0, -6.6f}, {1.2f, 2.4f, 2.4f, 3.4f, 4.4f, 2.6f, 4, .4f, 1.8f, .2f, 1.2f, 2.4f}, {0, -.4f, .9f, -2, 0, -1.7f}, {1.2f, -3.6f, 1.2f, -6.4f}};
    private static final float[] DIAMOND = {0, 7.3f, 4.6f, 0, 0, -7.3f};
    private static final float[][] TRIANGLE = {{0, 5.6f, 4.9f, -2.9f, 0, -2.9f}, {0, 1.6f, 1.9f, 0, 0, -1.6f}};

    private static final float[] ROW = new float[80];

    /** Lines given for one side only; the other is its mirror picture. Drawn twice, one behind the other, and joined at the corners. */
    static void lines(LaserPen p, float[][] all, float deep, float core, float soft, int a, int b) {
        for (int n = 0; n < all.length; n++) {
            float[] l = all[n];
            int m = l.length / 2, c = n % 2 == 0 ? a : b, d = n % 2 == 0 ? b : a, dim = ColorUtil.withAlpha(b, (b >>> 24) * 45 / 100);
            boolean middle = l[0] == 0 && l[m * 2 - 2] == 0, ring = l[0] == l[m * 2 - 2] && l[1] == l[m * 2 - 1];
            for (int side = 1; side >= (middle ? 1 : -1); side -= 2) {
                int k = 0;
                for (int i = 0; i < (ring && !middle ? m - 1 : m); i++) { ROW[k++] = l[i * 2] * side; ROW[k++] = l[i * 2 + 1]; }
                // from the middle down one side and back up the other
                if (middle) for (int i = m - 2; i > 0; i--) { ROW[k++] = -l[i * 2]; ROW[k++] = l[i * 2 + 1]; }
                p.path(ROW, k / 2, middle || ring, -deep, core, soft, c, d);
                p.path(ROW, k / 2, middle || ring, deep, core * .8f, soft * .7f, dim, dim);
            }
            if (n == 0) for (int side = -1; side <= 1; side += 2) for (int i = 1; i < m - 1; i++) p.edge(l[i * 2] * side, l[i * 2 + 1], -deep, l[i * 2] * side, l[i * 2 + 1], deep, core * .4f, soft * .4f, dim, dim);
        }
    }

    /** widths are in the units of the space the pen draws in. */
    static void light(LaserPen p, String design, float core, float soft, double t, int a, int b) {
        switch (design) {
            case "Phoenix" -> lines(p, WINGS, .7f, core, soft, a, b);
            case "Crystal heart" -> lines(p, HEART, 1.6f, core, soft, a, b);
            case "Skull of light" -> lines(p, SKULL, 1.8f, core, soft, a, b);
            case "Rune" -> {
                Matrix4f was = new Matrix4f(p.at);
                for (int i = 0; i < 3; i++) {
                    p.at.set(was).rotateX(1.5707964f).rotateY((float) (t * (i == 1 ? -.8 : .6) + i));
                    p.arc(7.6f - i * .8f, 0, i == 0 ? 1 : i == 1 ? .82f : .3f, 36, core * (i == 0 ? 1.1f : .7f), soft * (i == 0 ? 1 : .6f), i == 1 ? b : a, i == 1 ? a : b, false);
                }
                p.at.set(was);
                lines(p, TRIANGLE, .5f, core, soft, b, a);
                p.at.rotateZ(3.1415927f);
                lines(p, TRIANGLE, .5f, core * .7f, soft * .7f, a, b);
            }
            case "Prism" -> {
                Matrix4f was = new Matrix4f(p.at);
                p.at.rotateY((float) t).scale(5.4f);
                p.faces(LaserPen.GEM, LaserPen.GEM_FACES, ColorUtil.withAlpha(a, 38), ColorUtil.withAlpha(b, 12));
                p.wire(LaserPen.GEM, LaserPen.GEM_EDGES, core, soft, a, b);
                p.at.set(was).rotateY((float) (-t * 1.6)).scale(2.6f);
                p.faces(LaserPen.GEM, LaserPen.GEM_FACES, ColorUtil.withAlpha(b, 60), ColorUtil.withAlpha(a, 30));
                p.wire(LaserPen.GEM, LaserPen.GEM_EDGES, core * .7f, soft * .6f, 0xF0FFFFFF, a);
            }
            default -> lines(p, TOTEM, 1.4f, core, soft, a, b);
        }
    }

    // ------------------------------------------------------------------ one totem

    private static final Matrix4f SAME = new Matrix4f();

    /** The totem stands around the origin of the matrices, a block high, its face at negative z. flat: seen without perspective, as an icon. */
    static void draw(Look l, MatrixStack m, Out out, int light, int a, int b, boolean flat) { draw(l, m, out, light, a, b, flat, false); }

    /** glint: enchanted, as some servers have them. */
    static void draw(Look l, MatrixStack m, Out out, int light, int a, int b, boolean flat, boolean glint) {
        m.push();
        if (l.kind.equals("Laser")) {
            out.draw(Render3D.GLOW, (e, vc) -> {
                Matrix4f at = e.getPositionMatrix();
                LaserPen p = LaserPen.of(SAME, vc);
                p.flat = flat;
                p.at.set(at).scale(1 / 17f);
                float k = at.getColumn(1, V4).length();
                light(p, l.design, (flat ? .021f : .012f) * k, (flat ? .055f : .042f) * k, flat ? .5 : (System.nanoTime() / 1_000_000 % 1_000_000) / 1000.0, a, b);
                p.flat = false;
            });
            if (glint) out.draw(Render3D.GLINT_LIGHT, (e, vc) -> {
                Matrix4f at = new Matrix4f(e.getPositionMatrix()).scale(1 / 17f);
                switch (l.design) {
                    case "Phoenix" -> { ShieldModels.sheet(vc, at, WINGS[0], 0, 0); ShieldModels.sheet(vc, at, WINGS[1], 4.4f, 3); }
                    case "Crystal heart" -> ShieldModels.sheet(vc, at, HEART[0], 0, 1);
                    case "Skull of light" -> ShieldModels.sheet(vc, at, SKULL[0], 0, 1);
                    case "Rune" -> ShieldModels.disc(vc, at, 7.6f);
                    case "Prism" -> ShieldModels.sheet(vc, at, DIAMOND, 0, 0);
                    default -> ShieldModels.sheet(vc, at, TOTEM[0], 0, -.5f);
                }
            });
        } else if (l.kind.equals("Skin") && l.skin != null) {
            Figure f = FIGURES.computeIfAbsent(l.skin, id -> {
                Figure n = new Figure(id, l.slim);
                n.big = 1.45f;
                n.tiltZ[Figure.RIGHT_ARM] = 62;
                n.tiltZ[Figure.LEFT_ARM] = -62;
                return n;
            });
            m.translate(0, -0.42f, 0);
            m.scale(1 / 40f, 1 / 40f, 1 / 40f);
            out.draw(RenderLayers.entityCutoutNoCull(l.skin), (e, vc) -> f.paint(e, vc, light, null));
            if (glint) out.draw(RenderLayers.entityGlint(), (e, vc) -> f.paint(e, vc, light, null));
            out.draw(Fx.solid(), (e, vc) -> carved(PLINTH, e, vc, light, a));
        } else {
            HatModel h = model(l.design);
            float k = l.design.equals("Skull king") || l.design.equals("Creeper idol") ? 1 / 17f : l.design.equals("Frost idol") || l.design.equals("Angel") ? 1 / 20f : 1 / 17f;
            if (k < 1 / 18f) m.translate(0, -0.06f, 0);
            m.scale(k, k, k);
            out.draw(Fx.solid(), (e, vc) -> carved(h, e, vc, light, a));
            if (glint) out.draw(RenderLayers.entityGlint(), (e, vc) -> h.glint(e.getPositionMatrix(), vc, 1));
        }
        m.pop();
        // skins are thrown away when their files change
        if (FIGURES.size() > 40) FIGURES.clear();
    }

    private static final org.joml.Vector4f V4 = new org.joml.Vector4f();

    private static void carved(HatModel h, MatrixStack.Entry e, net.minecraft.client.render.VertexConsumer vc, int light, int accent) {
        MatrixStack own = new MatrixStack();
        own.peek().copy(e);
        h.draw(own, vc, light, accent | 0xFF000000, 255);
    }
}
