package pl.krs.visuals.mixin;

import net.minecraft.client.util.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** A small window that never takes the keyboard from the user. */
@Mixin(Window.class)
abstract class QuietWindow {
    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J", remap = false))
    private long quiet(int w, int h, CharSequence t, long a, long b) {
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, 0);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, 0);
        return GLFW.glfwCreateWindow(w, h, t, a, b);
    }
}
