package pl.krs.visuals.mixin;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.krs.visuals.screen.LiveMode;

/** Every text goes through here to be measured and drawn: the chat, the player list, names above heads, the scoreboard and all menus. */
@Mixin(TextRenderer.class)
public abstract class LiveTextMixin {
    @ModifyVariable(method = {"prepare(Ljava/lang/String;FFIZI)Lnet/minecraft/client/font/TextRenderer$GlyphDrawable;", "getWidth(Ljava/lang/String;)I"}, at = @At("HEAD"), argsOnly = true)
    private String krs$plain(String s) { return LiveMode.text(s); }

    @ModifyVariable(method = {"prepare(Lnet/minecraft/text/OrderedText;FFIZZI)Lnet/minecraft/client/font/TextRenderer$GlyphDrawable;", "getWidth(Lnet/minecraft/text/OrderedText;)I",
            "drawWithOutline(Lnet/minecraft/text/OrderedText;FFIILorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"}, at = @At("HEAD"), argsOnly = true)
    private OrderedText krs$styled(OrderedText t) { return LiveMode.text(t); }

    @ModifyVariable(method = "getWidth(Lnet/minecraft/text/StringVisitable;)I", at = @At("HEAD"), argsOnly = true)
    private StringVisitable krs$whole(StringVisitable t) { return LiveMode.text(t); }
}
