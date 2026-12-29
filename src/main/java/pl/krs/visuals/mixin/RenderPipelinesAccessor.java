package pl.krs.visuals.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gl.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderPipelines.class)
public interface RenderPipelinesAccessor {
    @Accessor("POSITION_COLOR_SNIPPET")
    static RenderPipeline.Snippet krs$positionColor() { throw new AssertionError(); }

    @Accessor("FOG_SNIPPET")
    static RenderPipeline.Snippet krs$fog() { throw new AssertionError(); }

    @Accessor("GLOBALS_SNIPPET")
    static RenderPipeline.Snippet krs$globals() { throw new AssertionError(); }

    @Accessor("TRANSFORMS_AND_PROJECTION_SNIPPET")
    static RenderPipeline.Snippet krs$transforms() { throw new AssertionError(); }
}
