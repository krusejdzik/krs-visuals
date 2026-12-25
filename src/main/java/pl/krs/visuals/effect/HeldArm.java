package pl.krs.visuals.effect;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.RangedWeaponItem;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.util.HashMap;
import java.util.Map;

/**
 * The arm that holds the item in first person; the game draws the item alone. The fist is where the item is gripped, the arm runs from there to a
 * shoulder outside the picture. So it goes with every swing, meal and drawn bow, and when the blade turns in the hand, only the blade turns.
 */
public class HeldArm extends Module {
    private final BoolSetting weapons = add(new BoolSetting("Weapons and tools", true));
    private final BoolSetting totem = add(new BoolSetting("Totem", true));
    private final BoolSetting rest = add(new BoolSetting("Other items", true));
    private final BoolSetting offHand = add(new BoolSetting("Off hand", true));

    /** How much higher and further the item is held, otherwise the hand would lie under the edge of the picture. */
    private final NumberSetting raise = add(new NumberSetting("Hand height", 0.18, 0, 0.35, 0.01));

    private static boolean pushed;
    private static final float SCALE = 0.72f, TILT = 0.1f;
    /** The view before the game moves the item. */
    private static final Matrix4f base = new Matrix4f(), rel = new Matrix4f(), arm = new Matrix4f();
    private static final Vector3f grip = new Vector3f(), to = new Vector3f(), x = new Vector3f(), z = new Vector3f();
    private static final Map<Item, Boolean> blocks = new HashMap<>();

    public HeldArm() { super("HeldArm", "See the arm that holds your sword, totem or any other item.", Category.SCREEN); }

    private static HeldArm active(LivingEntity who) {
        HeldArm m = ModuleManager.get(HeldArm.class);
        return m == null || !m.isEnabled() || who.isInvisible() ? null : m;
    }

    public static void before(LivingEntity who, ItemStack stack, boolean main, MatrixStack matrices) {
        pushed = false;
        if (!(who instanceof ClientPlayerEntity p)) return;
        HeldArm m = active(p);
        if (m == null || !m.wants(stack, main)) return;
        matrices.push();
        pushed = true;
        matrices.translate(0, m.raise.getFloat(), -0.6f * m.raise.getFloat());
        base.set(matrices.peek().getPositionMatrix());
    }

    public static void after(MatrixStack matrices) {
        if (pushed) matrices.pop();
        pushed = false;
    }

    private boolean wants(ItemStack stack, boolean main) {
        if (stack.isEmpty() || !main && !offHand.isOn() || stack.contains(DataComponentTypes.MAP_ID)) return false;
        if (stack.isOf(Items.TOTEM_OF_UNDYING)) return totem.isOn();
        boolean weapon = stack.contains(DataComponentTypes.WEAPON) || stack.contains(DataComponentTypes.TOOL) || stack.contains(DataComponentTypes.BLOCKS_ATTACKS) || stack.getItem() instanceof RangedWeaponItem;
        return (weapon ? weapons : rest).isOn();
    }

    /** Whether the item is a block held on the palm, not something flat held by its lower end. */
    private static boolean block(ItemStack stack, LivingEntity who) {
        return blocks.computeIfAbsent(stack.getItem(), i -> {
            ItemRenderState s = new ItemRenderState();
            mc.getItemModelManager().updateForLivingEntity(s, stack, ItemDisplayContext.GUI, who);
            return s.isSideLit() && !stack.contains(DataComponentTypes.BLOCKS_ATTACKS) && !stack.contains(DataComponentTypes.WEAPON);
        });
    }

    /** Called where the item is drawn, with the matrix of the item. */
    public static void draw(LivingEntity who, ItemStack stack, ItemDisplayContext context, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        if (!pushed || !(who instanceof ClientPlayerEntity p) || context != ItemDisplayContext.FIRST_PERSON_LEFT_HAND && context != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) return;
        boolean right = context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        float side = right ? 1 : -1;
        rel.set(base).invert().mul(matrices.peek().getPositionMatrix());
        if (block(stack, who)) grip.set(side * 0.19f, -0.13f, 0.10f); else grip.set(side * 0.02f, -0.04f, 0);
        rel.transformPosition(grip);
        // from the shoulder to the fist
        to.set(grip).sub(side * 0.95f, -1.25f, 0.42f).normalize();
        // far from the eyes the arm gets longer, so that its end never comes into the picture
        float longer = Math.clamp((-0.2f - grip.z) / Math.max(0.2f, -to.z) / (0.75f * SCALE), 1, 1.9f);
        // the back of the hand looks up and a little outwards
        z.set(side * 0.25f, 1, 0);
        z.fma(-z.dot(to), to).normalize().negate();
        to.cross(z, x);
        boolean slim = p.getSkin().model() == PlayerSkinType.SLIM;
        arm.set(x.x, x.y, x.z, 0, to.x, to.y, to.z, 0, z.x, z.y, z.z, 0, grip.x, grip.y, grip.z, 1)
                .scale(SCALE, SCALE * longer, SCALE).translate(side * (slim ? 0.5f : 1) / 16, -8.2f / 16, 0).rotateZ(-side * TILT).translate(side * 5 / 16f, -2 / 16f, 0);
        matrices.push();
        matrices.multiplyPositionMatrix(rel.invert().mul(arm));
        var renderer = mc.getEntityRenderDispatcher().getPlayerRenderer(p);
        var skin = p.getSkin().body().texturePath();
        if (right) renderer.renderRightArm(matrices, queue, light, skin, p.isModelPartVisible(PlayerModelPart.RIGHT_SLEEVE));
        else renderer.renderLeftArm(matrices, queue, light, skin, p.isModelPartVisible(PlayerModelPart.LEFT_SLEEVE));
        matrices.pop();
    }
}
