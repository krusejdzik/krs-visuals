package pl.krs.visuals.effect;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.ActionSetting;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.util.Map;

/**
 * Knives in the style of tactical shooters in place of the sword: models from Blender ({@link KnifeModel}), a hand with fingers
 * ({@link KnifeHand}) and movements of its own ({@link KnifeMoves}). Only the picture on this computer changes: the item, its reach,
 * its damage and everything sent to the server stay the sword's.
 */
public class Knives extends Module {
    /** Put away for now: with knives=false in gradle.properties the models and pictures stay out of the mod, and then there is no effect, no key and no preview. */
    public static final boolean READY = Knives.class.getResource("/assets/krsvisuals/knife/moves.txt") != null;

    static final String[] KNIVES = {"Karambit", "Balisong", "M9 bayonet", "Bayonet", "Talon", "Stiletto", "Skeleton", "Kukri"};
    static final String[] FINISHES = {"Steel", "Doppler", "Gamma Doppler", "Ruby", "Sapphire", "Full Fade", "Marble Fade", "Tiger Tooth", "Crimson Web", "Case Hardened", "Slaughter", "Damascus", "Lore", "KRS"};
    /** For the shader: 1 = the fittings are painted too, 2 = the picture runs once along the blade, 4 = bare steel, 8 = clear colour that shimmers. */
    private static final Map<String, Integer> FLAGS = Map.ofEntries(Map.entry("Steel", 4), Map.entry("Doppler", 8), Map.entry("Gamma Doppler", 8), Map.entry("Ruby", 8), Map.entry("Sapphire", 8),
            Map.entry("Full Fade", 2 | 8), Map.entry("Marble Fade", 2 | 8), Map.entry("Tiger Tooth", 0), Map.entry("Crimson Web", 1), Map.entry("Case Hardened", 1), Map.entry("Slaughter", 0),
            Map.entry("Damascus", 0), Map.entry("Lore", 1), Map.entry("KRS", 1 | 8));
    /** Centimetres of the model in one block of the hand's picture. */
    private static final float CM = 1 / 36f;

    private final ModeSetting knife = add(new ModeSetting("Knife", "Karambit", KNIVES));
    private final ModeSetting finish = add(new ModeSetting("Finish", "Doppler", FINISHES));
    private final ModeSetting items = add(new ModeSetting("Shown instead of", "Swords", "Swords", "Swords and axes", "Swords and empty hand"));
    private final NumberSetting wear = add(new NumberSetting("Wear", 0, 0, 1, 0.01));
    private final NumberSetting pattern = add(new NumberSetting("Pattern", 0, 0, 100, 1));
    private final NumberSetting gloss = add(new NumberSetting("Gloss", 1.0, 0.4, 1.6, 0.05));
    private final BoolSetting hand = add(new BoolSetting("Hand", true));
    private final NumberSetting size = add(new NumberSetting("Size", 1.0, 0.7, 1.3, 0.05));
    private final NumberSetting speed = add(new NumberSetting("Animation speed", 1.0, 0.6, 1.6, 0.05));
    private final BoolSetting figure = add(new BoolSetting("On the figure", true));
    private final BoolSetting enchanted = add(new BoolSetting("Enchantment shine", true));
    private final NumberSetting volume = add(new NumberSetting("Sounds", 0.5, 0, 1, 0.05));
    private final ActionSetting view = add(new ActionSetting("Look at it", "Pokaż", () -> asked = true));

    private final KnifeHand arm = new KnifeHand();
    private final float[] pose = new float[KnifeMoves.COUNT], from = new float[KnifeMoves.COUNT];
    private KnifeMoves.Move move;
    private long started, last, blend;
    private int heard, strikes, looks;
    private float lastSwing;
    private boolean queued;
    /** The button in the panel: whoever draws a knife first, the stage beside the panel or the real hand, shows the look. */
    private static boolean asked;
    private String shown = "";
    private Object held;

    /** For tests: a movement by name and its moment, instead of the clock. */
    static String demoMove;
    static float demoAt = -1;

    public Knives() { super("Knives", "Noże jak ze strzelanek zamiast miecza w ręce.", Category.PLAYER); }

    @Override
    protected void onDisable() { move = null; last = 0; }

    private static Knives active() {
        Knives m = ModuleManager.get(Knives.class);
        return m != null && m.isEnabled() ? m : null;
    }

    static String id(String name) { return name.equals("M9 bayonet") ? "m9" : name.equals("Balisong") ? "butterfly" : name.toLowerCase(java.util.Locale.ROOT); }
    private static String file(String finish) { return finish.equals("Full Fade") ? "fade" : finish.toLowerCase(java.util.Locale.ROOT).replace(' ', '_'); }

    private boolean fits(ItemStack s) {
        if (s.isEmpty()) return items.is("Swords and empty hand");
        return s.isIn(ItemTags.SWORDS) || items.is("Swords and axes") && s.isIn(ItemTags.AXES);
    }

    /** The key: turn the knife in the hand and have a look at it. */
    public static void look() {
        Knives m = active();
        if (m != null && m.last != 0) m.turn();
    }

    /** Every second time the other of the two looks. */
    private void turn() { begin(looks++ % 2 == 0 ? "look" : "look2"); }

    private void begin(String name) {
        KnifeMoves.Move next = KnifeMoves.find(id(knife.get()), name);
        if (next == null) return;
        System.arraycopy(pose, 0, from, 0, from.length);
        // whole turns do not have to be turned back
        for (int c : new int[]{KnifeMoves.SPIN, KnifeMoves.TWIST, KnifeMoves.TILT, KnifeMoves.A, KnifeMoves.B, KnifeMoves.PITCH, KnifeMoves.YAW, KnifeMoves.ROLL}) from[c] -= Math.round(from[c] / 360) * 360;
        move = next;
        started = blend = System.nanoTime();
        heard = 0;
        queued = false;
    }

    // ------------------------------------------------------------------ first person

    /** Draws knife and hand in place of the item; false leaves the item alone. */
    public static boolean first(AbstractClientPlayerEntity p, ItemStack stack, float equip, float swing, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        Knives m = active();
        if (m == null || !m.fits(stack) || p.isInvisible() && stack.isEmpty()) return false;
        KnifeModel model = KnifeModel.of(id(m.knife.get()));
        if (model.parts.isEmpty()) return false;
        m.time(p, stack, swing);
        float lower = p.getMainHandStack().getItem() == stack.getItem() ? 0 : equip;
        m.draw(model, p, stack, lower, matrices, queue, light);
        return true;
    }

    private void time(AbstractClientPlayerEntity p, ItemStack stack, float swing) {
        long now = System.nanoTime();
        String key = knife.get();
        boolean fresh = now - last > 250_000_000L || !key.equals(shown) || held != stack.getItem() && stack.getItem() == p.getMainHandStack().getItem();
        last = now;
        if (stack.getItem() == p.getMainHandStack().getItem()) held = stack.getItem();
        shown = key;
        if (fresh) {
            java.util.Arrays.fill(pose, 0);
            begin("draw");
            blend = 0;
        }
        // the game's swing starts anew with every click
        boolean strike = swing > 0 && (lastSwing == 0 || swing < lastSwing - 0.02f);
        lastSwing = swing;
        double t = move == null ? 1 : (now - started) / 1e9 * speed.get() / move.length;
        boolean striking = move != null && (move.name.startsWith("slash") || move.name.equals("stab"));
        if (strike && !fresh) {
            if (striking && t < 0.45) queued = true;
            else strike(p);
        } else if (queued && t >= 0.55) strike(p);
        if (asked && !fresh) { asked = false; turn(); }
        if (demoMove != null) { move = KnifeMoves.find(id(key), demoMove); blend = 0; }
        if (move == null) { calm(pose); return; }
        double at = demoMove != null && demoAt >= 0 ? demoAt : (now - started) / 1e9 * speed.get();
        while (demoMove == null && heard < move.sounds.size() && (float) move.sounds.get(heard)[0] <= at) sound((String) move.sounds.get(heard++)[1]);
        KnifeMoves.sample(move, (float) at, pose);
        float b = blend == 0 ? 1 : (float) ((now - blend) / 1e9 / 0.09);
        if (b < 1) {
            b = b * b * (3 - 2 * b);
            for (int i = 0; i < pose.length; i++) pose[i] = from[i] + (pose[i] - from[i]) * b;
        }
        if (at >= move.length && demoMove == null) { move = null; calm(pose); }
    }

    private static void calm(float[] pose) { java.util.Arrays.fill(pose, 0); }

    private void strike(AbstractClientPlayerEntity p) {
        boolean falling = p.fallDistance > 0 && !p.isOnGround() && !p.isTouchingWater() && !p.isClimbing();
        begin(falling ? "stab" : "slash" + (1 + strikes++ % 3));
    }

    private void sound(String name) {
        if (volume.get() <= 0 || mc.world == null || ModuleManager.onStage()) return;
        mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvent.of(Identifier.of("krsvisuals", "knife." + name)), 0.94f + mc.world.random.nextFloat() * 0.12f, volume.getFloat()));
    }

    private final Matrix4f fist = new Matrix4f(), blade = new Matrix4f(), fore = new Matrix4f();

    /** Fist, knife and forearm from the pose, in centimetres before the eye. */
    private void place(KnifeMoves.Hold h, float breath) {
        float[] v = pose;
        Vector3f tip = new Vector3f(h.tip).normalize(), edge = new Vector3f(h.edge);
        edge.sub(new Vector3f(tip).mul(tip.dot(edge))).normalize();
        Vector3f up = new Vector3f(edge).negate(), out = new Vector3f(tip).cross(up);
        Matrix4f rest = new Matrix4f(tip.x, tip.y, tip.z, 0, up.x, up.y, up.z, 0, out.x, out.y, out.z, 0, 0, 0, 0, 1);
        fist.translation(h.at.x + v[KnifeMoves.X], h.at.y + v[KnifeMoves.Y] + breath, h.at.z - v[KnifeMoves.Z])
                .rotateY(rad(v[KnifeMoves.YAW])).rotateX(rad(v[KnifeMoves.PITCH])).rotateZ(rad(v[KnifeMoves.ROLL])).mul(rest);
        blade.set(fist).translate(h.shift + h.rx * h.big + v[KnifeMoves.KX], h.back + h.ry * h.big + v[KnifeMoves.KY], v[KnifeMoves.KZ]).rotateZ(rad(v[KnifeMoves.SPIN])).rotateX(rad(v[KnifeMoves.TWIST])).rotateY(rad(v[KnifeMoves.TILT]));
        blade.scale(h.big).translate(-h.rx, -h.ry, 0);
        // the forearm runs from the wrist to an elbow that follows only a little
        Vector3f wrist = fist.transformPosition(new Vector3f(0, 4.6f, 2.0f).mul(KnifeHand.SIZE)), elbow = new Vector3f(h.elbow).add(v[KnifeMoves.X] * 0.45f, v[KnifeMoves.Y] * 0.45f, -v[KnifeMoves.Z] * 0.45f);
        Vector3f y = elbow.sub(wrist).normalize(), x = fist.transformDirection(new Vector3f(1, 0, 0));
        Vector3f z = new Vector3f(x).cross(y);
        // a wrist does not turn as far as the fist
        if (z.length() < 0.35f) z.add(fist.transformDirection(new Vector3f(0, 0, 1)).mul(0.35f));
        z.normalize();
        x.set(y).cross(z).normalize();
        fore.set(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, z.x, z.y, z.z, 0, wrist.x, wrist.y, wrist.z, 1);
    }

    private static float rad(float d) { return (float) Math.toRadians(d); }

    private void look(float wearing) {
        Matrix4f l = KnifeModel.LOOK;
        l.rotation(mc.gameRenderer == null ? new Quaternionf() : mc.gameRenderer.getCamera().getRotation());
        l.m03(wearing).m13((System.nanoTime() / 1_000_000L % 1_000_000L) / 1000f).m23(gloss.getFloat());
        float n = pattern.getFloat();
        l.m30(n * 0.377f % 1).m31(n * 0.193f % 1);
    }

    private void draw(KnifeModel model, AbstractClientPlayerEntity p, ItemStack stack, float lower, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        String name = id(knife.get());
        float side = p.getMainArm() == Arm.RIGHT ? 1 : -1, s = CM * size.getFloat();
        double t = System.nanoTime() / 1e9;
        place(KnifeMoves.hold(name), (float) Math.sin(t * 1.7) * 0.16f);
        look(wear.getFloat());
        matrices.push();
        matrices.translate(0, lower * -0.75f, 0);
        matrices.scale(side * s, s, s);
        if (hand.isOn() && !p.isInvisible()) {
            SkinTextures skin = p.getSkin();
            boolean slim = skin.model() == PlayerSkinType.SLIM;
            float a = pose[KnifeMoves.INDEX], b = pose[KnifeMoves.REST], c = pose[KnifeMoves.THUMB];
            Matrix4f f = new Matrix4f(fist).scale(KnifeHand.SIZE), e = new Matrix4f(fore).scale(KnifeHand.SIZE);
            queue.submitCustom(matrices, RenderLayers.entityCutoutNoCull(skin.body().texturePath()), (entry, vc) -> {
                Matrix4f at = entry.getPositionMatrix();
                arm.draw(new Matrix4f(at).mul(f), new Matrix4f(at).mul(e), vc, light, slim, a, b, c);
            });
        }
        model(model, name, matrices, queue, blade, pose[KnifeMoves.A], pose[KnifeMoves.B], enchanted.isOn() && stack.hasGlint(), light, true);
        if (move != null && (move.name.startsWith("slash") || move.name.equals("stab"))) {
            double at = (System.nanoTime() - started) / 1e9 * speed.get() / move.length;
            if (at > 0.10 && at < 0.62) SwordTrail.onKnife(new Matrix4f(matrices.peek().getPositionMatrix()).mul(blade), new Vector3f(7, 0, 0), tip(name));
        }
        matrices.pop();
    }

    private static Vector3f tip(String knife) {
        return switch (knife) {
            case "karambit" -> new Vector3f(16.3f, -4.7f, 0); case "talon" -> new Vector3f(19.2f, -3.9f, 0); case "kukri" -> new Vector3f(22.4f, -5.1f, 0);
            case "butterfly" -> new Vector3f(16.1f, 0, 0); case "stiletto" -> new Vector3f(17.4f, 0, 0); case "skeleton" -> new Vector3f(18.4f, 0, 0); default -> new Vector3f(23.8f, 0, 0);
        };
    }

    /** a and b turn the parts of a folding knife. */
    private void model(KnifeModel model, String name, MatrixStack matrices, OrderedRenderCommandQueue queue, Matrix4f place, float a, float b, boolean shine, int light, boolean eye) {
        int flags = FLAGS.getOrDefault(finish.get(), 0);
        var layer = KnifeModel.layer(name, file(finish.get()));
        Matrix4f root = new Matrix4f(place);
        queue.submitCustom(matrices, layer, (entry, vc) -> {
            Matrix4f base = new Matrix4f(entry.getPositionMatrix()).mul(root), at = new Matrix4f();
            for (KnifeModel.Part q : model.parts) {
                at.set(base);
                if (name.equals("butterfly") && !q.name.equals("down")) {
                    // the lower handle stays in the hand, the blade turns on it, the upper handle on the blade
                    turn(at, 4.55f, -0.74f, a);
                    if (q.name.equals("up")) turn(at, 4.55f, 0.74f, b);
                } else if (q.name.equals("blade")) turn(at, q.px, q.py, a);
                KnifeModel.draw(q, at, vc, flags, shine, light, eye);
            }
        });
    }

    private static void turn(Matrix4f m, float x, float y, float angle) { m.translate(x, y, 0).rotateZ(rad(angle)).translate(-x, -y, 0); }

    // ------------------------------------------------------------------ seen from outside

    /** Only the player's own figure, everybody else keeps what they really hold. */
    private static Knives outside(PlayerEntityRenderState p, ItemStack stack, Arm side) {
        Knives m = active();
        if (m == null || !m.figure.isOn() || mc.player == null || p.id != mc.player.getId() || side != p.mainArm || stack.isEmpty() || !m.fits(stack)) return null;
        return KnifeModel.of(id(m.knife.get())).parts.isEmpty() ? null : m;
    }

    /** The way from the place of the item to the knife in the fist, in centimetres. */
    private Matrix4f grip(Arm side) {
        KnifeMoves.Hold h = KnifeMoves.hold(id(knife.get()));
        float s = size.getFloat() / 46f, down = rad(24), c = (float) Math.cos(down), d = (float) Math.sin(down);
        // the game puts the item before the hand: back into the fist, blade forward, the arm runs along -z
        return new Matrix4f().translation(0, -0.125f, 0.07f).scale(side == Arm.RIGHT ? s : -s, s, s)
                .mul(new Matrix4f(0, c, -d, 0, 0, d, c, 0, 1, 0, 0, 0, 0, 0, 0, 1)).translate(h.shift, h.back, 0).scale(h.big);
    }

    public static boolean body(PlayerEntityRenderState p, ItemStack stack, Arm side, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        Knives m = outside(p, stack, side);
        if (m == null) return false;
        String name = id(m.knife.get());
        m.look(m.wear.getFloat());
        m.model(KnifeModel.of(name), name, matrices, queue, m.grip(side), 0, 0, m.enchanted.isOn() && stack.hasGlint(), light, false);
        return true;
    }

    /** Two points of the blade for the trail, or null when the figure holds its item. */
    static Vector3f[] blade(PlayerEntityRenderState p, ItemStack stack, Arm side, Matrix4f at) {
        Knives m = outside(p, stack, side);
        if (m == null) return null;
        Matrix4f q = new Matrix4f(at).mul(m.grip(side));
        return new Vector3f[]{q.transformPosition(new Vector3f(7, 0, 0)), q.transformPosition(tip(id(m.knife.get())))};
    }
}
