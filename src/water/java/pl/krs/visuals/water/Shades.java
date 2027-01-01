package pl.krs.visuals.water;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.Biome;
import pl.krs.visuals.render.Around;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * What the water of each biome is like: the colour of its depth, how far one sees in it and how high its waves are. A small picture of the land around
 * (four blocks a point), so that a clear river runs into a brown swamp without a line.
 */
public final class Shades {
    /** clear: 1 is ordinary, 2 twice as far; waves the same. */
    record Shade(float r, float g, float b, float clear, float waves) {}

    private static final int N = 64, ORDINARY = 0x3F76E4;
    private static final Map<Biome, Shade> known = new IdentityHashMap<>();
    private static final int[] points = new int[N * N];
    private static java.nio.ByteBuffer picture;
    private static boolean changed;
    private static ClientWorld world;
    private static int row, atX, atY, atZ;
    private static Shade here = of("", ORDINARY, 0.8f);

    private Shades() {}

    static void forget() {
        known.clear();
        world = null;
        here = of("", ORDINARY, 0.8f);
        changed = true;
        if (picture != null) {
            org.lwjgl.system.MemoryUtil.memFree(picture);
            picture = null;
        }
    }

    /** The texture holding the biome patch can expire while the water stays enabled. */
    private static long generation;

    static Shade of(String name, int water, float warmth) {
        if (name.contains("mangrove")) return new Shade(0.092f, 0.068f, 0.038f, 0.21f, 0.25f);
        if (name.contains("swamp") || name.contains("bayou") || name.contains("marsh")) return new Shade(0.074f, 0.070f, 0.036f, 0.20f, 0.22f);
        if (name.contains("lukewarm")) return new Shade(0.030f, 0.310f, 0.370f, 1.45f, 1.00f);
        if (name.contains("warm_ocean")) return new Shade(0.035f, 0.400f, 0.420f, 1.75f, 0.85f);
        if (name.contains("frozen_ocean")) return new Shade(0.060f, 0.190f, 0.245f, 0.85f, 0.60f);
        if (name.contains("deep") && name.contains("ocean")) return new Shade(0.016f, 0.115f, 0.205f, 1.15f, 1.50f);
        if (name.contains("cold_ocean")) return new Shade(0.028f, 0.140f, 0.190f, 0.90f, 1.35f);
        if (name.contains("ocean")) return new Shade(0.026f, 0.165f, 0.240f, 1.10f, 1.30f);
        if (name.contains("beach") || name.contains("shore")) return new Shade(0.045f, 0.245f, 0.275f, 1.15f, 1.00f);
        if (name.contains("frozen") || name.contains("snowy") || name.contains("ice_") || name.equals("grove")) return new Shade(0.060f, 0.205f, 0.250f, 0.95f, 0.40f);
        if (name.contains("jungle")) return new Shade(0.068f, 0.125f, 0.068f, 0.42f, 0.45f);
        if (name.contains("badlands")) return new Shade(0.235f, 0.125f, 0.060f, 0.34f, 0.50f);
        if (name.contains("desert") || name.contains("savanna")) return new Shade(0.150f, 0.170f, 0.105f, 0.55f, 0.55f);
        if (name.contains("meadow") || name.contains("cherry") || name.contains("peaks") || name.contains("windswept") || name.contains("lush")) return new Shade(0.045f, 0.290f, 0.310f, 1.25f, 0.45f);
        // peat colours the water of old needle woods like tea
        if (name.contains("old_growth") && name.contains("taiga")) return new Shade(0.085f, 0.105f, 0.060f, 0.60f, 0.45f);
        if (name.contains("taiga")) return new Shade(0.045f, 0.155f, 0.150f, 0.80f, 0.50f);
        if (name.contains("dark_forest")) return new Shade(0.045f, 0.130f, 0.095f, 0.60f, 0.40f);
        if (name.contains("pale_garden")) return new Shade(0.105f, 0.130f, 0.130f, 0.50f, 0.30f);
        if (name.contains("river")) return new Shade(0.058f, 0.170f, 0.172f, 0.80f, 0.70f);
        // a biome of somebody else: its own colour, as water would show it
        if (water != ORDINARY && water != 0) return new Shade((water >> 16 & 255) / 255f * 0.30f, (water >> 8 & 255) / 255f * 0.36f, (water & 255) / 255f * 0.32f, 0.8f, 0.6f);
        return warmth < 0.15f ? new Shade(0.060f, 0.205f, 0.250f, 0.95f, 0.40f) : new Shade(0.052f, 0.178f, 0.205f, 0.95f, 0.55f);
    }

    private static Shade of(RegistryEntry<Biome> e) {
        Shade s = known.get(e.value());
        if (s == null) known.put(e.value(), s = of(e.getKey().map(k -> k.getValue().getPath()).orElse(""), e.value().getWaterColor() & 0xFFFFFF, e.value().getTemperature()));
        return s;
    }

    /** A few rows per tick; everything at once in a new place. */
    public static void tick(ClientWorld w, Vec3d camera) {
        int x = MathHelper.floor(camera.x) >> 2, y = MathHelper.floor(camera.y) >> 2, z = MathHelper.floor(camera.z) >> 2;
        boolean all = w != world || Math.abs(x - atX) > 16 || Math.abs(z - atZ) > 16 || Math.abs(y - atY) > 4;
        if (w != world) known.clear();
        world = w;
        here = of(w.getBiomeForNoiseGen(x, y, z));
        for (int i = 0; i < (all ? N : 5); i++) {
            row = (row + 1) % N;
            int wz = z - N / 2 + row;
            for (int k = 0; k < N; k++) {
                int wx = x - N / 2 + k;
                Shade s = of(w.getBiomeForNoiseGen(wx, y, wz));
                int c = Math.round(s.clear * 127) << 24 | Math.round(s.b * 510) << 16 | Math.round(s.g * 510) << 8 | Math.round(s.r * 510), at = (wz & N - 1) * N + (wx & N - 1);
                if (points[at] == c) continue;
                points[at] = c;
                changed = true;
            }
        }
        if (all) { atX = x; atY = y; atZ = z; }
    }

    /** Before drawing: the new points, if there are any. */
    static void update() {
        if (!changed && generation == Around.generation()) return;
        generation = Around.generation();
        if (picture == null) picture = org.lwjgl.system.MemoryUtil.memAlloc(N * N * 4);
        picture.clear();
        picture.asIntBuffer().put(points);
        changed = !Around.shades(picture);
    }

    /** Additional attenuation only. Even clear tropical water keeps the game's own fog. */
    static float silt(boolean biomes, float clarity) {
        return silt(biomes ? here.clear : 1f, clarity);
    }

    static float silt(float clear, float clarity) {
        return Math.clamp((1.1f - clear * clarity) * 1.25f, 0, 1);
    }

    static Shade here() { return here; }
    public static float waves() { return here.waves; }
}
