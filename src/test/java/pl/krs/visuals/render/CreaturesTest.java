package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.AbstractHorseEntityModel;
import net.minecraft.client.render.entity.model.CamelEntityModel;
import net.minecraft.client.render.entity.model.SheepEntityModel;
import net.minecraft.client.render.entity.model.SheepWoolEntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.entity.state.SheepEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** The shadow of an animal comes from the boxes that the game draws it with. Here they are the real models of the game, and what is expected comes from their drawn corners alone. */
class CreaturesTest {
    private static final Vector3f EYE = new Vector3f(0.3f, 4.5f, -5.5f);

    @BeforeEach void open() {
        Creatures.wish();
        Creatures.begin();
    }

    @AfterEach void close() { Creatures.forget(); }

    private static ModelPart horse() {
        ModelPart root = TexturedModelData.of(AbstractHorseEntityModel.getModelData(Dilation.NONE), 64, 64).createModel();
        // in the middle of a step, with the head turned a little
        root.getChild("left_front_leg").pitch = 0.4f;
        root.getChild("right_front_leg").pitch = -0.4f;
        root.getChild("left_hind_leg").pitch = -0.4f;
        root.getChild("right_hind_leg").pitch = 0.4f;
        root.getChild("head_parts").yaw = 0.3f;
        return root;
    }

    /** As the game does it for a living creature standing at (0, 0, 0). */
    private static MatrixStack pose(float yaw, float size) {
        var m = new MatrixStack();
        m.translate(-EYE.x, -EYE.y, -EYE.z);
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 - yaw));
        m.scale(-size, -size, size);
        m.translate(0, -1.501f, 0);
        return m;
    }

    /** Every four corners are one side of a box, every six sides one box. */
    private static List<Vector3f> drawn(ModelPart root, MatrixStack pose) {
        var all = new ArrayList<Vector3f>();
        root.render(pose, new VertexConsumer() {
            @Override public VertexConsumer vertex(float x, float y, float z) { all.add(new Vector3f(x, y, z)); return this; }
            @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
            @Override public VertexConsumer color(int argb) { return this; }
            @Override public VertexConsumer texture(float u, float v) { return this; }
            @Override public VertexConsumer overlay(int u, int v) { return this; }
            @Override public VertexConsumer light(int u, int v) { return this; }
            @Override public VertexConsumer normal(float x, float y, float z) { return this; }
            @Override public VertexConsumer lineWidth(float width) { return this; }
        }, 0, 0, -1);
        return all;
    }

    private record Box(Vector3f middle, Matrix3f edges, Matrix3f into, int number, int first, int count, float feet) {
        static List<Box> of(float[] all) {
            var list = new ArrayList<Box>();
            for (int o = 0; o < all.length; o += 16) {
                var edges = new Matrix3f(all[o + 4], all[o + 5], all[o + 6], all[o + 8], all[o + 9], all[o + 10], all[o + 12], all[o + 13], all[o + 14]);
                list.add(new Box(new Vector3f(all[o], all[o + 1], all[o + 2]), edges, new Matrix3f(edges).invert(), (int) all[o + 3], (int) all[o + 7], (int) all[o + 11], all[o + 15]));
            }
            return list;
        }

        Vector3f inside(Vector3f p) { return into.transform(new Vector3f(p).sub(middle)); }

        /** enterAt of living_light.fsh: where the way to the light comes into the box. */
        float enter(Vector3f from, Vector3f way) {
            Vector3f o = inside(from), d = into.transform(new Vector3f(way));
            float near = 0, far = Float.POSITIVE_INFINITY;
            for (int i = 0; i < 3; i++) {
                float by = Math.abs(d.get(i)) < 1e-6f ? 1e-6f : d.get(i), a = (-1 - o.get(i)) / by, b = (1 - o.get(i)) / by;
                near = Math.max(near, Math.min(a, b));
                far = Math.min(far, Math.max(a, b));
            }
            return near < far ? near : 1e3f;
        }
    }

    private static String shader(String kind) {
        try (var in = CreaturesTest.class.getResourceAsStream("/assets/krsvisuals/shaders/core/living_light." + kind)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) { throw new AssertionError(e); }
    }

    private static String number(String text, String name) {
        var m = Pattern.compile("const (?:float|ivec2) " + name + " = ([^;]+);").matcher(text);
        assertTrue(m.find(), name);
        return m.group(1);
    }

    /** The whole way to a sun this high, turned by this much: as long as in living_light.vsh. */
    private static Vector3f way(double high, double turn) {
        double up = Math.max(high, Double.parseDouble(number(shader("vsh"), "LOWEST"))), level = Math.sqrt(1 - up * up);
        return new Vector3f((float) (level * Math.cos(turn)), (float) up, (float) (level * Math.sin(turn))).mul((float) (Double.parseDouble(number(shader("vsh"), "REACH")) / up));
    }

    /** What the drawn corners alone say: where they fall on the ground along the light, and what lies between them. */
    private static boolean covered(List<Vector3f> corners, Vector3f way, float x, float z) {
        for (int box = 0; box < corners.size(); box += 24) {
            float[] px = new float[24], pz = new float[24];
            for (int i = 0; i < 24; i++) {
                Vector3f c = corners.get(box + i);
                float t = (c.y + EYE.y) / way.y;
                px[i] = c.x + EYE.x - way.x * t - x;
                pz[i] = c.z + EYE.z - way.z * t - z;
            }
            // outside of them as soon as a line through the place leaves all of them on one side
            boolean in = true;
            for (int i = 0; i < 24 && in; i++) for (int k = 0; k < 24 && in; k++) {
                float ex = px[k] - px[i], ez = pz[k] - pz[i];
                if (ex * ex + ez * ez < 1e-8f) continue;
                float here = ex * -pz[i] - ez * -px[i];
                if (here >= 0) continue;
                boolean edge = true;
                for (int j = 0; j < 24 && edge; j++) edge = ex * (pz[j] - pz[i]) - ez * (px[j] - px[i]) >= -1e-5f;
                in = !edge;
            }
            if (in) return true;
        }
        return false;
    }

    /** Every box has the corners that are drawn, and nothing is missing or there twice. */
    private static void assertDrawn(List<Vector3f> corners, List<Box> boxes) {
        assertEquals(corners.size() / 24, boxes.size());
        for (int i = 0; i < boxes.size(); i++) {
            boolean[] met = new boolean[8], flat = new boolean[3];
            for (int a = 0; a < 3; a++) flat[a] = boxes.get(i).edges.getColumn(a, new Vector3f()).length() < Creatures.THIN * 1.5f;
            for (Vector3f c : corners.subList(i * 24, i * 24 + 24)) {
                Vector3f p = boxes.get(i).inside(c);
                int at = 0, both = 0;
                for (int a = 0; a < 3; a++) {
                    // without any thickness it is drawn in the middle of the thinnest box that there can be
                    if (flat[a]) {
                        assertTrue(Math.abs(p.get(a)) <= 1.02f, "box " + i);
                        both |= 1 << a;
                    } else assertEquals(1, Math.abs(p.get(a)), 0.02f, "box " + i);
                    if (!flat[a] && p.get(a) > 0) at |= 1 << a;
                }
                for (int k = 0; k < 8; k++) if ((k & ~both) == at) met[k] = true;
            }
            for (boolean b : met) assertTrue(b, "box " + i + " is larger than what is drawn");
        }
    }

    @Test void boxesAreTheOnesThatTheGameDraws() {
        for (ModelPart root : List.of(horse(), CamelEntityModel.getTexturedModelData().createModel(), SheepEntityModel.getTexturedModelData().createModel(), SheepWoolEntityModel.getTexturedModelData().createModel())) for (float yaw : new float[]{0, 37, 200}) {
            open();
            assertEquals(1, Creatures.add(root, pose(yaw, 1.1f), 0));
            var boxes = Box.of(Creatures.boxes(0));
            var corners = drawn(root, pose(yaw, 1.1f));
            assertDrawn(corners, boxes);
            float lowest = corners.stream().map(c -> c.y).min(Float::compare).orElseThrow();
            for (Box b : boxes) {
                assertEquals(1, b.number);
                assertEquals(0, b.first);
                assertEquals(boxes.size(), b.count);
                assertEquals(lowest, b.feet, 0.02f, "its feet");
            }
        }
    }

    @Test void hiddenPartsThrowNothing() {
        ModelPart root = horse();
        int all = drawn(root, pose(0, 1)).size() / 24;
        root.getChild("head_parts").visible = false;
        root.getChild("body").hidden = true;
        Creatures.add(root, pose(0, 1), 0);
        var boxes = Box.of(Creatures.boxes(0));
        assertTrue(boxes.size() < all - 2);
        assertDrawn(drawn(root, pose(0, 1)), boxes);
    }

    /** What the picture of the malformed horse was about: its shape, from any side and with a low sun. */
    @Test void horseThrowsItsOwnShape() {
        ModelPart root = horse();
        for (float yaw : new float[]{0, 50, 90, 200}) for (double high : new double[]{0.15, 0.29, 0.8}) for (double turn : new double[]{0.5, 2.6}) {
            open();
            Creatures.add(root, pose(yaw, 1.1f), 0);
            var boxes = Box.of(Creatures.boxes(0));
            var corners = drawn(root, pose(yaw, 1.1f));
            Vector3f way = way(high, turn);
            int dark = 0, wrong = 0;
            for (int z = -150; z < 150; z += 2) for (int x = -150; x < 150; x += 2) {
                float gx = (x + 0.5f) / 16, gz = (z + 0.5f) / 16;
                Vector3f from = new Vector3f(gx, 0.0005f, gz).sub(EYE);
                boolean shaded = boxes.stream().anyMatch(b -> b.enter(from, way) < 1), expected = covered(corners, way, gx, gz);
                if (expected) dark++;
                if (shaded != expected) wrong++;
            }
            assertTrue(dark > 100, "nothing to look at");
            assertTrue(wrong <= dark * 0.02, yaw + ", " + high + ": " + wrong + " of " + dark + " pixels differ");
        }
    }

    /** From its side: four legs with light between them, a belly above them, then a neck and a head much narrower than the body. */
    @Test void horseFromItsSideHasLegsBellyAndNeck() {
        ModelPart root = TexturedModelData.of(AbstractHorseEntityModel.getModelData(Dilation.NONE), 64, 64).createModel();
        // it hangs beside the hind legs
        root.getChild("body").getChild("tail").visible = false;
        Creatures.add(root, pose(0, 1.1f), 0);
        var boxes = Box.of(Creatures.boxes(0));
        Vector3f way = way(0.29, 0);
        float far = way.x / way.y;
        // across the shadow, at the height that the light had when it passed the middle of the horse
        int[] stretches = new int[40], wide = new int[40];
        for (int h = 0; h < 40; h++) {
            boolean was = false;
            for (int z = -32; z < 40; z++) {
                Vector3f from = new Vector3f(-far * (h + 0.5f) / 16, 0.0005f, (z + 0.5f) / 16).sub(EYE);
                boolean dark = boxes.stream().anyMatch(b -> b.enter(from, way) < 1);
                if (dark) wide[h]++;
                if (dark && !was) stretches[h]++;
                was = dark;
            }
        }
        for (int h = 2; h < 10; h++) assertEquals(2, stretches[h], "front and hind legs at " + h + " in " + Arrays.toString(stretches));
        for (int h = 2; h < 10; h++) assertTrue(wide[h] < 14, "light under the belly in " + Arrays.toString(wide));
        assertTrue(wide[17] > 22, "belly in " + Arrays.toString(wide));
        for (int h = 31; h < 35; h++) assertTrue(wide[h] > 3 && wide[h] < wide[17] * 0.7, "neck and head in " + Arrays.toString(wide));
        assertEquals(0, wide[39], "nothing above the ears");
    }

    /** living_light.vsh draws each box together with everything behind it. Each pixel has to meet exactly one of the sides that are kept, wherever the camera is, or there would be holes or work done twice. */
    @Test void wayOfABoxIsClosedAndDrawnOnce() {
        float[] corners = Creatures.corners();
        short[] faces = Creatures.faces();
        assertEquals(72, faces.length);
        var random = new Random(5);
        Creatures.add(horse(), pose(25, 1.1f), 0);
        int inside = 0;
        for (Box b : Box.of(Creatures.boxes(0))) for (int k = 0; k < 40; k++) {
            Vector3f away = way(0.15 + random.nextDouble() * 0.8, random.nextDouble() * 6.28).mul(k == 0 ? 0 : -0.85f), ahead = b.into.transform(new Vector3f(away));
            var edges = new Matrix3f(b.edges);
            for (int a = 0; a < 3; a++) if (ahead.get(a) < 0) edges.setColumn(a, edges.getColumn(a, new Vector3f()).negate());
            if (edges.determinant() < 0) {
                Vector3f x = edges.getColumn(0, new Vector3f()), y = edges.getColumn(1, new Vector3f());
                edges.setColumn(0, y).setColumn(1, x);
            }
            var at = new Vector3f[16];
            for (int i = 0; i < 16; i++) {
                Vector3f c = new Vector3f(Math.signum(corners[i * 3]), Math.signum(corners[i * 3 + 1]), Math.signum(corners[i * 3 + 2]));
                at[i] = edges.transform(c).add(b.middle);
                if (Math.abs(corners[i * 3]) > 1.5f) at[i].add(away);
            }
            // a place in the middle of its way, seen from anywhere
            Vector3f place = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f);
            edges.transform(place).add(b.middle).add(new Vector3f(away).mul(random.nextFloat()));
            Vector3f eye = k % 4 == 1 ? new Vector3f(b.middle).add(new Vector3f(away).mul(0.3f)) : new Vector3f(random.nextFloat() * 8 - 4, random.nextFloat() * 5, random.nextFloat() * 8 - 4);
            if (k % 4 == 1) inside++;
            Vector3f look = new Vector3f(place).sub(eye);
            int kept = 0;
            for (int i = 0; i < 72; i += 3) {
                Vector3f p = at[faces[i]], u = new Vector3f(at[faces[i + 1]]).sub(p), v = new Vector3f(at[faces[i + 2]]).sub(p), n = u.cross(v, new Vector3f());
                // turned to the left as the camera sees it
                if (n.dot(new Vector3f(eye).sub(p)) <= 0) continue;
                float turn = n.dot(look), t = new Vector3f(p).sub(eye).dot(n) / turn;
                Vector3f hit = new Vector3f(look).mul(t).add(eye).sub(p);
                float s = hit.cross(v, new Vector3f()).dot(n) / n.lengthSquared(), r = u.cross(hit, new Vector3f()).dot(n) / n.lengthSquared();
                if (t > 0 && s >= 0 && r >= 0 && s + r <= 1) kept++;
            }
            assertEquals(1, kept, "box at " + b.middle + ", way " + away + ", from " + eye);
        }
        assertTrue(inside > 50);
    }

    @Test void shaderHasTheSameBlockAndTheSameNumbers() {
        assertTrue(shader("vsh").contains("uniform " + Creatures.BLOCK + " { vec4 Boxes[" + Creatures.BATCH * 4 + "]; };"));
        assertTrue(Creatures.BATCH * 64 <= 16384, "more than every graphics card takes");
        assertEquals(number(shader("fsh"), "EVERY"), number(shader("vsh"), "EVERY"));
        assertEquals(number(shader("fsh"), "ENDS"), number(shader("vsh"), "ENDS"));
    }

    // ------------------------------------------------------------------ which creatures, and for how long

    private static LivingEntityRenderState near(LivingEntityRenderState state) {
        state.squaredDistanceToCamera = 30;
        return state;
    }

    @Test void nothingIsKeptUnlessAskedFor() {
        var state = near(new SheepEntityRenderState());
        assertTrue(Creatures.wants(state));
        Creatures.add(horse(), pose(0, 1), 0);
        assertTrue(Creatures.any());
        Creatures.end();
        assertFalse(Creatures.wants(state), "menus are drawn after the world");
        assertTrue(Creatures.any(), "still needed for the shadows of this frame");
        Creatures.begin();
        assertFalse(Creatures.any(), "a shadow of the last frame");
        assertEquals(0, Creatures.boxes(0).length);
        assertFalse(Creatures.wants(state), "nobody asked for this frame");
    }

    @Test void invisibleAndFarAreLeftOut() {
        // what a player holds needs the items of the game
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        for (var make : List.<java.util.function.Supplier<LivingEntityRenderState>>of(SheepEntityRenderState::new, PlayerEntityRenderState::new)) {
            assertTrue(Creatures.wants(near(make.get())));
            var hidden = near(make.get());
            hidden.invisible = true;
            assertFalse(Creatures.wants(hidden));
            var far = near(make.get());
            far.squaredDistanceToCamera = Creatures.FAR * Creatures.FAR;
            assertFalse(Creatures.wants(far));
        }
    }

    /** The figure of the preview is drawn outside of the world, and leaves nothing for it. */
    @Test void stageHasItsOwnCreatures() {
        Creatures.add(horse(), pose(0, 1), 0);
        Creatures.beginStage();
        assertFalse(Creatures.any(), "creatures of the world on the stage");
        assertTrue(Creatures.wants(near(new SheepEntityRenderState())), "nobody has to ask for the stage a frame ahead");
        Creatures.add(horse(), pose(0, 1), 0);
        assertThrows(IllegalStateException.class, () -> ScreenPass.run(null, v -> { throw new IllegalStateException("effect"); }));
        assertFalse(Creatures.any(), "left for the next frame");
    }

    /** Saddles, armour and markings are drawn with the same state, markings even with the same model. */
    @Test void eachCreatureIsTakenOnceTogetherWithItsWool() {
        Model<?> body = new SheepEntityModel(SheepEntityModel.getTexturedModelData().createModel()), wool = new SheepWoolEntityModel(SheepWoolEntityModel.getTexturedModelData().createModel()), other = new SheepEntityModel(SheepEntityModel.getTexturedModelData().createModel());
        var first = near(new SheepEntityRenderState());
        var second = near(new SheepEntityRenderState());
        var never = near(new SheepEntityRenderState());
        for (var s : List.of(first, second)) {
            Creatures.expect(s, body);
            Creatures.expectCover(s, wool);
        }
        // sorted by texture: all the bodies first
        var pose = pose(0, 1).peek();
        for (int i = 0; i < 2; i++) for (var s : List.of(first, second, never)) Creatures.see(body, s, pose);
        for (var s : List.of(first, second)) Creatures.see(other, s, pose);
        for (var s : List.of(first, second)) Creatures.see(wool, s, pose);
        Creatures.see(body, "no creature at all", pose);
        var boxes = Box.of(Creatures.boxes(0));
        assertEquals(List.of(1, 2, 1, 2), boxes.stream().filter(b -> boxes.indexOf(b) == b.first).map(Box::number).toList());
        assertEquals(4 * 6, boxes.size());
    }

    @Test void herdStaysWholeAndWithinItsLimits() {
        ModelPart root = horse();
        int each = drawn(root, pose(0, 1)).size() / 24, fits = Creatures.BATCH / each * Creatures.BATCHES;
        for (int i = 0; i < 400; i++) assertEquals(i < fits ? i + 1 : 0, Creatures.add(root, pose(i, 1), 0));
        for (int batch = 0; batch < Creatures.BATCHES; batch++) {
            var boxes = Box.of(Creatures.boxes(batch));
            assertEquals(Creatures.BATCH / each * each, boxes.size());
            for (int i = 0; i < boxes.size(); i++) {
                assertEquals(i / each * each, boxes.get(i).first);
                assertEquals(each, boxes.get(i).count);
            }
        }
        open();
        ModelPart small = root.getChild("body").getChild("tail");
        for (int i = 0; i < 400; i++) assertEquals(i < Creatures.HERD ? i + 1 : 0, Creatures.add(small, pose(0, 1), 0), "a number has to fit in a byte");
    }

    private static final class Fake extends GpuBuffer {
        private boolean closed;
        Fake() { super(0, 1); }
        @Override public boolean isClosed() { return closed; }
        @Override public void close() { closed = true; }
    }

    @Test void nothingStaysOnTheGraphicsCard() {
        for (boolean leaving : new boolean[]{false, true}) {
            var all = new GpuBuffer[Creatures.TURNS + 2];
            for (int i = 0; i < all.length; i++) all[i] = new Fake();
            Creatures.buffers = all;
            Creatures.used = 1000;
            Creatures.add(horse(), pose(0, 1), 0);
            Creatures.trim(1000 + SceneCopy.IDLE, false);
            assertSame(all, Creatures.buffers, "still in use");
            Creatures.trim(leaving ? 0 : 1001 + SceneCopy.IDLE, leaving);
            assertNull(Creatures.buffers);
            for (GpuBuffer b : all) assertTrue(b.isClosed());
            assertEquals(!leaving, Creatures.any(), "creatures of a world that is gone");
            assertDoesNotThrow(() -> Creatures.trim(0, true));
        }
    }
}
