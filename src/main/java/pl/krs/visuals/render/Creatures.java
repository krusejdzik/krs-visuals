package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import pl.krs.visuals.mixin.ModelPartChildrenAccessor;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * The boxes that the creatures of this frame are made of, exactly as they are drawn, for the shadows that they throw.
 * Only numbers are kept, and only until the frame ends. Whether a creature can really be seen is left to the shader: it looks for it in the finished picture.
 */
public final class Creatures {
    /** The sampler of what is in {@link ScreenTarget#CREATURES}: the number of the creature seen there, 0 for none. */
    public static final String MAP = "CreatureMap";
    /** The block of uniforms with the boxes. */
    public static final String BLOCK = "Creatures";
    /** Boxes in one draw: every graphics card takes 16 KB of uniforms. Also the size of the array in the shader, 4 vectors for each. */
    static final int BATCH = 256;
    static final int BATCHES = 3;
    private static final int FLOATS = 16, BATCH_BYTES = BATCH * FLOATS * 4;
    /** Numbers of creatures have to fit in a byte, without the 0. */
    static final int HERD = 255;
    /** Shadows end 40 blocks away, and those of a low sun are long. */
    static final double FAR = 52;
    /** Half of the thinnest box, in blocks: fins and wings have no thickness at all. */
    static final float THIN = 0.004f;

    private static final float[] boxes = new float[BATCH * BATCHES * FLOATS];
    private static final int[] filled = new int[BATCHES];
    private static int batch, herd;
    private static boolean wished, open;
    private static MatrixStack matrices;

    private static final Vector3f low = new Vector3f(), high = new Vector3f(), at = new Vector3f();
    private static ByteBuffer bytes;
    /** One for each of the last few frames, then the corners and the faces of a box. All of them or none. */
    static GpuBuffer[] buffers;
    static final int TURNS = 4;
    private static int turn;
    static long used;

    private Creatures() {}

    /** What is remembered with a creature between handing its models over and drawing them, which the game does sorted by their textures. */
    public interface Figure {
        int krs$number();
        void krs$number(int number);
        /** The body, or with cover what is thicker than it, such as wool. Null for none, and once its boxes are known: markings of a horse are the same model again. */
        Model<?> krs$model(boolean cover);
        void krs$model(boolean cover, Model<?> model);
    }

    /** Asks for the creatures of the next frame. Without it nothing is looked at, so an effect that is off costs nothing. */
    public static void wish() { wished = true; }

    /** The world is about to be drawn. */
    static void begin() {
        forget();
        open = wished;
        wished = false;
    }

    /** The preview is about to be drawn, after the world or without one. Its figure throws a shadow as well. */
    public static void beginStage() {
        forget();
        open = true;
    }

    /** The world is finished: creatures in menus are not a part of it. */
    static void end() { open = false; }

    static void forget() {
        end();
        batch = herd = 0;
        Arrays.fill(filled, 0);
    }

    public static boolean any() { return herd > 0; }

    static boolean wants(LivingEntityRenderState state) {
        return open && !state.invisible && state.squaredDistanceToCamera < FAR * FAR;
    }

    /** The game is going to draw this body, so its boxes are wanted. Its armour, saddle and markings are not: they have nearly the same ones. */
    public static void expect(LivingEntityRenderState state, Model<?> body) {
        if (!wants(state)) return;
        var figure = (Figure) state;
        figure.krs$number(0);
        figure.krs$model(false, body);
        figure.krs$model(true, null);
    }

    /** Something around the body that has just been handed over. */
    public static void expectCover(LivingEntityRenderState state, Model<?> cover) { if (wants(state)) ((Figure) state).krs$model(true, cover); }

    /** A model that has just been drawn, still in the pose that it was drawn in. */
    public static void see(Model<?> model, Object of, MatrixStack.Entry pose) {
        if (!open || !(of instanceof LivingEntityRenderState state) || !wants(state)) return;
        var figure = (Figure) state;
        boolean cover = figure.krs$model(true) == model;
        if (!cover && figure.krs$model(false) != model) return;
        figure.krs$model(cover, null);
        if (matrices == null) matrices = new MatrixStack();
        matrices.push();
        try {
            matrices.peek().copy(pose);
            figure.krs$number(add(model.getRootPart(), matrices, figure.krs$number()));
        } finally {
            matrices.pop();
        }
    }

    /** All of a model or nothing: half of a shadow is worse than none. Number 0 is a creature not seen before; gives the one that it has now. */
    static int add(ModelPart root, MatrixStack matrices, int number) {
        if (number == 0 && herd == HERD) return 0;
        int first = filled[batch], end = walk(root, matrices, first);
        if (end < 0 && first > 0 && batch + 1 < BATCHES) {
            // the boxes of one model have to stay together
            batch++;
            first = 0;
            end = walk(root, matrices, 0);
        }
        if (end <= first) return number;
        if (number == 0) number = ++herd;
        filled[batch] = end;
        float feet = Float.POSITIVE_INFINITY;
        for (int i = first; i < end; i++) {
            int o = at(batch, i);
            feet = Math.min(feet, boxes[o + 1] - Math.abs(boxes[o + 5]) - Math.abs(boxes[o + 9]) - Math.abs(boxes[o + 13]));
        }
        for (int i = first; i < end; i++) {
            int o = at(batch, i);
            boxes[o + 3] = number;
            boxes[o + 7] = first;
            boxes[o + 11] = end - first;
            boxes[o + 15] = feet;
        }
        return number;
    }

    private static int at(int batch, int i) { return (batch * BATCH + i) * FLOATS; }

    /** Goes through a model just like the game does when it draws it. Gives the end of what has been written, or -1 when there is no room. */
    private static int walk(ModelPart part, MatrixStack matrices, int next) {
        if (!part.visible) return next;
        var in = (ModelPartChildrenAccessor) (Object) part;
        var own = in.krs$cuboids();
        var children = in.krs$children();
        if (own.isEmpty() && children.isEmpty()) return next;
        matrices.push();
        try {
            part.applyTransform(matrices);
            if (!part.hidden) {
                Matrix4f pose = matrices.peek().getPositionMatrix();
                for (int i = 0; i < own.size(); i++) {
                    if (next >= BATCH) return -1;
                    if (write(own.get(i), pose, at(batch, next))) next++;
                }
            }
            if (!children.isEmpty()) for (ModelPart child : children.values()) {
                next = walk(child, matrices, next);
                if (next < 0) return -1;
            }
            return next;
        } finally {
            matrices.pop();
        }
    }

    /** The middle of a box and half of each of its edges. The size comes from its corners: the one that it was made with does not count what it is swollen by. */
    private static boolean write(ModelPart.Cuboid box, Matrix4f pose, int o) {
        low.set(Float.POSITIVE_INFINITY);
        high.set(Float.NEGATIVE_INFINITY);
        for (ModelPart.Quad side : box.sides) for (ModelPart.Vertex v : side.vertices()) {
            low.min(at.set(v.x(), v.y(), v.z()));
            high.max(at);
        }
        if (!(low.x <= high.x)) return false;
        float x = (low.x + high.x) / 32, y = (low.y + high.y) / 32, z = (low.z + high.z) / 32;
        float a = Math.max((high.x - low.x) / 32, THIN), b = Math.max((high.y - low.y) / 32, THIN), c = Math.max((high.z - low.z) / 32, THIN);
        boxes[o] = pose.m00() * x + pose.m10() * y + pose.m20() * z + pose.m30();
        boxes[o + 1] = pose.m01() * x + pose.m11() * y + pose.m21() * z + pose.m31();
        boxes[o + 2] = pose.m02() * x + pose.m12() * y + pose.m22() * z + pose.m32();
        boxes[o + 4] = pose.m00() * a;
        boxes[o + 5] = pose.m01() * a;
        boxes[o + 6] = pose.m02() * a;
        boxes[o + 8] = pose.m10() * b;
        boxes[o + 9] = pose.m11() * b;
        boxes[o + 10] = pose.m12() * b;
        boxes[o + 12] = pose.m20() * c;
        boxes[o + 13] = pose.m21() * c;
        boxes[o + 14] = pose.m22() * c;
        // a part that an animation has made vanish has no inside that could be asked about
        return Math.abs(pose.determinant3x3()) > 1e-6f;
    }

    /** What has been collected: 16 numbers for each box, as the shader gets them. */
    static float[] boxes(int batch) { return Arrays.copyOfRange(boxes, batch * BATCH * FLOATS, (batch * BATCH + filled[batch]) * FLOATS); }

    // ------------------------------------------------------------------ drawing

    /** Corners of a box, and the same ones, twice as far from the middle, for where it is moved to by the light. */
    static float[] corners() {
        float[] all = new float[48];
        for (int i = 0; i < 16; i++) for (int a = 0; a < 3; a++) all[i * 3 + a] = ((i >> a & 1) * 2 - 1) * (i < 8 ? 1 : 2);
        return all;
    }

    /**
     * Everything that a box goes through on its way towards (1, 1, 1): three of its sides where it starts, three where it ends, and the ways of the six edges in between.
     * Seen from the inside all of them turn to the left, so that exactly one of them is drawn on every pixel, also with the camera in the middle of it.
     */
    static short[] faces() {
        short[] all = new short[72];
        int n = 0;
        for (int a = 0; a < 3; a++) {
            int b = (a + 1) % 3, c = (a + 2) % 3, x = 1 << a, y = 1 << b, z = 1 << c;
            n = quad(all, n, 0, z, y | z, y);
            n = quad(all, n, 8 | x, 8 | x | y, 8 | x | y | z, 8 | x | z);
            // edges along c, where one of the sides next to them looks ahead and the other one back
            n = quad(all, n, x, x | 8, x | z | 8, x | z);
            n = quad(all, n, y, y | z, y | z | 8, y | 8);
        }
        return all;
    }

    private static int quad(short[] all, int n, int a, int b, int c, int d) {
        for (int i : new int[]{a, c, b, a, d, c}) all[n++] = (short) i;
        return n;
    }

    /** Nothing of this stays on the graphics card without a world, nor for long without creatures. */
    static void trim(long now, boolean leaving) {
        if (leaving) forget();
        if (buffers == null || !leaving && now - used <= SceneCopy.IDLE) return;
        for (GpuBuffer b : buffers) if (b != null) b.close();
        buffers = null;
        bytes = null;
    }

    /** One slice for each draw, made once in a frame. */
    private static void upload() {
        used = ScreenPass.frameStart;
        if (buffers == null) {
            var device = RenderSystem.getDevice();
            bytes = BufferUtils.createByteBuffer(BATCH_BYTES * BATCHES);
            ByteBuffer shape = BufferUtils.createByteBuffer(48 * 4), order = BufferUtils.createByteBuffer(72 * 2);
            for (float v : corners()) shape.putFloat(v);
            for (short v : faces()) order.putShort(v);
            buffers = new GpuBuffer[TURNS + 2];
            for (int i = 0; i < TURNS; i++) buffers[i] = device.createBuffer(() -> "KRS creatures", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, BATCH_BYTES * BATCHES);
            buffers[TURNS] = device.createBuffer(() -> "KRS creature corners", GpuBuffer.USAGE_VERTEX, shape.flip());
            buffers[TURNS + 1] = device.createBuffer(() -> "KRS creature faces", GpuBuffer.USAGE_INDEX, order.flip());
        }
        turn = (turn + 1) % TURNS;
        int size = batch * BATCH_BYTES + filled[batch] * FLOATS * 4;
        bytes.clear();
        bytes.asFloatBuffer().put(boxes, 0, size / 4);
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffers[turn].slice(0, size), bytes.limit(size));
    }

    /** Writes down where the creatures are seen, for the passes that follow. */
    public static void mark(RenderPipeline pipeline, int width, int height, GpuBufferSlice uniforms) {
        upload();
        var to = ScreenTarget.CREATURES.use(width, height, ScreenPass.frameStart);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS creatures", to.getColorAttachmentView(), OptionalInt.of(0), to.getDepthAttachmentView(), OptionalDouble.of(1))) {
            draw(pass, pipeline, uniforms);
        }
    }

    /** Their shadows over each other, on a white picture: each colour is the light in one of the four places that are asked about. */
    public static void cast(RenderPipeline pipeline, int width, int height, GpuBufferSlice uniforms) {
        var to = ScreenTarget.CASTS.use(width, height, ScreenPass.frameStart);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS shadows of creatures", to.getColorAttachmentView(), OptionalInt.of(-1))) {
            draw(pass, pipeline, uniforms);
        }
    }

    private static void draw(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice uniforms) {
        var nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        pass.setPipeline(pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", uniforms);
        pass.bindTexture("SceneDepth", MinecraftClient.getInstance().getFramebuffer().getDepthAttachmentView(), nearest);
        if (pipeline.getSamplers().contains(MAP)) pass.bindTexture(MAP, ScreenTarget.CREATURES.current().getColorAttachmentView(), nearest);
        if (pipeline.getSamplers().contains(BlockMap.CELLS)) BlockMap.bind(pass, pipeline.getSamplers().contains(BlockMap.SHAPES));
        pass.setVertexBuffer(0, buffers[TURNS]);
        pass.setIndexBuffer(buffers[TURNS + 1], VertexFormat.IndexType.SHORT);
        for (int i = 0; i <= batch; i++) {
            if (filled[i] == 0) continue;
            // the whole block even when it is half empty: less than the shader declares may not be bound
            pass.setUniform(BLOCK, buffers[turn].slice((long) i * BATCH_BYTES, BATCH_BYTES));
            pass.drawIndexed(0, 0, 72, filled[i]);
        }
    }
}
