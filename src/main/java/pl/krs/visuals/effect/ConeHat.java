package pl.krs.visuals.effect;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

/** Hats: the glowing cone, other hats of light from {@link LaserHats}, or the blocky ones from {@link Hats}. The name is the config key from when there was only the cone. */
public class ConeHat extends Module {
    private final ModeSetting kind = add(new ModeSetting("Kind", "Model", "Model", "Laser"));
    private final ModeSetting model = add(new ModeSetting("Hat", "Royal crown", Hats.NAMES).when(() -> kind.is("Model")));
    private final ModeSetting laser = add(new ModeSetting("Laser hat", "Cone", LaserHats.NAMES).when(() -> kind.is("Laser")));
    private final NumberSetting scale = add(new NumberSetting("Hat size", 1.0, 0.9, 1.6, 0.05).when(() -> !cone()));
    private final NumberSetting size = add(new NumberSetting("Size", 0.6, 0.2, 1.5, 0.05).when(this::cone));
    private final NumberSetting height = add(new NumberSetting("Height", 0.5, 0.1, 1.5, 0.05).when(this::cone));
    private final BoolSetting others = add(new BoolSetting("Others", true));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6, true));

    public ConeHat() {
        super("ConeHat", "Blocky hats in the style of the game, or hats made of light.", Category.PLAYER);
    }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        float spin = spin();
        render(c, mc.player, spin);
        if (others.isOn()) {
            for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
                if (p != mc.player && !p.isInvisible() && SharedEffects.of(p) == null) render(c, p, spin);
            }
        }
    }

    static float spin() { return (float) ((VisualUtil.now() * 0.2) % 1.0); }

    private boolean cone() { return kind.is("Laser") && laser.is("Cone"); }

    /** How far the hat worn by this player reaches above the head, in blocks. */
    static double above(Entity e) {
        SharedEffects.Outfit own = SharedEffects.of(e);
        if (own != null) return own.hat == null ? 0 : own.hat.reach();
        ConeHat m = ModuleManager.get(ConeHat.class);
        if (m == null || !m.isEnabled() || e != mc.player && !m.others.isOn()) return 0;
        return m.reach();
    }

    private double reach() {
        if (cone()) return height.get();
        return kind.is("Model") ? Hats.height(model.get(), scale.get()) : LaserHats.height(laser.get(), scale.get());
    }

    void render(Render3D.Ctx c, Entity e, float spin) {
        if (e == null || e.isRemoved()) return;
        if (e.isRemoved() || e instanceof net.minecraft.entity.LivingEntity l && l.isDead() || e == mc.player && VisualUtil.firstPerson() || e instanceof PlayerEntity rider && Ride.inside(rider)) return;
        if (!cone()) {
            if (!(e instanceof PlayerEntity p)) return;
            if (kind.is("Model")) Hats.draw(c, p, model.get(), scale.get(), VisualUtil.color(useTheme.isOn(), color, 0, 1f));
            else LaserHats.draw(c, p, laser.get(), scale.get(), (phase, alpha) -> VisualUtil.color(useTheme.isOn(), color, (float) (phase - Math.floor(phase)), alpha));
            return;
        }
        Vec3d p = Render3D.lerpPos(e, c.tickDelta);
        double base = p.y + e.getHeight() + 0.03;
        double tip = base + height.get();
        double r = size.get();
        Render3D.cone(c, Render3D.GLOW, p.x, base, tip, p.z, r, 64,
                i -> VisualUtil.color(useTheme.isOn(), color, i / 1000f + spin, 0.6f),
                VisualUtil.color(useTheme.isOn(), color, spin, 0.2f));
        Render3D.glowRing(c, p.x, base, p.z, r, 0.012, 0.07, 64,
                i -> VisualUtil.color(useTheme.isOn(), color, i / 1000f + spin, 0.95f));
        Render3D.glowDot(c, p.x, tip, p.z, 0.07, VisualUtil.color(useTheme.isOn(), color, spin, 0.8f));
    }
}
