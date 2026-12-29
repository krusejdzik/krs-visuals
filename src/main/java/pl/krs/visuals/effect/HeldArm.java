package pl.krs.visuals.effect;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.FishingRodItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.OnAStickItem;
import net.minecraft.item.consume.UseAction;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.util.HashMap;
import java.util.Map;

/**
 * The arm that holds the item in first person; the game draws the item alone. Here the hand comes first: a pose says where the fist and the elbow are
 * and where the item points, the forearm runs from the elbow to the fist and the item grows out of the fist by its handle. Swings move all of it
 * ({@link ArmSwings}). The place the game gives the item is undone with the numbers of its model files, so the item lies exactly in the hand.
 */
public class HeldArm extends Module {
    /** The thing being drawn now grows out of the visible fist. */
    static boolean inFist;

    private final BoolSetting weapons = add(new BoolSetting("Weapons and tools", true));
    private final BoolSetting totem = add(new BoolSetting("Totem", true));
    private final BoolSetting rest = add(new BoolSetting("Other items", true));
    private final BoolSetting offHand = add(new BoolSetting("Off hand", true));
    private final NumberSetting height = add(new NumberSetting("Hand height", 0, -0.15, 0.2, 0.01));

    /** Where the game puts most items of the right hand, as in their model files. */
    private static final Matrix4f USUAL = place(1.13f, 3.2f, 1.13f, 0, -90, 25, 0.68f);

    /** How things are held. Up and edge are directions in the picture of the item, grip is where the fist closes (in pixels from the middle). */
    private enum Kind {
        BLADE(1, 1, -1, 1, -6, -6, 0, 0.78f, USUAL),
        TOOL(1, 1, -1, 1, -4.8f, -4.8f, 0, 0.78f, USUAL),
        MACE(1, 1, -1, 1, -5, -5, 0, 0.70f, place(0, 3, 0.8f, 0, -90, 25, 0.9f)),
        ROD(1, 1, -1, 1, -4.6f, -4.6f, 0, 0.72f, place(0, 1.6f, 0.8f, 0, 90, 25, 0.68f)),
        FLAT(0, 1, -1, 0, 0, -7.4f, 0, 0.52f, USUAL),
        TOTEM(0, 1, -1, 0, 0, -8, 0, 0.55f, USUAL),
        BOW(1, 1, -1, 1, -2.6f, 2.6f, 0, 0.90f, USUAL),
        CROSSBOW(-1, 1, -1, -1, 4.2f, -4.2f, 0, 0.74f, place(1.13f, 3.2f, 1.13f, -90, 0, -55, 0.68f)),
        SPEAR(-1, 1, -1, -1, 0.8f, -0.8f, 0, 1.30f, place(3.13f, 2, 0.13f, -20, 90, -35, 1.36f)),
        TRIDENT(0, 1, -1, 0, -8, -23, -8, 1.0f, place(-3, 17, 1, 0, -90, 25, 1)),
        SHIELD(0, 1, -1, 0, -8, -8, -11, 0.90f, place(-10, 2, -10, 0, 180, 5, 1.25f)),
        BLOCK(0, 1, -1, 0, 0, 0, 0, 1, USUAL);

        final Matrix4f model = new Matrix4f(), game;

        Kind(float ux, float uy, float ex, float ey, float gx, float gy, float gz, float size, Matrix4f game) {
            this.game = game;
            Vector3f u = new Vector3f(ux, uy, 0).normalize(), e = new Vector3f(ex, ey, 0).normalize(), n = new Vector3f(u).cross(e);
            // from the picture to the hand: x along the item, y its edge, z its face
            model.set(u.x, e.x, n.x, 0, u.y, e.y, n.y, 0, u.z, e.z, n.z, 0, 0, 0, 0, 1).scale(size).translate(-gx / 16, -gy / 16, -gz / 16);
        }
    }

    private static Matrix4f place(float x, float y, float z, float rx, float ry, float rz, float scale) {
        return new Matrix4f().translate(x / 16, y / 16, z / 16).rotate(new Quaternionf().rotationXYZ((float) Math.toRadians(rx), (float) Math.toRadians(ry), (float) Math.toRadians(rz))).scale(scale);
    }

    /** Fist, elbow, direction of the item, and where its face (of bows: the arrow) looks; for the right hand, seen from the eyes. */
    private static final class Pose {
        final Vector3f fist = new Vector3f(), elbow = new Vector3f(), up = new Vector3f(), side = new Vector3f();

        Pose() {}
        Pose(float... v) { fist.set(v[0], v[1], v[2]); elbow.set(v[3], v[4], v[5]); up.set(v[6], v[7], v[8]).normalize(); side.set(v[9], v[10], v[11]).normalize(); }

        void set(Pose p) { fist.set(p.fist); elbow.set(p.elbow); up.set(p.up); side.set(p.side); }
        void mix(Pose p, float t) { fist.lerp(p.fist, t); elbow.lerp(p.elbow, t); up.lerp(p.up, t).normalize(); side.lerp(p.side, t).normalize(); }
    }

    /** The arm is drawn a little thinner than on the body: so near the eyes it would hide what it holds. */
    private static final float THIN = 0.8f;
    private static float thick;
    private static final Pose HOLD = new Pose(.758f, -.578f, -.944f, .694f, -.678f, -.356f, .085f, .988f, .127f, 0, .13f, -.99f);
    private static final Pose HOLD_TOOL = new Pose(.754f, -.631f, -.932f, .684f, -.708f, -.341f, .129f, .989f, .073f, 0, .07f, -.99f);
    private static final Pose CARRY = new Pose(.773f, -.617f, -.926f, .699f, -.714f, -.338f, .124f, .956f, .267f, -.045f, -.263f, .964f);
    /** The totem stands on the fist with its legs in it, leaning a little towards the eyes. */
    private static final Pose TOTEM = new Pose(.773f, -.617f, -.926f, .699f, -.714f, -.338f, .124f, .956f, .267f, -.045f, -.263f, .964f);
    private static final Pose CARRY_BLOCK = new Pose(.74f, -.64f, -.98f, .67f, -.74f, -.40f, .05f, .99f, .08f, 0, 0, 1);
    private static final Pose BOW_REST = new Pose(.70f, -.52f, -.96f, 1.02f, -.72f, -.36f, .04f, .99f, -.05f, 0, .05f, -.99f);
    private static final Pose BOW_DRAWN = new Pose(.24f, -.27f, -1.28f, 1.20f, -.84f, -.28f, .02f, .99f, .13f, -.10f, .13f, -.98f);
    private static final Pose CROSSBOW_REST = new Pose(.58f, -.48f, -.78f, .84f, -.94f, -.24f, -.08f, .20f, -.98f, 0, .98f, .20f);
    private static final Pose CROSSBOW_AIM = new Pose(.16f, -.44f, -.76f, .74f, -.88f, -.26f, -.12f, .24f, -.96f, -.06f, .96f, .24f);
    private static final Pose CROSSBOW_LOAD = new Pose(.42f, -.50f, -.80f, .90f, -.96f, -.24f, -.30f, .46f, -.84f, 0, .86f, .50f);
    private static final Pose EAT = new Pose(.22f, -.48f, -.74f, .56f, -.86f, -.20f, -.20f, .93f, .30f, .05f, -.30f, .95f);
    private static final Pose DRINK = new Pose(.20f, -.46f, -.76f, .56f, -.88f, -.22f, -.28f, .80f, .53f, .05f, -.55f, .83f);
    private static final Pose GUARD = new Pose(.32f, -.42f, -.74f, .88f, -.92f, -.28f, -.72f, .66f, -.20f, -.3f, .4f, -.8f);
    private static final Pose SHIELD_REST = new Pose(.76f, -.60f, -.92f, .69f, -.70f, -.33f, .28f, .95f, .02f, .93f, -.27f, -.35f);
    private static final Pose SHIELD_UP = new Pose(.20f, -.46f, -.76f, .86f, -.78f, -.42f, -.04f, .99f, .05f, .10f, .05f, -.99f);
    private static final Pose SPEAR_REST = new Pose(.74f, -.55f, -.97f, .69f, -.68f, -.38f, .02f, .97f, -.22f, 1, 0, 0);
    private static final Pose SPEAR_AIM = new Pose(.46f, -.36f, -.84f, .66f, -1.10f, -.50f, -.10f, .10f, -.99f, 1, 0, 0);
    private static final Pose TRIDENT_REST = new Pose(.74f, -.55f, -.97f, .69f, -.68f, -.38f, .02f, .97f, -.22f, -.45f, .20f, .87f);
    private static final Pose TRIDENT_THROW = new Pose(.70f, -.24f, -1.02f, 1.02f, -1.10f, -.56f, -.40f, .14f, -.90f, 0, 1, 0);
    private static final Pose BRUSH = new Pose(.24f, -.40f, -.78f, .74f, -.92f, -.28f, -.35f, .40f, -.85f, -.6f, .4f, -.6f);

    /** The movement of one hand. */
    private static final class Side {
        final SwingClock clock = new SwingClock();
        final Pose use = new Pose();
        float used, down, age, both;
        long last;
        /** The item last seen, and whether it has already been taken out. */
        Item taken;
        boolean ready;
    }

    private static final Side[] sides = {new Side(), new Side()};
    private static final Pose now = new Pose();
    private static final Matrix4f item = new Matrix4f(), arm = new Matrix4f();
    private static final Vector3f a = new Vector3f(), x = new Vector3f(), y = new Vector3f(), z = new Vector3f(), v = new Vector3f();
    private static final float[] key = new float[6], still = new float[3];
    private static final Map<Item, Boolean> blocks = new HashMap<>();
    private static final Matrix4f[][] UNDO = new Matrix4f[Kind.values().length][2];

    public HeldArm() { super("HeldArm", "See the arm that holds your sword, totem or any other item.", Category.SCREEN); }

    @Override
    protected void onDisable() { for (Side s : sides) { s.clock.reset(); s.used = 0; } }

    private static HeldArm active() {
        HeldArm m = ModuleManager.get(HeldArm.class);
        return m == null || !m.isEnabled() ? null : m;
    }

    /** How far the swing on the screen is, 0 at rest; below 0 when this effect does not hold the item. */
    static double progress(ItemStack stack) {
        HeldArm m = active();
        return m == null || !m.wants(stack, true) ? -1 : sides[0].clock.progress >= 1 ? 0 : sides[0].clock.progress;
    }

    private boolean wants(ItemStack stack, boolean main) {
        if (stack.isEmpty() || !main && !offHand.isOn() || stack.contains(DataComponentTypes.MAP_ID)) return false;
        if (stack.isOf(Items.TOTEM_OF_UNDYING)) return totem.isOn();
        Kind k = kind(stack);
        return (k == Kind.FLAT || k == Kind.BLOCK ? rest : weapons).isOn();
    }

    private static Kind kind(ItemStack s) {
        if (s.isOf(Items.TOTEM_OF_UNDYING)) return Kind.TOTEM;
        if (s.getItem() instanceof BowItem) return Kind.BOW;
        if (s.getItem() instanceof CrossbowItem) return Kind.CROSSBOW;
        if (s.isOf(Items.SHIELD)) return Kind.SHIELD;
        if (s.isOf(Items.TRIDENT)) return Kind.TRIDENT;
        if (s.isOf(Items.MACE)) return Kind.MACE;
        if (s.isIn(ItemTags.SPEARS)) return Kind.SPEAR;
        if (s.getItem() instanceof FishingRodItem || s.getItem() instanceof OnAStickItem) return Kind.ROD;
        if (s.isIn(ItemTags.SWORDS)) return Kind.BLADE;
        if (s.contains(DataComponentTypes.TOOL) && !s.isOf(Items.SHEARS) || s.contains(DataComponentTypes.WEAPON) || s.isOf(Items.STICK) || s.isOf(Items.BLAZE_ROD)
                || s.isOf(Items.BREEZE_ROD) || s.isOf(Items.BONE) || s.isOf(Items.BRUSH)) return Kind.TOOL;
        return blocks.computeIfAbsent(s.getItem(), i -> {
            ItemRenderState r = new ItemRenderState();
            mc.getItemModelManager().updateForLivingEntity(r, s, ItemDisplayContext.GUI, mc.player);
            return r.isSideLit();
        }) ? Kind.BLOCK : Kind.FLAT;
    }

    /** Draws the hand with its item instead of the game; false leaves it to the game. */
    public static boolean render(HeldItemRenderer game, PlayerEntity who, Hand hand, float tick, float swing, ItemStack stack, float equip, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        HeldArm m = active();
        boolean main = hand == Hand.MAIN_HAND;
        if (m == null || !(who instanceof ClientPlayerEntity p) || p.isInvisible() || p.isUsingSpyglass() || p.isUsingRiptide() || !m.wants(stack, main)) return false;
        Kind kind = kind(stack);
        Arm which = main ? p.getMainArm() : p.getMainArm().getOpposite();
        float side = which == Arm.RIGHT ? 1 : -1;
        Side s = sides[main ? 0 : 1];
        long time = System.nanoTime();
        float dt = Math.min(0.1f, (time - s.last) / 1e9f), lift = 0, turn = 0, pull = 0;
        s.last = time;

        now.set(switch (kind) {
            case FLAT -> CARRY;
            case BLOCK -> CARRY_BLOCK;
            case BOW -> BOW_REST;
            case CROSSBOW -> CROSSBOW_REST;
            case SHIELD -> SHIELD_REST;
            case TOTEM -> TOTEM;
            case SPEAR -> SPEAR_REST;
            case TRIDENT -> TRIDENT_REST;
            case BLADE -> HOLD;
            default -> HOLD_TOOL;
        });

        // a loaded crossbow is held in both hands before the eyes, like in the game seen from outside
        s.both = Math.clamp(s.both + (kind == Kind.CROSSBOW && main && CrossbowItem.isCharged(stack) ? dt / 0.22f : -dt / 0.2f), 0, 1);
        float both = s.both * s.both * (3 - 2 * s.both);
        if (kind == Kind.CROSSBOW && both > 0) {
            now.mix(CROSSBOW_AIM, both);
            // it settles in the hands after loading and jumps up after the shot
            float kick = (float) Math.sin(s.both * Math.PI);
            if (CrossbowItem.isCharged(stack)) now.fist.y -= 0.035f * kick; else if (main) { now.fist.z += 0.07f * kick; now.up.y += 0.16f * kick; now.up.normalize(); }
        }

        // what the hand does while the use key is held
        boolean using = p.isUsingItem() && p.getItemUseTimeLeft() > 0 && p.getActiveHand() == hand;
        float held = using ? stack.getMaxUseTime(p) - (p.getItemUseTimeLeft() - tick + 1) : 0;
        UseAction action = using ? stack.getUseAction() : UseAction.NONE;
        Pose use = switch (action) {
            case EAT -> EAT;
            case DRINK, TOOT_HORN -> DRINK;
            case BLOCK -> kind == Kind.SHIELD ? SHIELD_UP : GUARD;
            case BOW -> BOW_DRAWN;
            case CROSSBOW -> CROSSBOW_LOAD;
            case TRIDENT -> TRIDENT_THROW;
            case SPEAR -> SPEAR_AIM;
            case BRUSH -> BRUSH;
            default -> null;
        };
        if (use != null) {
            s.use.set(use);
            switch (action) {
                case EAT, DRINK -> { if (held > 4) s.use.fist.y += Math.abs((float) Math.cos(held / 4 * Math.PI)) * 0.045f; }
                case BRUSH -> { float w = (float) Math.sin(held / 5 * Math.PI); s.use.fist.x += w * 0.09f; s.use.up.x += w * 0.35f; }
                case BOW -> { pull = BowItem.getPullProgress((int) held); shiver(s.use.fist, held, pull); }
                case CROSSBOW -> {
                    // the harder the string is, the more the crossbow gives way to the hand that pulls it
                    pull = Math.clamp(held / CrossbowItem.getPullTime(stack, p), 0, 1);
                    s.use.fist.add(0.03f * pull, -0.05f * pull, 0.07f * pull);
                    s.use.up.y += 0.16f * pull;
                    s.use.up.normalize();
                    if (pull < 1) s.use.fist.y += (float) Math.sin(held * 1.9f) * 0.004f * pull;
                }
                case TRIDENT -> { pull = Math.min(1, held / 10); s.use.fist.z += pull * 0.10f; shiver(s.use.fist, held, pull); }
                default -> { }
            }
        }
        s.used = Math.clamp(s.used + (use != null ? dt / 0.14f : -dt / 0.18f), 0, 1);
        if (s.used > 0) now.mix(s.use, s.used * s.used * (3 - 2 * s.used));

        // the swing
        boolean blade = kind == Kind.BLADE || kind == Kind.TOOL || kind == Kind.MACE;
        String style = main && blade ? SwingAnimation.style() : null;
        float t = Math.min(1, s.clock.step(swing, style != null ? SwingAnimation.seconds() : 0.34));
        String name = style != null ? style : switch (kind) {
            case BLADE, MACE -> "cut";
            case TOOL, ROD -> "dig";
            case SPEAR, TRIDENT -> "jab";
            default -> "nudge";
        };
        if (t < 1 && use == null) {
            still[0] = now.up.x; still[1] = now.up.y; still[2] = now.up.z;
            ArmSwings.at(name, t, style != null ? SwingAnimation.reach() : 1, still, key);
            now.fist.add(key[0], key[1], key[2]);
            // the elbow follows the fist only a little, so the forearm turns with the blow
            now.elbow.add(key[0] * 0.42f, key[1] * 0.35f, key[2] * 0.45f);
            now.up.set(key[3], key[4], key[5]).normalize();
            // pointing straight away the blade would hide behind the fist
            float away = Math.max(0, -now.up.z - 0.55f);
            now.up.y += away * 0.95f;
            now.up.normalize();
            now.fist.y -= away * 0.20f;
            turn = ArmSwings.turn(name, t);
            // a jab comes from below, so that the shaft passes over the forearm and not through it
            if (kind == Kind.TRIDENT || kind == Kind.SPEAR) {
                float low = Math.clamp((-now.up.z - 0.22f) / 0.5f, 0, 1);
                now.elbow.add(0.16f * low, -0.66f * low, -0.52f * low);
                now.fist.y += 0.16f * low;
            }
            if (name.equals("Flip")) lift = 0.34f * (float) Math.sin(turn * Math.PI);
        }

        // the game also drops the item after every blow until the next one is ready, which would hide the swing
        if (s.taken != stack.getItem()) { s.taken = stack.getItem(); s.ready = false; s.age = 0; }
        s.age += dt;
        // digging or hitting right after the change would keep the item down
        if (equip < 0.02f || s.age > 0.35f) s.ready = true;
        // and it drops what the other hand starts to use, though that hand only has to be raised
        boolean waits = s.ready && (main ? p.getMainHandStack().isOf(stack.getItem()) : use != null || s.used > 0);
        s.down += ((waits ? 0 : equip) - s.down) * Math.min(1, dt * 22);
        matrices.push();
        matrices.translate(0, m.height.getFloat() - s.down * 0.75f, 0);
        now.fist.x *= side; now.elbow.x *= side; now.up.x *= side; now.side.x *= side;

        // the item: x along it, y its edge, z its face
        x.set(now.up);
        if (blade || kind == Kind.ROD || kind == Kind.BOW) {
            // a blade stands edge forward, its flat side to the middle of the screen, and goes down in the same plane; only a blow from the side lays it flat
            if (kind == Kind.BOW || s.used > 0.5f) y.set(now.side); else y.set(0, x.z + 0.7f * x.x * x.x, -x.y - 0.7f * x.x * x.x);
            y.fma(-y.dot(x), x).normalize();
            x.cross(y, z);
        } else {
            z.set(now.side);
            z.fma(-z.dot(x), x).normalize();
            z.cross(x, y);
        }
        item.set(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, z.x, z.y, z.z, 0, now.fist.x, now.fist.y + lift, now.fist.z, 1);
        if (turn > 0 && name.equals("Whirlwind")) {
            item.setTranslation(0, 0, 0).rotateLocalY(side * turn * 2 * (float) Math.PI).setTranslation(now.fist);
        } else if (turn > 0) item.rotateZ((name.equals("Spin") ? 1 : -1) * side * turn * 2 * (float) Math.PI);

        // at rest the handle lies in the upper, inner part of the fist, in a blow in its middle
        float calm = kind == Kind.FLAT || kind == Kind.BLOCK || kind == Kind.TOTEM || kind == Kind.BOW ? 1 - s.used : kind == Kind.SHIELD ? 1 : blade || kind == Kind.ROD || kind == Kind.TRIDENT || kind == Kind.SPEAR ? (1 - 4 * t * (1 - t)) * (1 - s.used) : 0;
        thick = THIN + (1 - THIN) * calm;
        if (kind != Kind.BOW) forearm(p, which, side, now.fist, now.elbow, now.up, matrices, queue, light);
        matrices.push();
        // the fist closes round the lower end, the rest stands above it
        float above = switch (kind) { case BOW, SHIELD, TRIDENT, SPEAR -> 0; case FLAT, TOTEM -> 0.05f; case CROSSBOW -> 0.03f; case BLOCK -> 0.30f; case BLADE -> 0; default -> 0.06f; };
        item.setTranslation(item.m30() + x.x * above, item.m31() + x.y * above, item.m32() + x.z * above);
        if (calm > 0 && (blade || kind == Kind.ROD)) item.setTranslation(item.m30() - side * (p.getSkin().model() == PlayerSkinType.SLIM ? 0.04f : 0.075f) * calm, item.m31() + 0.01f * calm, item.m32() + 0.08f * calm);
        if (kind == Kind.FLAT || kind == Kind.TOTEM) item.setTranslation(item.m30() - side * 0.06f * calm, item.m31(), item.m32() - 0.02f * calm);
        if (kind == Kind.CROSSBOW) item.translate(0, 0, 0.17f).translateLocal(side * -0.06f * both, 0, 0);
        // carried, the bow goes through the fist like a sword
        if (kind == Kind.BOW) item.setTranslation(item.m30() - side * 0.075f * calm, item.m31(), item.m32() - 0.05f * calm);
        // the shield sits on the forearm: its handle goes round the wrist and the fist stays free before it
        if (kind == Kind.SHIELD) { v.set(now.elbow).sub(now.fist).normalize(0.20f); item.setTranslation(item.m30() + v.x, item.m31() + v.y, item.m32() + v.z); }
        if (kind == Kind.BLOCK) {
            matrices.translate(item.m30(), item.m31(), item.m32());
            matrices.multiply(new Quaternionf().rotationTo(0, 1, 0, now.up.x, now.up.y, now.up.z).rotateY(side * -0.45f));
            matrices.scale(0.85f, 0.85f, 0.85f);
        } else {
            item.mul(kind.model);
            if (kind == Kind.BOW) archer(p, which, side, pull, s.used * s.used * (3 - 2 * s.used), matrices, queue, light);
            matrices.multiplyPositionMatrix(item.mul(undo(kind, side, action == UseAction.BLOCK)));
        }
        inFist = true;
        game.renderItem(p, stack, side > 0 ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND, matrices, queue, light);
        inFist = false;
        matrices.pop();
        float busy = Math.max(both, action == UseAction.CROSSBOW ? s.used : 0);
        if (kind == Kind.CROSSBOW && busy > 0) load(p, which, side, action == UseAction.CROSSBOW ? pull : 1, both, busy, matrices, queue, light);
        matrices.pop();
        return true;
    }

    private static void shiver(Vector3f at, float held, float pull) {
        if (pull > 0.9f) at.y += (float) Math.sin(held * 1.3f) * 0.0035f;
    }

    /** Takes back what the game does with the item before drawing it. In the left hand only the way to the side is the other way round. */
    private static Matrix4f undo(Kind k, float side, boolean blocking) {
        boolean left = side < 0;
        if (k == Kind.SHIELD) return SHIELD[(left ? 1 : 0) + (blocking ? 2 : 0)];
        int i = left ? 1 : 0;
        Matrix4f u = UNDO[k.ordinal()][i];
        if (u != null) return u;
        Matrix4f g = new Matrix4f(k.game);
        if (left) {
            if (k == Kind.CROSSBOW) g = place(1.13f, 3.2f, 1.13f, -90, 0, -35, 0.68f);
            g.setTranslation(k == Kind.TRIDENT ? -13 / 16f : -g.m30(), g.m31(), g.m32());
        }
        return UNDO[k.ordinal()][i] = g.invert();
    }

    /** Right, left, and both while blocking. */
    private static final Matrix4f[] SHIELD = {place(-10, 2, -10, 0, 180, 5, 1.25f).invert(), place(-10, 0, -10, 0, -180, -5, 1.25f).invert(),
            place(-15, 5, -11, 0, 180, -5, 1.25f).invert(), place(-5, 5, -11, 0, -180, 5, 1.25f).invert()};

    /** An archer: the hand that carried the bow goes to the string, the other one holds the bow out. Way is 0 while it is only carried, 1 when drawn. */
    private static void archer(ClientPlayerEntity p, Arm main, float side, float pull, float way, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        float back = (1.4f + 2.6f * pull) / 16;
        Vector3f string = item.transformPosition(new Vector3f(back, -back, 0)), at = new Vector3f(now.fist).lerp(string, way);
        // only the tips of the fingers reach the string
        at.lerp(now.elbow, 0.13f * way);
        forearm(p, main, side, at, now.elbow, now.up, matrices, queue, light);
        Vector3f from = new Vector3f(side * -0.62f, -1.0f, -0.42f);
        // the fist ends at the bow, its knuckles must not come out on the side of the string
        Vector3f grip = new Vector3f(now.fist).add(new Vector3f(from).sub(now.fist).normalize(0.085f));
        if (way > 0) forearm(p, main.getOpposite(), -side, grip.lerp(from, (1 - way) * 0.9f), from, v.set(now.up), matrices, queue, light);
    }

    /** The other hand pulls the string of the crossbow back, then holds the loaded one from below. */
    private static void load(ClientPlayerEntity p, Arm held, float side, float pull, float below, float way, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        // the fist follows the string from the bow to the catch, the elbow goes back with it
        float string = 0.29f - 0.27f * pull;
        Vector3f at = new Vector3f(now.up).mul(string).add(now.fist).fma(0.18f, now.side).add(side * -0.20f, 0, 0);
        Vector3f from = new Vector3f(side * (-0.72f - 0.06f * pull), -0.96f, -0.62f + 0.24f * pull).lerp(new Vector3f(side * -0.58f, -0.92f, -0.46f), below);
        at.lerp(new Vector3f(now.up).mul(0.42f).add(now.fist).fma(0.03f, now.side).add(side * -0.13f, 0, 0), below).lerp(from, (1 - way) * 0.9f);
        forearm(p, held.getOpposite(), -side, at, from, v.set(0, 1, -0.2f), matrices, queue, light);
    }

    /** The arm of the player's skin from the elbow to the fist; the knuckles look where the item points. */
    private static void forearm(ClientPlayerEntity p, Arm which, float side, Vector3f fist, Vector3f elbow, Vector3f front, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        a.set(fist).sub(elbow).normalize();
        Vector3f back = new Vector3f(front);
        back.fma(-back.dot(a), a).normalize().negate();
        Vector3f across = new Vector3f(a).cross(back);
        boolean slim = p.getSkin().model() == PlayerSkinType.SLIM;
        // far from the eyes the arm gets longer, so that its cut end never comes into the picture
        float longer = Math.clamp((-0.16f - fist.z) / Math.max(0.25f, -a.z) / 0.62f, 1, 1.8f);
        arm.set(across.x, across.y, across.z, 0, a.x, a.y, a.z, 0, back.x, back.y, back.z, 0, fist.x, fist.y, fist.z, 1)
                .scale(thick, longer, thick).translate(side * (slim ? 0.5f : 1) / 16, -8.2f / 16, 0);
        matrices.push();
        matrices.multiplyPositionMatrix(arm);
        // the game turns the arm a little and starts at its place on the body
        matrices.multiply(new Quaternionf().rotationZ(-side * 0.1f));
        matrices.translate(side * 5 / 16f, -2 / 16f, 0);
        var renderer = mc.getEntityRenderDispatcher().getPlayerRenderer(p);
        var skin = p.getSkin().body().texturePath();
        if (which == Arm.RIGHT) renderer.renderRightArm(matrices, queue, light, skin, p.isModelPartVisible(PlayerModelPart.RIGHT_SLEEVE));
        else renderer.renderLeftArm(matrices, queue, light, skin, p.isModelPartVisible(PlayerModelPart.LEFT_SLEEVE));
        matrices.pop();
    }
}
