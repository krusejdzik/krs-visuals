package pl.krs.visuals.mixin;

import net.minecraft.client.gui.hud.ChatHud;
import org.joml.Matrix3x2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.ChatPlace;

/** The one place where the chat sets its scale: used for drawing, for hovering and for clicks. */
@Mixin(ChatHud.class)
public abstract class ChatPlaceMixin {
    @Inject(method = "method_75801", at = @At("HEAD"))
    private static void krs$move(float scale, Matrix3x2f pose, CallbackInfo ci) { ChatPlace.move(pose); }
}
