package pl.krs.visuals.effect;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

/**
 * The player's own shield changes colour while an axe has put it out of use. The game shows that time only on the icon in the hotbar;
 * how long the shields of others are out of use is not known to it, so theirs stay as they are.
 */
public class ShieldColour extends Module {
    private static final double PULSE = 0.55;
    private static final ItemStack SHIELD = new ItemStack(Items.SHIELD);

    private final ColorSetting blocked = add(new ColorSetting("Blocked colour", 0xFFFF3344, false));
    private final NumberSetting strength = add(new NumberSetting("Colour strength", 0.85, 0.2, 1, 0.05));
    private final BoolSetting back = add(new BoolSetting("Show when it works again", true));
    private final ColorSetting ready = add(new ColorSetting("Ready colour", 0xFF45F08A, false).when(back::isOn));

    private boolean was;
    private long since = System.nanoTime() - 60_000_000_000L, until = since;
    /** Set while the things held by one figure are being drawn. */
    private static boolean own;

    public ShieldColour() { super("ShieldColour", "Your shield changes colour while it is out of use.", Category.COMBAT); }

    @Override protected void onEnable() { was = false; since = until = System.nanoTime() - 60_000_000_000L; }

    @Override
    public void onTick() {
        boolean now = mc.player != null && mc.player.getItemCooldownManager().isCoolingDown(SHIELD);
        if (now != was) { if (now) since = System.nanoTime(); else if (mc.player != null) until = System.nanoTime(); }
        was = now;
    }

    public static void holder(int id) { Entity me = mc.player; own = me != null && me.getId() == id; }
    public static void nobody() { own = false; }

    /** The colour lying on the shield now, its alpha being how much of it; 0 leaves the shield alone. */
    public static int tint(ItemDisplayContext where) {
        ShieldColour s = ModuleManager.get(ShieldColour.class);
        if (s == null || !s.isEnabled() || !(own || where.isFirstPerson())) return 0;
        long now = System.nanoTime();
        double in = (now - s.since) / 1e9, out = (now - s.until) / 1e9;
        if (s.was) return ColorUtil.withAlpha(s.blocked.getRaw(), (int) (255 * s.strength.get() * (Math.min(1, in / 0.12) + 0.25 * Math.max(0, 1 - in / 0.35)) / 1.25));
        if (!s.back.isOn() || out >= PULSE) return 0;
        return ColorUtil.withAlpha(s.ready.getRaw(), (int) (230 * s.strength.get() * Math.pow(1 - out / PULSE, 1.5)));
    }

    /** The colour of the wood under it; white leaves it as it is. */
    public static int under(int tint) { return tint == 0 ? -1 : ColorUtil.lerp(0xFFFFFFFF, tint | 0xFF000000, (tint >>> 24) / 255f * 0.8f) | 0xFF000000; }

    /** Colour of the banner being drawn on a shield, 0 when there is none to change. */
    private static int banner;

    public static void banner(int tint) { banner = tint; }

    /** One dye of that banner: pulled towards the colour, but not all the way, so the pattern can still be read. */
    public static int dye(int colour) { return banner == 0 ? colour : ColorUtil.lerp(colour | 0xFF000000, banner | 0xFF000000, (banner >>> 24) / 255f * 0.82f) | 0xFF000000; }

    /** The frame around it. */
    public static int frame(int colour) { return banner == 0 ? colour : under(banner); }

    /** A thin coat over the front and back of a shield without a banner. */
    public static void coat(int tint, ModelPart plate, Identifier atlas, Sprite plain, MatrixStack m, OrderedRenderCommandQueue queue, int light) {
        m.push();
        // the board is one pixel thick and lies a pixel and a half from the middle; the coat goes out on both sides of it
        m.translate(0, 0, -1.5f / 16);
        m.scale(1.006f, 1.004f, 1.12f);
        m.translate(0, 0, 1.5f / 16);
        // after the board itself
        queue.getBatchingQueue(32).submitModelPart(plate, m, RenderLayers.entityTranslucent(atlas), light, OverlayTexture.packUv(OverlayTexture.getU(0.15f), 10), plain, false, false, ColorUtil.withAlpha(tint, (tint >>> 24) * 7 / 10), null, 0);
        m.pop();
    }
}
