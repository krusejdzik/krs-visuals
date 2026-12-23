package pl.krs.visuals.preview;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.recipebook.ClientRecipeBook;
import net.minecraft.stat.StatHandler;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

/** The two figures of the stage. They are never ticked by the game: the scene moves them itself. */
final class Actors {
    private static int nextId = -900_000;

    private Actors() {}

    static final class Me extends ClientPlayerEntity {
        private final PlayerListEntry entry;

        Me(StageWorld w) {
            super(MinecraftClient.getInstance(), w, w.handler, new StatHandler(), new ClientRecipeBook(), PlayerInput.DEFAULT, false);
            entry = new PlayerListEntry(MinecraftClient.getInstance().getGameProfile(), false);
            dataTracker.set(PLAYER_MODE_CUSTOMIZATION_ID, (byte) 127);
            setId(nextId--);
        }

        @Override protected PlayerListEntry getPlayerListEntry() { return entry; }
        @Override public boolean shouldRenderName() { return false; }
        void swing() { handSwinging = true; handSwingTicks = -1; }
        void step(Vec3d to, float yaw, float head, float pitch) { place(this, to, yaw, head, pitch); tickHandSwing(); ticksSinceLastAttack++; ticksSinceHandEquipping++; }
    }

    static final class Foe extends OtherClientPlayerEntity {
        private static final GameProfile PROFILE = new GameProfile(new UUID(0, 3), "KRS");

        Foe(StageWorld w) {
            super(w, PROFILE);
            dataTracker.set(PLAYER_MODE_CUSTOMIZATION_ID, (byte) 127);
            setId(nextId--);
        }

        @Override protected PlayerListEntry getPlayerListEntry() { return null; }
        @Override public boolean shouldRenderName() { return false; }
        void step(Vec3d to, float yaw) {
            place(this, to, yaw, yaw, 0);
            if (hurtTime > 0) hurtTime--;
            if (isDead()) deathTime = Math.min(20, deathTime + 1);
        }
    }

    private static void place(AbstractClientPlayerEntity p, Vec3d to, float yaw, float head, float pitch) {
        p.age++;
        p.resetPosition();
        p.lastBodyYaw = p.bodyYaw;
        p.lastHeadYaw = p.headYaw;
        p.lastHandSwingProgress = p.handSwingProgress;
        Vec3d by = to.subtract(p.getEntityPos());
        p.setPosition(to);
        p.setVelocity(by);
        p.setYaw(head);
        p.setPitch(pitch);
        p.headYaw = head;
        p.bodyYaw = yaw;
        p.limbAnimator.updateLimbs((float) Math.min(1, by.horizontalLength() * 4), 0.4f, 1);
        p.getState().tick(to, by);
        p.getState().addDistanceMoved((float) by.horizontalLength() * 0.6f);
        p.getState().tickMovement(p.isOnGround() ? (float) Math.min(0.1, by.horizontalLength()) : 0);
    }
}
