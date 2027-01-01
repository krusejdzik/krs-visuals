package pl.krs.visuals.effect;

import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

/** Animated cape on your own character. Only the texture is replaced, so the vanilla cape movement stays. */
public class Cape extends Module {
    /** Without this the game would put the cape sheet on an elytra. */
    private static final Identifier ELYTRA_ID = Identifier.ofVanilla("textures/entity/equipment/wings/elytra.png");
    private static final AssetInfo.TextureAsset ELYTRA = new AssetInfo.TextureAssetInfo(ELYTRA_ID, ELYTRA_ID);

    private final ModeSetting design = add(new ModeSetting("Design", "Aurora", "Aurora", "Galaxy", "Flame", "Waves", "Geometric",
            "Creeper", "Portal", "Lava", "Ender", "Diamonds", "Redstone", "Landscape", "Underwater"));
    private final NumberSetting speed = add(new NumberSetting("Speed", 1.0, 0, 3.0, 0.1));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6));

    private final CapeTexture texture;
    private final AssetInfo.TextureAsset asset;
    private static int others;
    private double time;
    private boolean painted;
    private SkinTextures source, result;

    public Cape() { this("cape"); }
    private Cape(String name) {
        super("Cape", "Animated cape on your back.", Category.PLAYER);
        texture = new CapeTexture(name);
        asset = new AssetInfo.TextureAssetInfo(texture.id, texture.id);
    }
    /** A cape of another player, with a picture of its own. */
    static Cape ofOther() { return new Cape("cape_" + ++others); }

    @Override
    protected void onDisable() {
        painted = false;
        source = result = null;
    }

    @Override
    public void onTick() {
        time += speed.get() / 20;
        if (painted && VisualUtil.firstPerson() && mc.currentScreen == null) return;
        paint();
    }

    private int first() { return useTheme.isOn() ? Bridges.STYLE.primary() : color.isGradient() ? color.getRaw() : color.get(); }
    private int next() { return useTheme.isOn() ? Bridges.STYLE.secondary() : color.isGradient() ? color.getSecond() : ColorUtil.lerp(color.get(), 0xFFFFFFFF, 0.45f); }
    private void paint() {
        texture.paint(design.get(), time, first(), next());
        painted = true;
    }

    long paintedAt;
    void step() { time += speed.get() / 20; }
    void paintLater() { paintedAt = System.nanoTime(); painted |= texture.paintLater(design.get(), time, first(), next()); }
    void close() { painted = false; texture.close(); }

    /** The player's skin with our cape, or the original when the effect is off. */
    public static SkinTextures apply(SkinTextures original) {
        Cape m = ModuleManager.get(Cape.class);
        return m == null || !m.isEnabled() ? original : m.on(original);
    }
    /** The same for somebody who shares their effects. */
    public static SkinTextures applyOther(net.minecraft.entity.player.PlayerEntity p, SkinTextures original) {
        Cape m = SharedEffects.cape(p);
        return m == null ? original : m.on(original);
    }

    private SkinTextures on(SkinTextures original) {
        Cape m = this;
        if (!m.painted || original == null) return original;
        if (m.source != original) {
            m.source = original;
            m.result = new SkinTextures(original.body(), m.asset, original.elytra() != null ? original.elytra() : ELYTRA,
                    original.model(), original.secure());
        }
        return m.result;
    }
}
