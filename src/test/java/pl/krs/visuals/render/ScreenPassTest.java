package pl.krs.visuals.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScreenPassTest {
    /** A pass left waiting would be drawn over the next frame, also over another world or the menu. */
    @Test void aFailedEffectLeavesNothingForTheNextFrame() throws Exception {
        var pending = ScreenPass.class.getDeclaredField("pending");
        pending.setAccessible(true);
        var pipeline = RenderPipeline.builder().withLocation("pipeline/test").withVertexShader("core/screen").withFragmentShader("core/screen")
                .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES).build();
        assertThrows(IllegalStateException.class, () -> ScreenPass.run(null, view -> {
            try { pending.set(null, pipeline); } catch (IllegalAccessException e) { throw new AssertionError(e); }
            throw new IllegalStateException("effect");
        }));
        assertNull(pending.get(null));
        // with nothing waiting the graphics card is not touched at all
        assertDoesNotThrow(() -> ScreenPass.run(null, view -> {}));
    }
}
