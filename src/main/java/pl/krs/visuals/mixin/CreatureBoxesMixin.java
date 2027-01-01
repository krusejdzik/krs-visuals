package pl.krs.visuals.mixin;

import net.minecraft.client.render.OutlineVertexConsumerProvider;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.render.Creatures;

/** Here the game has just posed a model and drawn it. Reading it now costs no second pose, and animations never notice. */
@Mixin(ModelCommandRenderer.class)
public abstract class CreatureBoxesMixin {
    @Inject(method = "render(Lnet/minecraft/client/render/command/OrderedRenderCommandQueueImpl$ModelCommand;Lnet/minecraft/client/render/RenderLayer;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/client/render/OutlineVertexConsumerProvider;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;)V", at = @At("RETURN"))
    private <S> void krs$boxes(OrderedRenderCommandQueueImpl.ModelCommand<S> command, RenderLayer layer, VertexConsumer vertices, OutlineVertexConsumerProvider outlines, VertexConsumerProvider.Immediate crumbling, CallbackInfo ci) {
        Creatures.see(command.model(), command.state(), command.matricesEntry());
    }
}
