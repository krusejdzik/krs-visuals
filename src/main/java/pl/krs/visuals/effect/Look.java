package pl.krs.visuals.effect;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerLikeEntity;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** What an entity is made of: pixels of the player's skin, or the colours found in a mob's texture. */
record Look(Identifier skin, int[] colors) {
    private static final int[] PLAIN = {0xFF8A8F98, 0xFF6F747D, 0xFFA7ABB3};
    private static final Map<Identifier, int[]> CACHE = new HashMap<>();
    /** Patches of a skin that are never transparent: x, y, width, height. */
    private static final int[][] SKIN = {{8, 8, 8, 8}, {20, 20, 8, 12}, {20, 20, 8, 12}, {4, 20, 4, 12}, {44, 20, 3, 12}, {20, 52, 4, 12}};

    static void forget() { CACHE.clear(); }

    static Look of(LivingEntity e) {
        if (e.isInvisible()) return new Look(null, PLAIN);
        if (e instanceof ClientPlayerLikeEntity p) return new Look(p.getSkin().body().texturePath(), PLAIN);
        try {
            Identifier id = texture(e);
            if (id == null) return new Look(null, PLAIN);
            if (CACHE.size() >= 512) return new Look(null, CACHE.getOrDefault(id, PLAIN));
            return new Look(null, CACHE.computeIfAbsent(id, Look::read));
        } catch (RuntimeException x) {
            return new Look(null, PLAIN);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Identifier texture(LivingEntity e) {
        var r = MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(e);
        if (!(r instanceof LivingEntityRenderer living)) return null;
        return living.getTexture((LivingEntityRenderState) living.getAndUpdateRenderState(e, 1f));
    }

    private static int[] read(Identifier id) {
        try (var in = MinecraftClient.getInstance().getResourceManager().open(id); NativeImage img = pl.krs.visuals.util.Png.texture(in, 4096)) {
            List<Integer> found = new ArrayList<>();
            Random r = new Random(7);
            for (int i = 0; i < 4000 && found.size() < 96; i++) {
                int c = img.getColorArgb(r.nextInt(img.getWidth()), r.nextInt(img.getHeight()));
                if (c >>> 24 > 200) found.add(c | 0xFF000000);
            }
            return found.isEmpty() ? PLAIN : found.stream().mapToInt(Integer::intValue).toArray();
        } catch (java.io.IOException x) {
            return PLAIN;
        }
    }

    /** Gives the piece a random bit of this look. */
    Debris.Piece dress(Debris.Piece p, Random r) {
        if (skin == null) { p.rgb = colors[r.nextInt(colors.length)]; return p; }
        int[] s = SKIN[r.nextInt(SKIN.length)];
        p.tex = skin;
        p.u = s[0] + r.nextInt(s[2]);
        p.v = s[1] + r.nextInt(s[3]);
        return p;
    }
}
