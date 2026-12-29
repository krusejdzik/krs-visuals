package pl.krs.visuals.effect;

import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import org.joml.Vector3f;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Less of what covers the view in a fight. Everything is the player's own screen: it only draws less, never more. */
public class ClearView extends Module {
    /** The cloud of a big explosion in the game: six puffs in each of eight ticks. */
    private static final int PUFFS = 6, TICKS = 8;
    private final NumberSetting smoke = add(new NumberSetting("Explosion smoke", 15, 0, 100, 5));
    private final NumberSetting dust = add(new NumberSetting("Block dust", 15, 0, 100, 5));

    private final NumberSetting totemDust = add(new NumberSetting("Totem particles", 30, 0, 100, 5));
    private final ModeSetting totem = add(new ModeSetting("Flying totem", "Smaller", "Smaller", "At the bottom", "In the corner", "From the game", "Hidden"));
    private final NumberSetting totemSize = add(new NumberSetting("Flying totem size", 45, 15, 100, 5).when(() -> !totem.is("From the game") && !totem.is("Hidden")));
    private final NumberSetting shield = add(new NumberSetting("Shield lower by", 25, 0, 60, 5));
    private final BoolSetting bubbles = add(new BoolSetting("Hide my potion swirls", true));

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

    /** The totem that flies over the screen after it has worked: false leaves it out. at is measured from the eye, z runs away from it. */
    public static boolean totem(Vector3f at) {
        ClearView v = on();
        if (v == null || v.totem.is("From the game")) return true;
        if (v.totem.is("Hidden")) return false;
        // the further away, the wider the view
        if (v.totem.is("At the bottom")) at.y += at.z * 0.42f;
        if (v.totem.is("In the corner")) { at.x -= at.z * 0.85f; at.y -= at.z * 0.36f; }
        return true;
    }

    /** For how many ticks the totem of the game throws its particles. */
    public static int totemDust(int ticks) {
        ClearView v = on();
        return v == null ? ticks : Math.round(ticks * v.totemDust.getFloat() / 100);
    }

    /** The same for the particles of an own totem. */
    static float totemShare() {
        ClearView v = on();
        return v == null ? 1 : v.totemDust.getFloat() / 100;
    }

    public static float totemSize() {
        ClearView v = on();
        return v == null || v.totem.is("From the game") ? 1 : v.totemSize.getFloat() / 100;
    }

    /** How far down the shield goes in the first person, in blocks. */
    static float shield(ItemStack stack) {
        ClearView v = on();
        return v == null || !stack.isOf(Items.SHIELD) ? 0 : v.shield.getFloat() / 100;
    }

    /** The swirls of the player's own potions fly right before the eyes; from outside they stay. */
    public static boolean swirls(Entity who) {
        ClearView v = on();
        return v == null || !v.bubbles.isOn() || who != mc.player || !mc.options.getPerspective().isFirstPerson();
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
