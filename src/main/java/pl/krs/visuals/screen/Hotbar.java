package pl.krs.visuals.screen;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.gui.HotbarArt;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.hud.HudWidget;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

/** The bar with nine items in another look. It shows exactly what the game's bar shows; choosing items stays the game's. */
public class Hotbar extends HudWidget {
    private final ModeSetting look = add(new ModeSetting("Look", "Glass", "Glass", "Islands", "Neon", "Minimal", "Pixel"));
    private final BoolSetting glide = add(new BoolSetting("Gliding selection", true));
    private final BoolSetting bigger = add(new BoolSetting("Larger chosen item", true));
    private final BoolSetting numbers = add(new BoolSetting("Slot numbers", false));
    private final NumberSetting opacity = add(new NumberSetting("Background opacity", 70, 0, 100, 5));
    private final BoolSetting theme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6).when(() -> !theme.isOn()));

    private static final Item[] SAMPLE = {Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.BOW, Items.GOLDEN_APPLE, Items.OAK_PLANKS, null, Items.WATER_BUCKET, null, Items.TORCH};
    private ItemStack[] sample;
    private float at = -1;
    private final float[] size = new float[9];
    private long last;

    public Hotbar() { super("Hotbar", "Another look of the item bar at the bottom of the screen."); }

    /** The look chosen for the bar, for the windows that follow it. */
    static String look() {
        Hotbar h = ModuleManager.get(Hotbar.class);
        return h == null ? "Glass" : h.look.get();
    }

    /** Whether the bar of the game stays away. */
    public static boolean replaces() {
        Hotbar h = ModuleManager.get(Hotbar.class);
        return h != null && h.isEnabled() && holder() != null;
    }

    private static PlayerEntity holder() { return mc.getCameraEntity() instanceof PlayerEntity p && mc.player != null && !mc.player.isSpectator() ? p : null; }

    @Override
    protected int[] measure() { return editing || holder() != null && !Bridges.EFFECTS.hidesHotbar() ? new int[]{182, 22} : null; }

    @Override
    protected boolean makesRoom() { return false; }

    @Override
    protected int[] home(int screenW, int screenH, int w, int h) { return new int[]{screenW / 2 - w / 2, screenH - h}; }

    private int tone(float offset) { return VisualUtil.color(theme.isOn(), color, offset, 1); }

    @Override
    protected void draw(DrawContext ctx, int w, int h) {
        PlayerEntity p = holder();
        boolean real = p != null && mc.world != null && !ModuleManager.onStage();
        int chosen = real ? p.getInventory().getSelectedSlot() : (int) (System.currentTimeMillis() / 1100 % 9);
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        at = at < 0 || !glide.isOn() ? chosen : HudDraw.approach(at, chosen, 24, dt);
        ItemStack off = real ? p.getOffHandStack() : ItemStack.EMPTY;
        boolean offLeft = !real || p.getMainArm() == Arm.RIGHT;
        for (int i = 0; i < 9; i++) size[i] = HudDraw.approach(size[i], i == chosen && bigger.isOn() ? 1 : 0, 20, dt);

        HotbarArt.under(ctx, look.get(), at, opacity.getFloat() / 100f, off.isEmpty() ? 0 : offLeft ? -1 : 1, this::tone);
        for (int i = 0; i < 9; i++) item(ctx, p, real ? p.getInventory().getStack(i) : sample(i), 3 + i * 20, size[i], i + 1);
        if (!off.isEmpty()) item(ctx, p, off, offLeft ? -26 : 192, 0, 10);
        if (numbers.isOn()) HotbarArt.numbers(ctx, chosen);
        if (real) SlotLock.drawBar(ctx, 3, 3);
        if (real && mc.options.getAttackIndicator().getValue() == AttackIndicator.HOTBAR) {
            float f = mc.player.getAttackCooldownProgress(0);
            if (f < 1) HotbarArt.charge(ctx, offLeft ? 188 : -10, f, tone(0));
        }
    }

    private ItemStack sample(int i) {
        if (sample == null) {
            sample = new ItemStack[9];
            for (int k = 0; k < 9; k++) sample[k] = SAMPLE[k] == null ? ItemStack.EMPTY : new ItemStack(SAMPLE[k], SAMPLE[k] == Items.OAK_PLANKS ? 64 : SAMPLE[k] == Items.TORCH ? 32 : 1);
        }
        return sample[i];
    }

    private void item(DrawContext ctx, PlayerEntity p, ItemStack s, int x, float big, int seed) {
        if (s.isEmpty()) return;
        var m = ctx.getMatrices();
        // the little jump of an item just picked up, as in the game
        float bob = s.getBobbingAnimationTime() - mc.getRenderTickCounter().getTickProgress(false), g = 1 + Math.max(0, bob) / 5, k = 1 + 0.14f * big;
        m.pushMatrix();
        m.translate(x + 8, 11 - 0.6f * big);
        m.scale(k, k);
        m.translate(-8, -8);
        m.pushMatrix();
        if (bob > 0) {
            m.translate(8, 12);
            m.scale(1 / g, (g + 1) / 2);
            m.translate(-8, -12);
        }
        if (p == null) ctx.drawItem(s, 0, 0, seed); else ctx.drawItem(p, s, 0, 0, seed);
        m.popMatrix();
        ctx.drawStackOverlay(mc.textRenderer, s, 0, 0);
        m.popMatrix();
    }
}
