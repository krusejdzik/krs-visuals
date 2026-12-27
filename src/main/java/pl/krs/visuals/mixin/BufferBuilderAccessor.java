package pl.krs.visuals.mixin;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.util.BufferAllocator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** For {@link pl.krs.visuals.render.Recorded}, which writes thousands of finished corners at once. */
@Mixin(BufferBuilder.class)
public interface BufferBuilderAccessor {
    @Accessor("allocator") BufferAllocator krs$allocator();
    @Accessor("vertexFormat") VertexFormat krs$format();
    @Accessor("drawMode") VertexFormat.DrawMode krs$mode();
    @Accessor("vertexCount") int krs$count();
    @Accessor("vertexCount") void krs$count(int n);
    @Accessor("vertexPointer") void krs$last(long pointer);
    @Invoker("ensureBuilding") void krs$check();
    @Invoker("endVertex") void krs$end();
}
