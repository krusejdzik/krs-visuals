package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.memory.ObjectAllocator;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.effect.SwordTrail;
import pl.krs.visuals.render.ScreenPass;

/** The world is finished here, the hand comes next. */
@Mixin(GameRenderer.class)
public abstract class AfterWorldMixin {
    @WrapOperation(method = "renderWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/util/memory/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"))
    private void krs$afterWorld(WorldRenderer world, ObjectAllocator allocator, RenderTickCounter ticks, boolean outline, Camera camera, Matrix4f rotation,
                                Matrix4f projection, Matrix4f culling, GpuBufferSlice fog, Vector4f fogColor, boolean thick, Operation<Void> original) {
        ScreenPass.beginWorld(projection);
        SwordTrail.world(true);
        try {
            original.call(world, allocator, ticks, outline, camera, rotation, projection, culling, fog, fogColor, thick);
        } finally {
            SwordTrail.world(false);
        }
        ScreenPass.afterWorld(rotation, projection, camera.getCameraPos());
    }
}
