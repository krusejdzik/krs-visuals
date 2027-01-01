package pl.krs.visuals.dev;

import com.google.gson.JsonPrimitive;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.WorldSavePath;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.setting.Setting;
import pl.krs.visuals.util.Fonts;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Guided tour of every effect on a small stage, only in the development environment and only in the world "KRS Pokaz".
 *   -Dkrs.showcase=live    plays the scenes with captions, then leaves you on the stage
 *   -Dkrs.showcase=record  also writes every frame to run/showcase/&lt;scene&gt;/ and closes the game
 */
public final class Showcase {
    private static final String WORLD = "KRS Pokaz";
    private static final int SETTLE = 14;

    private static int spinning = -1;

    private interface Act { void tick(MinecraftClient mc, int t); }

    private record Scene(String id, String title, String text, int ticks, View view, boolean night,
                         String cow, String item, String[] set, Act act, String... modules) {}

    private enum View { BACK, FRONT, FIRST }

    private static final List<Scene> SCENES = new ArrayList<>();
    private static int index = -1, t, wait = 60;
    private static boolean record, done;

    private Showcase() {}

    private static void scene(String id, String title, String text, int ticks, View v, boolean night, String cow,
                              String item, String set, Act act, String... modules) {
        SCENES.add(new Scene(id, title, text, ticks, v, night, cow, item, set.isEmpty() ? new String[0] : set.split(";"), act, modules));
    }

    /** The same song in different surroundings, which are built for the scene and cleared after it. */
    private static void press(SettingsScreen s, double x, double y) {
        var c = new net.minecraft.client.gui.Click(x, y, new net.minecraft.client.input.MouseInput(0, 0));
        s.mouseClicked(c, false);
        s.mouseReleased(c);
    }

    private static void key(SettingsScreen s, int key, int with) { s.keyPressed(new net.minecraft.client.input.KeyInput(key, 0, with)); }

    private static void songPlace(String id, String title, String place, View v, Act act, String words, String... blocks) {
        scene("54-" + id, "Tekst piosenki: " + title, "Szuka wolnego miejsca", 170, v, false, "", "", "SongText.Song title=false;SongText.Letter style=Gold;SongText.Text place=" + place, (mc, t) -> {
            if (t == 0) {
                commands(mc, blocks);
                pl.krs.visuals.music.NowPlaying.demo("Poranek z klocków", "Miejsce " + id, 185);
                pl.krs.visuals.music.Lyrics.demo(pl.krs.visuals.music.NowPlaying.song(), words);
            }
            act.tick(mc, t);
            if (t == 169) commands(mc, "fill -16 -59 -11 16 -55 18 air");
        }, "SongText");
    }

    public static void init() {
        String mode = System.getProperty("krs.showcase");
        if (mode == null || !FabricLoader.getInstance().isDevelopmentEnvironment()) return;
        record = mode.equals("record");
        scenes();
        String only = System.getProperty("krs.showcase.only"); // regex on scene ids, e.g. 2[2-5]-.*
        if (only != null) SCENES.removeIf(s -> !s.id.matches(only));
        ClientTickEvents.END_CLIENT_TICK.register(Showcase::tick);
        // like a mouse: the view turns with every frame, not with every tick
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.START_MAIN.register(c -> {
            var mc = MinecraftClient.getInstance();
            if (spinning >= 0 && mc.player != null) mc.player.setYaw(45 * (float) Math.sin((spinning + mc.getRenderTickCounter().getTickProgress(true)) * 0.21));
        });
        HudElementRegistry.addLast(Identifier.of(KrsVisuals.MOD_ID, "showcase"), (ctx, c) -> {
            if (record || done || index < 0 || index >= SCENES.size()) return;
            Scene s = SCENES.get(index);
            var tr = MinecraftClient.getInstance().textRenderer;
            var a = Fonts.semibold((index + 1) + "/" + SCENES.size() + "  " + s.title);
            var b = Fonts.medium(s.text);
            int w = Math.max(tr.getWidth(a), tr.getWidth(b)) + 20, x = (ctx.getScaledWindowWidth() - w) / 2;
            HudDraw.tile(ctx, x, 8, w, 32, 8, 0xE0181A1F);
            ctx.drawText(tr, a, x + 10, 14, 0xFFF4F4F5, false);
            ctx.drawText(tr, b, x + 10, 26, 0xFFA1A1AA, false);
        });
    }

    private static void scenes() {
        Act idle = (mc, t) -> {};
        Act turn = (mc, t) -> mc.player.setYaw(t * 3f);
        Act jump = (mc, t) -> { if (t % 24 == 4) mc.player.jump(); };
        Act run = (mc, t) -> {
            double a = t * 0.16;
            mc.player.setVelocity(Math.cos(a) * 0.3, mc.player.getVelocity().y, Math.sin(a) * 0.12);
        };
        Act hit = (mc, t) -> { if (t % 18 == 6) attack(mc); };
        Act swing = (mc, t) -> { if (t % 12 == 2) mc.player.swingHand(Hand.MAIN_HAND); };

        scene("01-fala", "Fala przy skoku", "Świetlna fala pod stopami przy skoku i lądowaniu", 56, View.BACK, true, "", "", "JumpCircles.Mode=Double", jump, "JumpCircles");
        scene("02-smuga", "Smuga: wstęga", "Zostaje za Tobą, gdy się poruszasz", 60, View.BACK, true, "", "", "Trails.Mode=Ribbon", run, "Trails");
        scene("03-iskry", "Smuga: iskry", "Drugi tryb smugi", 50, View.BACK, true, "", "", "Trails.Mode=Sparks;Trails.Length=30", run, "Trails");
        for (String m : List.of("Helix", "Silk", "Fire", "Lightning", "Comet", "Cubes", "Blossom", "Crystals", "Clouds", "Rainbow"))
            scene("02-" + id(m), "Smuga: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Zostaje za Tobą, gdy biegniesz", 70, View.BACK, List.of("Helix", "Silk", "Fire", "Lightning", "Comet").contains(m), "", "", "Trails.Length=30;Trails.Mode=" + m, (mc, t) -> {
                double a = t * 0.13;
                mc.player.setVelocity(Math.cos(a) * 0.28, mc.player.getVelocity().y, Math.sin(a) * 0.28);
                if (t == 0) mc.player.setPitch(24);
                if (t == 44) mc.player.jump();
            }, "Trails");
        scene("04-kapelusz", "Czapka: świecący stożek", "Świecący kapelusz nad głową", 50, View.BACK, true, "", "", "ConeHat.Kind=Laser", turn, "ConeHat");
        Act nod = (mc, t) -> { mc.options.setPerspective(t < 30 ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK); mc.player.setYaw(35 * (float) Math.sin(t * Math.PI / 15)); mc.player.setPitch(8); if (t == 8 || t == 38) mc.player.jump(); };
        for (String m : List.of("Royal crown", "Witch", "Winter", "Top hat", "Miner", "Propeller", "Mushroom", "Slime", "TNT", "Chicken", "Flowers", "Cat ears", "Horns", "Beacon"))
            scene("41-" + m.toLowerCase().replace(' ', '-'), "Czapka: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Klocki w stylu gry, miękkie części reagują na ruch", 60, View.BACK, List.of("Miner", "Beacon").contains(m), "", "", "ConeHat.Hat=" + m, nod, "ConeHat");
        for (String m : List.of("Neon crown", "Neon wizard", "Neon top hat", "Neon cat", "Bunny", "Neon horns", "Hologram", "Fire", "Saturn"))
            scene("42-" + m.toLowerCase().replace(' ', '-'), "Czapka laserowa: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Zrobiona z samego światła", 60, View.BACK, true, "", "", "ConeHat.Kind=Laser;ConeHat.Laser hat=" + m, nod, "ConeHat");
        for (String m : pl.krs.visuals.effect.WingPack.names())
            scene("43-" + m.toLowerCase().replace(' ', '-'), "Skrzydła modelowe: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Klocki w stylu gry, oświetlone przez świat", 44, View.BACK, false, "", "", "Wings.Kind=Model;Wings.Model wings=" + m, (mc, t) -> {
                if (t == 0) { mc.player.setPitch(6); mc.player.setBodyYaw(0); }
                // stands, then sprints ahead and jumps once; the arms must not touch the wings
                mc.options.forwardKey.setPressed(t > 12 && t < 43);
                mc.options.sprintKey.setPressed(t > 12 && t < 43);
                if (t == 32) mc.player.jump();
            }, "Wings");
        for (String m : List.of("Shadow", "Dragon wings", "Pages"))
            scene("50-" + id(m), "Animacja skrzydeł: Blazingpack", "Sztywne skrzydła na zawiasie, szybkie w powietrzu", 100, View.BACK, false, "", "", "Wings.Wing animation=Blazingback;Wings.Kind=Model;Wings.Model wings=" + m, (mc, t) -> {
                if (t == 0) { mc.player.setPitch(6); mc.player.setBodyYaw(0); }
                mc.options.forwardKey.setPressed(t > 50 && t < 98);
                mc.options.sprintKey.setPressed(t > 50 && t < 98);
                if (t == 22 || t == 36 || t == 74) mc.player.jump();
            }, "Wings");
        scene("50-z-gory", "Animacja skrzydeł: Blazingpack z góry", "Skrzydła nie nachodzą na siebie", 100, View.BACK, false, "", "", "Wings.Wing animation=Blazingback;Wings.Kind=Model;Wings.Model wings=anKordii", (mc, t) -> {
            if (t == 0) { mc.player.setPitch(62); mc.player.setBodyYaw(0); }
            mc.options.forwardKey.setPressed(t > 50 && t < 98);
            mc.options.sprintKey.setPressed(t > 50 && t < 98);
            if (t == 22 || t == 36 || t == 74) mc.player.jump();
        }, "Wings");
        for (String m : List.of("Ring", "Magic circle", "Helix", "Brackets", "Orbit cubes", "Spirits", "Box", "Radar", "Orbits", "Lightning cage", "Crosshair lock", "Flame ring", "Falling rings"))
            scene("46-" + id(m), "Znacznik celu: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Światło wokół istoty, którą trafiasz", 50, View.FIRST, true, "tough", "diamond_sword", "TargetMarker.Mode=" + m, hit, "TargetMarker");
        for (String m : List.of("Diamond", "Arrow", "Skull", "Swords", "Crown"))
            scene("46-" + id(m), "Znacznik celu: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Klocki w stylu gry nad celem", 50, View.FIRST, false, "tough", "diamond_sword", "TargetMarker.Kind=Model;TargetMarker.Model marker=" + m, hit, "TargetMarker");
        for (String m : List.of("Slash", "Shards", "Rays", "Arcs", "Hexagons", "Ring", "Particles", "Both"))
            scene("44-" + id(m), "Efekt trafienia: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Światło w miejscu ciosu", 36, View.FIRST, true, "tough", "diamond_axe", "HitEffect.Mode=" + m, hit, "HitEffect");
        for (String m : List.of("Pieces", "Hearts", "Stars", "Snowflakes", "Emeralds", "Coins"))
            scene("45-" + id(m), "Efekt trafienia: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Klocki w miejscu ciosu", 54, View.FIRST, false, "tough", "diamond_axe", "HitEffect.Kind=Model;HitEffect.Model effect=" + m, hit, "HitEffect");
        // falls on the target, as for a real critical hit
        Act drop = (mc, t) -> { if (t % 22 == 2) mc.player.jump(); if (t % 22 == 11) attack(mc); };
        scene("44-krytyk", "Mocniejszy krytyk", "Przy ciosie krytycznym efekt jest większy", 44, View.FIRST, true, "tough", "diamond_axe", "HitEffect.Mode=Slash", drop, "HitEffect");
        scene("45-krytyk", "Mocniejszy krytyk", "Przy ciosie krytycznym efekt jest większy", 44, View.FIRST, false, "tough", "diamond_axe", "HitEffect.Kind=Model;HitEffect.Model effect=Stars", drop, "HitEffect");
        for (String m : List.of("Steady", "Fading", "White flash", "Pulse", "Rainbow"))
            scene("47-" + id(m), "Kolor trafienia: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Własny kolor zamiast czerwonego błysku", 36, View.FIRST, false, "tough", "diamond_axe", "HitColor.Flash style=" + m, hit, "HitColor");
        scene("09-babelki", "Bąbelki trafienia", "Miękki bąbelek w miejscu ciosu", 54, View.FIRST, true, "tough", "diamond_sword", "HitEffect.Mode=Bubbles", hit, "HitEffect");
        Act last = (mc, t) -> { if (t == 0) commands(mc, "tp @a 0.5 -59 -0.5 0 8"); if (t == 4) defeat(mc); };
        for (String m : List.of("Glow burst", "Light pillar", "Fireworks", "Implosion", "Shockwave", "Lightning", "Particles"))
            scene("48-" + id(m), "Efekt pokonania: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Gdy pokonasz przeciwnika", 50, View.FIRST, true, "mannequin", "diamond_sword", "DefeatEffect.Mode=" + m, last, "DefeatEffect");
        for (String m : List.of("Pixels", "Soul", "Gravestone", "Coin fountain"))
            scene("48-" + id(m), "Efekt pokonania: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Klocki w stylu gry", m.equals("Gravestone") ? 110 : 56, View.FIRST, false, "mannequin", "diamond_sword", "DefeatEffect.Kind=Model;DefeatEffect.Model defeat=" + m, last, "DefeatEffect");
        Act fatal = (mc, t) -> { if (t == 0) commands(mc, "tp @a 0.5 -59 -1.8 0 -4"); dummy(mc, t); };
        for (String m : List.of("Giant sword", "Anvil", "Jaws", "Meteor", "Ice prison", "Black hole", "Thunderstorm", "Ascension", "Limb ripper", "Heart ripper", "Head ripper", "Split in half", "Thousand cuts", "Torn by chains", "Hellfire", "Spinning blade", "Dragon bite", "Two shadows", "Spike pit", "Bone breaker", "Giant fist", "Meat grinder", "Kraken", "Guillotine"))
            scene("49-" + id(m), "Fatality: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Scena zamiast ciała pokonanego gracza, tylko obraz", List.of("Giant sword", "Anvil", "Jaws", "Meteor", "Ice prison", "Black hole", "Thunderstorm", "Ascension").contains(m) ? 78 : 102, View.FIRST, List.of("Black hole", "Thunderstorm", "Ascension").contains(m), "", "diamond_sword", "Fatality.Volume=0;Fatality.Fatality=" + m, fatal, "Fatality");
        for (String m : List.of("Giant sword", "Limb ripper"))
            scene("51-manekin-" + id(m), "Fatality na manekinie", "Manekin ma skórkę, więc liczy się jak gracz", 100, View.FIRST, false, "mannequin", "diamond_sword", "Fatality.Volume=0;Fatality.Fatality=" + m,
                    (mc, t) -> { if (t == 0) commands(mc, "tp @a 0.5 -59 -0.1 0 -4"); if (t == 12) attack(mc); if (t == 16) commands(mc, "tp @a 0.5 -59 -1.8 0 -4"); }, "Fatality");
        String words = "[00:00.60]Klocek po klocku rośnie ten świt\n[00:03.00]źdźbła trawy drżą, gdy ruszam przez noc i cień\n[00:06.20]Hej, hej!\n[00:07.60]\n";
        for (String[] m : new String[][]{{"Assemble", "Shatter", "Colour", "Word by word"}, {"Drop", "Fly away", "Gold", "Word by word"}, {"Rise", "Shrink", "Frost", "Whole line"}, {"Spin in", "Shatter", "Rainbow", "Word by word"}, {"Assemble", "Shatter", "Magma", "Whole line"}})
            scene("52-" + id(m[0]) + "-" + id(m[2]), "Tekst piosenki 3D: " + pl.krs.visuals.util.Pl.t(m[0]).toLowerCase(), "Litery z klocków, równo z muzyką", 160, m[2].equals("Frost") ? View.BACK : View.FIRST, m[2].equals("Magma"), "", "", "SongText.Text motion=Calm;SongText.Entrance=" + m[0] + ";SongText.Exit=" + m[1] + ";SongText.Letter style=" + m[2] + ";SongText.Timing=" + m[3], (mc, t) -> {
                if (t == 0) {
                    mc.player.setPitch(4);
                    pl.krs.visuals.music.NowPlaying.demo("Poranek z klocków", "Przykład " + m[0], 185);
                    pl.krs.visuals.music.Lyrics.demo(pl.krs.visuals.music.NowPlaying.song(), words);
                }
                if (t > 70 && t < 120) mc.player.setYaw(25 * (float) Math.sin((t - 70) * Math.PI / 25));
                mc.options.forwardKey.setPressed(t > 110 && t < 150);
            }, "SongText", "MusicPanel");
        String long_ = "[00:00.50]Klocek po klocku rośnie ten świt\n[00:03.00]źdźbła trawy drżą, gdy ruszam przez noc i cień\n[00:06.00]Idę dalej przed siebie\n[00:08.60]\n";
        String[] hall = {"fill -2 -59 -4 -2 -56 18 stone_bricks", "fill 2 -59 -4 2 -56 18 stone_bricks", "fill -2 -56 -4 2 -56 18 stone_bricks", "setblock -1 -57 2 wall_torch[facing=east]", "setblock 1 -57 8 wall_torch[facing=west]", "setblock -1 -57 14 wall_torch[facing=east]", "tp @a 0.5 -59 -2.5 0 2"};
        String[] wall = {"fill -10 -59 9 12 -55 9 stone_bricks", "fill 6 -59 -4 6 -55 9 smooth_stone"};
        songPlace("otwarta", "Otwarta przestrzeń", "Smart", View.FIRST, (mc, t) -> { if (t > 60) mc.player.setYaw(30 * (float) Math.sin((t - 60) * Math.PI / 50)); }, long_);
        songPlace("korytarz-dawniej", "Korytarz, dawniej", "Straight ahead", View.FIRST, (mc, t) -> mc.options.forwardKey.setPressed(t > 30 && t < 110), long_, hall);
        songPlace("korytarz", "Korytarz", "Smart", View.FIRST, (mc, t) -> mc.options.forwardKey.setPressed(t > 30 && t < 110), long_, hall);
        songPlace("pokoj", "Mały pokój", "Smart", View.FIRST, (mc, t) -> { if (t > 50) mc.player.setYaw((t - 50) * 1.6f); }, long_,
                "fill -3 -59 -2 3 -55 4 spruce_planks hollow", "fill -2 -59 -1 2 -59 3 oak_planks", "setblock 2 -57 3 lantern[hanging=false]", "fill -2 -58 3 -1 -57 3 bookshelf", "setblock 2 -58 3 crafting_table", "tp @a 0.5 -58 0.5 0 2");
        songPlace("sciana-obok", "Ściana obok", "Smart", View.FIRST, (mc, t) -> mc.options.forwardKey.setPressed(t > 40 && t < 100), long_, "fill -1 -59 -4 -1 -55 18 stone_bricks", "tp @a 0.7 -59 -2.5 0 4");
        songPlace("las", "Bieg przez las", "Smart", View.FIRST, (mc, t) -> { mc.options.forwardKey.setPressed(t > 20 && t < 100); mc.player.setSprinting(t > 20); if (t > 30 && t % 14 == 0) mc.player.jump(); }, long_,
                "fill -2 -59 3 -2 -55 3 oak_log", "fill 3 -59 5 3 -55 5 oak_log", "fill -3 -59 9 -3 -55 9 oak_log", "fill 2 -59 11 2 -55 11 oak_log", "fill -1 -59 15 -1 -55 15 oak_log", "fill 5 -59 1 5 -55 1 oak_log", "fill -6 -59 6 -6 -55 6 oak_log", "fill 4 -59 15 4 -55 15 oak_log", "fill -8 -55 0 -2 -55 18 oak_leaves keep", "fill 2 -55 0 8 -55 18 oak_leaves keep", "tp @a 0.5 -59 -8.5 0 2");
        songPlace("z-boku", "Widok z tyłu, bieg i skoki", "Smart", View.BACK, (mc, t) -> { if (t == 0) mc.player.setPitch(6); mc.options.forwardKey.setPressed(t > 30 && t < 110); mc.player.setSprinting(t > 30); if (t > 40 && t % 14 == 0) mc.player.jump(); }, long_, "tp @a 0.5 -59 -9.5 0 6");
        for (String m : List.of("Smart", "Stays in place"))
            songPlace("lot-" + id(m), "Szybki lot, " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), m, View.BACK, (mc, t) -> { if (t == 0) mc.player.setPitch(4); mc.player.setVelocity(0, 0.02, Math.min(1.4, t * 0.05)); if (t == 167) commands(mc, "tp @a 0.5 -59 0.5 0 10"); }, long_, "tp @a 0.5 -30 0.5 0 4");
        songPlace("nos-w-scianie", "Tuż przy ścianie", "Smart", View.FIRST, (mc, t) -> { mc.options.forwardKey.setPressed(t > 40 && t < 100); if (t > 110) mc.player.setYaw((t - 110) * 2); }, long_, "fill -9 -59 4 9 -55 4 stone_bricks");
        songPlace("na-scianach", "Na ścianach", "On walls", View.FIRST, (mc, t) -> { if (t > 50) mc.player.setYaw(Math.max(-75, (50 - t) * 2.5f)); }, long_, wall);
        for (String p : List.of("Smart", "On walls")) songPlace("trawa-" + id(p), "Wysoka trawa i pochodnie", p, View.FIRST, (mc, t) -> { mc.options.forwardKey.setPressed(t > 60 && t < 100); if (t > 110) mc.player.setYaw(20 * (float) Math.sin((t - 110) * Math.PI / 30)); }, long_,
                "fill -16 -60 -11 16 -60 18 grass_block", "fill -8 -59 1 8 -59 17 short_grass", "fill -3 -59 4 -2 -59 12 tall_grass[half=lower]", "fill -3 -58 4 -2 -58 12 tall_grass[half=upper]", "fill 2 -59 5 3 -59 5 torch", "fill 0 -59 8 1 -59 8 torch", "tp @a 0.5 -59 -2.5 0 6");
        Act play = (mc, t) -> { mc.options.forwardKey.setPressed(t > 20 && t < 70); mc.player.setSprinting(t > 20 && t < 70); if (t > 75) mc.player.setYaw(100 * (float) Math.sin((t - 75) * Math.PI / 24)); };
        songPlace("live", "Na live", "At the side", View.FIRST, play, long_);
        songPlace("live-z-tylu", "Na live, widok z tyłu", "At the side;SongText.Text side=High on the right;SongText.Text motion=Calm", View.BACK, play, long_);
        songPlace("live-lot", "Na live, w powietrzu", "At the side", View.FIRST, (mc, t) -> { if (t == 0) mc.player.setPitch(-25); if (t == 167) commands(mc, "tp @a 0.5 -59 0.5 0 10"); mc.player.setVelocity(0, 0.02, 0); }, long_, "tp @a 0.5 -10 0.5 0 -25");
        songPlace("live-korytarz", "Na live, korytarz", "At the side", View.FIRST, (mc, t) -> mc.options.forwardKey.setPressed(t > 30 && t < 110), long_, hall);
        songPlace("na-niebie", "Na niebie", "In the sky", View.FIRST, (mc, t) -> { if (t == 0) mc.player.setPitch(-12); if (t > 60) mc.player.setYaw(20 * (float) Math.sin((t - 60) * Math.PI / 50)); }, long_);
        // invented words, sung about as fast as quick rap
        String rap = "[00:00.40]Szybko lecą klocki, nie ma na co czekać\n[00:02.00]skok przez trzy kałuże, potem długa rzeka\n[00:03.70]noc, deszcz, światła miasta, pod butami piach\n[00:05.40]biegnę po tych dachach i nie wiem co to strach\n[00:07.20]Raz! Dwa!\n[00:08.10]I od nowa gram\n[00:09.60]\n";
        String[] hills = {"fill -16 -60 -11 16 -60 18 grass_block", "fill -10 -59 8 -3 -59 14 grass_block", "fill -8 -58 10 -4 -58 14 grass_block", "fill 4 -59 6 9 -59 9 grass_block", "fill -1 -59 10 -1 -59 10 short_grass", "fill 6 -59 14 6 -56 14 oak_log", "fill 4 -55 12 8 -55 16 oak_leaves"};
        songPlace("live-domy", "Na live, wśród ścian i wzgórz", "At the side", View.FIRST, (mc, t) -> { mc.options.forwardKey.setPressed(t > 20 && t < 80); if (t > 90) mc.player.setYaw(60 * (float) Math.sin((t - 90) * Math.PI / 40)); }, long_, hills);
        for (String p : List.of("Smart", "On walls", "In the sky", "Straight ahead", "Stays in place")) {
            songPlace("rap-" + id(p), "Dynamiczny tekst, " + pl.krs.visuals.util.Pl.t(p).toLowerCase(), p, View.BACK, (mc, t) -> { if (t == 0) mc.player.setPitch(12); mc.options.forwardKey.setPressed(t > 60 && t < 100); if (t > 100) mc.player.setYaw(35 * (float) Math.sin((t - 100) * Math.PI / 35)); }, rap, hills);
        }
        songPlace("rap-pokoj", "Dynamiczny tekst w domu, ściany", "On walls", View.FIRST, (mc, t) -> { if (t > 50) mc.player.setYaw((t - 50) * 2f); }, rap, "fill -5 -59 -4 5 -55 6 spruce_planks hollow", "setblock 4 -58 5 lantern", "setblock -4 -58 5 lantern", "tp @a 0.5 -58 0.5 0 0");
        songPlace("rap-zmiana", "Zmiana miejsca w trakcie", "Smart", View.FIRST, (mc, t) -> { if (t % 34 == 33) ((pl.krs.visuals.setting.ModeSetting) ModuleManager.getByName("SongText").getSettings().stream().filter(q -> q.getName().equals("Text place")).findFirst().orElseThrow()).cycle(true); }, rap, hills);
        for (String m : List.of("Side", "Columns", "Window"))
            scene("53-panel-" + id(m), "Układ panelu: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Do wyboru w ustawieniach motywu", 90, View.BACK, false, "", "", "Theme.Panel layout=" + m + ";Wings.Kind=Model;Wings.Model wings=Shadow", (mc, t) -> {
                if (t == 4) SettingsScreen.openForTest(Category.PLAYER, "Wings");
                if (!(mc.currentScreen instanceof SettingsScreen s)) return;
                double w = s.width;
                var at = new net.minecraft.client.gui.Click(w / 2 - 30, 24, new net.minecraft.client.input.MouseInput(0, 0));
                if (t > 30 && t < 44) s.mouseScrolled(m.equals("Side") ? w - 60 : w / 2 - 190, 140, 0, -0.5);
                if (!m.equals("Columns")) return;
                if (t == 50) s.mouseClicked(at, false); // drags the second column by its header
                if (t > 50 && t < 66) s.mouseDragged(new net.minecraft.client.gui.Click(w / 2 - 30, 24 + (t - 50) * 4, at.buttonInfo()), 0, 4);
                if (t == 66) s.mouseReleased(at);
                if (t == 72) s.mouseClicked(new net.minecraft.client.gui.Click(w / 2 - 70, 24 + 60 + 28, at.buttonInfo()), false);
            }, "Wings", "Compass");
        String two = "Theme.Panel layout=Two panels;Theme.Live preview=true;Wings.Kind=Model;Wings.Model wings=Shadow";
        scene("78-panel-wyspa", "Dwa panele", "Lista, postać i ustawienia", 150, View.FIRST, false, "", "", two, (mc, t) -> {
            if (t == 4) SettingsScreen.openForTest(Category.PLAYER, "Wings");
            if (!(mc.currentScreen instanceof SettingsScreen s)) return;
            if (t == 30 || t == 34) key(s, org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN, 0);
            if (t == 44) key(s, org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0);
            if (t == 58) key(s, org.lwjgl.glfw.GLFW.GLFW_KEY_Z, 2);
            if (t == 66) key(s, org.lwjgl.glfw.GLFW.GLFW_KEY_Y, 2);
            if (t == 76) SettingsScreen.openForTest(Category.WORLD, "LivingSky");
            if (t == 100) SettingsScreen.openForTest(Category.PLAYER, "Aura", "Colour");
            if (t > 110 && t < 125) s.mouseScrolled(s.width - 60, 140, 0, -0.5);
        }, "Wings", "LivingSky");
        scene("78-panel-szukaj", "Szukanie", "Efekty i ustawienia", 110, View.FIRST, false, "", "", two, (mc, t) -> {
            if (t == 4) SettingsScreen.openForTest(Category.PLAYER, "Wings");
            if (!(mc.currentScreen instanceof SettingsScreen s)) return;
            if (t == 20) press(s, 60, 27);
            if (t >= 34 && t < 40) s.charTyped(new net.minecraft.client.input.CharInput("głośno".charAt(t - 34), 0));
            if (t == 66) key(s, org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0);
        }, "Wings");
        scene("78-panel-zestawy", "Gotowe zestawy", "Jedno kliknięcie i jedno cofnięcie", 130, View.FIRST, false, "", "", two, (mc, t) -> {
            if (t == 4) SettingsScreen.openForTest(Category.PLAYER, "Wings");
            if (!(mc.currentScreen instanceof SettingsScreen s)) return;
            if (t == 20) s.setsForTest();
            if (t == 50) press(s, s.width / 2.0 + 110, s.height / 2.0 - 45);
            if (t == 52) pl.krs.visuals.KrsVisuals.LOGGER.info("KRS ZESTAW filmowy {}", pl.krs.visuals.config.ReadySets.FILM.active());
            if (t == 80) key(s, org.lwjgl.glfw.GLFW.GLFW_KEY_Z, 2);
            if (t == 82) pl.krs.visuals.KrsVisuals.LOGGER.info("KRS ZESTAW po cofnieciu {}", pl.krs.visuals.config.ReadySets.FILM.active());
            if (t == 100) s.setsForTest();
        }, "Wings", "Compass");
        // made for a window 960 wide in the units of the game: marks, rows, groups and a slider under a real mouse
        scene("78-panel-mysz", "Obsługa myszą", "Klikanie, przewijanie i suwak", 130, View.FIRST, false, "", "", two, (mc, t) -> {
            if (t == 4) SettingsScreen.openForTest(Category.PLAYER, "Wings");
            if (!(mc.currentScreen instanceof SettingsScreen s)) return;
            java.util.function.Consumer<String> say = w -> pl.krs.visuals.KrsVisuals.LOGGER.info("KRS MYSZ {}: czapki {} aureola {} wielkosc {}", w, ModuleManager.getByName("ConeHat").isEnabled(), ModuleManager.getByName("Halo").isEnabled(),
                    ModuleManager.getByName("Halo").getSettings().stream().filter(x -> x.getName().equals("Size")).findFirst().orElseThrow().get());
            var from = new net.minecraft.client.gui.Click(747, 173, new net.minecraft.client.input.MouseInput(0, 0));
            switch (t) {
                case 14 -> press(s, 179, 123);
                case 16 -> say.accept("znak czapek");
                case 20 -> press(s, 60, 143);
                case 30 -> s.mouseClicked(from, false);
                case 34 -> s.mouseDragged(new net.minecraft.client.gui.Click(880, 173, from.buttonInfo()), 0, 0);
                case 36 -> { s.mouseReleased(from); say.accept("suwak aureoli"); }
                case 40 -> press(s, 923, 27);
                case 42 -> say.accept("przelacznik");
                case 46, 50, 54 -> key(s, org.lwjgl.glfw.GLFW.GLFW_KEY_Z, 2);
                case 56 -> say.accept("trzy razy cofnij");
                case 60, 64, 68 -> key(s, org.lwjgl.glfw.GLFW.GLFW_KEY_Z, 3);
                case 70 -> say.accept("trzy razy ponow");
                case 74 -> press(s, 60, 349);
                case 84 -> press(s, 179, 27);
                case 100 -> press(s, 24, 24);
                case 112 -> press(s, 147, 56);
                default -> { }
            }
        }, "Wings");
        scene("78-panel-gra", "Moja gra", "Efekty na postaci w świecie", 110, View.FIRST, false, "", "", two.replace("preview=true", "preview=false"), (mc, t) -> {
            if (t == 4) SettingsScreen.openForTest(Category.PLAYER, "Wings");
            if (t == 50) SettingsScreen.openForTest(Category.COMBAT, "HeldArm");
            if (t == 85 && mc.currentScreen != null) mc.currentScreen.close();
        }, "Wings", "HeldArm", "Hotbar");
        for (String m : List.of("Side", "Columns", "Window"))
            scene("77-lista-" + id(m), "Kółko myszy nad otwartą listą", "Lista efektów przewija się dalej", 80, View.BACK, false, "", "", "Theme.Panel layout=" + m + (m.equals("Side") ? "" : ";Theme.Live preview=false"), (mc, t) -> {
                var trails = ModuleManager.getByName("Trails");
                if (t == 4) SettingsScreen.openForTest(Category.PLAYER, "Trails");
                if (t == 42) SettingsScreen.openForTest(Category.PLAYER, "SharedEffects");
                if (!(mc.currentScreen instanceof SettingsScreen s)) return;
                if (t == 14 && !m.equals("Columns")) s.mouseScrolled(m.equals("Side") ? s.width - 90 : s.width / 2.0, 200, 0, -1);
                if (t == 24) s.listForTest(trails, "Mode");
                if (t != 32) return;
                double[] was = s.listForTest(trails, null);
                // at the very end of the list, also where it sticks out of the panel
                s.mouseScrolled(was[0] - 20, was[1] + was[2] + 150, 0, -1);
                pl.krs.visuals.KrsVisuals.LOGGER.info("KRS LISTA {} otwarta {} przewiniecie {} -> {}", m, was[4], was[3], s.listForTest(trails, null)[3]);
            }, "Trails");
        scene("11-pora", "Pora dnia i pogoda", "Zmienia niebo tylko u Ciebie", 70, View.BACK, false, "", "", "", (mc, t) -> number("Ambience", "Time", t * 340), "Ambience");
        scene("12-drobinki", "Drobinki: blask", "Światełka unoszące się wokół", 46, View.BACK, true, "", "", "GlowMotes.Mode=Glow;GlowMotes.Amount=200", idle, "GlowMotes");
        scene("13-swietliki", "Drobinki: świetliki", "Ciepłe, migające przy ziemi", 46, View.BACK, true, "", "", "GlowMotes.Mode=Fireflies;GlowMotes.Amount=200;GlowMotes.Range=8", idle, "GlowMotes");
        scene("14-snieg", "Drobinki: śnieg", "Spokojnie padający śnieg", 46, View.BACK, true, "", "", "GlowMotes.Mode=Snow;GlowMotes.Amount=300;GlowMotes.Range=8", idle, "GlowMotes");
        scene("15-platki", "Drobinki: płatki", "Opadające różowe płatki", 46, View.BACK, false, "", "", "GlowMotes.Mode=Petals;GlowMotes.Amount=300;GlowMotes.Range=8", idle, "GlowMotes");
        scene("64-celowniki", "Gotowe celowniki", "Wzory, własne i rysowanie", 120, View.FIRST, false, "", "", "", (mc, t) -> {
            if (t == 2) { pl.krs.visuals.gui.CrosshairScreen.show(0); mc.setScreen(new pl.krs.visuals.gui.CrosshairScreen(null)); }
            if (t == 40) { pl.krs.visuals.gui.CrosshairScreen.show(2); pl.krs.visuals.screen.Crosshair.get().apply(pl.krs.visuals.screen.CrosshairStyle.READY.get(20).style()); }
            if (t == 80) pl.krs.visuals.gui.CrosshairScreen.show(1);
            if (t == 119) { pl.krs.visuals.gui.CrosshairScreen.show(0); mc.setScreen(null); }
        }, "Crosshair");
        scene("64-celownik-w-grze", "Celowniki w grze", "Co chwilę inny", 24 * 6, View.FIRST, false, "tough", "diamond_sword", "", (mc, t) -> {
            if (t % 6 == 0) pl.krs.visuals.screen.Crosshair.get().apply(pl.krs.visuals.screen.CrosshairStyle.READY.get(t / 6 % 24).style());
            if (t % 24 == 8) attack(mc);
        }, "Crosshair");
        scene("65-skorka", "Własna skórka", "Z pliku, także bez konta premium", 120, View.BACK, false, "", "", "", (mc, t) -> {
            if (t == 2) pl.krs.visuals.effect.Skins.refresh();
            if (t == 20 && !pl.krs.visuals.effect.Skins.list().isEmpty()) pl.krs.visuals.effect.CustomSkin.get().choose(pl.krs.visuals.effect.Skins.list().getLast().name());
            if (t == 60) mc.setScreen(new pl.krs.visuals.gui.SkinScreen(null));
            if (t == 119) { mc.setScreen(null); pl.krs.visuals.effect.CustomSkin.get().choose(""); }
        }, "CustomSkin");
        scene("16-celownik", "Celownik", "Rozszerza się, gdy idziesz", 50, View.FIRST, false, "", "", "Crosshair.Length=7;Crosshair.Thickness=2;Crosshair.Gap=3", (mc, t) -> { if (t / 12 % 2 == 1) mc.player.setVelocity(t / 24 % 2 == 0 ? 0.12 : -0.12, 0, 0); }, "Crosshair");
        scene("17-dlon", "Pozycja dłoni", "Przesuwa, obraca i skaluje przedmiot", 60, View.FIRST, false, "", "diamond_sword", "", (mc, t) -> {
            double a = Math.sin(t * Math.PI * 2 / 60);
            number("ViewModel", "X", -0.35 * Math.max(0, a));
            number("ViewModel", "RotY", 60 * a);
            number("ViewModel", "Scale", 1 + 0.4 * Math.max(0, -a));
        }, "ViewModel");
        for (String[] m : new String[][]{{"Smooth", "płynna"}, {"Slide", "cięcie"}, {"Sweep", "szeroki zamach"}, {"Chop", "rąbnięcie z góry"}, {"Uppercut", "cios od dołu"}, {"Push", "pchnięcie"}, {"Spin", "obrót"}, {"Flip", "salto"}, {"Double slash", "podwójne cięcie"}, {"Whirlwind", "wir"}, {"Hammer", "młot"}, {"Reverse grip", "odwrócony chwyt"}, {"Thrust combo", "seria pchnięć"}, {"Backhand", "z bekhendu"}, {"Meteor", "meteor"}, {"Katana", "katana"}})
            scene("18-" + id(m[0]), "Animacja uderzenia: " + m[1], "Inny zamach ręką, sam cios bez zmian", 38, View.FIRST, false, "", "diamond_sword", "SwingAnimation.Mode=" + m[0], swing, "SwingAnimation");
        for (String kind : List.of("Laser", "Minecraft")) {
            scene("82-krysztaly-" + id(kind), "Kryształy", "Dwa rodzaje, dziewiętnaście wyglądów", 180, View.FIRST, kind.equals("Laser"), "", "", "Crystals.Kind=" + kind, (mc, t) -> {
                if (t % 90 == 0) {
                    commands(mc, "kill @e[type=end_crystal]", "fill -14 -60 -10 14 -60 16 obsidian", "tp @a 0.5 -59 0.5 0 4");
                    for (int i = 0; i < 5; i++) commands(mc, "summon end_crystal " + (-3.3 + i * 1.9) + " -59 4.6 {ShowBottom:0b}");
                    pl.krs.visuals.effect.Crystals.demo = t / 90 * 5;
                }
                if (t == 179) { pl.krs.visuals.effect.Crystals.demo = -1; commands(mc, "kill @e[type=end_crystal]", "fill -16 -60 -11 16 -60 18 deepslate_tiles"); }
            }, "Crystals");
            String[] booms = kind.equals("Laser") ? new String[]{"Shockwave", "Rays", "Spiral", "Implosion", "Lightning", "From the game"} : new String[]{"Crystal pieces", "Pixel fire", "Hearts", "Stars", "Snowflakes", "Big skull"};
            String[] looks = kind.equals("Laser") ? new String[]{"Tesseract", "Prism", "Double helix", "Black hole", "Plasma ball", "Atom"} : new String[]{"Royal crystal", "Magma", "Heart", "Nether star", "Ice crystal", "Skull"};
            scene("82-wybuch-" + id(kind), "Kryształy", "Własny wybuch zamiast dymu", 34 * 6, View.FIRST, kind.equals("Laser"), "", "", "Crystals.Kind=" + kind, (mc, t) -> {
                int i = t / 34, f = t % 34;
                if (f == 0) {
                    commands(mc, "effect give @a resistance 60 255 true", "fill -14 -60 -10 14 -60 16 obsidian", "tp @a 0.5 -59 0.5 0 6", "summon end_crystal 0.5 -59 6.5 {ShowBottom:0b}");
                    set("Crystals." + kind.replace("Minecraft", "Model") + " explosion=" + booms[i]);
                    set("Crystals." + (kind.equals("Laser") ? "Laser crystal=" : "Crystal model=") + looks[i]);
                }
                if (f == 11) commands(mc, "damage @e[type=end_crystal,limit=1] 1 player_attack by @p");
                if (t == 34 * 6 - 1) commands(mc, "effect clear @a", "fill -16 -60 -11 16 -60 18 deepslate_tiles");
            }, "Crystals");
        }
        for (String kind : List.of("Skin", "Minecraft", "Laser")) {
            String[] looks = kind.equals("Skin") ? new String[]{""} : kind.equals("Laser") ? pl.krs.visuals.effect.TotemModels.LASERS : pl.krs.visuals.effect.TotemModels.MODELS;
            for (View v : new View[]{View.FIRST, View.FRONT})
                scene("83-totem-" + id(kind) + (v == View.FIRST ? "" : "-z-przodu"), "Totemy", "Skórka gracza, modele i światło", 24 * looks.length, v, kind.equals("Laser"), "", "totem_of_undying", "Totems.Kind=" + kind, (mc, t) -> {
                    if (t == 0) commands(mc, "item replace entity @p weapon.offhand with totem_of_undying", "fill -14 -60 -10 14 -60 16 obsidian", "tp @a 0.5 -59 0.5 0 4");
                    if (t % 24 == 0 && !kind.equals("Skin")) set("Totems." + (kind.equals("Laser") ? "Laser totem=" : "Totem model=") + looks[t / 24]);
                    if (t == 24 * looks.length - 1) commands(mc, "item replace entity @p weapon.offhand with air", "fill -16 -60 -11 16 -60 18 deepslate_tiles");
                }, "Totems");
        }
        scene("83-totem-okno", "Totemy", "Skórka z nicku gracza", 60, View.FIRST, false, "", "totem_of_undying", "Totems.Kind=Skin", (mc, t) -> {
            if (t == 4) mc.setScreen(new pl.krs.visuals.gui.TotemScreen(null));
            if (t == 59) mc.setScreen(null);
        }, "Totems");
        scene("83-totem-w-dloni", "Totemy", "Z widoczną ręką", 96, View.FIRST, false, "", "totem_of_undying", "", (mc, t) -> {
            if (t == 0) commands(mc, "tp @a 0.5 -59 0.5 0 4", "item replace entity @p weapon.offhand with totem_of_undying");
            if (t % 24 == 0) { set("Totems.Kind=" + List.of("Skin", "Minecraft", "Laser", "From the game").get(t / 24)); set("Totems.Totem model=Golden idol"); set("Totems.Laser totem=Phoenix"); }
            if (t == 95) commands(mc, "item replace entity @p weapon.offhand with air");
        }, "Totems", "HeldArm");
        String[] after = {"Leaving soul", "Golden shell", "Rising totem", "Ring of totems", "Rings of light", "Pillar of light", "Dome of light", "Phoenix"}, dust = {"In your colours", "Small totems", "Hearts", "Stars", "Sparks", "In your colours", "Small totems", "Stars"};
        for (View v : new View[]{View.FIRST, View.FRONT})
            scene("83-uzycie" + (v == View.FIRST ? "" : "-z-przodu"), "Totemy", "Efekt i cząsteczki po użyciu", 40 * after.length, v, false, "", "", "Totems.Kind=Skin", (mc, t) -> {
                int i = t / 40, f = t % 40;
                if (t == 0) commands(mc, "fill -14 -60 -10 14 -60 16 obsidian", "tp @a 0.5 -59 0.5 0 4");
                if (f == 0) {
                    set("Totems.Effect after use=" + after[i]);
                    set("Totems.Totem particles=" + dust[i]);
                    commands(mc, "item replace entity @p weapon.offhand with totem_of_undying");
                }
                if (f == 6) pl.krs.visuals.effect.Totems.pop(mc.player);
                if (t == 40 * after.length - 1) commands(mc, "item replace entity @p weapon.offhand with air", "fill -16 -60 -11 16 -60 18 deepslate_tiles");
            }, "Totems");
        for (View v : new View[]{View.FIRST, View.FRONT})
            scene("85-tarcza" + (v == View.FIRST ? "" : "-z-przodu"), "Kolor tarczy", "Czerwona, gdy topór ją zablokuje", 150, v, false, "", "diamond_sword", "", (mc, t) -> {
                if (t == 0) commands(mc, "tp @a 0.5 -59 0.5 0 4", "item replace entity @p weapon.offhand with shield");
                if (t == 75) commands(mc, "item replace entity @p weapon.offhand with shield[base_color=blue,banner_patterns=[{pattern:creeper,color:white}]]");
                if (t % 75 == 20) mc.getServer().execute(() -> mc.getServer().getPlayerManager().getPlayerList().getFirst().getItemCooldownManager().set(new net.minecraft.item.ItemStack(net.minecraft.item.Items.SHIELD), 35));
                if (t == 149) commands(mc, "item replace entity @p weapon.offhand with air");
            }, "ShieldColour");
        // the clear view with an own shield and an own totem; the axe puts the shield out of use near the end
        for (boolean on : new boolean[]{false, true}) for (boolean arm : new boolean[]{false, true}) {
            List<String> with = new java.util.ArrayList<>(List.of("Shields", "Totems", "ShieldColour"));
            if (on) with.add("ClearView");
            if (arm) with.add("HeldArm");
            scene("88-wlasne-" + (on ? "czysty" : "zwykly") + (arm ? "-reka" : ""), "Czysty widok", on ? "Własna tarcza i totem, czysty widok" : "Własna tarcza i totem", 120, View.FIRST, false, "", "diamond_sword", "Shields.Kind=Minecraft;Shields.Shield model=Royal shield;Totems.Kind=Skin;Totems.Totem particles=Small totems;Totems.Effect after use=Rings of light", (mc, t) -> {
                if (t == 0) commands(mc, "tp @a 0.5 -59 0.5 0 4", "item replace entity @p weapon.offhand with shield");
                mc.options.useKey.setPressed(t >= 20 && t < 40);
                if (t == 50) new net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket(mc.player, (byte) 35).apply(mc.getNetworkHandler());
                if (t == 96) mc.player.getItemCooldownManager().set(new net.minecraft.item.ItemStack(net.minecraft.item.Items.SHIELD), 18);
                if (t == 119) commands(mc, "item replace entity @p weapon.offhand with air");
            }, with.toArray(new String[0]));
        }
        // every shield in the visible arm, enchanted; the left hand, then the right one
        for (boolean light : new boolean[]{false, true}) for (int way = 0; way < 4; way++) {
            boolean right = way == 1, outside = way == 2, plain = way == 3;
            List<String> all = List.of(light ? pl.krs.visuals.effect.Shields.lasers() : pl.krs.visuals.effect.Shields.models());
            scene("89-tarcze-" + (light ? "laser" : "model") + (right ? "-prawa" : outside ? "-z-przodu" : plain ? "-bez-reki" : "-lewa"), "Tarcze", "Zaklęte, w widocznej ręce", all.size() * 30, outside ? View.FRONT : View.FIRST, false, "", right ? "shield[enchantments={unbreaking:3}]" : "diamond_sword", "Shields.Kind=" + (light ? "Laser" : "Minecraft"), (mc, t) -> {
                if (t == 0) commands(mc, "tp @a 0.5 -59 0.5 0 4", right ? "item replace entity @p weapon.offhand with air" : "item replace entity @p weapon.offhand with shield[enchantments={unbreaking:3}]");
                if (t % 30 == 0) set("Shields." + (light ? "Laser shield=" : "Shield model=") + all.get(t / 30));
                mc.options.useKey.setPressed(t % 30 >= 14 && t % 30 < 28);
                if (t == all.size() * 30 - 1) { mc.options.useKey.setPressed(false); commands(mc, "item replace entity @p weapon.offhand with air"); }
            }, plain ? new String[]{"Shields", "EnchantGlint"} : new String[]{"Shields", "EnchantGlint", "HeldArm"});
        }
        for (View v : new View[]{View.FRONT, View.FIRST}) {
            String[] looks = {"Kind=Skin", "Kind=Minecraft;Totem model=Golden idol", "Kind=Minecraft;Totem model=Skull king", "Kind=Laser;Laser totem=Neon totem", "Kind=Laser;Laser totem=Phoenix", "Kind=Laser;Laser totem=Rune", "Kind=Laser;Laser totem=Prism"};
            scene("89-totemy" + (v == View.FIRST ? "-oczy" : ""), "Totemy", "Z połyskiem", looks.length * 20, v, false, "", "totem_of_undying[enchantment_glint_override=true]", "", (mc, t) -> {
                if (t == 0) commands(mc, "tp @a 0.5 -59 0.5 0 4", "item replace entity @p weapon.offhand with totem_of_undying");
                if (t % 20 == 0) for (String s : looks[t / 20].split(";")) set("Totems." + s);
                if (t == looks.length * 20 - 1) commands(mc, "item replace entity @p weapon.offhand with air");
            }, "Totems", "EnchantGlint", "HeldArm");
        }
        // every shield for a while, then raised
        for (boolean light : new boolean[]{false, true}) for (View v : new View[]{View.FRONT, View.FIRST}) {
            List<String> all = light ? List.of("Neon shield", "Honeycomb", "Energy disc", "Rune shield", "Winged shield", "Prism shield") : List.of("Royal shield", "Viking shield", "Dragon shield", "Obsidian shield", "Frost shield", "Magma shield", "Skull shield", "Golden sun");
            scene("87-tarcze-" + (light ? "laser" : "model") + (v == View.FIRST ? "-oczy" : ""), light ? "Tarcze laserowe" : "Tarcze", "Opuszczona i podniesiona", all.size() * 50, v, false, "", "diamond_sword", "Shields.Kind=" + (light ? "Laser" : "Minecraft"), (mc, t) -> {
                if (t == 0) commands(mc, "tp @a 0.5 -59 0.5 0 4", "item replace entity @p weapon.offhand with shield");
                if (t % 50 == 0) set("Shields." + (light ? "Laser shield=" : "Shield model=") + all.get(t / 50));
                mc.options.useKey.setPressed(t % 50 >= 26 && t % 50 < 48);
                if (t == all.size() * 50 - 1) { mc.options.useKey.setPressed(false); commands(mc, "item replace entity @p weapon.offhand with air"); }
            }, "Shields");
        }
        for (boolean on : new boolean[]{false, true})
            scene("86-widok-" + (on ? "czysty" : "z-gry"), "Czysty widok", on ? "Mniej dymu, mały totem, niższa tarcza" : "Tak wygląda gra", 110, View.FIRST, false, "", "end_crystal", "", (mc, t) -> {
                if (t == 0) commands(mc, "effect give @a resistance 60 255 true", "fill -14 -60 -10 14 -60 16 obsidian", "tp @a 0.5 -59 0.5 0 6", "item replace entity @p weapon.offhand with shield", "effect give @a strength 60 1");
                if (t % 26 == 6 && t < 80) commands(mc, "summon end_crystal 0.5 -59 6.5 {ShowBottom:0b}");
                if (t % 26 == 14 && t < 80) commands(mc, "damage @e[type=end_crystal,limit=1] 1 player_attack by @p");
                if (t == 56) new net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket(mc.player, (byte) 35).apply(mc.getNetworkHandler());
                if (t == 109) commands(mc, "effect clear @a", "item replace entity @p weapon.offhand with air", "fill -16 -60 -11 16 -60 18 deepslate_tiles");
            }, on ? new String[]{"ClearView"} : new String[0]);
        // the real way: the server takes the totem and tells about it
        scene("84-ostatni-totem", "Licznik totemów", "Ostrzeżenie po ostatnim", 230, View.FIRST, false, "", "diamond_sword", "Totems.Kind=Skin;Totems.Effect after use=Golden shell", (mc, t) -> {
            if (t == 0) commands(mc, "gamemode survival @p", "tp @a 0.5 -59 0.5 0 4", "item replace entity @p weapon.offhand with totem_of_undying", "give @p totem_of_undying 2");
            if (t == 30 || t == 80 || t == 130) commands(mc, "effect clear @p", "damage @p 100 generic");
            if (t == 60) commands(mc, "clear @p totem_of_undying", "item replace entity @p weapon.offhand with totem_of_undying", "give @p totem_of_undying 1");
            if (t == 110) commands(mc, "clear @p totem_of_undying", "item replace entity @p weapon.offhand with totem_of_undying");
            if (t == 229) commands(mc, "effect clear @p", "effect give @p instant_health 1 10 true", "gamemode creative @p");
        }, "Totems", "TotemCount");
        scene("75-czat", "Miejsce czatu", "Czat tam, gdzie chcesz, a linki dalej działają", 60, View.FIRST, false, "", "", "", (mc, t) -> {
            var w = pl.krs.visuals.module.ModuleManager.get(pl.krs.visuals.screen.ChatPlace.class);
            int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
            int[] b = w.bounds(sw, sh);
            var hud = mc.inGameHud.getChatHud();
            if (t == 0) { w.clearPlace(); hud.clear(false); for (int i = 1; i < 5; i++) hud.addMessage(net.minecraft.text.Text.literal("Wiadomość numer " + i)); hud.addMessage(net.minecraft.text.Text.literal("[kliknij tutaj]").styled(s -> s.withClickEvent(new net.minecraft.text.ClickEvent.SuggestCommand("trafione")))); }
            if (t == 12) w.moveTo(sw - b[2] - 6, 6, sw, sh, b[2], b[3]);
            if (t == 24) mc.setScreen(new net.minecraft.client.gui.screen.ChatScreen("", false));
            if (t == 34) mc.currentScreen.mouseClicked(new net.minecraft.client.gui.Click(b[0] + 20, b[1] + b[3] - 5, new net.minecraft.client.input.MouseInput(0, 0)), false);
            if (t == 44) mc.setScreen(new pl.krs.visuals.hud.HudEditor(null));
            if (t == 59) { mc.setScreen(null); w.clearPlace(); hud.clear(false); }
        }, "ChatPlace");
        scene("79-live", "Tryb live", "Nick, współrzędne i hasło znikają z ekranu", 100, View.FIRST, false, "", "", "LiveMode.Hide my nick=true", (mc, t) -> {
            var hud = mc.inGameHud.getChatHud();
            String me = mc.getSession().getUsername();
            var ask = mc.debugHudEntryList;
            if (t == 0) {
                pl.krs.visuals.module.ModuleManager.getByName("InfoPanel").setEnabled(true);
                set("InfoPanel.Coordinates=true");
                hud.clear(false);
                hud.addMessage(net.minecraft.text.Text.literal("<Ala> hej " + me + ", idziesz na arenę? " + me.toUpperCase() + " odpisz, bo czekamy już bardzo długo i zaraz zaczynamy bez Ciebie " + me));
                hud.addMessage(net.minecraft.text.Text.literal("<").append(net.minecraft.text.Text.literal(me).styled(s -> s.withColor(0xFFAA00))).append("> już lecę"));
                commands(mc, "scoreboard objectives add krs dummy", "scoreboard objectives setdisplay sidebar krs", "scoreboard players set " + me + " krs 7", "title @a actionbar {\"text\":\"Witaj " + me + "\"}");
            }
            if (t == 12) ask.setF3Enabled(true);
            if (t == 30) { ask.setF3Enabled(false); mc.options.playerListKey.setPressed(true); }
            if (t == 42) { mc.options.playerListKey.setPressed(false); mc.setScreen(new net.minecraft.client.gui.screen.ChatScreen("", false)); }
            if (t >= 44 && t < 60 && mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen) { String all = "/login tajne1234"; mc.currentScreen.charTyped(new net.minecraft.client.input.CharInput(all.charAt(t - 44), 0)); }
            if (t == 72 && mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen) mc.currentScreen.keyPressed(new net.minecraft.client.input.KeyInput(257, 28, 0));
            if (t == 88) SettingsScreen.openForTest(Category.SCREEN, "LiveMode");
            if (t == 99) { mc.setScreen(null); hud.clear(false); commands(mc, "scoreboard objectives remove krs"); pl.krs.visuals.module.ModuleManager.getByName("InfoPanel").setEnabled(false); }
        }, "LiveMode");
        for (String[] w : new String[][]{{"bez", ""}, {"skrzydla", "Wings.Kind=Model"}, {"laser", ""}, {"korona", ""}, {"wszystko", "Wings.Kind=Model"}, {"jazda", ""}}) {
            String way = w[0];
            scene("80-postac-" + way, "Postać w ekwipunku", "Ma na sobie to samo co w grze", 40, View.FIRST, false, "", "", w[1], (mc, t) -> {
                if (t == 0) commands(mc, "clear @a", "gamemode survival @a");
                if (t == 14) mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player));
                if (t == 28) { commands(mc, "gamemode creative @a"); mc.setScreen(null); }
                if (t == 39) mc.setScreen(null);
            }, switch (way) { case "bez" -> new String[0]; case "skrzydla", "laser" -> new String[]{"Wings"}; case "korona" -> new String[]{"ConeHat", "Halo"}; case "jazda" -> new String[]{"Ride", "ConeHat", "Wings"}; default -> new String[]{"Wings", "ConeHat", "Halo", "Aura"}; });
        }
        scene("81-jazda-podglad", "Jazda na podglądzie", "Emotki nie wchodzą w drogę", 260, View.BACK, false, "", "", "Wings.Kind=Model;Wings.Model wings=Phoenix", (mc, t) -> {
            if (t == 4) SettingsScreen.openForTest(Category.PLAYER, "Ride");
            if (t == 200) SettingsScreen.openForTest(Category.PLAYER, "Emotes");
            if (t == 240) mc.setScreen(null); // the real figure goes on as it was
        }, "Ride", "ConeHat", "Wings", "Emotes");
        scene("82-klawisze", "Podgląd klawiszy", "Świeci ten, który trzymasz", 70, View.FIRST, false, "", "", "Keystrokes.Scale=2", (mc, t) -> {
            var o = mc.options;
            net.minecraft.client.option.KeyBinding[] all = {o.forwardKey, o.leftKey, o.backKey, o.rightKey, o.jumpKey, o.attackKey, o.useKey};
            for (int i = 0; i < all.length; i++) all[i].setPressed(t / 10 == i && t % 10 < 8);
        }, "Keystrokes");
        scene("77-elementy", "Elementy ekranu", "Każdy robi miejsce pozostałym", 40, View.FIRST, false, "", "diamond_sword", "", (mc, t) -> {
            if (t == 0) {
                for (var m : pl.krs.visuals.module.ModuleManager.getModules()) if (m instanceof pl.krs.visuals.hud.HudWidget w) w.clearPlace();
                commands(mc, "gamemode survival @a", "item replace entity @a armor.head with diamond_helmet[enchantments={protection:4,unbreaking:3}]", "item replace entity @a armor.chest with diamond_chestplate[enchantments={protection:4,unbreaking:3,mending:1}]", "item replace entity @a armor.legs with diamond_leggings", "item replace entity @a armor.feet with diamond_boots", "effect give @a speed 60 1 true");
            }
            if (t == 22) mc.setScreen(new pl.krs.visuals.hud.HudEditor(null));
            if (t == 39) { mc.setScreen(null); commands(mc, "clear @a", "effect clear @a", "gamemode creative @a"); }
        }, "ArmorStatus", "MusicPanel", "PotionTimers", "Keystrokes", "InfoPanel", "Compass", "Hotbar");
        for (String i : List.of("diamond_sword", "totem_of_undying", "diamond_pickaxe", "stone", "bow", "shield", "torch", "cooked_beef", "trident", "mace", "crossbow", "iron_spear", "fishing_rod", "potion", "diamond_axe"))
            scene("73-reka-" + i.replace('_', '-'), "Widoczna ręka", "Ręka trzyma przedmiot i rusza się razem z nim", 24, View.FIRST, false, "", i, "", swing, "HeldArm");
        scene("73-reka-obie", "Widoczna ręka", "Totem w drugiej ręce, jedzenie i łuk", 70, View.FIRST, false, "", "bow", "", (mc, t) -> {
            if (t == 0) commands(mc, "gamemode survival @a", "item replace entity @a weapon.offhand with totem_of_undying", "give @a arrow 5", "effect give @a hunger 5 200 true");
            if (t == 8) mc.options.useKey.setPressed(true);
            if (t == 30) { mc.options.useKey.setPressed(false); commands(mc, "item replace entity @a weapon.mainhand with golden_apple"); }
            if (t == 40) mc.options.useKey.setPressed(true);
            if (t == 69) { mc.options.useKey.setPressed(false); commands(mc, "clear @a", "gamemode creative @a"); }
        }, "HeldArm");
        scene("73-reka-rzut", "Widoczna ręka", "Trójząb: trzymanie i zamach, potem naładowana kusza", 50, View.FIRST, false, "", "trident", "", (mc, t) -> {
            if (t == 0) commands(mc, "gamemode survival @a");
            if (t == 12) mc.options.useKey.setPressed(true);
            if (t == 30) { mc.options.useKey.setPressed(false); commands(mc, "item replace entity @a weapon.mainhand with crossbow[charged_projectiles=[{id:'minecraft:arrow'}]]"); }
            if (t == 49) commands(mc, "clear @a", "gamemode creative @a");
        }, "HeldArm");
        scene("73-reka-wlocznia", "Widoczna ręka", "Włócznia: pchnięcie i natarcie", 40, View.FIRST, false, "", "iron_spear", "", (mc, t) -> {
            if (t == 0) commands(mc, "gamemode survival @a");
            if (t == 8) mc.player.swingHand(Hand.MAIN_HAND);
            if (t == 20) mc.options.useKey.setPressed(true);
            if (t == 39) { mc.options.useKey.setPressed(false); commands(mc, "clear @a", "gamemode creative @a"); }
        }, "HeldArm");
        scene("73-reka-uzycie", "Widoczna ręka", "Jedzenie, picie, stawianie bloku i kopanie", 110, View.FIRST, false, "", "golden_apple", "", (mc, t) -> {
            if (t == 0) commands(mc, "gamemode survival @a", "effect give @a hunger 5 200 true");
            mc.options.useKey.setPressed(t >= 8 && t < 26 || t >= 38 && t < 56);
            if (t == 28) commands(mc, "effect clear @a", "item replace entity @a weapon.mainhand with potion[potion_contents=water]");
            if (t == 58) commands(mc, "item replace entity @a weapon.mainhand with cherry_log 16");
            if (t == 68 || t == 76) mc.player.swingHand(Hand.MAIN_HAND);
            if (t == 84) commands(mc, "item replace entity @a weapon.mainhand with diamond_pickaxe");
            if (t > 92 && t % 3 == 0) mc.player.swingHand(Hand.MAIN_HAND);
            if (t == 109) commands(mc, "clear @a", "gamemode creative @a");
        }, "HeldArm");
        scene("73-reka-lewa", "Widoczna ręka", "Totem w lewej ręce, miecz w prawej", 24, View.FIRST, false, "", "diamond_sword", "", (mc, t) -> {
            if (t == 0) commands(mc, "item replace entity @a weapon.offhand with totem_of_undying");
            if (t == 8) mc.player.swingHand(Hand.MAIN_HAND);
            if (t == 23) commands(mc, "clear @a");
        }, "HeldArm");
        scene("73-reka-leworeczny", "Widoczna ręka", "Gracz leworęczny: miecz w lewej, totem w prawej, potem łuk", 60, View.FIRST, false, "", "diamond_sword", "", (mc, t) -> {
            if (t == 0) { mc.options.getMainArm().setValue(net.minecraft.util.Arm.LEFT); mc.options.sendClientSettings(); commands(mc, "item replace entity @a weapon.offhand with totem_of_undying"); }
            if (t == 12) mc.player.swingHand(Hand.MAIN_HAND);
            if (t == 28) commands(mc, "item replace entity @a weapon.mainhand with bow");
            if (t == 38) mc.options.useKey.setPressed(true);
            if (t == 59) { mc.options.useKey.setPressed(false); mc.options.getMainArm().setValue(net.minecraft.util.Arm.RIGHT); mc.options.sendClientSettings(); commands(mc, "clear @a"); }
        }, "HeldArm", "SwingAnimation");
        scene("73-reka-kusza", "Widoczna ręka", "Ładowanie kuszy", 50, View.FIRST, false, "", "crossbow", "", (mc, t) -> {
            if (t == 0) commands(mc, "gamemode survival @a", "give @a arrow 5", "item replace entity @a weapon.offhand with shield");
            if (t == 8) mc.options.useKey.setPressed(true);
            if (t == 38) mc.options.useKey.setPressed(false);
            if (t == 49) commands(mc, "clear @a", "gamemode creative @a");
        }, "HeldArm");
        scene("73-reka-tarcza", "Widoczna ręka", "Zasłona tarczą", 44, View.FIRST, false, "", "diamond_sword", "", (mc, t) -> {
            if (t == 0) commands(mc, "item replace entity @a weapon.offhand with shield");
            if (t == 24) mc.options.useKey.setPressed(true);
            if (t == 43) { mc.options.useKey.setPressed(false); commands(mc, "clear @a"); }
        }, "HeldArm");
        for (String m : List.of("Smooth", "Slide", "Sweep", "Chop", "Uppercut", "Push", "Spin", "Flip", "Double slash", "Whirlwind", "Hammer", "Reverse grip", "Thrust combo", "Backhand", "Meteor", "Katana"))
            scene("74-reka-" + id(m), "Widoczna ręka: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Miecz w dłoni i animacja uderzenia", 24, View.FIRST, false, "", "diamond_sword", "SwingAnimation.Mode=" + m, swing, "SwingAnimation", "HeldArm");
        for (String e : List.of("SwordTrail", "ViewModel", "OwnBody", "Ride"))
            scene("73-razem-" + id(e), "Widoczna ręka i " + pl.krs.visuals.util.Pl.t(e), "Dwie opcje naraz", 38, View.FIRST, false, "", "diamond_sword", "", swing, "HeldArm", "SwingAnimation", e);
        for (String way : List.of("bez", "opcja", "wymagana"))
            scene("76-paczka-" + way, "Pomiń paczki", "Propozycja paczki serwera bez pytania", 30, View.FIRST, false, "", "", "", (mc, t) -> {
                if (t == 2) offerPack(mc, way.equals("wymagana"));
                if (t == 20) {
                    pl.krs.visuals.KrsVisuals.LOGGER.info("KRS PACZKA {}: odpowiedź {}, {}", way, packAnswer, mc.currentScreen == null ? "bez pytania" : mc.currentScreen.getClass().getSimpleName());
                    mc.setScreen(null);
                }
            }, way.equals("bez") ? new String[0] : new String[]{"ServerPacks"});
        for (String way : List.of("pod", "nad"))
            scene("76-tekstury-" + way, "Pomiń paczki", "Wymagana paczka serwera wczytana, tekstury gry na wierzchu", 90, View.FIRST, false, "", "diamond_sword", "", (mc, t) -> {
                if (t == 2) loadPack(mc);
                if (t == 80) pl.krs.visuals.KrsVisuals.LOGGER.info("KRS PACZKA {}: {}", way, packAnswer);
                if (t == 86) mc.getServerResourcePackProvider().removeAll();
            }, way.equals("nad") ? new String[0] : new String[]{"ServerPacks"});
        scene("18-szybko", "Animacja uderzenia: szybkie klikanie", "Każdy zamach dochodzi do końca", 38, View.FIRST, false, "", "diamond_sword", "SwingAnimation.Mode=Sweep", (mc, t) -> { if (t % 3 == 0) mc.player.swingHand(Hand.MAIN_HAND); }, "SwingAnimation");
        scene("18-dlon", "Animacja uderzenia: pusta dłoń", "Działa też bez przedmiotu", 38, View.FIRST, false, "", "", "SwingAnimation.Mode=Uppercut", swing, "SwingAnimation");
        scene("19-klawisze", "Podgląd klawiszy", "Podświetla to, co wciskasz", 56, View.FIRST, false, "", "", "Keystrokes.Scale=1.5", (mc, t) -> {
            var o = mc.options;
            int k = t / 8 % 7;
            o.forwardKey.setPressed(k == 0 || k == 5);
            o.leftKey.setPressed(k == 1);
            o.backKey.setPressed(k == 2);
            o.rightKey.setPressed(k == 3 || k == 5);
            o.jumpKey.setPressed(k == 4);
            o.useKey.setPressed(k == 6);
        }, "Keystrokes");
        scene("20-panel", "Panel informacji", "FPS, ping, godzina i Twoja pozycja", 40, View.FIRST, false, "", "", "InfoPanel.Coordinates=true", (mc, t) -> mc.player.setVelocity(0.15, 0, 0), "InfoPanel");
        Act wing = (mc, t) -> { if (t == 22) mc.player.jump(); };
        Act look = (mc, t) -> mc.player.setPitch(16 + 25 * (float) Math.sin(t * 0.15));
        scene("22-energy", "Skrzydła: energia", "Machają mocniej w biegu i w powietrzu", 44, View.BACK, true, "", "", "Wings.Mode=Energy", wing, "Wings");
        scene("22-feathers", "Skrzydła: pióra", "Machają mocniej w biegu i w powietrzu", 44, View.BACK, true, "", "", "Wings.Mode=Feathers", wing, "Wings");
        scene("22-butterfly", "Skrzydła: motyl", "Machają mocniej w biegu i w powietrzu", 44, View.BACK, true, "", "", "Wings.Mode=Butterfly", wing, "Wings");
        scene("22-dragon", "Skrzydła: smok", "Machają mocniej w biegu i w powietrzu", 44, View.BACK, true, "", "", "Wings.Mode=Dragon", wing, "Wings");
        scene("22-crystal", "Skrzydła: kryształ", "Machają mocniej w biegu i w powietrzu", 44, View.BACK, true, "", "", "Wings.Mode=Crystal", wing, "Wings");
        for (String m : List.of("Phoenix", "Fairy", "Pixel", "Mechanical", "Bolts"))
            scene("22-" + m.toLowerCase(), "Skrzydła: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Machają mocniej w biegu i w powietrzu", 44, View.BACK, true, "", "", "Wings.Mode=" + m, wing, "Wings");
        for (String m : List.of("Ring", "Double", "Crown", "Orbit", "Sunburst", "Broken halo", "Infinity", "Star chain", "Hologram rings", "Eclipse"))
            scene("23-" + id(m), "Aureola laserowa: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Porusza się razem z głową", 60, View.BACK, true, "", "", "Halo.Kind=Laser;Halo.Mode=" + m, nod, "Halo");
        for (String m : List.of("Golden halo", "Blaze rods", "Amethyst", "Enchanted books", "Ender eyes", "Flower wreath", "Rain cloud", "Block planets"))
            scene("23-mc-" + id(m), "Aureola Minecraft: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Klocki w stylu gry", 60, View.BACK, false, "", "", "Halo.Kind=Minecraft;Halo.Halo model=" + m, nod, "Halo");
        for (String m : List.of("Flame", "Spiral", "Runes", "Particles", "Electric", "Galaxy", "Energy shield", "Whirlwind", "Butterflies", "Pulse waves"))
            scene("24-" + id(m), "Aura laserowa: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Światło wokół postaci", 60, View.BACK, true, "", "", "Aura.Kind=Laser;Aura.Mode=" + m, idle, "Aura");
        for (String m : List.of("Cherry petals", "Ore orbit", "Souls", "Music notes", "Hearts", "Redstone", "Bubbles", "Snowstorm"))
            scene("24-mc-" + id(m), "Aura Minecraft: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Klocki w stylu gry", 60, View.BACK, false, "", "", "Aura.Kind=Minecraft;Aura.Aura model=" + m, idle, "Aura");
        scene("25-aurora", "Peleryna: zorza", "Animowany wzór, widoczny tylko u Ciebie", 44, View.BACK, false, "", "", "Cape.Design=Aurora", idle, "Cape");
        scene("25-galaxy", "Peleryna: galaktyka", "Animowany wzór, widoczny tylko u Ciebie", 44, View.BACK, false, "", "", "Cape.Design=Galaxy", idle, "Cape");
        scene("25-flame", "Peleryna: płomień", "Animowany wzór, widoczny tylko u Ciebie", 44, View.BACK, false, "", "", "Cape.Design=Flame", idle, "Cape");
        scene("25-waves", "Peleryna: fale", "Animowany wzór, widoczny tylko u Ciebie", 44, View.BACK, false, "", "", "Cape.Design=Waves", idle, "Cape");
        scene("25-geometric", "Peleryna: geometryczna", "Animowany wzór, widoczny tylko u Ciebie", 44, View.BACK, false, "", "", "Cape.Design=Geometric", idle, "Cape");
        for (String m : List.of("Creeper", "Portal", "Lava", "Ender", "Diamonds", "Redstone", "Landscape", "Underwater"))
            scene("25-" + m.toLowerCase(), "Peleryna: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Animowane piksele, widoczne tylko u Ciebie", 60, View.BACK, false, "", "", m.equals("Landscape") ? "Cape.Speed=3;Cape.Design=" + m : "Cape.Design=" + m, idle, "Cape");
        Act sweep = (mc, t) -> { mc.player.setYaw(35 * (float) Math.sin(t * 0.12)); mc.player.setPitch(48 + 14 * (float) Math.cos(t * 0.12)); };
        for (String m : List.of("Outline", "Fill", "Both"))
            scene("26-" + m.toLowerCase(), "Obrys bloku: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Płynnie przechodzi z bloku na blok", 50, View.FIRST, false, "", "", "BlockOutline.Mode=" + m, sweep, "BlockOutline");
        for (String m : List.of("Fade", "Pop", "Rise", "Drop", "Bounce", "Spin", "From pixels", "Assemble", "Scan", "Ring", "Unfold", "Vortex", "Jelly wave", "From light"))
            scene("27-" + id(m), "Stawianie bloków: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Animuje się sam blok", 50, View.FIRST, false, "", "bookshelf 64", "PlaceAnimation.Duration=0.9;PlaceAnimation.Mode=" + m, (mc, t) -> {
                if (t == 0 || t == 49) commands(mc, "fill -8 -59 1 8 -57 10 air");
                mc.player.setPitch(33);
                mc.player.setYaw(t / 12 * 24 - 36);
                if (t % 12 == 6 && mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult h) mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, h);
            }, "PlaceAnimation");
        scene("28-zoom", "Przybliżenie", "Przytrzymaj C, aby przybliżyć", 60, View.FIRST, false, "", "", "", (mc, t) -> pl.krs.visuals.screen.Zoom.demo = t > 12 && t < 42, "Zoom");
        scene("28-kolko", "Przybliżenie kółkiem", "Kółko myszy przybliża i oddala", 80, View.FIRST, false, "", "", "", (mc, t) -> {
            pl.krs.visuals.screen.Zoom.demo = t > 6 && t < 70;
            if (t > 16 && t < 34) pl.krs.visuals.screen.Zoom.scroll(t % 2);
            if (t > 44 && t < 62) pl.krs.visuals.screen.Zoom.scroll(-(t % 2));
        }, "Zoom");
        for (String m : List.of("Vertical", "Horizontal"))
            scene("38-" + m.toLowerCase(), "Zaklęcia na zbroi", "Skróty obok wytrzymałości", 30, View.FIRST, false, "", "diamond_sword[damage=300,enchantments={sharpness:5,fire_aspect:2,looting:3,unbreaking:3,mending:1}]", "ArmorStatus.Layout=" + m, (mc, t) -> {
                if (t == 0) commands(mc, "item replace entity @a armor.head with netherite_helmet[damage=40,enchantments={protection:4,respiration:3,aqua_affinity:1,unbreaking:3,mending:1}]",
                        "item replace entity @a armor.chest with diamond_chestplate[damage=260,enchantments={protection:3,unbreaking:2}]", "item replace entity @a armor.legs with diamond_leggings[damage=420,enchantments={fire_protection:4,binding_curse:1}]",
                        "item replace entity @a armor.feet with diamond_boots[enchantments={protection:4,feather_falling:4,depth_strider:3,soul_speed:3,thorns:2,unbreaking:3,mending:1}]");
            }, "ArmorStatus");
        scene("39-jasnosc", "Pełna jasność", "Najpierw zwykła ciemność, potem efekt", 60, View.FIRST, true, "", "", "", (mc, t) -> {
            if (t == 0) commands(mc, "fill -5 -59 -3 5 -54 12 stone hollow", "fill -4 -59 -2 4 -59 11 air", "fill -3 -59 9 -2 -58 10 gold_ore", "setblock 2 -59 8 crafting_table", "fill 3 -59 9 3 -57 9 oak_log", "setblock 0 -59 10 red_wool");
            if (t == 59) commands(mc, "fill -5 -59 -3 5 -54 12 air");
            ModuleManager.getByName("Fullbright").setEnabled(t >= 25);
        }, "Fullbright");
        scene("40-panel", "Panel", "Płynnie się otwiera i zamyka", 60, View.FIRST, false, "", "", "", (mc, t) -> {
            if (t == 5) mc.setScreen(new SettingsScreen());
            if (t == 42 && mc.currentScreen != null) mc.currentScreen.close();
        });
        scene("29-ekran", "Elementy ekranu", "Kompas, stan zbroi, mikstury i prędkość", 60, View.FIRST, false, "", "diamond_sword[damage=700]", "InfoPanel.Movement speed=true", (mc, t) -> {
            if (t == 0) commands(mc, "item replace entity @a armor.head with diamond_helmet[damage=40]", "item replace entity @a armor.chest with diamond_chestplate[damage=260]",
                    "item replace entity @a armor.legs with diamond_leggings[damage=420]", "item replace entity @a armor.feet with iron_boots", "effect give @a speed 95 1", "effect give @a fire_resistance 9", "effect give @a strength 300");
            if (t == 59) commands(mc, "effect clear @a");
            mc.player.setYaw(t * 3);
            mc.player.setVelocity(0.1, 0, 0.1);
        }, "Compass", "ArmorStatus", "PotionTimers", "InfoPanel");
        scene("30-ogien", "Niższy ogień", "Najpierw zwykły ogień, potem niższy", 50, View.FIRST, false, "", "", "", (mc, t) -> {
            if (t == 0) commands(mc, "effect give @a fire_resistance 20");
            ModuleManager.getByName("LowFire").setEnabled(t >= 25); // ordinary fire first, for comparison
            boolean on = t < 49;
            mc.getServer().execute(() -> mc.getServer().getPlayerManager().getPlayerList().forEach(p -> { if (on) p.setOnFireFor(3); else p.extinguish(); }));
            if (!on) commands(mc, "effect clear @a");
        }, "LowFire");
        Act pan = (mc, t) -> { mc.player.setPitch(-24); mc.player.setYaw(-35 + t * 1.2f); };
        for (String m : List.of("Galaxy", "Aurora", "Nebula", "Black hole", "Planets", "Constellations", "Storm", "Silk"))
            scene("31-" + m.toLowerCase().replace(' ', '-'), "Żywe niebo: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Porusza się i mieni, widoczne tylko u Ciebie", 60, View.FIRST, true, "", "", "LivingSky.Speed=3;LivingSky.Mode=" + m, pan, "LivingSky");
        for (String m : List.of("Summer clouds", "Feather clouds", "Little lambs", "Rainbow", "Sun halo", "Pearl clouds", "Planets by day", "Silk ribbons"))
            scene("32-dzien-" + id(m), "Żywe niebo w dzień: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Chmury płyną, a wieczorem przechodzą w niebo nocy", 60, View.FIRST, false, "", "", "LivingSky.Speed=3;LivingSky.Day sky=" + m, (mc, t) -> {
                // the rainbow stands in the north, the halo around the sun
                if (t == 0 && m.equals("Sun halo")) commands(mc, "time set 2400");
                mc.player.setPitch(-28);
                mc.player.setYaw((m.equals("Rainbow") ? 160 : m.equals("Sun halo") ? -105 : -20) + t * 0.6f);
            }, "LivingSky");
        for (int way : new int[]{90, -90})
            scene("32-zmierzch-" + (way > 0 ? "zachod" : "wschod"), "Od dnia do nocy", "Niebo ciemnieje stopniowo, najpierw po stronie przeciwnej do słońca", 160, View.FIRST, false, "", "", "LivingSky.Mode=Galaxy;LivingSky.Day sky=Summer clouds",
                    (mc, t) -> { commands(mc, "time set " + (11300 + t * 18)); mc.player.setPitch(-18); mc.player.setYaw(way); }, "LivingSky");
        scene("32-zawsze", "Nocne niebo także w dzień", "Z ustawieniem „Kiedy: zawsze”", 40, View.FIRST, false, "", "", "LivingSky.When=Always", pan, "LivingSky");
        for (String when : List.of("Always", "Night"))
            scene("32-dom-" + when.toLowerCase(), "Niebo zostaje na dworze", "Sufit i ściany je zasłaniają, widać je tylko przez otwór w dachu", 40, View.FIRST, false, "", "", "LivingSky.When=" + when, (mc, t) -> {
                if (t == 0) commands(mc, "fill -5 -59 -4 5 -54 8 red_terracotta hollow", "fill -5 -59 -4 5 -57 -4 white_concrete", "fill -5 -59 8 5 -57 8 white_concrete", "fill -5 -59 -4 -5 -57 8 white_concrete", "fill 5 -59 -4 5 -57 8 white_concrete", "fill -4 -59 -3 4 -59 7 grass_block", "fill -2 -54 3 2 -54 6 air", "tp @a 0.5 -58 0.5 0 -18");
                mc.player.setPitch(-18);
                mc.player.setYaw(-20 + t);
                if (t == 39) commands(mc, "fill -16 -59 -11 16 -53 18 air");
            }, "LivingSky");
        for (String air : List.of("cisza", "deszcz", "burza", "snieg", "noc", "gora", "spacer"))
            scene("34-trawa-" + air, "Żywa trawa", "Trawa, kwiaty i zboże ruszają się inaczej w każdą pogodę", 100, View.FIRST, air.equals("noc"), "", "",
                    air.equals("deszcz") || air.equals("burza") ? "Rain.When=Always" : air.equals("snieg") ? "Snow.When=Always" : "LivingGrass.Wind strength=1", (mc, t) -> {
                boolean wet = air.equals("deszcz") || air.equals("burza"), cold = air.equals("snieg");
                pl.krs.visuals.world.Rain.demo = wet && t < 99;
                pl.krs.visuals.world.Snow.demo = cold && t < 99;
                if (t < 99) ModuleManager.get(pl.krs.visuals.world.LivingGrass.class).now(wet ? 1 : 0, air.equals("burza") ? 1 : 0, cold ? 1 : 0);
                if (t == 0) {
                    List<String> c = new ArrayList<>(List.of("fill -16 -60 -11 16 -60 18 grass_block", "fill 7 -59 8 12 -57 13 grass_block", "fill 9 -56 10 12 -55 13 grass_block", "fill -9 -60 9 -5 -60 14 farmland[moisture=7]", "fill -9 -59 9 -5 -59 14 wheat[age=7]", "tp @a 0.5 -59 -2 0 14"));
                    String[] plants = {"short_grass", "short_grass", "short_grass", "short_grass", "fern", "poppy", "dandelion", "oxeye_daisy", "cornflower", "azure_bluet", "red_tulip", "pink_petals[flower_amount=4]", "wildflowers[flower_amount=3]", "tall_grass", "peony", "sunflower", "lilac", "oak_sapling"};
                    var random = new java.util.Random(7);
                    for (int z = -8; z < 17; z++) for (int x = -14; x < 15; x++) {
                        if (random.nextInt(100) > 42 || x > 6 && z > 7 || x < -4 && x > -10 && z > 8 && z < 15 || Math.abs(x) < 2 && z < 1) continue;
                        String p = plants[random.nextInt(plants.length)];
                        c.add("setblock " + x + " -59 " + z + " " + p);
                        if (List.of("tall_grass", "peony", "sunflower", "lilac").contains(p)) c.add("setblock " + x + " -58 " + z + " " + p + "[half=upper]");
                    }
                    commands(mc, c.toArray(String[]::new));
                }
                if (t == 99) commands(mc, "fill -16 -59 -11 16 -53 18 air", "fill -16 -60 -11 16 -60 18 deepslate_tiles");
                if (air.equals("spacer")) mc.options.forwardKey.setPressed(t > 20 && t < 60);
                mc.player.setYaw(air.equals("gora") ? 0 : -12 + t * 0.12f);
                mc.player.setPitch(air.equals("gora") ? 62 : air.equals("spacer") ? 38 : 14);
            }, air.equals("deszcz") || air.equals("burza") ? new String[]{"LivingGrass", "Rain"} : air.equals("snieg") ? new String[]{"LivingGrass", "Snow"} : new String[]{"LivingGrass"});
        for (boolean cold : new boolean[]{false, true})
            scene("33-drzewo-" + (cold ? "snieg" : "deszcz"), "Ziemia spod ściętego drzewa", cold ? "Bieleje stopniowo" : "Moknie stopniowo, plamami", 330, View.FIRST, false, "", "", (cold ? "Snow" : "Rain") + ".When=Always", (mc, t) -> {
                if (cold) pl.krs.visuals.world.Snow.demo = t < 329; else pl.krs.visuals.world.Rain.demo = t < 329;
                if (t == 0) commands(mc, "fill -16 -60 -11 16 -60 18 grass_block", "fill -3 -56 4 3 -55 10 oak_leaves[persistent=true]", "fill 0 -59 7 0 -56 7 oak_log", "tp @a 0.5 -59 -2 0 24");
                if (t == 40) commands(mc, "fill -3 -59 4 3 -55 10 air");
                if (t == 329) commands(mc, "fill -16 -60 -11 16 -60 18 deepslate_tiles");
                mc.player.setYaw(0); mc.player.setPitch(24);
            }, cold ? "Snow" : "Rain");
        for (String air : List.of("deszcz-dzien", "burza-dzien", "deszcz-noc", "burza-noc"))
            scene("35-niebo-" + air, "Żywe niebo w złą pogodę", "Prześwituje między chmurami", 120, View.FIRST, air.endsWith("noc"), "", "", "LivingSky.Mode=Galaxy;LivingSky.Day sky=Summer clouds", (mc, t) -> {
                if (t == 0) { commands(mc, air.startsWith("burza") ? "weather thunder 100000" : "weather rain 100000", "tp @a 0.5 -59 -2 0 -22"); }
                if (mc.world != null && t > 1) { mc.world.setRainGradient(1); mc.world.setThunderGradient(air.startsWith("burza") ? 1 : 0); }
                if (t == 119) commands(mc, "weather clear 100000");
                mc.player.setPitch(-22); mc.player.setYaw(-150 + t * 0.4f);
            }, "LivingSky", "Rain");
        for (String kind : List.of("dzien", "noc", "deszcz", "burza", "pod", "skok", "spad", "gora", "skoki", "bagno", "ocean", "mroz"))
            scene("90-woda-" + kind, "Żywa woda", "Fale, odbicia, dno i światło pod powierzchnią", 160, View.FIRST, kind.equals("noc"), "", "", kind.equals("deszcz") || kind.equals("burza") ? "Rain.When=Always;LivingSky.Day sky=Summer clouds" : "LivingSky.Day sky=Summer clouds", (mc, t) -> {
                boolean wet = kind.equals("deszcz") || kind.equals("burza"), in = kind.equals("pod");
                pl.krs.visuals.world.Rain.demo = wet && t < 159;
                if (wet && t < 159) pl.krs.visuals.bridge.Bridges.WATER.weather(1, kind.equals("burza") ? 1 : 0);
                if (t == 0) {
                    List<String> c = new ArrayList<>(List.of("fill -16 -59 -11 16 -56 18 grass_block", "fill -13 -56 0 13 -56 16 sand", "fill -12 -56 1 12 -56 15 water", "fill -11 -57 2 11 -57 15 water", "fill -9 -58 4 10 -58 14 water", "fill -7 -59 6 8 -59 13 water",
                            "fill -13 -57 0 13 -60 16 sand replace grass_block", "fill -13 -60 0 13 -60 16 sand", "fill -4 -60 7 3 -60 12 gravel", "setblock -3 -59 9 seagrass", "setblock -2 -59 10 seagrass", "setblock 2 -59 8 mossy_cobblestone", "setblock 5 -58 6 mossy_cobblestone", "setblock -8 -56 3 lily_pad",
                            "fill -9 -55 17 -9 -51 17 oak_log", "fill -12 -52 15 -6 -50 18 oak_leaves[persistent=true]", "fill -11 -49 16 -7 -49 18 oak_leaves[persistent=true]",
                            "fill 7 -55 17 7 -51 17 birch_log", "fill 4 -52 15 10 -50 18 birch_leaves[persistent=true]", "fill -3 -55 17 1 -52 18 red_terracotta", in ? "tp @a 0.5 -58.9 7 0 -30" : kind.equals("gora") ? "tp @a 0.5 -55 0.3 0 55" : kind.equals("skoki") ? "tp @a 0.5 -56 6 0 42" : List.of("bagno", "ocean", "mroz").contains(kind) ? "tp @a 0.5 -55 -0.5 0 24" : "tp @a 0.5 -55 -2 0 14"));
                    String biome = kind.equals("bagno") ? "swamp" : kind.equals("ocean") ? "warm_ocean" : kind.equals("mroz") ? "snowy_plains" : "plains";
                    for (int q = 0; q < 4; q++) c.add("fillbiome " + (q % 2 * 33 - 33) + " -62 " + (q / 2 * 33 - 33) + " " + (q % 2 * 33 - 1) + " -44 " + (q / 2 * 33 - 1) + " " + biome);
                    if (kind.equals("spad")) c.addAll(List.of("fill 0 -60 5 0 -56 5 sand", "tp @a 0.5 -55 5.5 0 20", "fill -4 -55 13 4 -50 18 stone", "fill -2 -50 14 2 -50 16 water", "fill -2 -50 13 2 -50 13 water"));
                    commands(mc, c.toArray(String[]::new));
                }
                if (t == 159) commands(mc, "fill -16 -59 -11 16 -56 18 air", "fill -16 -55 -11 16 -48 18 air", "fill -16 -60 -11 16 -60 18 deepslate_tiles");
                mc.options.forwardKey.setPressed(kind.equals("skok") && t > 40 && t < 80);
                mc.options.jumpKey.setPressed(kind.equals("skok") && t > 46 && t < 52 || kind.equals("skoki") && t > 30 && t < 70 && t % 16 < 9);
                mc.player.setYaw(in ? -30 + t * 0.4f : -14 + t * 0.18f);
                mc.player.setPitch(in ? t < 90 ? -42 : 22 : kind.equals("gora") ? 50 : kind.equals("skok") ? 34 : kind.equals("skoki") ? 42 : List.of("bagno", "ocean", "mroz").contains(kind) ? 26 : 13);
            }, wet(kind) ? new String[]{"LivingWater", "Rain", "LivingSky"} : new String[]{"LivingWater", "LivingSky"});
        for (String ground : List.of("kamien", "piasek", "trawa"))
            for (boolean near : new boolean[]{false, true})
                scene("33-kaluze-" + ground + (near ? "-zoom" : ""), "Kałuże", "Odbijają to, co stoi obok, także przy zoomie", 100, View.FIRST, false, "", "", "Rain.When=Always;Rain.Realistic drops=" + !near, (mc, t) -> {
                    pl.krs.visuals.world.Rain.demo = t < 99;
                    if (t == 0) {
                        String block = ground.equals("kamien") ? "stone_bricks" : ground.equals("piasek") ? "sand" : "grass_block";
                        commands(mc, "fill -16 -60 -11 16 -60 18 " + block, "fill -10 -56 9 -4 -53 15 oak_leaves[persistent=true]", "fill -7 -59 12 -7 -54 12 oak_log",
                                "fill 3 -56 10 8 -53 15 cherry_leaves[persistent=true]", "fill 6 -59 13 6 -54 13 cherry_log", "fill -2 -59 14 1 -54 15 red_terracotta", "tp @a 0.5 -59 -2 0 24");
                    }
                    mc.options.getFov().setValue(near && t > 30 && t < 99 ? 30 : 70);
                    if (t == 99) commands(mc, "fill -16 -59 -11 16 -53 18 air", "fill -16 -60 -11 16 -60 18 deepslate_tiles");
                    mc.player.setYaw(near ? 0 : -10 + t * 0.2f);
                    mc.player.setPitch(near ? 24 : 20);
                }, "Rain");
        Act white = (mc, t) -> { pl.krs.visuals.world.Snow.demo = t < 59; mc.player.setPitch(6); mc.player.setYaw(-30 + t); };
        scene("33-snieg", "Śnieg", "Pojedyncze płatki i biała warstwa na ziemi; tu w trybie „zawsze”", 60, View.FIRST, false, "", "", "Snow.When=Always", white, "Snow");
        scene("33-snieg-zamiec", "Śnieg: zamieć", "Silny wiatr i mgła ze śniegu", 60, View.FIRST, false, "", "", "Snow.When=Always;Snow.Wind=1;Snow.Amount of snow=1;Snow.Haze in the distance=0.9", white, "Snow");
        scene("33-snieg-noc", "Śnieg pod żywym niebem", "Płatki świecą tylko tyle, ile światła pada na nie w grze", 60, View.FIRST, true, "", "", "Snow.When=Always;LivingSky.Mode=Aurora", white, "Snow", "LivingSky");
        Act walk = (mc, t) -> { pl.krs.visuals.world.Rain.demo = t < 59; mc.player.setPitch(14); mc.player.setYaw(-30 + t); };
        scene("33-deszcz", "Deszcz i kałuże", "Odbicia i kręgi od kropel; tu w trybie „zawsze”", 60, View.FIRST, false, "", "", "Rain.When=Always", walk, "Rain");
        scene("33-noc", "Kałuże pod żywym niebem", "Galaktyka odbija się w wodzie", 60, View.FIRST, true, "", "", "Rain.When=Always;Rain.Puddles=0.9;LivingSky.Speed=3", walk, "Rain", "LivingSky");
        Act gaze = (mc, t) -> { mc.player.setPitch(4); mc.player.setYaw(-30 + t); };
        scene("34-mgla", "Mgła", "Własny kolor i gęstość", 60, View.FIRST, false, "", "", "Fog.Distance=48;Fog.Ground mist=0", gaze, "Fog");
        scene("34-opar", "Mgła: opar przy ziemi", "Powoli pełznie po ziemi", 60, View.FIRST, false, "", "", "Fog.Ground mist=1", gaze, "Fog");
        scene("34-noc", "Mgła i zorza", "Mgła ciemnieje razem z niebem", 60, View.FIRST, true, "", "", "Fog.Ground mist=1;LivingSky.Mode=Aurora;LivingSky.Speed=3", gaze, "Fog", "LivingSky");
        Act spin = (mc, t) -> { mc.player.setPitch(6); spinning = t < 59 ? t : -1; };
        scene("36-rozmycie", "Rozmycie w ruchu", "Najpierw bez efektu, potem z rozmyciem", 60, View.FIRST, false, "", "diamond_sword", "MotionBlur.Strength=0.7", (mc, t) -> { spin.tick(mc, t); ModuleManager.getByName("MotionBlur").setEnabled(t >= 30); }, "MotionBlur");
        Act garden = (mc, t) -> {
            if (t == 0) commands(mc, "fill -16 -59 8 16 -59 18 grass_block", "fill -9 -58 12 -7 -57 13 orange_wool", "fill -3 -58 15 -1 -56 16 red_wool", "fill 3 -58 11 5 -58 12 yellow_wool", "fill 8 -58 15 10 -56 16 lime_wool", "fill -5 -59 4 -4 -59 5 light_blue_wool", "fill 3 -59 3 4 -59 4 magenta_wool");
            if (t == 69) commands(mc, "fill -16 -59 -11 16 -55 18 air");
            mc.player.setPitch(10);
            mc.player.setVelocity(0, mc.player.isOnGround() && mc.player.horizontalCollision ? 0.42 : mc.player.getVelocity().y, t < 62 ? 0.2 : 0);
        };
        scene("37-szary", "Szary świat", "Kolory zostają tylko wokół Ciebie", 70, View.FIRST, false, "", "", "GreyWorld.Colour radius=7", garden, "GreyWorld");
        scene("37-caly", "Szary świat bez kolorów", "Można wyłączyć kolorowy krąg", 70, View.FIRST, false, "", "", "GreyWorld.Colour radius=7", (mc, t) -> { garden.tick(mc, t); if (t == 30) set("GreyWorld.Colours around you=false"); }, "GreyWorld");
        scene("37-trzecia", "Szary świat", "Kolory idą razem z Tobą", 70, View.BACK, false, "", "", "GreyWorld.Colour radius=6", garden, "GreyWorld");
        for (String at : List.of("poranek", "poludnie", "zachod", "pod-slonce", "zmierzch", "noc", "deszcz", "jaskinia", "lekka", "zero", "obrot", "trzecia"))
            scene("37-swiatlo-" + at, "Żywe światło: " + at, "Połowa czasu bez efektu, potem z efektem", 120, at.equals("trzecia") ? View.BACK : View.FIRST, at.equals("noc"), "", "",
                    "LivingLight.Quality=" + (at.equals("lekka") ? "Light" : "Full") + ";LivingLight.Strength=" + (at.equals("zero") ? "0" : "0.7"), (mc, t) -> {
                boolean cave = at.equals("jaskinia"), wet = at.equals("deszcz");
                if (t == 0) {
                    commands(mc, "fill -16 -60 -11 16 -60 18 grass_block", "fill -7 -59 9 -3 -56 9 stone_bricks", "fill -7 -59 5 -7 -57 9 oak_planks", "fill -1 -59 8 -1 -56 8 oak_log", "fill -3 -56 6 1 -54 10 oak_leaves[persistent=true]",
                            "fill 4 -59 8 7 -59 11 sand", "fill 5 -58 9 7 -58 11 white_wool", "fill 6 -57 10 6 -56 10 red_wool", "fill 3 -59 4 7 -59 4 oak_fence", "setblock 2 -59 5 torch", "setblock -5 -59 7 lantern", "setblock 2 -59 9 short_grass", "setblock 3 -59 10 poppy",
                            "time set " + (at.equals("noc") ? "midnight" : at.equals("zachod") ? "12500" : at.equals("zmierzch") ? "13000" : at.equals("pod-slonce") ? "12500" : at.equals("poludnie") ? "noon" : "2500"), "tp @a 0.5 -59 -2 0 10");
                    if (cave) commands(mc, "fill -16 -55 -11 16 -54 18 stone", "fill -16 -59 -11 16 -55 -11 stone", "fill -16 -59 -10 -16 -55 18 stone", "fill 16 -59 -10 16 -55 18 stone", "fill -16 -59 18 16 -55 18 stone");
                    if (wet) commands(mc, "weather rain 100000");
                }
                if (wet && t > 1) mc.world.setRainGradient(1);
                if (t == 0 || t == 60) ModuleManager.getByName("LivingLight").setEnabled(t == 60);
                if (t == 119) commands(mc, "weather clear 100000", "fill -16 -59 -11 16 -53 18 air", "fill -16 -60 -11 16 -60 18 deepslate_tiles");
                mc.player.setPitch(10);
                mc.player.setYaw(at.equals("obrot") ? 40 * (float) Math.sin(t * 0.1) : at.equals("zachod") ? -35 : at.equals("pod-slonce") || at.equals("zmierzch") ? 70 : 0);
            }, "LivingLight");
        for (String m : List.of("Blade", "Fire", "Lightning", "Frost", "Petals", "Shadow", "Squares", "Rainbow")) {
            Act slash = (mc, t) -> { if (t % 14 == 2) mc.player.swingHand(Hand.MAIN_HAND); };
            boolean night = !m.equals("Shadow") && !m.equals("Petals");
            scene("55-" + id(m), "Smuga miecza: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Światło ciągnące się za ostrzem", 44, View.FIRST, night, "", "diamond_sword", "SwingAnimation.Mode=Sweep;SwordTrail.Trail style=" + m, slash, "SwordTrail", "SwingAnimation");
            scene("55-z-boku-" + id(m), "Smuga miecza: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Tak widać ją z zewnątrz", 44, View.FRONT, night, "", "diamond_sword", "SwordTrail.Trail style=" + m, slash, "SwordTrail");
        }
        scene("55-zwykly-zamach", "Smuga miecza", "Ze zwykłym zamachem z gry", 44, View.FIRST, true, "", "iron_axe", "", (mc, t) -> { if (t % 14 == 2) mc.player.swingHand(Hand.MAIN_HAND); }, "SwordTrail");
        Act knife = (mc, t) -> {
            if (t == 22) pl.krs.visuals.effect.Knives.look();
            if (t == 108 || t == 121 || t == 134) mc.player.swingHand(Hand.MAIN_HAND);
            if (t == 156) pl.krs.visuals.effect.Knives.look();
        };
        if (pl.krs.visuals.effect.Knives.READY) for (String[] m : new String[][]{{"Karambit", "Doppler"}, {"Balisong", "Full Fade"}, {"M9 bayonet", "Crimson Web"}, {"Bayonet", "Case Hardened"}, {"Talon", "Marble Fade"}, {"Stiletto", "Sapphire"}, {"Skeleton", "Tiger Tooth"}, {"Kukri", "Lore"}})
            scene("69-noz-" + id(m[0]), "Nóż: " + pl.krs.visuals.util.Pl.t(m[0]), pl.krs.visuals.util.Pl.t(m[1]), 244, View.FIRST, false, "", "diamond_sword", "Knives.Knife=" + m[0] + ";Knives.Finish=" + m[1], knife, "Knives");
        if (pl.krs.visuals.effect.Knives.READY) scene("69-noz-z-zewnatrz", "Nóż w ręce postaci", "", 60, View.FRONT, false, "", "diamond_sword", "SwordTrail.Trail style=Blade", (mc, t) -> { if (t % 16 == 2) mc.player.swingHand(Hand.MAIN_HAND); }, "Knives", "SwordTrail");
        Act jog = (mc, t) -> {
            boolean go = t > 20 && t < 62;
            mc.options.forwardKey.setPressed(go);
            mc.player.setSprinting(go);
            if (t == 40 || t == 54) mc.player.jump();
        };
        for (String m : pl.krs.visuals.effect.Companion.names()) {
            boolean night = List.of("Light orb", "Jellyfish", "Phoenix").contains(m);
            scene("56-" + id(m), "Towarzysz: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Leci obok i nadąża, gdy biegniesz", 90, View.BACK, night, "", "", "Companion.Pet=" + m, jog, "Companion");
            scene("56-przod-" + id(m), "Towarzysz: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Każdy ma własną sztuczkę", 96, View.FRONT, night, "", "", "Companion.Size=2;Companion.Pet=" + m, (mc, t) -> {
                pl.krs.visuals.effect.Companion.demo = t < 90 ? "own" : null;
            }, "Companion");
        }
        scene("56-sztuczki", "Towarzysz: sztuczki", "Co chwilę robi coś innego", 260, View.FRONT, false, "", "", "Companion.Size=2;Companion.Pet=Cat", (mc, t) -> {
            String[] all = {"look", "tilt", "hop", "wiggle", "spin", "flip", "shake", "wave", "roll"};
            pl.krs.visuals.effect.Companion.demo = t < 250 ? all[t / 28 % all.length] : null;
        }, "Companion");
        scene("56-sen", "Towarzysz: sen", "Zasypia, gdy długo stoisz", 120, View.FRONT, false, "", "", "Companion.Size=2;Companion.Pet=Panda", (mc, t) -> pl.krs.visuals.effect.Companion.demo = t < 95 ? "sleep" : null, "Companion");
        scene("56-z-oczu", "Towarzysz", "Widać go z boku ekranu", 90, View.FIRST, false, "", "", "Companion.Pet=Dragon;Companion.In view=Always", jog, "Companion");
        scene("56-zawolany", "Towarzysz", "Przylatuje na klawisz i odlatuje", 110, View.FIRST, false, "", "", "Companion.Pet=Bee;Companion.In view=When called", (mc, t) -> { if (t == 25 || t == 80) pl.krs.visuals.effect.Companion.call(); }, "Companion");
        scene("56-z-oczu-obrot", "Towarzysz", "Przy obrocie też zostaje z boku", 130, View.FIRST, false, "", "", "Companion.Pet=Bee;Companion.In view=Always", (mc, t) -> { if (t > 20) mc.player.setYaw(120 * (float) Math.sin((t - 20) * Math.PI / 24)); }, "Companion");
        scene("56-postoj", "Towarzysz", "Z nudów krąży, ale nie przed twarzą", 220, View.BACK, false, "", "", "Companion.Pet=Bee", (mc, t) -> {}, "Companion");
        String[] soils = {"sand", "red_sand", "dirt", "grass_block", "clay", "mud", "snow_block", "stone"};
        for (String kind : List.of("Natural", "Glowing")) for (int n = 0; n < soils.length; n++) {
            String soil = soils[n];
            if (kind.equals("Glowing") && n % 3 != 0) continue;
            scene("57-" + id(kind) + "-" + soil.replace('_', '-'), "Ślady stóp", "Każde podłoże odciska się inaczej, twarde wcale", 84, View.BACK, kind.equals("Glowing"), "", "", "Footprints.Style=" + kind, (mc, t) -> {
                if (t == 0) commands(mc, "fill -16 -59 -11 16 -59 18 " + soil, "tp @a 0.5 -58 -8 0 38");
                mc.options.forwardKey.setPressed(t > 8 && t < 56);
                mc.player.setSprinting(t > 24 && t < 56);
                if (t == 38) mc.player.jump();
                if (t == 60) { mc.options.setPerspective(Perspective.FIRST_PERSON); mc.player.setYaw(180); mc.player.setPitch(44); }
                if (t == 83) commands(mc, "fill -16 -59 -11 16 -55 18 air");
            }, "Footprints");
        }
        Act beat = (mc, t) -> { pl.krs.visuals.music.Rhythm.demo(t < 99 ? 0.5 : 0); if (t == 0) mc.player.setPitch(-4); };
        scene("58-rytm", "Świat w rytm muzyki", "Niebo, aura, skrzydła i ziemia pulsują z basem", 100, View.BACK, true, "", "", "Wings.Kind=Laser;LivingSky.Mode=Aurora;MusicPulse.Strength=1.4", beat, "MusicPulse", "Aura", "Wings", "LivingSky", "Halo");
        scene("58-rytm-z-oczu", "Świat w rytm muzyki", "Kręgi na ziemi widać też z pierwszej osoby", 100, View.FIRST, true, "", "", "LivingSky.Mode=Galaxy", (mc, t) -> { beat.tick(mc, t); mc.player.setPitch(14); }, "MusicPulse", "LivingSky");
        // a short song: calm, normal, the drop, wild
        Act film = (mc, t) -> {
            pl.krs.visuals.music.Rhythm.demo(t < 219 ? 0.46 : 0, t < 50 ? 0.15 : t < 110 ? 0.5 : 0.95, t == 110);
            if (t == 0) pl.krs.visuals.music.NowPlaying.demo("Poranek z klocków", "Przykładowy zespół", 185);
        };
        scene("60-edit-noc", "Edit na żywo", "Postać tańczy, kamera i świat idą za muzyką", 220, View.FIRST, true, "", "", "LiveEdit.Stop when you play=false", film, "LiveEdit");
        scene("60-edit-dzien", "Edit na żywo w dzień", "To samo w dzień, ze skrzydłami i czapką", 220, View.FIRST, false, "", "diamond_sword", "LiveEdit.Stop when you play=false;Wings.Kind=Model", film, "LiveEdit", "Wings", "ConeHat", "SwordTrail");
        scene("60-edit-pokoj", "Edit na żywo w domu", "Światła wchodzą na ściany, a kamera nie przechodzi przez blok", 220, View.FIRST, true, "", "", "LiveEdit.Stop when you play=false", (mc, t) -> {
            if (t == 0) commands(mc, "fill -5 -59 -4 5 -54 6 spruce_planks hollow", "setblock 4 -58 5 lantern", "setblock -4 -58 5 lantern", "tp @a 0.5 -58 1.5 0 0");
            film.tick(mc, t);
            if (t == 219) commands(mc, "fill -16 -59 -11 16 -54 18 air");
        }, "LiveEdit");
        scene("60-edit-przerwa", "Edit na żywo ustępuje", "Gdy ruszysz, wraca zwykły widok", 190, View.FIRST, true, "", "", "SongText.Song title=false;SongText.Letter style=Gold", (mc, t) -> {
            film.tick(mc, t < 1 ? 0 : 130);
            if (t == 1) pl.krs.visuals.music.Lyrics.demo(pl.krs.visuals.music.NowPlaying.song(), words);
            mc.options.forwardKey.setPressed(t > 60 && t < 85);
            if (t == 189) pl.krs.visuals.music.Rhythm.demo(0);
        }, "LiveEdit", "SongText");
        for (String v : List.of("Electric scooter", "Motorcycle", "Car", "Drift coupe", "Quad", "Drift trike", "BMX", "Skateboard", "Electric wheel", "Hoverboard", "Light bike", "Snowboard")) {
            String set = "Ride.Garage=false;Ride.Snowboard on snow=false;Ride.Vehicle=" + v + ";Ride.Use theme=false", id = id(v), title = pl.krs.visuals.util.Pl.t(v);
            // a short drive to one side turns the vehicle, then it stands and shows itself
            for (View view : List.of(View.FRONT, View.BACK))
                scene("65-postoj-" + id + (view == View.FRONT ? "" : "-tyl"), title, "Szczegółowy model, światła i prawdziwe obroty kół", 60, view, false, "", "", set, (mc, t) -> {
                    if (t == 0) { commands(mc, "tp @a 0.5 -58 1.5 0 12"); pl.krs.visuals.effect.Ride.demoHold = false; }
                    mc.options.rightKey.setPressed(t > 3 && t < 12);
                }, "Ride");
            scene("65-jazda-" + id, title, "Skręca, pochyla się i hamuje", 90, View.BACK, true, "", "", set, (mc, t) -> {
                if (t == 0) commands(mc, "tp @a 0.5 -58 -8 0 14");
                mc.options.forwardKey.setPressed(t > 8 && t < 70);
                mc.player.setSprinting(t > 14 && t < 70);
                if (t > 25 && t < 70) mc.player.setYaw(38 * (float) Math.sin((t - 25) * Math.PI / 15));
            }, "Ride");
            // seen from the side, because the player walks sideways
            scene("65-triki-" + id, title, "Triki na spacji", 150, View.BACK, false, "", "", set, (mc, t) -> {
                if (t == 0) commands(mc, "tp @a -10 -58 3 0 8");
                boolean end = t >= 149;
                mc.options.leftKey.setPressed(t > 8 && t < 62 && !end);
                mc.options.rightKey.setPressed(t >= 66 && t < 120 && !end);
                boolean scooter = v.equals("Electric scooter");
                boolean key = scooter ? t % 16 < 3 && t > 14 && t < 118 : t > 22 && t < 54 || t > 84 && t < 87 || t > 122 && t < 146;
                if (scooter) pl.krs.visuals.effect.Ride.demoTrick = end ? -1 : (t / 16) % 6;
                else if (t == 0) pl.krs.visuals.effect.Ride.demoTrick = 100;
                else if (end) pl.krs.visuals.effect.Ride.demoTrick = -1;
                if (!scooter) key = t > 10 && t < 100 && t % 13 < 3 || t > 108 && t < 146;
                mc.options.jumpKey.setPressed(key && !end);
            }, "Ride");
            scene("65-nowe-" + id, title, "Wszystkie triki po kolei", 300, View.BACK, false, "", "", set, (mc, t) -> {
                if (t == 0) { commands(mc, "tp @a -12 -58 3 0 8"); pl.krs.visuals.effect.Ride.demoTrick = 100; pl.krs.visuals.effect.Ride.demoHold = false; }
                boolean end = t >= 299;
                mc.options.leftKey.setPressed(t > 8 && t % 150 < 75 && !end);
                mc.options.rightKey.setPressed(t % 150 >= 75 && !end);
                mc.options.jumpKey.setPressed(t > 12 && t % 14 < 3 && !end);
                if (end) pl.krs.visuals.effect.Ride.demoTrick = -1;
            }, "Ride");
        }
        scene("65-z-oczu", "Pojazd z oczu gracza", "Kierownica i maska są pod tobą", 80, View.FIRST, false, "", "", "Ride.Garage=false;Ride.Vehicle=Motorcycle", (mc, t) -> {
            if (t == 0) commands(mc, "tp @a 0.5 -58 -8 0 30");
            mc.options.forwardKey.setPressed(t > 8 && t < 60);
        }, "Ride");
        for (String v : List.of("Drift coupe", "Car", "Motorcycle", "Skateboard"))
            scene("66-garaz-" + id(v), "Garaż", "Wyrasta z ziemi, a pojazd z niego wyjeżdża", 190, View.BACK, true, "", "", "Ride.Garage=true;Ride.Vehicle=" + v, (mc, t) -> {
                if (t == 0) commands(mc, "tp @a 0.5 -58 -4 0 10");
                if (t == 2) ModuleManager.getByName("Ride").setEnabled(false);
                if (t == 12) ModuleManager.getByName("Ride").setEnabled(true);
            }, "Ride");
        for (String v : List.of("Motorcycle", "Drift coupe", "Skateboard"))
            for (boolean own : new boolean[]{false, true})
                scene("66-walka-" + (own ? "ja-" : "") + id(v), "Zejście z pojazdu w walce", "Widać, gdzie gracz naprawdę stoi", 90, own ? View.BACK : View.FIRST, false, "", "diamond_sword", own ? "Ride.Garage=false;Ride.Vehicle=" + v : "", (mc, t) -> {
                    if (t == 0) commands(mc, "tp @a 0.5 -58 -4 0 12");
                    if (t == 6) Together.rider(mc, v, own ? 2.4 : 3.6);
                    if (t == 44) mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                    if (t == 89) Together.home();
                }, own ? new String[]{"SharedEffects", "Ride"} : new String[]{"SharedEffects"});
        scene("66-slady", "Ślady opon", "Zostają na miękkiej ziemi", 130, View.BACK, false, "", "", "Ride.Garage=false;Ride.Vehicle=Quad", (mc, t) -> {
            if (t == 0) commands(mc, "fill -9 -59 -10 9 -59 18 sand", "tp @a -6 -58 -8 0 35");
            mc.options.forwardKey.setPressed(t > 8 && t < 80);
            if (t > 20 && t < 80) mc.player.setYaw((t - 20) * -4.5f);
            if (t == 129) commands(mc, "fill -9 -59 -10 9 -59 18 grass_block");
        }, "Ride");
        for (String v : List.of("Drift coupe", "Motorcycle", "Hoverboard"))
            scene("66-edit-" + id(v), "Z pojazdu prosto do editu", "Wyskok w powietrze, a pojazd odjeżdża na bok", 150, View.BACK, true, "", "", "LiveEdit.Stop when you play=false;Ride.Garage=false;Ride.Vehicle=" + v, (mc, t) -> {
                if (t == 0) { film.tick(mc, 0); commands(mc, "tp @a 0.5 -58 1.5 0 10"); ModuleManager.getByName("LiveEdit").setEnabled(false); }
                else film.tick(mc, t);
                if (t == 70) ModuleManager.getByName("LiveEdit").setEnabled(true);
            }, "LiveEdit", "Ride");
        for (String v : List.of("Motorcycle", "Drift coupe", "Car", "Skateboard", "Light bike"))
            scene("66-dodatki-" + id(v), "Skrzydła, aura i towarzysz", "Układają się do pojazdu", 90, View.BACK, true, "", "", "Ride.Garage=false;Wings.Kind=Model;Ride.Vehicle=" + v, (mc, t) -> {
                if (t == 0) commands(mc, "tp @a -8 -58 3 0 12");
                mc.options.leftKey.setPressed(t > 30 && t < 86);
            }, "Ride", "Wings", "Aura", "Companion", "Halo");
        scene("66-woda", "Skuter wodny", "Sam się pojawia, gdy wejdziesz do wody", 104, View.BACK, false, "", "", "Ride.Garage=false", (mc, t) -> {
            if (t == 0) commands(mc, "fill -12 -61 -10 12 -59 18 water", "tp @a -8 -59.5 2 0 12");
            mc.options.jumpKey.setPressed(t > 2 && t < 68 || t > 71 && t < 103);
            mc.options.leftKey.setPressed(t > 25 && t < 100);
            if (t == 103) commands(mc, "tp @a 0.5 -58 -11", "fill -12 -61 -10 12 -60 18 dirt", "fill -12 -59 -10 12 -59 18 grass_block");
        }, "Ride");
        for (String v : List.of("Hang glider", "Jet pack"))
            scene("66-lot-" + id(v), v.startsWith("H") ? "Lotnia" : "Plecak odrzutowy", "Zamiast wyglądu elytry", 90, View.BACK, false, "", "", "Ride.Garage=false;Ride.In flight=" + v, (mc, t) -> {
                if (t == 0) commands(mc, "item replace entity @a armor.chest with elytra", "tp @a -30 -20 -30 -45 8");
                mc.options.jumpKey.setPressed(t == 6 || t == 7 || t == 10 || t == 11);
                if (t > 30) mc.player.setYaw(-45 + 25 * (float) Math.sin((t - 30) * 0.09));
                if (t == 89) commands(mc, "item replace entity @a armor.chest with air", "tp @a 0.5 -58 1.5 0 0");
            }, "Ride");
        // every new move for two seconds, seen from one place
        for (int from = 60; from < 108; from += 6) {
            int first = from;
            scene("64-ruchy-" + from, "Edit na żywo: ruchy", "Nowe kroki", 240, View.FIRST, false, "", "", "LiveEdit.Stop when you play=false;LiveEdit.Camera shake=0;LiveEdit.Picture effects=0;LiveEdit.Afterimages=false;LiveEdit.Film bars=false;LiveEdit.Song card=false", (mc, t) -> {
                boolean end = t >= 239;
                pl.krs.visuals.effect.LiveEdit.demoStill = !end;
                pl.krs.visuals.effect.Dance.demoMove = end ? -1 : Math.min(107, first + t / 40);
                pl.krs.visuals.music.Rhythm.demoClub(end || first < 80 ? 1 : 0);
                pl.krs.visuals.music.Rhythm.demo(end ? 0 : first < 80 ? 0.25 : 0.4, 0.6, false);
            }, "LiveEdit");
        }
        for (int from = 0; from < 17; from += 6) {
            int first = from;
            scene("64-gesty-" + from, "Edit na żywo: gesty", "Odpowiedź na serię dźwięków albo słowo", 240, View.FIRST, false, "", "", "LiveEdit.Stop when you play=false;LiveEdit.Camera shake=0;LiveEdit.Picture effects=0;LiveEdit.Afterimages=false;LiveEdit.Film bars=false;LiveEdit.Song card=false", (mc, t) -> {
                boolean end = t >= 239;
                pl.krs.visuals.effect.LiveEdit.demoStill = !end;
                pl.krs.visuals.effect.Dance.demoMove = end ? -1 : 90;
                pl.krs.visuals.effect.Dance.demoGesture = end ? -1 : Math.min(16, first + t / 40);
                pl.krs.visuals.music.Rhythm.demoClub(end ? 1 : 0);
                pl.krs.visuals.music.Rhythm.demo(end ? 0 : 0.4, 0.6, false);
            }, "LiveEdit");
        }
        scene("64-ratata", "Edit na żywo: ratatata", "Na serię w piosence ręce strzelają", 200, View.FIRST, true, "", "", "LiveEdit.Stop when you play=false;LiveEdit.Dance style=Hard rap;SongText.Song title=false;SongText.Letter style=Magma", (mc, t) -> {
            pl.krs.visuals.music.Rhythm.demoClub(t < 199 ? 0 : 1);
            pl.krs.visuals.music.Rhythm.demo(t < 199 ? 0.42 : 0, 0.9, false);
            if (t == 0) {
                pl.krs.visuals.music.NowPlaying.demo("Seria z klocków", "Przykładowy zespół", 185);
                pl.krs.visuals.music.Lyrics.demo(pl.krs.visuals.music.NowPlaying.song(), "[00:00.80]Kładę bloki, ratatata\n[00:03.00]ratatata, ratatata\n[00:05.50]skrrt, nowa fura z redstone\n[00:08.00]boom, i po ścianie\n[00:10.00]\n");
            }
        }, "LiveEdit", "SongText");
        for (String part : List.of("cicho", "pelnia"))
            scene("62-emo-" + part, "Edit na żywo: smutna piosenka", "Ruch, światło i kamera idą za melodią", 240, View.FIRST, part.equals("cicho"), "", "", "LiveEdit.Stop when you play=false", (mc, t) -> {
                pl.krs.visuals.music.Rhythm.demoClub(t < 239 ? 0 : 1);
                pl.krs.visuals.music.Rhythm.demo(t < 239 ? 0.43 : 0, part.equals("cicho") ? 0.35 : 0.75, false);
                if (t == 0) pl.krs.visuals.music.NowPlaying.demo("Szary poranek", "Przykładowy zespół", 185);
            }, "LiveEdit");
        scene("63-odtwarzacz", "Odtwarzacz", "Twoje pliki MP3 w grze", 120, View.FIRST, false, "", "", "", (mc, t) -> {
            if (t == 2) {
                var own = pl.krs.visuals.music.Player.tracks();
                if (!own.isEmpty()) { pl.krs.visuals.music.Player.setVolume(4); pl.krs.visuals.music.Player.play(own.getFirst()); }
                else {
                    List<pl.krs.visuals.music.Player.Track> list = new ArrayList<>();
                    String[] names = {"Poranek z klocków|Przykładowy zespół", "Szary poranek|Przykładowy zespół", "Deszcz na dachu|Kwadraty", "Pixelowa noc|Kwadraty", "Droga do kopalni|Redstone Trio", "Ostatnia pochodnia|Redstone Trio", "Śnieg w tundrze|Biomy", "Pod lodem|Biomy", "Rym z klocków|MC Kilof", "Zachód nad wioską|MC Kilof"};
                    for (int i = 0; i < names.length; i++) { String[] n = names[i].split("\\|"); list.add(new pl.krs.visuals.music.Player.Track(java.nio.file.Path.of(i + ".mp3"), n[0], n[1], 140 + i * 17 % 90)); }
                    pl.krs.visuals.music.Player.demo(list, 3);
                    pl.krs.visuals.music.NowPlaying.demo("Pixelowa noc", "Kwadraty", 191);
                }
            }
            if (t == 4) mc.setScreen(new pl.krs.visuals.gui.PlayerScreen(null));
            if (t == 119) { mc.setScreen(null); if (!pl.krs.visuals.music.Player.tracks().isEmpty()) pl.krs.visuals.music.Player.stop(); }
        }, "MusicPanel", "LivingSky");
        scene("63-zrodla", "Odtwarzacz: inne źródła", "YouTube Music i Spotify bez logowania w modzie", 100, View.FIRST, false, "", "", "", (mc, t) -> {
            if (t == 2) { pl.krs.visuals.music.NowPlaying.demo("Szary poranek", "Przykładowy zespół", 191, "opera.exe"); pl.krs.visuals.music.Player.choose(pl.krs.visuals.music.Player.Source.YOUTUBE); }
            if (t == 4) mc.setScreen(new pl.krs.visuals.gui.PlayerScreen(null));
            if (t == 50) { pl.krs.visuals.music.NowPlaying.demo("", "", 0, ""); pl.krs.visuals.music.Player.choose(pl.krs.visuals.music.Player.Source.SPOTIFY); }
            if (t == 99) { pl.krs.visuals.music.Player.choose(pl.krs.visuals.music.Player.Source.FILES); mc.setScreen(null); }
        }, "LivingSky");
        // invented words: syllables, commas and spelled letters, each on its own hit
        String spelt = "[00:00.50]Stawiam kostkę, drugą, trzecią\n[00:02.60]K L O C E K\n[00:04.60]pa, pa, pa, pa\n[00:06.00]CU, CK, podkręcam bas\n[00:08.20]mówię prosto z podwórka, bez ściemy\n[00:10.60]\n";
        for (String[] m : new String[][]{{"Hip-hop", "hiphop", "0.5"}, {"Hard rap", "ostry", "0.95"}, {"Street story", "przekaz", "0.5"}})
            scene("61-rap-" + m[1], "Edit na żywo: " + pl.krs.visuals.util.Pl.t(m[0]).toLowerCase(), "Ręce idą za melodią, a każda litera ma własne uderzenie", 220, View.FIRST, !m[1].equals("hiphop"), "", "", "LiveEdit.Stop when you play=false;LiveEdit.Dance style=" + m[0] + ";SongText.Song title=false;SongText.Letter style=" + (m[1].equals("ostry") ? "Magma" : "Gold"), (mc, t) -> {
                pl.krs.visuals.music.Rhythm.demoClub(t < 219 ? 0 : 1);
                pl.krs.visuals.music.Rhythm.demo(t < 219 ? 0.5 : 0, Double.parseDouble(m[2]), t == 110 && m[1].equals("ostry"));
                if (t == 0) {
                    pl.krs.visuals.music.NowPlaying.demo("Rym z klocków", "Przykład " + m[1], 185);
                    pl.krs.visuals.music.Lyrics.demo(pl.krs.visuals.music.NowPlaying.song(), spelt);
                }
            }, "LiveEdit", "SongText");
        scene("59-karta", "Karta muzyki", "To, co gra na komputerze, albo podpowiedź", 120, View.FIRST, false, "", "", "", (mc, t) -> {}, "MusicPanel");
        scene("59-przyciski", "Karta muzyki z przyciskami", "Otwórz czat i kliknij", 60, View.FIRST, false, "", "", "", (mc, t) -> {
            if (t == 0) pl.krs.visuals.music.NowPlaying.demo("Poranek z klocków", "Przykładowy zespół", 185);
            if (t == 15) mc.setScreen(new net.minecraft.client.gui.screen.ChatScreen("", false));
            if (t == 35) pl.krs.visuals.music.NowPlaying.press("TOGGLE");
            if (t == 58) { pl.krs.visuals.music.NowPlaying.press("TOGGLE"); mc.setScreen(null); }
        }, "MusicPanel");
        var emotes = pl.krs.visuals.effect.EmoteMoves.ALL;
        for (int from = 0; from < emotes.size(); from++) {
            int which = from;
            double lasts = emotes.get(from).lasts();
            int ticks = (int) Math.round((lasts > 0 ? lasts : 3) * 20);
            scene("67-emotka-" + String.format("%02d", from) + "-" + id(emotes.get(from).name()), "Emotka: " + pl.krs.visuals.util.Pl.t(emotes.get(from).name()).toLowerCase(), "Koło emotek pod klawiszem U", ticks, View.FRONT, false, "", "", "",
                    (mc, t) -> pl.krs.visuals.effect.Emotes.demo(t >= ticks - 1 ? -1 : which, t / 20.0), "Emotes", "LivingSky");
        }
        for (int which : new int[]{2, 11, 17, 19})
            scene("67-zbroja-" + which, "Emotka w zbroi", "Zbroja i miecz zginają się razem z ręką", 70, View.FRONT, false, "", "", "Emotes.Put items away=false", (mc, t) -> {
                if (t == 0) commands(mc, "item replace entity @a armor.chest with diamond_chestplate", "item replace entity @a armor.legs with iron_leggings", "item replace entity @a armor.feet with golden_boots", "item replace entity @a weapon.mainhand with diamond_sword");
                pl.krs.visuals.effect.Emotes.demo(t >= 69 ? -1 : which, t / 20.0);
            }, "Emotes", "LivingSky");
        scene("67-kolo", "Koło emotek", "Przytrzymaj U i wskaż", 150, View.FIRST, true, "", "diamond_sword", "", (mc, t) -> {
            if (t == 2) { pl.krs.visuals.gui.EmoteWheel.show(0); mc.setScreen(new pl.krs.visuals.gui.EmoteWheel()); }
            if (mc.currentScreen instanceof pl.krs.visuals.gui.EmoteWheel w) {
                double a = t * 0.11, r = Math.min(mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight()) * 0.32;
                w.demoX = mc.getWindow().getScaledWidth() / 2.0 + Math.sin(a) * r;
                w.demoY = mc.getWindow().getScaledHeight() / 2.0 - Math.cos(a) * r;
                if (t % 28 == 27) w.mouseScrolled(0, 0, 0, -1);
            }
            if (t == 0) mc.player.setPitch(-14);
            if (t == 149) mc.setScreen(null);
        }, "Emotes", "LivingSky", "Hotbar");
        scene("67-kolo-wybor", "Wybór emotek", "Osiem na pierwszą stronę koła", 60, View.FIRST, false, "", "", "", (mc, t) -> {
            if (t == 2) mc.setScreen(new pl.krs.visuals.gui.EmoteScreen(null));
            if (t % 14 == 13) pl.krs.visuals.gui.EmoteScreen.show(t / 14 % 4);
            if (t == 59) mc.setScreen(null);
        }, "Emotes");
        // as a player does it: the emote is chosen, plays, and a step ends it
        scene("67-przerwanie", "Emotka kończy się od ruchu", "Widok wraca sam", 90, View.FIRST, false, "", "", "", (mc, t) -> {
            if (t == 4) pl.krs.visuals.effect.Emotes.play(pl.krs.visuals.effect.EmoteMoves.find("Sit"));
            mc.options.forwardKey.setPressed(t > 40 && t < 52);
            if (t == 62) pl.krs.visuals.effect.Emotes.play(pl.krs.visuals.effect.EmoteMoves.find("Wave"));
            mc.options.backKey.setPressed(t > 72 && t < 80);
        }, "Emotes");
        // the key held and let go over an emote, then pressed shortly and clicked away
        scene("67-klawisz", "Koło pod klawiszem", "Przytrzymaj, wskaż, puść", 110, View.FIRST, false, "", "diamond_sword", "", (mc, t) -> {
            var h = new net.minecraft.client.input.KeyInput(org.lwjgl.glfw.GLFW.GLFW_KEY_U, 0, 0);
            if (t == 4 || t == 70) pl.krs.visuals.effect.Emotes.open();
            if (mc.currentScreen instanceof pl.krs.visuals.gui.EmoteWheel w) {
                w.demoX = mc.getWindow().getScaledWidth() * 0.5;
                w.demoY = mc.getWindow().getScaledHeight() * 0.2;
                if (t > 6 && t < 20) w.keyPressed(h); // the system repeats a held key
                if (t == 20 || t == 72) w.keyReleased(h);
                else if (t == 95) w.keyPressed(h);
            }
            if (t == 19 || t == 24 || t == 80 || t == 98) KrsVisuals.LOGGER.info("KRS WHEEL t={} open={} view={} (expected: true/false/true/false)", t, mc.currentScreen != null, mc.options.getPerspective());
        }, "Emotes");
        String[] bag = {"item replace entity @a hotbar.1 with diamond_pickaxe[enchantments={efficiency:5}]", "item replace entity @a hotbar.2 with bow", "item replace entity @a hotbar.3 with golden_apple 12", "item replace entity @a hotbar.4 with oak_planks 64", "item replace entity @a hotbar.6 with water_bucket", "item replace entity @a hotbar.8 with torch 32"};
        for (String m : List.of("Glass", "Islands", "Neon", "Minimal", "Pixel"))
            scene("68-pasek-" + id(m), "Pasek ekwipunku: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Zaznaczenie płynie między polami", 50, View.FIRST, false, "", "diamond_sword", "Hotbar.Look=" + m, (mc, t) -> {
                if (t == 0) { commands(mc, bag); if (!m.equals("Neon")) commands(mc, "item replace entity @a weapon.offhand with shield"); mc.options.getAttackIndicator().setValue(net.minecraft.client.option.AttackIndicator.HOTBAR); }
                if (t % 6 == 5) mc.player.getInventory().setSelectedSlot((mc.player.getInventory().getSelectedSlot() + 1) % 9);
                if (t == 30) mc.player.swingHand(Hand.MAIN_HAND);
                if (t == 49) { mc.player.getInventory().setSelectedSlot(0); mc.options.getAttackIndicator().setValue(net.minecraft.client.option.AttackIndicator.CROSSHAIR); }
            }, "Hotbar");
        scene("68-blokada", "Blokada slotów", "Kłódki na pasku i w ekwipunku", 60, View.FIRST, false, "", "diamond_sword",
                "SlotLock.Lock slot 1=true;SlotLock.Lock slot 4=true;SlotLock.Lock slot 9=true;Hotbar.Slot numbers=true", (mc, t) -> {
            if (t == 0) commands(mc, bag);
            if (t == 30) mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player));
            if (t == 59) mc.setScreen(null);
        }, "Hotbar", "SlotLock");
        for (String m : List.of("vanilla", "Glass", "Islands", "Neon", "Minimal", "Pixel", "Frost", "Slate", "Night sky", "Parchment"))
            scene("71-okna-" + id(m), "Okna ekwipunku: " + pl.krs.visuals.util.Pl.t(m).toLowerCase(), "Plecak, skrzynie i cała reszta", WINDOWS.length * 8 + 8, View.FIRST, false, "", "", m.equals("vanilla") ? "" : "Windows.Look=" + m, Showcase::windows, m.equals("vanilla") ? "Hotbar" : "Windows");
        for (String m : List.of("Glass", "Frost"))
            scene("72-okna-inne-" + id(m), "Okna ekwipunku", "Muł, handel, tryb kreatywny", 60, View.FIRST, false, "", "", "Windows.Look=" + m, (mc, t) -> {
                if (t == 0) commands(mc, "summon mule 0.5 -59 0.5 {Tame:1b,NoAI:1b,ChestedHorse:1b,Tags:[\"krs\"],Items:[{Slot:0b,id:\"apple\",count:5}]}", "ride @p mount @e[tag=krs,limit=1]");
                if (t == 14) mc.player.openRidingInventory();
                if (t == 23) commands(mc, "ride @p dismount", "kill @e[tag=krs]", "kill @e[type=item]", "gamemode creative @a");
                if (t == 29) {
                    net.minecraft.client.gui.screen.ingame.HandledScreens.open(net.minecraft.screen.ScreenHandlerType.MERCHANT, mc, 77, net.minecraft.text.Text.literal("Bibliotekarz"));
                    var offers = new net.minecraft.village.TradeOfferList();
                    for (int i = 0; i < 9; i++) offers.add(new net.minecraft.village.TradeOffer(new net.minecraft.village.TradedItem(net.minecraft.item.Items.EMERALD, 3 + i), new net.minecraft.item.ItemStack(i % 2 == 0 ? net.minecraft.item.Items.BOOKSHELF : net.minecraft.item.Items.LANTERN, 1 + i % 3), i == 1 ? 0 : 12, 2, 0.05f));
                    var h = (net.minecraft.screen.MerchantScreenHandler) mc.player.currentScreenHandler;
                    h.setOffers(offers);
                    h.setLevelProgress(2);
                    h.setExperienceFromServer(30);
                    h.setLeveled(true);
                }
                if (t == 40) mc.setScreen(new net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen(mc.player, mc.world.getEnabledFeatures(), true));
                if (t == 48 && mc.currentScreen != null) {
                    int f = mc.getWindow().getScaleFactor(), x = (mc.getWindow().getScaledWidth() - 195) / 2 + 182, y = (mc.getWindow().getScaledHeight() - 136) / 2 + 150;
                    var c = new net.minecraft.client.gui.Click(x, y, new net.minecraft.client.input.MouseInput(0, 0));
                    mc.currentScreen.mouseClicked(c, false);
                    mc.currentScreen.mouseReleased(c);
                }
                if (t == 59) mc.setScreen(null);
            }, "Windows");
        String[] dress = {"item replace entity @a armor.head with diamond_helmet[enchantments={protection:4}]", "item replace entity @a armor.chest with diamond_chestplate[enchantments={protection:4}]", "item replace entity @a armor.legs with diamond_leggings[enchantments={protection:4}]", "item replace entity @a armor.feet with diamond_boots[enchantments={protection:4}]", "item replace entity @a weapon.mainhand with diamond_sword[enchantments={sharpness:5}]"};
        for (String m : List.of("As in the pack", "Soft silk", "Tiny stars", "wylaczony")) for (View v : List.of(View.FRONT, View.FIRST))
            scene("69-polysk-" + id(m) + (v == View.FIRST ? "-dlon" : ""), "Połysk zaklęć", "W kolorach motywu", 40, v, false, "", "", m.equals("wylaczony") ? "" : "EnchantGlint.Shine pattern=" + m, (mc, t) -> { if (t == 0) commands(mc, dress); }, m.equals("wylaczony") ? "Hotbar" : "EnchantGlint");
        for (String m : List.of("stoi", "biegnie", "skrada", "zbroja", "puste", "lodz", "kon"))
            scene("70-cialo-" + m, "Ciało z widoku z oczu", "Spójrz w dół", 60, View.FIRST, false, "", m.equals("puste") ? "" : "diamond_sword", "", (mc, t) -> {
                if (t == 0 && m.equals("zbroja")) { commands(mc, dress); commands(mc, "item replace entity @a weapon.offhand with shield"); }
                if (t == 0 && m.equals("lodz")) commands(mc, "summon oak_boat 0.5 -59 0.5 {Tags:[\"krs\"]}", "ride @p mount @e[tag=krs,limit=1]");
                if (t == 0 && m.equals("kon")) commands(mc, "summon horse 0.5 -59 0.5 {Tame:1b,NoAI:1b,Tags:[\"krs\"],equipment:{saddle:{id:\"saddle\",count:1}}}", "ride @p mount @e[tag=krs,limit=1]");
                if (t == 0) mc.player.setPitch(m.equals("biegnie") ? 45 : 62);
                mc.options.forwardKey.setPressed(m.equals("biegnie") && t > 4 && t < 50);
                mc.options.sneakKey.setPressed(m.equals("skrada") && t > 4 && t < 55);
                if (t > 30 && t < 58) mc.player.setYaw((t - 30) * 5);
                if (m.equals("biegnie")) mc.player.setPitch(t < 30 ? 55 : 70);
                if (m.equals("kon")) mc.player.setPitch(t < 30 ? 50 : 75);
                if (m.equals("stoi") && t > 12 && t < 30) mc.player.setPitch(62 + (t - 12) * 1.6f);
                if (t == 59 && (m.equals("lodz") || m.equals("kon"))) commands(mc, "ride @p dismount", "kill @e[tag=krs]");
            }, "OwnBody");
        scene("21-motyw", "Motyw", "Jedne kolory dla wszystkich efektów", 66, View.BACK, true, "", "", "ConeHat.Kind=Laser", (mc, t) -> {
            set("Theme.Style=" + (t < 22 ? "Gradient" : t < 44 ? "Static" : "Rainbow"));
            if (t % 22 == 2) mc.player.jump();
        }, "ConeHat", "JumpCircles");
    }

    private static void tick(MinecraftClient mc) {
        if (done || mc.player == null || mc.world == null) return;
        var server = mc.getServer();
        if (server == null || !server.getSavePath(WorldSavePath.ROOT).normalize().getFileName().toString().equals(WORLD)) return;
        mc.options.pauseOnLostFocus = false;
        if (index < 0) {
            // the world is flat with a solid floor everywhere; decorate and start only once the area is really there
            var under = mc.world.getBlockState(new net.minecraft.util.math.BlockPos(0, -60, 0));
            if (under.isAir() || !mc.player.isOnGround()) return;
            if (wait == 60) buildStage(mc);
            if (wait-- > 0) return;
            if (mc.world.getBlockState(new net.minecraft.util.math.BlockPos(12, -56, 19)).isAir()) { wait = 60; return; }
            if (System.getProperty("krs.showcase").equals("check")) {
                if (wait == -1) { mc.options.hudHidden = true; mc.options.setPerspective(Perspective.THIRD_PERSON_BACK); }
                if (wait == -10) { ScreenshotRecorder.saveScreenshot(mc.runDirectory, "stage-check.png", mc.getFramebuffer(), 1, x -> {}); KrsVisuals.LOGGER.info("KRS SHOWCASE STAGE y={}", mc.player.getY()); }
                if (wait == -20) mc.scheduleStop();
                return;
            }
            next(mc);
            return;
        }
        mc.getToastManager().clear();
        Scene s = SCENES.get(index);
        if (t == SETTLE - 2 && mc.currentScreen != null) mc.setScreen(null);
        if (t >= SETTLE) {
            int f = t - SETTLE;
            s.act.tick(mc, f);
            if (record) frame(mc, s.id, f);
        }
        if (mc.player.getY() < -59.5) KrsVisuals.LOGGER.error("KRS SHOWCASE: player fell in {}", s.id);
        if (++t >= SETTLE + s.ticks) next(mc);
    }

    private static void next(MinecraftClient mc) {
        releaseKeys(mc);
        index++;
        t = 0;
        for (Module m : ModuleManager.getModules()) {
            if (m.isEnabled()) m.setEnabled(false);
            reset(m);
        }
        if (index >= SCENES.size()) {
            done = true;
            mc.options.hudHidden = false;
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            KrsVisuals.LOGGER.info("KRS SHOWCASE DONE");
            if (record || Boolean.getBoolean("krs.showcase.close")) mc.scheduleStop();
            else SettingsScreen.openForTest(Category.PLAYER, null);
            return;
        }
        Scene s = SCENES.get(index);
        commands(mc, "tp @e[type=!player] 14 -59 -11", "kill @e[type=!player]", "tp @a 0.5 -59 0.5 0 " + (s.view == View.FIRST ? (s.cow.isEmpty() ? 6 : 22) : 16),
                "time set " + (s.night ? "midnight" : "noon"), "clear @a",
                s.item.isEmpty() ? "" : "item replace entity @a weapon.mainhand with minecraft:" + s.item,
                s.cow.equals("tough") ? "summon cow 0.5 -59 2.9 {NoAI:1b,Silent:1b,Health:1000f,Rotation:[60f,0f],attributes:[{id:\"minecraft:max_health\",base:1000d}]}" : "",
                s.cow.equals("mannequin") ? "summon mannequin 0.5 -59 2.9 {Health:1f,Rotation:[180f,0f]}" :
                s.cow.equals("weak") ? "summon cow 0.5 -59 2.9 {NoAI:1b,Silent:1b,Health:1f,Rotation:[60f,0f]}" : "");
        for (String kv : s.set) set(kv);
        for (String n : s.modules) ModuleManager.getByName(n).setEnabled(true);
        mc.options.hudHidden = record && s.view == View.BACK;
        mc.options.setPerspective(s.view == View.FIRST ? Perspective.FIRST_PERSON
                : s.view == View.FRONT ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK);
        mc.inGameHud.getChatHud().clear(true);
    }

    /** A dark platform with lit edges, a back wall with pillars and nothing else. */
    private static void buildStage(MinecraftClient mc) {
        commands(mc, "tp @a 0.5 -59 0.5 0 10", "gamemode survival @a", "difficulty peaceful", "gamerule send_command_feedback false",
                "gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "weather clear",
                "fill -16 -60 -12 16 -60 -12 minecraft:sea_lantern", "fill -16 -60 20 16 -60 20 minecraft:sea_lantern",
                "fill -16 -60 -12 -16 -60 20 minecraft:sea_lantern", "fill 16 -60 -12 16 -60 20 minecraft:sea_lantern",
                "fill -16 -59 20 16 -54 20 minecraft:deepslate_tiles",
                "fill -12 -59 19 -12 -54 19 minecraft:quartz_pillar", "fill -6 -59 19 -6 -54 19 minecraft:quartz_pillar",
                "fill 6 -59 19 6 -54 19 minecraft:quartz_pillar", "fill 12 -59 19 12 -54 19 minecraft:quartz_pillar",
                // leftovers from earlier visits
                "fill 17 -59 -12 40 -55 20 air", "fill -16 -59 -11 16 -55 18 air",
                "setworldspawn 0 -59 0", "tp @a 0.5 -59 0.5 0 10");
    }

    private static volatile String packAnswer = "";

    /** The network handler gets a pack offer as from a server that was joined before the option was switched on; nothing leaves the computer. */
    private static void offerPack(MinecraftClient mc, boolean required) {
        try {
            packAnswer = "brak";
            var info = new net.minecraft.client.network.ServerInfo("KRS", "127.0.0.1", net.minecraft.client.network.ServerInfo.ServerType.OTHER);
            for (var f : net.minecraft.client.network.ClientCommonNetworkHandler.class.getDeclaredFields())
                if (f.getType() == net.minecraft.client.network.ServerInfo.class) { f.setAccessible(true); f.set(mc.getNetworkHandler(), info); }
            var loader = mc.getServerResourcePackProvider();
            loader.init(mc.getNetworkHandler().getConnection(), net.minecraft.client.resource.server.ServerResourcePackManager.AcceptanceStatus.PENDING);
            var id = java.util.UUID.randomUUID();
            loader.getPackLoadFuture(id).whenComplete((ok, no) -> packAnswer = no == null ? "wczytana" : "odrzucona");
            mc.getNetworkHandler().onResourcePackSend(new net.minecraft.network.packet.s2c.common.ResourcePackSendS2CPacket(id, "http://127.0.0.1:1/krs.zip", "", required, java.util.Optional.empty()));
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    /** A pack as from a server: a pink sword. */
    private static void loadPack(MinecraftClient mc) {
        try {
            packAnswer = "brak";
            var file = java.nio.file.Path.of("showcase", "krs-paczka.zip").toAbsolutePath();
            java.nio.file.Files.createDirectories(file.getParent());
            var picture = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            for (int i = 0; i < 16; i++) for (int k = Math.max(0, i - 1); k < Math.min(16, i + 2); k++) picture.setRGB(i, 15 - k, 0xFFFF40C0);
            try (var zip = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(file))) {
                zip.putNextEntry(new java.util.zip.ZipEntry("pack.mcmeta"));
                zip.write("{\"pack\":{\"description\":\"KRS\",\"pack_format\":75,\"min_format\":75,\"max_format\":75}}".getBytes());
                zip.putNextEntry(new java.util.zip.ZipEntry("assets/minecraft/textures/item/diamond_sword.png"));
                javax.imageio.ImageIO.write(picture, "png", zip);
            }
            var loader = mc.getServerResourcePackProvider();
            loader.init(mc.getNetworkHandler().getConnection(), net.minecraft.client.resource.server.ServerResourcePackManager.AcceptanceStatus.ALLOWED);
            var id = java.util.UUID.randomUUID();
            loader.getPackLoadFuture(id).whenComplete((ok, no) -> packAnswer = no == null ? "wczytana" : "blad " + no);
            loader.addResourcePack(id, file);
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    private static void commands(MinecraftClient mc, String... list) {
        var server = mc.getServer();
        server.execute(() -> {
            var src = server.getCommandSource().withSilent();
            for (String c : list) if (!c.isEmpty()) server.getCommandManager().parseAndExecute(src, c);
        });
    }

    private static final Object[] WINDOWS = {"plecak", "ksiega", "skrzynka", net.minecraft.screen.ScreenHandlerType.GENERIC_9X3, net.minecraft.screen.ScreenHandlerType.GENERIC_9X6, net.minecraft.screen.ScreenHandlerType.SHULKER_BOX,
            net.minecraft.screen.ScreenHandlerType.GENERIC_3X3, net.minecraft.screen.ScreenHandlerType.HOPPER, net.minecraft.screen.ScreenHandlerType.CRAFTING, net.minecraft.screen.ScreenHandlerType.CRAFTER_3X3, net.minecraft.screen.ScreenHandlerType.FURNACE,
            net.minecraft.screen.ScreenHandlerType.BREWING_STAND, net.minecraft.screen.ScreenHandlerType.ENCHANTMENT, net.minecraft.screen.ScreenHandlerType.ANVIL, net.minecraft.screen.ScreenHandlerType.BEACON, net.minecraft.screen.ScreenHandlerType.SMITHING,
            net.minecraft.screen.ScreenHandlerType.GRINDSTONE, net.minecraft.screen.ScreenHandlerType.LOOM, net.minecraft.screen.ScreenHandlerType.CARTOGRAPHY_TABLE, net.minecraft.screen.ScreenHandlerType.STONECUTTER, net.minecraft.screen.ScreenHandlerType.MERCHANT, "kreatywny"};

    /** One window after another, opened on this computer only and filled with things to look at. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void windows(MinecraftClient mc, int t) {
        if (t == 0) commands(mc, "clear @a", "gamemode survival @a", "item replace entity @a hotbar.0 with diamond_sword[enchantments={sharpness:5}]", "item replace entity @a hotbar.2 with golden_apple 12", "item replace entity @a hotbar.4 with oak_planks 64", "item replace entity @a inventory.3 with cobblestone 64",
                "item replace entity @a inventory.12 with iron_ingot 23", "item replace entity @a inventory.13 with redstone 40", "item replace entity @a armor.chest with diamond_chestplate", "item replace entity @a armor.feet with golden_boots", "effect give @a speed 100 1");
        int which = t / 8 - 1;
        if (t < 8 || which >= WINDOWS.length) { if (which >= WINDOWS.length) mc.setScreen(null); return; }
        if (t % 8 != 0) return;
        Object w = WINDOWS[which];
        if (which == WINDOWS.length - 2) commands(mc, "gamemode creative @a");
        if (w == "plecak") { mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player)); return; }
        if (w == "ksiega") { if (mc.currentScreen instanceof net.minecraft.client.gui.screen.Screen s) for (var c : s.children()) if (c instanceof net.minecraft.client.gui.widget.TexturedButtonWidget b) { b.onPress(new net.minecraft.client.input.MouseInput(0, 0)); break; } return; }
        if (w == "kreatywny") { mc.setScreen(new net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen(mc.player, mc.world.getEnabledFeatures(), true)); return; }
        if (w == "skrzynka") w = net.minecraft.screen.ScreenHandlerType.GENERIC_9X1;
        net.minecraft.client.gui.screen.ingame.HandledScreens.open((net.minecraft.screen.ScreenHandlerType) w, mc, 90 + which, net.minecraft.text.Text.literal(w == net.minecraft.screen.ScreenHandlerType.GENERIC_9X6 ? "Duża skrzynia" : "Okno"));
        var things = List.of(net.minecraft.item.Items.DIAMOND, net.minecraft.item.Items.COAL, net.minecraft.item.Items.EMERALD, net.minecraft.item.Items.BREAD, net.minecraft.item.Items.ENDER_PEARL);
        var h = mc.player.currentScreenHandler;
        if (w == net.minecraft.screen.ScreenHandlerType.LOOM) h.slots.get(0).setStackNoCallbacks(new net.minecraft.item.ItemStack(net.minecraft.item.Items.WHITE_BANNER));
        else for (int i = 0; i < h.slots.size(); i++) if (!(h.slots.get(i).inventory instanceof net.minecraft.entity.player.PlayerInventory) && i % 3 == 0) h.slots.get(i).setStackNoCallbacks(new net.minecraft.item.ItemStack(things.get(i / 3 % 5), 1 + i % 16));
        if (w == net.minecraft.screen.ScreenHandlerType.FURNACE) { h.setProperty(0, 120); h.setProperty(1, 200); h.setProperty(2, 130); h.setProperty(3, 200); }
    }

    /** A normal attack on the stage cow, through the same call a mouse click makes. */
    private static void attack(MinecraftClient mc) {
        for (var e : mc.world.getEntities()) {
            if ((e instanceof CowEntity || e instanceof net.minecraft.entity.decoration.MannequinEntity) && e.isAlive()) {
                mc.interactionManager.attackEntity(mc.player, e);
                mc.player.swingHand(Hand.MAIN_HAND);
                return;
            }
        }
        KrsVisuals.LOGGER.warn("KRS SHOWCASE: no cow for {}", SCENES.get(index).id);
    }

    private static String id(String mode) { return mode.toLowerCase().replace(' ', '-'); }

    private static void defeat(MinecraftClient mc) { attack(mc); }

    private static net.minecraft.client.network.OtherClientPlayerEntity dummy;

    /** A stand-in player that exists only on this screen: it is never attacked, its health is simply set to zero here. */
    private static void dummy(MinecraftClient mc, int t) {
        if (t == 0) {
            dummy = new net.minecraft.client.network.OtherClientPlayerEntity(mc.world, new com.mojang.authlib.GameProfile(new java.util.UUID(4, 8), "Cel"));
            dummy.setId(-777_000);
            dummy.refreshPositionAndAngles(0.5, -59, 3.6, 180, 0);
            dummy.setBodyYaw(180);
            dummy.setHeadYaw(180);
            mc.world.addEntity(dummy);
        }
        if (dummy == null) return;
        if (t == 8) { pl.krs.visuals.effect.CombatEffects.onAttack(dummy, false); mc.player.swingHand(Hand.MAIN_HAND); dummy.setHealth(0); }
        if (t == 28) { mc.world.removeEntity(dummy.getId(), net.minecraft.entity.Entity.RemovalReason.KILLED); dummy = null; }
    }

    private static void releaseKeys(MinecraftClient mc) {
        var o = mc.options;
        for (var k : List.of(o.forwardKey, o.leftKey, o.backKey, o.rightKey, o.jumpKey, o.useKey)) k.setPressed(false);
    }

    @SuppressWarnings("unchecked")
    private static void reset(Module m) {
        for (Setting<?> s : m.getSettings()) ((Setting<Object>) s).set(s.getDefault());
    }

    private static void number(String module, String setting, double v) {
        for (Setting<?> s : ModuleManager.getByName(module).getSettings())
            if (s.getName().equals(setting)) ((NumberSetting) s).fromJson(new JsonPrimitive(v));
    }

    /** "Module.Setting=value" */
    private static boolean wet(String kind) { return kind.equals("deszcz") || kind.equals("burza"); }

    private static void set(String kv) {
        String name = kv.substring(0, kv.indexOf('.')), key = kv.substring(kv.indexOf('.') + 1, kv.indexOf('=')), v = kv.substring(kv.indexOf('=') + 1);
        for (Setting<?> s : ModuleManager.getByName(name).getSettings()) {
            if (!s.getName().equals(key)) continue;
            s.fromJson(v.matches("-?[0-9.]+") ? new JsonPrimitive(Double.parseDouble(v))
                    : v.equals("true") || v.equals("false") ? new JsonPrimitive(Boolean.parseBoolean(v)) : new JsonPrimitive(v));
            return;
        }
        KrsVisuals.LOGGER.warn("KRS SHOWCASE: unknown setting {}", kv);
    }

    private static void frame(MinecraftClient mc, String id, int f) {
        File dir = new File(mc.runDirectory, "showcase/" + id);
        dir.mkdirs();
        ScreenshotRecorder.takeScreenshot(mc.getFramebuffer(), img -> Util.getIoWorkerExecutor().execute(() -> {
            try (img) {
                img.writeTo(new File(dir, String.format("%03d.png", f)));
            } catch (Exception e) {
                KrsVisuals.LOGGER.error("frame", e);
            }
        }));
    }
}
