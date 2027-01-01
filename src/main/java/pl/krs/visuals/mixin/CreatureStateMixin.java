package pl.krs.visuals.mixin;

import net.minecraft.client.model.Model;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import pl.krs.visuals.render.Creatures;

@Mixin(LivingEntityRenderState.class)
public abstract class CreatureStateMixin implements Creatures.Figure {
    @Unique private int krs$number;
    @Unique private Model<?> krs$body, krs$cover;

    @Override public int krs$number() { return krs$number; }
    @Override public void krs$number(int number) { krs$number = number; }
    @Override public Model<?> krs$model(boolean cover) { return cover ? krs$cover : krs$body; }
    @Override public void krs$model(boolean cover, Model<?> model) { if (cover) krs$cover = model; else krs$body = model; }
}
