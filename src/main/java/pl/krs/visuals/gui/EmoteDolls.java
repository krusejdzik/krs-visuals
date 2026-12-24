package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import pl.krs.visuals.effect.EmoteMoves;

import java.util.ArrayList;
import java.util.List;

/** Small figures in the player's skin, each in its own emote. Every one drawn in a frame needs a model of its own, because they are painted later. */
final class EmoteDolls {
    private final List<PlayerEntityModel> wide = new ArrayList<>(), slim = new ArrayList<>();
    private int used;

    void frame() { used = 0; }

    private PlayerEntityModel model(boolean thin) {
        List<PlayerEntityModel> l = thin ? slim : wide;
        while (l.size() <= used) {
            var models = MinecraftClient.getInstance().getLoadedEntityModels();
            l.add(new PlayerEntityModel(models.getModelPart(thin ? new EntityModelLayer(Identifier.ofVanilla("player_slim"), "main") : EntityModelLayers.PLAYER), thin));
        }
        return l.get(used++);
    }

    /** The figure stands in the middle of the rectangle; tall is the height of a standing one in GUI pixels, turn in degrees. */
    void draw(DrawContext c, SkinTextures skin, int emote, double t, float x, float y, float w, float h, float tall, float turn) {
        PlayerEntityModel m = model(skin.model() == PlayerSkinType.SLIM);
        EmoteMoves.pose(m, emote, t);
        float scale = tall / 2f;
        // the picture stands on the lower edge; it is lifted so that its own middle is in the middle
        m.getRootPart().originY -= 16 * (h / 2f / scale - EmoteMoves.middle(emote));
        c.addPlayerSkin(m, skin.body().texturePath(), scale, -6, 18 + turn, -(h / 2f / scale), Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h));
    }
}
