package pl.krs.visuals.music;

import net.minecraft.client.gui.DrawContext;
import pl.krs.visuals.bridge.MusicBridge;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.module.ModulePack;

import java.util.List;

import static pl.krs.visuals.module.ModulePack.entry;
import static pl.krs.visuals.module.ModulePack.section;

public enum MusicPack implements MusicBridge {
    INSTANCE;

    public static ModulePack definition() {
        return new ModulePack("music", 1, List.of(
                section("player",
                        entry(300, MusicPanel.class, MusicPanel::new)),
                section("lyrics",
                        entry(490, SongText.class, SongText::new)),
                section("rhythm",
                        entry(600, MusicPulse.class, MusicPulse::new))));
    }

    public static void reload() { BlockFont.forget(); }

    @Override public void cameraCut() { SongText.cut(); }

    @Override public void extraPanel(DrawContext context, float tickDelta) {
        MusicPanel panel = ModuleManager.get(MusicPanel.class);
        if (panel != null && !panel.isEnabled()) panel.onHudRender(context, tickDelta);
    }

    private final CueCursor cursor = new CueCursor();

    public static void leaveWorld() { INSTANCE.cursor.clear(); }

    @Override public Cue cueAfter(int previous) {
        if (!NowPlaying.isPlaying()) {
            cursor.clear();
            return null;
        }
        return cursor.read(Lyrics.known(NowPlaying.song()), NowPlaying.time() + 0.06, previous);
    }

    /** True when the song playing is his: the artist or the title says so. Nothing is asked for, only what Windows already shows is read. */
    @Override public boolean popChoreography() {
        NowPlaying.Song s = NowPlaying.song();
        if (s == null) return false;
        String a = s.artist().toLowerCase(java.util.Locale.ROOT), t = s.title().toLowerCase(java.util.Locale.ROOT);
        return a.contains("michael jackson") || a.contains("jackson 5") || a.contains("the jacksons")
                || t.contains("billie jean") || t.contains("smooth criminal") || t.contains("thriller")
                || t.contains("beat it") || t.contains("moonwalk");
    }

    @Override public double sky() { return MusicPulse.sky(); }
    @Override public double skySpeed() { return MusicPulse.skySpeed(); }
    @Override public double aura() { return MusicPulse.aura(); }
    @Override public double wings() { return MusicPulse.wings(); }
    @Override public double pet() { return MusicPulse.pet(); }

    @Override public void want() { Rhythm.want(); }
    @Override public double energy() { return Rhythm.energy(); }
    @Override public double beat() { return Rhythm.beat(); }
    @Override public double period() { return Rhythm.period(); }
    @Override public double kick() { return Rhythm.kick(); }
    @Override public double lively() { return Rhythm.lively(); }
    @Override public double feel() { return Rhythm.feel(); }
    @Override public int drops() { return Rhythm.drops(); }
    @Override public int notes() { return Rhythm.notes(); }
    @Override public boolean sounds() { return Rhythm.sounds(); }
    @Override public double club() { return Rhythm.club(); }
    @Override public double snare() { return Rhythm.snare(); }
    @Override public double tune() { return Rhythm.tune(); }
    @Override public double note(int side) { return Rhythm.note(side); }

    public static void initialize() { Player.load(); }
    public static void tickPlayer() { Player.tick(); }
}
