package pl.krs.visuals.effect;

import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.NumberSetting;

/** Client-side time of day and clear weather. Never touches the server. */
public class Ambience extends Module {
    private final NumberSetting time = add(new NumberSetting("Time", 6000, 0, 24000, 100));
    private final BoolSetting clearWeather = add(new BoolSetting("Clear weather", true));

    public Ambience() {
        super("Ambience", "Client-side time of day and weather.", Category.WORLD);
    }

    @Override
    public void onTick() {
        mc.world.setTime(mc.world.getLevelProperties().getTime(), (long) time.getInt(), false);
    }

    public static boolean clearWeather() {
        Ambience m = ModuleManager.get(Ambience.class);
        return m != null && m.isEnabled() && m.clearWeather.isOn();
    }
}
