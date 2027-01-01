package pl.krs.visuals.effect;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Render3D;

/**
 * Wings, hat, halo and aura on the player's figure in the inventory. The game draws that figure into a small picture of its own, away from the world,
 * so the effects are drawn there once more, around a stand-in that holds the angles of the figure. It is never put into the world.
 */
public final class InventoryFigure {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    /** The figure the inventory has asked for last. */
    private static EntityRenderState mine;
    private static StandIn standIn;
    private static boolean broken;
    /** True while the effects are drawn for the figure, which is lit in full wherever the player stands. */
    static boolean drawing;

    private InventoryFigure() {}

    static void forget() { standIn = null; mine = null; }

    private static final class StandIn extends OtherClientPlayerEntity {
        final ClientWorld of;
        StandIn(ClientWorld w) { super(w, mc.player.getGameProfile()); of = w; }
        @Override public ItemStack getEquippedStack(EquipmentSlot slot) { return mc.player == null ? ItemStack.EMPTY : mc.player.getEquippedStack(slot); }
    }

    private static boolean ours(LivingEntity e) { return e != null && e == mc.player && mc.currentScreen instanceof HandledScreen<?>; }

    /** The game has prepared a figure for a window. */
    public static void made(LivingEntity e, EntityRenderState state) { if (ours(e)) mine = state; }

    /** This one stands, whatever the player rides or does in the world. */
    public static boolean is(EntityRenderState s) { return s != null && s == mine; }

    static boolean standsFor(Entity e) { return e != null && e == standIn; }

    private static <M extends Module> M on(Class<M> c) { M m = ModuleManager.get(c); return m != null && m.isEnabled() ? m : null; }

    /** The frame is made for a bare figure; with something above the head or on the back it has to be a little smaller. */
    public static int size(int size, LivingEntity e) {
        if (!ours(e) || broken) return size;
        Halo halo = on(Halo.class);
        // half of the frame is 1.17 blocks at the usual size, and half of the figure takes 0.97 of them
        double above = ConeHat.above(e) + (halo == null ? 0 : halo.reach()), k = Math.max(0.62, Math.min(1, 1.17 / (0.97 + above)));
        return (int) Math.round(size * (on(Wings.class) != null ? Math.min(k, 0.80) : on(Aura.class) != null ? Math.min(k, 0.86) : k));
    }

    /** Right after the figure; at turns the space of the figure (blocks from its feet) into the picture. */
    public static void draw(EntityRenderState state, Matrix4f at, VertexConsumerProvider.Immediate body) {
        if (state != mine || broken || !(state instanceof PlayerEntityRenderState s) || s.invisible || mc.player == null || mc.world == null) return;
        Wings wings = on(Wings.class);
        ConeHat hat = on(ConeHat.class);
        Halo halo = on(Halo.class);
        Aura aura = on(Aura.class);
        if (wings == null && hat == null && halo == null && aura == null) return;
        body.draw(); // light needs the figure behind it
        AbstractClientPlayerEntity p = dress(s);
        // where the viewer is, in the space of the figure; the picture has no perspective, so far away
        Matrix4f back = new Matrix4f(at).invert();
        Vector3f right = back.transformDirection(new Vector3f(1, 0, 0)).normalize(), up = back.transformDirection(new Vector3f(0, 1, 0)).normalize();
        if (up.y < 0) up.negate();
        Vector3f toward = new Vector3f(right).cross(up).normalize();
        Vector3f eye = new Vector3f(toward).mul(40).add(0, 1, 0);
        Vec3d feet = p.getEntityPos();
        var view = RenderSystem.getModelViewStack();
        var light = mc.gameRenderer.getDiffuseLighting();
        view.pushMatrix();
        drawing = true;
        try {
            view.mul(at).translate(eye);
            light.setShaderLights(DiffuseLighting.Type.LEVEL);
            Render3D.Ctx c = new Render3D.Ctx(new MatrixStack(), Render3D.buffers(), 1, feet.add(eye.x, eye.y, eye.z), new Quaternionf().setFromNormalized(new Matrix3f(right, up, toward)));
            if (wings != null) wings.render(c, p);
            if (hat != null) hat.render(c, p, ConeHat.spin());
            if (halo != null) halo.render(c, p);
            if (aura != null) aura.render(c, p);
        } catch (RuntimeException e) {
            broken = true;
            KrsVisuals.LOGGER.error("The effects in the inventory are off", e);
        } finally {
            Render3D.buffers().draw();
            drawing = false;
            light.setShaderLights(DiffuseLighting.Type.ENTITY_IN_UI);
            view.popMatrix();
        }
    }

    private static AbstractClientPlayerEntity dress(PlayerEntityRenderState s) {
        if (standIn == null || standIn.of != mc.world) standIn = new StandIn(mc.world);
        StandIn p = standIn;
        p.refreshPositionAndAngles(mc.player.getX(), mc.player.getY(), mc.player.getZ(), s.bodyYaw + s.relativeHeadYaw, s.pitch);
        p.setPose(mc.player.getPose());
        p.bodyYaw = s.bodyYaw;
        p.headYaw = s.bodyYaw + s.relativeHeadYaw;
        p.resetPosition();
        p.lastBodyYaw = p.bodyYaw;
        p.lastHeadYaw = p.headYaw;
        return p;
    }
}
