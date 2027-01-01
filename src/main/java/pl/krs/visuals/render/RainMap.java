package pl.krs.visuals.render;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;

/** Remembers for 4x4 columns whether rain falls there; asking the biome for every block made frames stutter. */
final class RainMap {
    private static final Long2ByteOpenHashMap KNOWN = new Long2ByteOpenHashMap();
    private static final Biome.Precipitation[] KINDS = Biome.Precipitation.values();
    private static ClientWorld world;
    private static long madeAt;

    private RainMap() {}

    static void clear() { KNOWN.clear(); world = null; }

    /** What the biome says, before the effects have their word. */
    static Biome.Precipitation kind(ClientWorld w, BlockPos pos) {
        long now = System.nanoTime();
        if (w != world || KNOWN.size() > 20000 || now - madeAt > 10_000_000_000L) {
            KNOWN.clear();
            world = w;
            madeAt = now;
        }
        long key = BlockPos.asLong(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2);
        byte known = KNOWN.get(key);
        if (known == 0) {
            Biome biome = w.getBiomeForNoiseGen(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2).value();
            known = (byte) (biome.getPrecipitation(pos, w.getSeaLevel()).ordinal() + 1);
            // an unloaded chunk has no real biome yet
            if (w.getChunkManager().isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) KNOWN.put(key, known);
        }
        return KINDS[known - 1];
    }
}
