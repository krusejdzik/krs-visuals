package pl.krs.visuals.bridge;

import net.minecraft.world.biome.Biome;
import org.joml.Vector4f;
import pl.krs.visuals.render.ScreenPass;

import java.util.List;

/** Weather and sky information for water and menus. Never writes to the world. */
public interface WorldBridge {
    float rain(float real);
    Vector4f sun(Vector4f destination);
    List<String> skies();
    int sky();

    Biome.Precipitation precipitation(Biome.Precipitation actual);
    int skyBase();
    int dayMode();
    int[] colours();
    float light();
    float amount();
    boolean falling();
    float clouds();
    float dayLight();

    /** False also at zero strength, under water, in blindness and in dimensions without a sun: then there is nothing to draw. */
    boolean livingLight();
    /** Only after {@link #livingLight} has been true in the same frame. */
    void drawLivingLight(ScreenPass.View view);
    boolean greyscale();
    void drawGreyscale(ScreenPass.View view);
}
