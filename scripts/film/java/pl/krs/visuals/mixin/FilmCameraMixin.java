package pl.krs.visuals.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.dev.Film;

@Mixin(value = Camera.class, priority = 2000)
abstract class FilmCameraMixin {
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f horizontalPlane;
    @Shadow @Final private Vector3f verticalPlane;
    @Shadow @Final private Vector3f diagonalPlane;
    @Shadow protected abstract void setPos(Vec3d pos);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void film(World world, Entity entity, boolean third, boolean front, float td, CallbackInfo ci) {
        Film.Cam c = Film.camera(td);
        if (c == null) return;
        Vec3d d = c.target().subtract(c.eye());
        setPos(c.eye());
        setRotation((float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
        if (c.roll() == 0) return;
        Quaternionf roll = new Quaternionf().rotationAxis((float) Math.toRadians(c.roll()), horizontalPlane);
        rotation.premul(roll);
        verticalPlane.rotate(roll);
        diagonalPlane.rotate(roll);
    }
}
