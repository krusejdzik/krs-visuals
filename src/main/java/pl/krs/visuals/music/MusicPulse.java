package pl.krs.visuals.music;

import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

import java.util.ArrayDeque;

/** Lets other effects move to the beat of the music playing on the computer, and adds rings on the ground. */
public class MusicPulse extends Module {
    private static final double RING = 0.9;

    private final NumberSetting strength = add(new NumberSetting("Strength", 1.0, 0.2, 2.0, 0.1));
    private final BoolSetting sky = add(new BoolSetting("Sky to the beat", true));
    private final BoolSetting aura = add(new BoolSetting("Aura and halo", true));
    private final BoolSetting wings = add(new BoolSetting("Wings to the beat", true));
    private final BoolSetting pet = add(new BoolSetting("Companion to the beat", true));
    private final BoolSetting rings = add(new BoolSetting("Ground rings", true));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6));

    private final ArrayDeque<Ring> running = new ArrayDeque<>();
    private int seen;

    private record Ring(Vec3d at, long start, float phase) {}

    public MusicPulse() { super("MusicPulse", "Sky, aura, wings and the ground move to the beat of your music.", Category.WORLD); }

    @Override
    protected void onDisable() { running.clear(); }

    @Override
    public void onTick() { Rhythm.want(); }

    private static double of(java.util.function.Predicate<MusicPulse> part, double kick, double loud) {
        MusicPulse m = ModuleManager.get(MusicPulse.class);
        return m == null || !m.isEnabled() || !part.test(m) ? 0 : m.strength.get() * (kick * Rhythm.kick() + loud * Rhythm.energy());
    }

    // what the other effects add to their size or brightness; 0 without music
    static double sky() { return of(m -> m.sky.isOn(), 0.55, 0.15); }
    static double skySpeed() { return of(m -> m.sky.isOn(), 2.0, 0.6); }
    static double aura() { return of(m -> m.aura.isOn(), 0.20, 0); }
    static double wings() { return of(m -> m.wings.isOn(), 0.11, 0); }
    static double pet() { return of(m -> m.pet.isOn(), 0.20, 0); }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        long now = System.nanoTime();
        int hits = Rhythm.hits();
        if (hits != seen) {
            seen = hits;
            if (rings.isOn() && !mc.player.isSpectator()) {
                running.addLast(new Ring(Fx.ground(Render3D.lerpPos(mc.player, c.tickDelta)), now, hits % 5 * 0.2f));
                if (running.size() > 6) running.removeFirst();
            }
        }
        running.removeIf(r -> (now - r.start) / 1e9 > RING);
        for (Ring r : running) {
            double t = (now - r.start) / 1e9 / RING, a = Math.min(1, t * 8) * (1 - t) * (1 - t) * Math.min(1, 0.55 + 0.3 * strength.get());
            double radius = 0.35 + 3.3 * Math.sqrt(strength.get()) * Fx.out(t);
            Render3D.glowRing(c, r.at.x, r.at.y + 0.03, r.at.z, radius, 0.02, 0.24, 64, i -> {
                int col = VisualUtil.color(useTheme.isOn(), color, r.phase + i / 1000f, 1);
                return ColorUtil.withAlpha(col, (int) ((col >>> 24) * a));
            });
        }
    }
}
