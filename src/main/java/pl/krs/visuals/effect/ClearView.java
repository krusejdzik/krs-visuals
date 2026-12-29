package pl.krs.visuals.effect;

import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.NumberSetting;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Less of what covers the view in a fight. Everything is the player's own screen: it only draws less, never more. */
public class ClearView extends Module {
    /** The cloud of a big explosion in the game: six puffs in each of eight ticks. */
    private static final int PUFFS = 6, TICKS = 8;
    private final NumberSetting smoke = add(new NumberSetting("Explosion smoke", 25, 0, 100, 5));
    private final NumberSetting dust = add(new NumberSetting("Block dust", 40, 0, 100, 5));

    private static final class Cloud { double x, y, z, owed; int age; }
    private final List<Cloud> clouds = new ArrayList<>();

    public ClearView() { super("ClearView", "Less smoke and smaller things on the screen in a fight.", Category.COMBAT); }

    private static ClearView on() {
        ClearView v = ModuleManager.get(ClearView.class);
        return v != null && v.isEnabled() ? v : null;
    }

    /** True when the smoke of this explosion is made here, thinner than in the game. */
    public static boolean smoke(ParticleEffect effect, double x, double y, double z) {
        ClearView v = on();
        if (v == null || v.smoke.get() >= 100) return false;
        if (effect.getType() == ParticleTypes.EXPLOSION) return ThreadLocalRandom.current().nextDouble(100) >= v.smoke.get();
        if (effect.getType() != ParticleTypes.EXPLOSION_EMITTER) return false;
        if (v.smoke.get() > 0 && v.clouds.size() < 64) {
            Cloud c = new Cloud();
            c.x = x; c.y = y; c.z = z;
            v.clouds.add(c);
        }
        return true;
    }

    public static float dust() {
        ClearView v = on();
        return v == null ? 1 : v.dust.getFloat() / 100;
    }

    @Override protected void onDisable() { clouds.clear(); }

    @Override
    public void onTick() {
        if (clouds.isEmpty()) return;
        if (mc.world == null) { clouds.clear(); return; }
        var r = ThreadLocalRandom.current();
        for (Cloud c : clouds) {
            for (c.owed += PUFFS * smoke.get() / 100; c.owed >= 1; c.owed--)
                mc.world.addParticleClient(ParticleTypes.EXPLOSION, c.x + (r.nextDouble() - r.nextDouble()) * 4, c.y + (r.nextDouble() - r.nextDouble()) * 4, c.z + (r.nextDouble() - r.nextDouble()) * 4, (double) c.age / TICKS, 0, 0);
            c.age++;
        }
        clouds.removeIf(c -> c.age >= TICKS);
    }
}
