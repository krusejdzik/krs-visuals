package pl.krs.visuals.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.LiveEdit;
import pl.krs.visuals.effect.Ride;

/** The film camera of the live edit. It stays as close to the player as the game's own third-person view and never goes through walls. */
@Mixin(Camera.class)
public abstract class EditCameraMixin {
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f horizontalPlane;
    @Shadow @Final private Vector3f verticalPlane;
    @Shadow @Final private Vector3f diagonalPlane;

    @Shadow protected abstract void setPos(Vec3d pos);
    @Shadow public abstract Vec3d getCameraPos();
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void krs$film(World world, Entity entity, boolean third, boolean front, float tickDelta, CallbackInfo ci) {
        LiveEdit.Shot s = LiveEdit.camera(entity, third, tickDelta);
        if (s == null) {
            double drop = third && entity == net.minecraft.client.MinecraftClient.getInstance().player ? Ride.drop(tickDelta) : 0;
            if (drop < 0) setPos(Ride.lower(getCameraPos(), drop));
            return;
        }
        setPos(s.pos());
        setRotation(s.yaw(), s.pitch());
        Quaternionf roll = new Quaternionf().rotationAxis((float) Math.toRadians(s.roll()), horizontalPlane);
        rotation.premul(roll);
        verticalPlane.rotate(roll);
        diagonalPlane.rotate(roll);
    }
}
