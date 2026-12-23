package pl.krs.visuals.gui;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import pl.krs.visuals.effect.CustomSkin;

import java.util.UUID;
import java.util.function.Supplier;

/** The player's own figure on screens outside a world, where there is no player yet. Looks after the mouse, breathes and waves. */
final class Doll {
    private final Supplier<SkinTextures> skin;
    private final PlayerEntityModel wide, slim;
    private float turn, nod;

    Doll() {
        MinecraftClient mc = MinecraftClient.getInstance();
        UUID id = mc.getSession().getUuidOrNull();
        skin = mc.getSkinProvider().supplySkinTextures(new GameProfile(id == null ? new UUID(0, 0) : id, mc.getSession().getUsername()), false);
        var models = mc.getLoadedEntityModels();
        wide = new PlayerEntityModel(models.getModelPart(EntityModelLayers.PLAYER), false);
        slim = new PlayerEntityModel(models.getModelPart(new EntityModelLayer(Identifier.ofVanilla("player_slim"), "main")), true);
    }

    /** The sheet with the skin worn now. */
    Identifier face() { return CustomSkin.apply(MinecraftClient.getInstance().getSession().getUsername(), skin.get()).body().texturePath(); }

    /** wave 0..1 raises the hand. */
    void draw(DrawContext c, float x, float y, float w, float h, double mx, double my, float wave, float dt) {
        MinecraftClient mc = MinecraftClient.getInstance();
        SkinTextures s = CustomSkin.apply(mc.getSession().getUsername(), skin.get());
        double time = System.nanoTime() / 1e9;
        float all = Math.max(1, mc.getWindow().getScaledWidth()), high = Math.max(1, mc.getWindow().getScaledHeight());
        turn = Ui.approach(turn, (float) Math.clamp((mx - (x + w / 2)) / all * 90, -55, 30), 5, dt);
        nod = Ui.approach(nod, (float) Math.clamp((my - (y + h * 0.25)) / high * -24, -14, 14), 5, dt);
        PlayerEntityModel m = s.model() == PlayerSkinType.SLIM ? slim : wide;
        float breath = (float) Math.sin(time * 1.5);
        m.rightArm.roll = 0.05f + 0.03f * breath + wave * (0.18f + 0.22f * (float) Math.sin(time * 9));
        m.leftArm.roll = -0.05f - 0.03f * breath;
        m.rightArm.pitch = 0.06f * (float) Math.sin(time * 1.1) - 2.7f * wave;
        m.leftArm.pitch = -0.06f * (float) Math.sin(time * 1.1);
        m.head.yaw = (float) Math.toRadians(turn * 0.35);
        m.head.pitch = (float) Math.toRadians(-nod * 0.8);
        c.addPlayerSkin(m, s.body().texturePath(), 0.97f * h / 2.125f, nod * 0.4f, 18 + turn, -1.0625f, (int) x, (int) y, (int) (x + w), (int) (y + h));
    }
}
