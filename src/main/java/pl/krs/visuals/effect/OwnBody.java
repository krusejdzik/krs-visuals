package pl.krs.visuals.effect;

import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.NumberSetting;

/** The own body seen when looking down in first person: the figure the game draws in the other views, without its head and the hands the game already shows. */
public class OwnBody extends Module {
    private final BoolSetting arms = add(new BoolSetting("Free arm", true));
    private final BoolSetting vehicle = add(new BoolSetting("In boats and on horses", true));
    private final NumberSetting back = add(new NumberSetting("Distance behind the eyes", 0.30, 0.15, 0.50, 0.05));

    /** The picture of the own figure for this frame, when it is seen from its own eyes. */
    private static EntityRenderState mine;
    private static boolean right, left;

    public OwnBody() { super("OwnBody", "Look down in first person and see your body.", Category.PLAYER); }

    /** Whether the figure is drawn although the view is from its eyes. */
    public static boolean shows() {
        OwnBody m = ModuleManager.get(OwnBody.class);
        var p = mc.player;
        if (m == null || !m.isEnabled() || p == null || ModuleManager.onStage() || !VisualUtil.firstPerson() || mc.getCameraEntity() != p) return false;
        if (p.isSpectator() || p.isSleeping() || p.isDead() || p.isGliding() || p.isUsingRiptide() || p.isInvisible() || p.hasVehicle() && !m.vehicle.isOn()) return false;
        return (p.getPose() == EntityPose.STANDING || p.getPose() == EntityPose.CROUCHING) && !Ride.steady(p) && !Dance.riding() && !LiveEdit.active() && Dance.body(p) == null && !above(m, p);
    }

    /**
     * Whether the lower edge of the picture lies above everything the body can show. It hangs under the eyes and behind them: the furthest
     * a hand or a foot reaches in a run is 0.42 before the eyes and 0.50 under them, whatever its place to the side; standing, it is behind them. Only for the plain
     * pose with a steady view; in every other case the body is drawn.
     */
    private static boolean above(OwnBody m, net.minecraft.client.network.ClientPlayerEntity p) {
        if (p.hasVehicle() || p.getPose() != EntityPose.STANDING || p.isInSneakingPose() || p.hurtTime > 0 || p.nauseaIntensity > 0 || p.getScale() != 1) return false;
        var c = mc.gameRenderer.getCamera();
        double td = mc.getRenderTickCounter().getTickProgress(false);
        if (c.getCameraPos().y - MathHelper.lerp(td, p.lastY, p.getY()) < 1.55) return false; // still getting up
        double half = ((pl.krs.visuals.mixin.GameRendererAccessor) mc.gameRenderer).krs$fov(c, (float) td, true) / 2;
        return hidden(c.getPitch(), half, m.back.get(), p.limbAnimator.getAmplitude((float) td));
    }

    /** Degrees; swing is 1 in a run and 0 at rest. The limbs and the shoulders each set a limit; three degrees are left for the sway of the view. */
    static boolean hidden(double pitch, double half, double back, double swing) {
        double limbs = Math.atan2(0.50, 0.36 + 0.36 * Math.min(1, swing) - back), shoulders = Math.atan2(0.15, 0.24 - back);
        return pitch + half + 3 < Math.min(88, Math.toDegrees(Math.min(limbs, shoulders)));
    }

    /** Called when the game has read how an entity looks this frame. */
    public static void shape(Entity e, EntityRenderState state, float td) {
        if (state == mine) mine = null;
        if (e != mc.player || !(state instanceof PlayerEntityRenderState s) || !shows()) return;
        OwnBody m = ModuleManager.get(OwnBody.class);
        var p = mc.player;
        mine = s;
        // the body follows the eyes closely, otherwise a turned shoulder would cover half of the picture; in a boat it keeps to the boat and stays behind the eyes
        float look = MathHelper.lerpAngleDegrees(td, p.lastHeadYaw, p.headYaw), aside = MathHelper.wrapDegrees(s.bodyYaw - look);
        if (!p.hasVehicle()) { aside = MathHelper.clamp(aside, -14, 14); s.bodyYaw = look + aside; }
        double yaw = Math.toRadians(p.hasVehicle() ? look : s.bodyYaw), far = m.back.get() - (p.isInSneakingPose() ? 0.06 : 0) + 0.16 * Math.abs(Math.sin(Math.toRadians(aside)));
        s.x += Math.sin(yaw) * far;
        s.z -= Math.cos(yaw) * far;
        s.equippedHeadStack = ItemStack.EMPTY;
        s.headItemRenderState.clear();
        s.wearingSkullType = null;
        s.onFire = false;
        s.leftShoulderParrotVariant = s.rightShoulderParrotVariant = null;
        // a hand the game draws before the eyes is not drawn a second time on the body
        boolean both = !m.arms.isOn() || p.isUsingItem() || p.getMainHandStack().isOf(Items.CROSSBOW) || p.getMainHandStack().isOf(Items.FILLED_MAP), other = both || !p.getOffHandStack().isEmpty();
        boolean rightMain = p.getMainArm() == Arm.RIGHT;
        right = rightMain || other;
        left = !rightMain || other;
        s.rightHandItemState.clear();
        s.leftHandItemState.clear();
    }

    public static boolean is(BipedEntityRenderState s) { return s == mine; }
    public static boolean hidesRight() { return right; }
    public static boolean hidesLeft() { return left; }
}
