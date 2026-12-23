package pl.krs.visuals.effect;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import static pl.krs.visuals.effect.Vehicles.*;

/** The engine of {@link Ride}: one loop whose pitch and loudness follow the speed. It is played on this computer only. The sounds are made by scripts/engine_sounds.py. */
final class RideSound extends MovingSoundInstance {
    private static RideSound engine, tyres;

    private float loud, high = 1;
    private boolean over;

    private RideSound(String name) {
        super(event(name), SoundCategory.PLAYERS, SoundInstance.createRandom());
        repeat = true;
        relative = true;
        attenuationType = AttenuationType.NONE;
        volume = 0.001f;
    }

    private static SoundEvent event(String name) { return SoundEvent.of(Identifier.of("krsvisuals", "ride." + name)); }

    @Override public boolean shouldAlwaysPlay() { return true; }

    @Override
    public void tick() {
        volume += (loud - volume) * 0.3f;
        pitch += (high - pitch) * 0.25f;
        if (over && volume < 0.004f || MinecraftClient.getInstance().world == null) setDone();
    }

    private void end() { over = true; loud = 0; }

    private static String of(int kind) {
        return switch (kind) {
            case BIKE -> "motor"; case CAR, COUPE -> "six"; case QUAD, TRIKE -> "single"; case SCOOTER, UNI -> "electric"; case HOVER, NEON -> "light";
            case SNOW -> "snow"; case JET -> "water"; case GLIDER -> "wind"; case PACK -> "thrust"; default -> "wheels";
        };
    }

    private static int playing = -1;

    /** Once per tick. k is the speed (1 is a sprint), burn how much the tyres slide. */
    static void run(int kind, double volume, double k, double burn, boolean hold) {
        var m = MinecraftClient.getInstance().getSoundManager();
        if (volume <= 0.01 || kind < 0) { stop(); return; }
        if (playing != kind || engine == null || engine.isDone()) {
            if (engine != null) engine.end();
            m.play(engine = new RideSound(of(kind)));
            playing = kind;
        }
        boolean coasts = kind == BOARD || kind == BMX || kind == SNOW || kind == GLIDER, motor = kind == BIKE || kind == CAR || kind == COUPE || kind == QUAD || kind == TRIKE;
        k = Math.min(1.3, k);
        // a motor climbs through three gears
        double gear = Math.min(2, Math.floor(k * 3)), in = k * 3 - gear, high = motor ? 0.72 + 0.34 * Math.min(1, in) + 0.13 * gear + (burn > 0.2 || hold ? 0.38 : 0) : coasts ? 0.75 + 0.45 * k : 0.75 + 0.65 * k + (hold ? 0.2 : 0);
        double loud = coasts ? Math.min(1, k * 1.1) : motor ? 0.42 + 0.45 * Math.min(1, k) + 0.2 * burn : 0.16 + 0.60 * Math.min(1, k) + (hold ? 0.2 : 0);
        engine.loud = (float) (loud * volume);
        engine.high = (float) high;
        if (burn > 0.2) {
            if (tyres == null || tyres.isDone() || tyres.over) m.play(tyres = new RideSound(kind == JET || kind == SNOW ? "snow" : "skid"));
            tyres.loud = (float) (0.5 * burn * volume);
            tyres.high = (float) (0.9 + 0.15 * k);
        } else if (tyres != null) tyres.end();
    }

    static void stop() {
        if (engine != null) { engine.end(); engine = null; }
        if (tyres != null) { tyres.end(); tyres = null; }
        playing = -1;
    }

    static void once(String name, Vec3d at, double volume, double pitch) {
        if (volume > 0.01) MinecraftClient.getInstance().getSoundManager().play(new PositionedSoundInstance(event(name), SoundCategory.PLAYERS, (float) volume, (float) pitch, SoundInstance.createRandom(), at.x, at.y, at.z));
    }
}
