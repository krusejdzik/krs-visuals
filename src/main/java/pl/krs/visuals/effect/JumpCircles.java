package pl.krs.visuals.effect;

import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Expanding shockwave ring at the feet when you jump (and optionally land). */
public class JumpCircles extends Module {
    private final NumberSetting radius = add(new NumberSetting("Radius", 1.6, 0.5, 4.0, 0.1));
    private final NumberSetting duration = add(new NumberSetting("Duration", 0.8, 0.2, 2.0, 0.05));
    private final ModeSetting mode = add(new ModeSetting("Mode", "Single", "Single", "Double"));
    private final BoolSetting wall = add(new BoolSetting("Energy wall", true));
    private final BoolSetting onLanding = add(new BoolSetting("On landing", true));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6, true));

    private final List<Wave> waves = new ArrayList<>();
    private boolean wasOnGround = true;
    private double groundY;

    public JumpCircles() {
        super("JumpCircles", "Shockwave rings when you jump or land.", Category.PLAYER);
    }

    @Override
    protected void onEnable() {
        waves.clear();
        wasOnGround = inGame() && mc.player.isOnGround();
        if (inGame()) groundY = mc.player.getY();
    }

    @Override
    protected void onDisable() {
        waves.clear();
    }

    private final Hops hops = new Hops();

    @Override
    public void onTick() {
        if (foreign()) {
            hops.tick(me());
            if (hops.ground) groundY = me().getY();
            if ((hops.jumped || hops.landed && onLanding.isOn()) && !me().isInvisible()) spawn();
            return;
        }
        boolean ground = mc.player.isOnGround();
        if (ground) groundY = mc.player.getY();
        if (wasOnGround && !ground && mc.player.getVelocity().y > 0.08) {
            spawn();
        } else if (!wasOnGround && ground && onLanding.isOn()) {
            spawn();
        }
        wasOnGround = ground;
    }

    private void spawn() {
        Vec3d p = me().getEntityPos();
        long now = System.currentTimeMillis();
        long ms = Math.max(100L, Math.round(duration.get() * 1000.0));
        double r = radius.get();
        waves.add(new Wave(p.x, groundY + 0.03, p.z, now, 0L, ms, r));
        if (mode.is("Double")) {
            waves.add(new Wave(p.x, groundY + 0.03, p.z, now, ms / 3L, ms, r));
        }
    }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        if (waves.isEmpty()) return;
        long now = System.currentTimeMillis();
        Iterator<Wave> it = waves.iterator();
        while (it.hasNext()) {
            Wave w = it.next();
            float age = (now - w.start - w.delay) / (float) w.duration;
            if (age < 0f) continue;
            if (age >= 1f) {
                it.remove();
                continue;
            }
            float ease = 1f - (float) Math.pow(1f - age, 4);
            double r = w.radius * (0.08 + 0.92 * ease);
            float alpha = (float) Math.pow(1f - age, 1.5);
            // colour travels around the ring and shifts over the wave's life
            java.util.function.IntUnaryOperator col =
                    i -> VisualUtil.color(useTheme.isOn(), color, i / 1000f + age * 0.8f, alpha);
            Render3D.band(c, w.x, w.y, w.z, r * 0.25, r, 0f, 0.28f, 72, col);
            Render3D.glowRing(c, w.x, w.y + 0.005, w.z, r, 0.025 + 0.03 * (1 - age), 0.22, 72, col);
            if (wall.isOn()) {
                Render3D.glowWall(c, w.x, w.y, w.y + 0.45 * (1 - age), w.z, r, 0.5f, 0f, 72, col);
            }
        }
    }

    private static final class Wave {
        final double x, y, z;
        final long start, delay, duration;
        final double radius;

        Wave(double x, double y, double z, long start, long delay, long duration, double radius) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.start = start;
            this.delay = delay;
            this.duration = duration;
            this.radius = radius;
        }
    }
}
