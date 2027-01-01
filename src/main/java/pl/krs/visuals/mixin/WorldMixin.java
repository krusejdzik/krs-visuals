package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.world.Ambience;

@Mixin(World.class)
public abstract class WorldMixin {
    @ModifyReturnValue(method = {"getRainGradient", "getThunderGradient"}, at = @At("RETURN"))
    private float krs$gradient(float strength) {
        return strength != 0 && (Object) this instanceof ClientWorld && Ambience.clearWeather() ? 0f : strength;
    }

    @ModifyReturnValue(method = {"isRaining", "isThundering"}, at = @At("RETURN"))
    private boolean krs$weather(boolean wet) {
        return wet && !((Object) this instanceof ClientWorld && Ambience.clearWeather());
    }
}
