package pl.krs.visuals.mixin;

import net.minecraft.client.render.item.ItemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemRenderState.class)
public interface ItemLayersAccessor {
    @Accessor("layers")
    ItemRenderState.LayerRenderState[] krs$layers();
}
