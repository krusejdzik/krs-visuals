package pl.krs.visuals.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.SpecialGuiElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import pl.krs.visuals.effect.EmoteMoves;

/** Small figures in the player's skin, each in its own emote. A figure that stands still is painted once and its picture stays until something about it changes. */
public final class EmoteDolls {
    private EmoteDolls() {}

    public static void init() { SpecialGuiElementRegistry.register(c -> new Painter(c.vertexConsumers())); }

    /** The figure stands in the middle of the rectangle; tall is the height of a standing one in GUI pixels, turn in degrees. */
    static void draw(DrawContext c, SkinTextures skin, int emote, double t, float x, float y, float w, float h, float tall, float turn) {
        float scale = tall / 2f;
        c.state.addSpecialElement(new Doll(skin.model() == PlayerSkinType.SLIM, skin.body().texturePath(), emote, t, h / 2f / scale, 18 + turn, scale,
                Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h), c.scissorStack.peekLast()));
    }

    /** pivot is the middle of the picture, in blocks above its lower edge. */
    private record Doll(boolean thin, Identifier skin, int emote, double t, float pivot, float turn, float scale, int x1, int y1, int x2, int y2, ScreenRect scissorArea) implements SpecialGuiElementRenderState {
        @Override public ScreenRect bounds() { return SpecialGuiElementRenderState.createBounds(x1, y1, x2, y2, scissorArea); }

        /** The same picture, wherever on the screen it lies; its size is compared by the game. */
        boolean like(Doll o) { return o != null && thin == o.thin && emote == o.emote && t == o.t && pivot == o.pivot && turn == o.turn && scale == o.scale && skin.equals(o.skin); }
    }

    /** The game's painter of a figure on a screen; Fabric keeps one for every figure seen at once, in the same order each frame. */
    private static final class Painter extends SpecialGuiElementRenderer<Doll> {
        private static PlayerEntityModel wide, slim;
        private static Object made;
        private Doll last;
        private Object pixels;
        private int zoom;

        Painter(VertexConsumerProvider.Immediate consumers) { super(consumers); }

        @Override public Class<Doll> getElementClass() { return Doll.class; }
        @Override protected String getName() { return "krsvisuals emote"; }

        /** The skin itself may change under the same name. */
        private static Object pixels(Doll d) { return MinecraftClient.getInstance().getTextureManager().getTexture(d.skin).getGlTexture(); }
        private static int zoom() { return MinecraftClient.getInstance().getWindow().getScaleFactor(); }

        @Override protected boolean shouldBypassScaling(Doll d) { return d.like(last) && zoom == zoom() && pixels == pixels(d); }

        private static PlayerEntityModel model(boolean thin) {
            var models = MinecraftClient.getInstance().getLoadedEntityModels();
            if (made != models) { made = models; wide = slim = null; }
            PlayerEntityModel m = thin ? slim : wide;
            if (m != null) return m;
            m = new PlayerEntityModel(models.getModelPart(thin ? new EntityModelLayer(Identifier.ofVanilla("player_slim"), "main") : EntityModelLayers.PLAYER), thin);
            if (thin) slim = m; else wide = m;
            return m;
        }

        @Override
        protected void render(Doll d, MatrixStack matrices) {
            MinecraftClient mc = MinecraftClient.getInstance();
            PlayerEntityModel m = model(d.thin);
            EmoteMoves.pose(m, d.emote, d.t);
            // the picture stands on the lower edge; it is lifted so that its own middle is in the middle
            m.getRootPart().originY -= 16 * (d.pivot - EmoteMoves.middle(d.emote));
            mc.gameRenderer.getDiffuseLighting().setShaderLights(DiffuseLighting.Type.PLAYER_SKIN);
            var view = RenderSystem.getModelViewStack();
            view.pushMatrix();
            view.rotateAround(RotationAxis.POSITIVE_X.rotationDegrees(-6), 0, d.scale * zoom() * d.pivot, 0);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-d.turn));
            matrices.translate(0, -1.6010001f, 0);
            m.render(matrices, vertexConsumers.getBuffer(m.getLayer(d.skin)), LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
            vertexConsumers.draw();
            view.popMatrix();
            last = d;
            zoom = zoom();
            pixels = pixels(d);
        }
    }
}
