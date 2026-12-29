package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.ShieldEntityModel;
import net.minecraft.client.render.item.model.special.ShieldModelRenderer;
import net.minecraft.client.render.model.ModelBaker;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteHolder;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.ComponentMap;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BannerPatternsComponent;
import net.minecraft.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.sugar.Local;
import pl.krs.visuals.effect.ShieldColour;

@Mixin(ShieldModelRenderer.class)
public abstract class ShieldColourMixin {
    @Unique private static final String RENDER = "render(Lnet/minecraft/component/ComponentMap;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;IIZI)V";

    @Shadow @Final private SpriteHolder spriteHolder;
    @Shadow @Final private ShieldEntityModel model;

    @WrapOperation(method = RENDER,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModelPart(Lnet/minecraft/client/model/ModelPart;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IILnet/minecraft/client/texture/Sprite;ZZILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;I)V"))
    private void krs$wood(OrderedRenderCommandQueue queue, ModelPart part, MatrixStack m, RenderLayer layer, int light, int overlay, Sprite sprite, boolean sheeted, boolean glint, int tint, ModelCommandRenderer.CrumblingOverlayCommand cracks, int outline, Operation<Void> game, @Local(argsOnly = true) ItemDisplayContext where) {
        game.call(queue, part, m, layer, light, overlay, sprite, sheeted, glint, ShieldColour.under(ShieldColour.tint(where)), cracks, outline);
    }

    @Inject(method = RENDER, at = @At("HEAD"))
    private void krs$banner(ComponentMap data, ItemDisplayContext where, MatrixStack m, OrderedRenderCommandQueue queue, int light, int overlay, boolean glint, int outline, CallbackInfo ci) { ShieldColour.banner(ShieldColour.tint(where)); }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void krs$done(ComponentMap data, ItemDisplayContext where, MatrixStack m, OrderedRenderCommandQueue queue, int light, int overlay, boolean glint, int outline, CallbackInfo ci) { ShieldColour.banner(0); }

    @Inject(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;pop()V"))
    private void krs$coat(ComponentMap data, ItemDisplayContext where, MatrixStack m, OrderedRenderCommandQueue queue, int light, int overlay, boolean glint, int outline, CallbackInfo ci) {
        int tint = ShieldColour.tint(where);
        if (tint != 0 && data.get(DataComponentTypes.BASE_COLOR) == null && data.getOrDefault(DataComponentTypes.BANNER_PATTERNS, BannerPatternsComponent.DEFAULT).layers().isEmpty()) ShieldColour.coat(tint, model.getPlate(), ModelBaker.SHIELD_BASE_NO_PATTERN.getAtlasId(), spriteHolder.getSprite(ModelBaker.SHIELD_BASE_NO_PATTERN), m, queue, light);
    }
}
