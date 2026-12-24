package pl.krs.visuals.mixin;

import net.minecraft.client.model.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;

@Mixin(ModelPart.class)
public interface ModelPartChildrenAccessor {
    @Accessor("children") Map<String, ModelPart> krs$children();
    @Accessor("cuboids") List<ModelPart.Cuboid> krs$cuboids();
}
