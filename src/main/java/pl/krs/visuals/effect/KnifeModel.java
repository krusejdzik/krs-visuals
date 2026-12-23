package pl.krs.visuals.effect;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.TextureTransform;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.mixin.RenderLayerInvoker;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.io.DataInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A knife built in Blender (scripts/knives), smooth unlike everything else in the mod, drawn with shaders/core/knife.
 * Units are centimetres: x to the tip, y to the spine, z across; the origin is the middle of the palm.
 */
final class KnifeModel {
    private static final Identifier SHADER = Identifier.of("krsvisuals", "core/knife");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/knife"))
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .withSampler("Sampler0")
            .withSampler("Sampler2")
            .withSampler("Finish")
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.TRIANGLES)
            .build();
    /** What the shader has to know: rotation from the eye to the world, wear, time, gloss, shift of the pattern. */
    static final Matrix4f LOOK = new Matrix4f();
    private static final TextureTransform TRANSFORM = new TextureTransform("krs_knife", () -> LOOK);

    /** A piece that moves by itself. */
    static final class Part {
        String name;
        float px, py;
        float[] at, normal, uv;
        int[] finish, material;
        char[] corners;
    }

    private static final Map<String, KnifeModel> LOADED = new HashMap<>();
    private static final Map<String, RenderLayer> LAYERS = new HashMap<>();
    private static float[] moved = new float[0];

    final List<Part> parts = new ArrayList<>();

    static KnifeModel of(String name) {
        return LOADED.computeIfAbsent(name, n -> {
            KnifeModel m = new KnifeModel();
            try (InputStream in = KnifeModel.class.getResourceAsStream("/assets/krsvisuals/knife/" + n + ".bin")) { m.read(new DataInputStream(new java.io.ByteArrayInputStream(in.readAllBytes()))); }
            catch (Exception e) { KrsVisuals.LOGGER.error("Knife {} could not be read", n, e); m.parts.clear(); }
            return m;
        });
    }

    static RenderLayer layer(String knife, String finish) {
        return LAYERS.computeIfAbsent(knife + "/" + finish, k -> RenderLayerInvoker.krs$of("krs_knife_" + k, RenderSetup.builder(PIPELINE)
                .texture("Sampler0", Identifier.of("krsvisuals", "textures/knife/shade_" + knife + ".png"), () -> RenderSystem.getSamplerCache().get(FilterMode.LINEAR))
                .texture("Finish", Identifier.of("krsvisuals", "textures/knife/" + finish + ".png"), () -> RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR))
                .useLightmap().textureTransform(TRANSFORM).expectedBufferSize(1 << 20).build()));
    }

    private void read(DataInputStream in) throws java.io.IOException {
        in.readInt();
        for (int n = in.readUnsignedByte(); n > 0; n--) {
            Part p = new Part();
            p.name = new String(in.readNBytes(in.readUnsignedByte()), java.nio.charset.StandardCharsets.US_ASCII);
            p.px = in.readFloat(); p.py = in.readFloat();
            int v = in.readInt(), c = in.readInt();
            p.at = new float[v * 3]; p.normal = new float[v * 3]; p.uv = new float[v * 2]; p.finish = new int[v]; p.material = new int[v];
            for (int i = 0; i < v; i++) {
                for (int k = 0; k < 3; k++) p.at[i * 3 + k] = in.readFloat();
                for (int k = 0; k < 3; k++) p.normal[i * 3 + k] = in.readShort() / 32767f;
                p.uv[i * 2] = in.readUnsignedShort() / 65535f; p.uv[i * 2 + 1] = in.readUnsignedShort() / 65535f;
                p.finish[i] = in.readUnsignedShort() | in.readUnsignedShort() << 16;
                p.material[i] = in.readUnsignedByte();
            }
            p.corners = new char[c];
            for (int i = 0; i < c; i++) p.corners[i] = (char) in.readUnsignedShort();
            parts.add(p);
        }
    }

    /** eye: the eye is the origin of m, so faces turned away can be left out. flags and enchanted go to the shader. */
    static void draw(Part p, Matrix4f m, VertexConsumer vc, int flags, boolean enchanted, int light, boolean eye) {
        int n = p.at.length / 3;
        if (moved.length < n * 6) moved = new float[n * 6];
        float[] o = moved, a = p.at, b = p.normal;
        float xx = m.m00(), xy = m.m01(), xz = m.m02(), yx = m.m10(), yy = m.m11(), yz = m.m12(), zx = m.m20(), zy = m.m21(), zz = m.m22(), tx = m.m30(), ty = m.m31(), tz = m.m32();
        float k = 1 / (float) Math.sqrt(xx * xx + xy * xy + xz * xz);
        boolean mirrored = m.determinant3x3() < 0;
        for (int i = 0, q = 0, w = 0; i < n; i++, q += 3, w += 6) {
            float x = a[q], y = a[q + 1], z = a[q + 2];
            o[w] = xx * x + yx * y + zx * z + tx; o[w + 1] = xy * x + yy * y + zy * z + ty; o[w + 2] = xz * x + yz * y + zz * z + tz;
            x = b[q] * k; y = b[q + 1] * k; z = b[q + 2] * k;
            o[w + 3] = xx * x + yx * y + zx * z; o[w + 4] = xy * x + yy * y + zy * z; o[w + 5] = xz * x + yz * y + zz * z;
        }
        int color = 0xFF000000 | flags << 8 | (enchanted ? 1 : 0);
        for (int i = 0; i < p.corners.length; i += 3) {
            int u = p.corners[i], v = p.corners[i + 1], w = p.corners[i + 2];
            if (eye) {
                float ax = o[u * 6], ay = o[u * 6 + 1], az = o[u * 6 + 2], bx = o[v * 6] - ax, by = o[v * 6 + 1] - ay, bz = o[v * 6 + 2] - az, cx = o[w * 6] - ax, cy = o[w * 6 + 1] - ay, cz = o[w * 6 + 2] - az;
                float away = (by * cz - bz * cy) * ax + (bz * cx - bx * cz) * ay + (bx * cy - by * cx) * az;
                if (mirrored ? away < 0 : away > 0) continue;
            }
            corner(p, vc, u, color, light); corner(p, vc, v, color, light); corner(p, vc, w, color, light);
        }
    }

    private static void corner(Part p, VertexConsumer vc, int i, int color, int light) {
        int w = i * 6;
        vc.vertex(moved[w], moved[w + 1], moved[w + 2], color | p.material[i] << 16, p.uv[i * 2], p.uv[i * 2 + 1], p.finish[i], light, moved[w + 3], moved[w + 4], moved[w + 5]);
    }
}
