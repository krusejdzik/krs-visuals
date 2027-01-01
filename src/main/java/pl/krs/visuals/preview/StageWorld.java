package pl.krs.visuals.preview;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientConnectionState;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.session.telemetry.TelemetrySender;
import net.minecraft.client.session.telemetry.WorldSession;
import net.minecraft.client.world.ClientChunkLoadProgress;
import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.packet.Packet;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryLoader;
import net.minecraft.registry.ServerDynamicRegistryType;
import net.minecraft.registry.tag.TagGroupLoader;
import net.minecraft.resource.LifecycledResourceManagerImpl;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.VanillaDataPackProvider;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.server.ServerLinks;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.ColorResolver;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.EmptyChunk;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.dimension.DimensionTypes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

/**
 * A world that exists only to show the effects in the panel: endless flat ground and nothing else. It is never sent to or received from anybody,
 * and it is not the world of the game; the preview puts it in place only while it moves or draws its own actors.
 */
public final class StageWorld extends ClientWorld {
    /** What the game reads from its own files before a world can be made. */
    record Files(DynamicRegistryManager.Immutable registries, List<Registry.PendingTagLoad<?>> tags) {}

    /** The kind of ground, by the distance run. */
    interface Ground { BlockState at(int x, int z); }

    final List<AbstractClientPlayerEntity> actors = new ArrayList<>();
    final List<Entity> extras = new ArrayList<>();
    /** Blocks standing on the ground. */
    final Map<BlockPos, BlockState> built = new HashMap<>();
    final ClientPlayNetworkHandler handler;
    Ground ground = (x, z) -> Blocks.GRASS_BLOCK.getDefaultState();
    private ClientChunkManager chunks;
    private WorldChunk chunk;

    /** Takes about a second, so not on the main thread. */
    static CompletableFuture<Files> load() {
        return CompletableFuture.supplyAsync(() -> {
            try (var files = new LifecycledResourceManagerImpl(ResourceType.SERVER_DATA, List.of(VanillaDataPackProvider.createDefaultPack()))) {
                var all = ServerDynamicRegistryType.createCombinedDynamicRegistries();
                var tags = TagGroupLoader.startReload(files, all.get(ServerDynamicRegistryType.STATIC));
                var known = TagGroupLoader.collectRegistries(all.getPrecedingRegistryManagers(ServerDynamicRegistryType.WORLDGEN), tags);
                var loaded = RegistryLoader.loadFromResource(files, known, RegistryLoader.DYNAMIC_REGISTRIES);
                return new Files(all.with(ServerDynamicRegistryType.WORLDGEN, loaded).getCombinedRegistryManager(), tags);
            }
        }, net.minecraft.util.Util.getMainWorkerExecutor());
    }

    static StageWorld create(Files f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var connection = new ClientConnection(NetworkSide.CLIENTBOUND); // never opened
        var state = new ClientConnectionState(new ClientChunkLoadProgress(), mc.getGameProfile(), new WorldSession(TelemetrySender.NOOP, false, null, null), f.registries, FeatureFlags.DEFAULT_ENABLED_FEATURES, null, null, null,
                Map.of(), new ChatHud.ChatState(List.of(), List.of(), List.of()), Map.of(), ServerLinks.EMPTY, Map.of(), false);
        return new StageWorld(new ClientPlayNetworkHandler(mc, connection, state), f);
    }

    private StageWorld(ClientPlayNetworkHandler handler, Files f) {
        super(handler, new Properties(Difficulty.PEACEFUL, false, true), World.OVERWORLD, f.registries.getOrThrow(RegistryKeys.DIMENSION_TYPE).getOrThrow(DimensionTypes.OVERWORLD), 2, 2,
                MinecraftClient.getInstance().worldRenderer, false, 0, 63);
        this.handler = handler;
        setTime(0, 18000, false);
        chunk = new EmptyChunk(this, new ChunkPos(0, 0), f.registries.getOrThrow(RegistryKeys.BIOME).getOrThrow(BiomeKeys.PLAINS)) {
            @Override public BlockState getBlockState(BlockPos p) { return StageWorld.this.getBlockState(p); }
            @Override public FluidState getFluidState(BlockPos p) { return Fluids.EMPTY.getDefaultState(); }
            @Override public int sampleHeightmap(Heightmap.Type type, int x, int z) { return -1; }
            @Override public boolean isEmpty() { return false; }
        };
        chunks = new ClientChunkManager(this, 2) {
            @Override public WorldChunk getChunk(int x, int z, ChunkStatus status, boolean create) { return chunk; }
            @Override public boolean isChunkLoaded(int x, int z) { return true; }
        };
    }

    @Override public BlockState getBlockState(BlockPos p) {
        if (p.getY() == -1) return ground.at(p.getX(), p.getZ());
        if (p.getY() < 0) return Blocks.DIRT.getDefaultState();
        BlockState b = built.get(p);
        return b == null ? Blocks.AIR.getDefaultState() : b;
    }

    @Override public FluidState getFluidState(BlockPos p) { return Fluids.EMPTY.getDefaultState(); }
    @Override public WorldChunk getChunk(int x, int z) { return chunk; }
    @Override public net.minecraft.world.chunk.Chunk getChunk(int x, int z, ChunkStatus status, boolean create) { return chunk; }
    @Override public boolean isChunkLoaded(int x, int z) { return true; }
    @Override public ClientChunkManager getChunkManager() { return chunks == null ? super.getChunkManager() : chunks; }
    @Override public int getTopY(Heightmap.Type type, int x, int z) { return 0; }
    @Override public int getLightLevel(LightType type, BlockPos p) { return p.getY() < 0 ? 0 : 15; }
    @Override public int getBaseLightLevel(BlockPos p, int darkness) { return 15; }
    @Override public int getColor(BlockPos p, ColorResolver what) { return 0xFF79C05A; }
    @Override public List<AbstractClientPlayerEntity> getPlayers() { return actors == null ? List.of() : actors; }
    @Override public void addEntity(Entity e) { extras.add(e); }
    @Override public Entity getEntityById(int id) {
        for (Entity e : actors) if (e.getId() == id) return e;
        return null;
    }
    @Override public List<Entity> getOtherEntities(Entity except, Box box, Predicate<? super Entity> fits) { return List.of(); }
    @Override public void sendPacket(Packet<?> packet) {}

    // the stage is silent: its scenes repeat all the time
    @Override public void playSoundClient(SoundEvent s, SoundCategory c, float volume, float pitch) {}
    @Override public void playSoundClient(double x, double y, double z, SoundEvent s, SoundCategory c, float volume, float pitch, boolean far) {}
    @Override public void playSoundFromEntityClient(Entity e, SoundEvent s, SoundCategory c, float volume, float pitch) {}
}
