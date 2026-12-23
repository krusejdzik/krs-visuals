package pl.krs.visuals.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
    @Final @Mutable @Accessor("camera") void krs$camera(Camera c);
    @Accessor("fogRenderer") FogRenderer krs$fog();
    @Invoker("getFov") float krs$fov(Camera c, float tickDelta, boolean changing);
}
