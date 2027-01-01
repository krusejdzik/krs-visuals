package pl.krs.visuals.world;

import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.render.GlowParticles;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

import java.util.concurrent.ThreadLocalRandom;

/** Glowing motes drifting slowly around the player: classic glow, fireflies, snow or petals. */
public class GlowMotes extends Module {
    private static final int WARM = 0xFFFFC15E;
    private static final int SNOW_WHITE = 0xFFF3F7FF;
    private static final int PETAL_PINK = 0xFFF7A8C4;

    private final ModeSetting mode = add(new ModeSetting("Mode", "Glow", "Glow", "Fireflies", "Snow", "Petals"));
    private final NumberSetting amount = add(new NumberSetting("Amount", 80, 10, 300, 10));
    private final NumberSetting range = add(new NumberSetting("Range", 12, 4, 24, 1));
    private final NumberSetting size = add(new NumberSetting("Size", 0.08, 0.03, 0.25, 0.01));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6, true));
    private final GlowParticles glow = new GlowParticles();
    private String lastMode;

    public GlowMotes() {
        super("GlowMotes", "Glowing particles floating around you.", Category.WORLD);
    }

    @Override
    protected void onDisable() { glow.clear(); }

    @Override
    public void onTick() {
        String m = mode.get();
        if (lastMode != null && !lastMode.equals(m)) glow.clear();
        lastMode = m;

        var r = ThreadLocalRandom.current();
        double d = range.get();
        Vec3d base = mc.player.getEntityPos();
        for (int i = 0; i < 6 && glow.size() < amount.getInt(); i++) {
            double x = base.x + r.nextDouble(-d, d);
            double z = base.z + r.nextDouble(-d, d);
            Vec3d pos, vel;
            float life, sz;
            switch (m) {
                case "Fireflies" -> {
                    pos = new Vec3d(x, base.y + r.nextDouble(-0.5, 1.2), z);
                    vel = new Vec3d(r.nextDouble(-0.25, 0.25), r.nextDouble(-0.1, 0.12), r.nextDouble(-0.25, 0.25));
                    life = r.nextFloat(4f, 9f);
                    sz = (float) size.get().doubleValue() * r.nextFloat(0.8f, 1.5f);
                }
                case "Snow" -> {
                    pos = new Vec3d(x, base.y + r.nextDouble(1.5, Math.max(2.5, d * 0.7)), z);
                    vel = new Vec3d(r.nextDouble(-0.12, 0.12), r.nextDouble(-0.7, -0.35), r.nextDouble(-0.12, 0.12));
                    life = r.nextFloat(6f, 12f);
                    sz = (float) size.get().doubleValue() * r.nextFloat(0.7f, 1.2f);
                }
                case "Petals" -> {
                    pos = new Vec3d(x, base.y + r.nextDouble(0.5, Math.max(1.5, d * 0.5)), z);
                    vel = new Vec3d(r.nextDouble(-0.3, 0.3), r.nextDouble(-0.4, -0.15), r.nextDouble(-0.3, 0.3));
                    life = r.nextFloat(5f, 10f);
                    sz = (float) size.get().doubleValue() * r.nextFloat(1.0f, 1.8f);
                }
                default -> {
                    pos = base.add(r.nextDouble(-d, d), r.nextDouble(-1, d * 0.5), r.nextDouble(-d, d));
                    vel = new Vec3d(r.nextDouble(-0.4, 0.4), r.nextDouble(0.05, 0.35), r.nextDouble(-0.4, 0.4));
                    life = r.nextFloat(3f, 6f);
                    sz = (float) size.get().doubleValue() * r.nextFloat(0.6f, 1.4f);
                }
            }
            glow.spawn(pos, vel, life, sz, r.nextFloat());
        }

        switch (m) {
            case "Fireflies" -> glow.wander(0.05);
            case "Snow" -> glow.sway(0.02, 1.1);
            case "Petals" -> glow.sway(0.025, 0.7);
            default -> { }
        }
    }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        switch (mode.get()) {
            case "Fireflies" -> glow.render(c, 0, 0.85, (ph, a) -> mote(WARM, ph, a, blink(ph), 0.85f));
            case "Snow" -> glow.render(c, 2.0, 0.35, (ph, a) -> mote(SNOW_WHITE, ph, a, 1f, 0.9f));
            case "Petals" -> glow.renderQuads(c, 0.8, 0.45, (ph, a) -> mote(PETAL_PINK, ph, a, 1f, 0.95f));
            default -> glow.render(c, 0, 1, (ph, a) -> VisualUtil.color(useTheme.isOn(), color, ph, a * 0.8f));
        }
    }

    /** Mode colour while "Use theme" is on, the Colour setting when it is off; alpha = fade * blink * mul. */
    private int mote(int modeColour, float phase, float alpha, float blink, float mul) {
        int base = useTheme.isOn() ? modeColour : color.get(phase);
        float a = Math.max(0f, Math.min(1f, alpha * blink * mul));
        return ColorUtil.withAlpha(base, Math.round(ColorUtil.alpha(base) * a));
    }

    private static float blink(float phase) {
        double t = VisualUtil.now();
        return 0.3f + 0.7f * (float) (0.5 + 0.5 * Math.sin(t * 2.4 + phase * Math.PI * 2));
    }
}
