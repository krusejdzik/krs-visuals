package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.client.render.item.KeyedItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.render.ItemIcon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Icons that shine are painted anew in every frame, and the game sends each of them to the graphics card on its own. Here all
 * the flat ones go together. Every icon has its own place in the picture of icons, so the result is the same to the pixel.
 */
@Mixin(GuiRenderer.class)
public abstract class ItemIconsMixin {
    @Shadow @Final private OrderedRenderCommandQueue commandQueue;
    @Shadow @Final private RenderDispatcher dispatcher;
    @Shadow @Final private VertexConsumerProvider.Immediate vertexConsumers;
    @Shadow private GpuTexture itemAtlasTexture;
    @Shadow private GpuTexture itemAtlasDepthTexture;

    @Unique private final List<ItemIcon> krs$icons = new ArrayList<>();
    /** Whether a model stays within its own place; asked once for each. */
    @Unique private final Map<Object, Boolean> krs$fits = new HashMap<>();

    @Unique
    private boolean krs$fits(KeyedItemRenderState s) {
        if (krs$fits.size() > 1000) krs$fits.clear();
        return krs$fits.computeIfAbsent(s.getModelKey(), k -> {
            var b = s.getModelBoundingBox();
            return b.minX >= -0.5001 && b.minY >= -0.5001 && b.maxX <= 0.5001 && b.maxY <= 0.5001;
        });
    }

    /** The place of an older icon that has to be wiped; the call that follows says whose it is. */
    @Unique private boolean krs$stale;
    @Unique private Runnable krs$wipe;

    @WrapOperation(method = "method_71055", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearColorAndDepthTextures(Lcom/mojang/blaze3d/textures/GpuTexture;ILcom/mojang/blaze3d/textures/GpuTexture;DIIII)V"))
    private void krs$later(CommandEncoder encoder, GpuTexture color, int clear, GpuTexture depth, double far, int x, int y, int w, int h, Operation<Void> now) {
        krs$stale = true;
        krs$wipe = () -> now.call(encoder, color, clear, depth, far, x, y, w, h);
    }

    @WrapOperation(method = "method_71055", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;prepareItemInitially(Lnet/minecraft/client/render/item/KeyedItemRenderState;Lnet/minecraft/client/util/math/MatrixStack;III)V"))
    private void krs$collect(GuiRenderer self, KeyedItemRenderState state, MatrixStack matrices, int x, int y, int size, Operation<Void> one) {
        if (state.isAnimated() && !state.isSideLit() && krs$fits(state)) krs$icons.add(new ItemIcon(state, x, y, size, krs$stale));
        else {
            if (krs$stale) krs$wipe.run();
            one.call(self, state, matrices, x, y, size);
        }
        krs$stale = false;
        krs$wipe = null;
    }

    /** Neighbours in one row are wiped with one call. */
    @Unique
    private void krs$wipeAll() {
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        int high = itemAtlasTexture.getHeight(0);
        for (int i = 0; i < krs$icons.size(); ) {
            ItemIcon a = krs$icons.get(i++);
            if (!a.stale()) continue;
            int end = a.x() + a.size();
            while (i < krs$icons.size() && krs$icons.get(i).stale() && krs$icons.get(i).y() == a.y() && krs$icons.get(i).x() == end) end += krs$icons.get(i++).size();
            encoder.clearColorAndDepthTextures(itemAtlasTexture, 0, itemAtlasDepthTexture, 1, a.x(), high - a.y() - a.size(), end - a.x(), a.size());
        }
    }

    @Inject(method = "prepareItemElements", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/state/GuiRenderState;forEachItemElement(Ljava/util/function/Consumer;)V", ordinal = 0, shift = At.Shift.AFTER))
    private void krs$together(CallbackInfo ci) {
        if (krs$icons.isEmpty()) return;
        krs$wipeAll();
        MinecraftClient.getInstance().gameRenderer.getDiffuseLighting().setShaderLights(DiffuseLighting.Type.ITEMS_FLAT);
        MatrixStack m = new MatrixStack();
        int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE, right = 0, bottom = 0;
        for (ItemIcon i : krs$icons) {
            m.push();
            m.translate(i.x() + i.size() / 2f, i.y() + i.size() / 2f, 0);
            m.scale(i.size(), -i.size(), i.size());
            i.state().render(m, commandQueue, 0xF000F0, OverlayTexture.DEFAULT_UV, 0);
            m.pop();
            left = Math.min(left, i.x()); top = Math.min(top, i.y()); right = Math.max(right, i.x() + i.size()); bottom = Math.max(bottom, i.y() + i.size());
        }
        krs$icons.clear();
        RenderSystem.enableScissorForRenderTypeDraws(left, itemAtlasTexture.getHeight(0) - bottom, right - left, bottom - top);
        dispatcher.render();
        vertexConsumers.draw();
        RenderSystem.disableScissorForRenderTypeDraws();
    }
}
