package pl.krs.visuals.dev;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.effect.Companion;
import pl.krs.visuals.effect.CombatEffects;
import pl.krs.visuals.effect.Dance;
import pl.krs.visuals.effect.LiveEdit;
import pl.krs.visuals.effect.Rain;
import pl.krs.visuals.effect.Ride;
import pl.krs.visuals.gui.CrosshairScreen;
import pl.krs.visuals.gui.PlayerScreen;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.music.Lyrics;
import pl.krs.visuals.music.NowPlaying;
import pl.krs.visuals.music.Player;
import pl.krs.visuals.music.Rhythm;

import java.util.ArrayList;
import java.util.List;

import static pl.krs.visuals.dev.Film.*;

/** Every take of the film. Those named xx-... are cells of a wider picture, put together afterwards. */
final class FilmTakes {
    private static long tickAt;

    /** The film goes slower or faster than the server, which would load a crossbow at once or never; here the server keeps the pace of the film. */
    private static void pace(MinecraftClient mc, int n, int end) {
        long now = System.nanoTime();
        var server = mc.getServer();
        float rate = n >= end || n <= 0 ? 20 : Math.clamp(1e9f / Math.max(1, now - tickAt), 1, 200);
        tickAt = now;
        server.execute(() -> server.getTickManager().setTickRate(rate));
        mc.world.getTickManager().setTickRate(20);
    }

    private static final double TAU = Math.PI * 2;

    private FilmTakes() {}

    private static Take take(String id, int w, int h, double s) { Take t = new Take(id, w, h, s); TAKES.add(t); return t; }
    private static String id(String s) { return s.toLowerCase().replace(' ', '-'); }
    private static void on(String module, boolean on) { ModuleManager.getByName(module).setEnabled(on); }

    static void keys(MinecraftClient mc) {
        var o = mc.options;
        for (var k : List.of(o.forwardKey, o.leftKey, o.backKey, o.rightKey, o.jumpKey, o.useKey, o.sprintKey)) k.setPressed(false);
    }

    static void all() {
        if ("2".equals(System.getProperty("krs.film.menu"))) { tour(); return; }
        if (System.getProperty("krs.film.menu") != null) { menus(); return; }
        wings(); cells(); cars(); drives(); fatal(); hits(); skies(); world(); music(); panels(); company(); soils(); arm(); fight(); totems(); clear(); lake();
    }

    // ---- living water ----

    /** The lake of the set, filled to the brim, with a few stones and plants on its bed. */
    private static void lake() {
        List<String> fill = new ArrayList<>(List.of("fill -87 -60 -35 -38 -60 43 water replace air"));
        var dice = new java.util.Random(5);
        for (int i = 0; i < 150; i++) {
            int x = -82 + dice.nextInt(41), z = -28 + dice.nextInt(65);
            double deep = Math.hypot((x + 62) / 24.0, (z - 4) / 38.0);
            if (deep < 0.78) fill.add("setblock " + x + " " + (deep < 0.5 ? -62 : -61) + " " + z + " " + (i % 4 == 0 ? i % 8 == 0 ? "mossy_cobblestone" : "stone" : "seagrass"));
        }
        String[] full = fill.toArray(String[]::new), empty = {"fill -87 -62 -35 -38 -61 43 water replace seagrass", "fill -87 -62 -35 -38 -61 43 water replace mossy_cobblestone", "fill -87 -62 -35 -38 -61 43 water replace stone", "fill -87 -60 -35 -38 -60 43 air replace water", "weather clear"};
        for (String when : List.of("dzien", "burza", "noc")) {
            boolean wet = when.equals("burza");
            Take t = take("woda-" + when, 1920, 1080, 7).time(when.equals("noc") ? 18000 : wet ? 5000 : 4600).clear().at(-56.5, -59, 43.5, 160).pitch(6).warm(100).on("LivingWater", "LivingSky")
                    .set("LivingSky.Day sky=Summer clouds", "LivingSky.Mode=Galaxy", "Rain.When=Always").cmd(full).end(empty)
                    .tick((mc, n) -> {
                        Rain.demo = wet && n < 138;
                        if (wet) { ModuleManager.get(pl.krs.visuals.effect.LivingWater.class).now(1, 1); mc.world.setRainGradient(1); mc.world.setThunderGradient(1); }
                    })
                    .cam((s, p) -> new Cam(new Vec3d(-55 - 0.9 * s, (wet ? -58.1 : -57.6) + 0.05 * s, 38 - 0.9 * s), new Vec3d(-66 - 0.5 * s, wet ? -58.6 : -59.4, 6), 64, 0));
            if (wet) t.on("Rain").cmd("weather thunder 100000");
        }
        take("woda-wejscie", 1920, 1080, 8).time(2600).clear().at(-62.5, -59, -38.5, 0).pitch(8).warm(100).on("LivingWater", "LivingSky").set("LivingSky.Day sky=Summer clouds").cmd(full).end(empty)
                .tick((mc, n) -> { mc.options.forwardKey.setPressed(n > 6 && n < 110); mc.options.jumpKey.setPressed(n > 24 && n < 32 || n > 50 && mc.player.getY() < -60.4); })
                .cam((s, p) -> orbit(new Vec3d(p.x, Math.max(p.y, -60.6) + 0.9, p.z + 0.8), 62 - 7 * s, 17, 5.4, 62));
        take("woda-skok", 1920, 1080, 6).time(3400).clear().at(-62.5, -56, -27.5, 0).pitch(8).warm(100).on("LivingWater", "LivingSky").set("LivingSky.Day sky=Summer clouds").cmd(full)
                .cmd("fill -64 -57 -36 -62 -57 -18 spruce_planks", "fill -64 -62 -19 -64 -58 -19 spruce_log", "fill -62 -62 -19 -62 -58 -19 spruce_log", "fill -64 -62 -27 -64 -58 -27 spruce_log", "fill -62 -62 -27 -62 -58 -27 spruce_log")
                .end("fill -64 -62 -36 -62 -56 -18 water replace spruce_log", "fill -64 -59 -36 -62 -56 -18 air").end(empty)
                .tick((mc, n) -> { mc.options.sprintKey.setPressed(true); mc.options.forwardKey.setPressed(n > 0 && n < 46); mc.options.jumpKey.setPressed(n > 34 && n < 40 || n > 62 && mc.player.getY() < -60.5); })
                .cam((s, p) -> new Cam(new Vec3d(-57.6 - 0.1 * s, -57.6, -11.2), new Vec3d(-62.4, -58.3 - 0.5 * ease(2, 3.2, s), -15.2), 68, 0));
        take("woda-pod", 1920, 1080, 7).time(4200).clear().at(-62.5, -61, 0.5, 0).pitch(0).warm(100).on("LivingWater", "LivingSky").set("LivingSky.Day sky=Summer clouds").cmd(full).end(empty)
                .tick((mc, n) -> { mc.options.forwardKey.setPressed(n > 0); mc.options.jumpKey.setPressed(n > -90 && mc.player.getY() < -60.4); })
                .cam((s, p) -> new Cam(new Vec3d(-59.6, -61.45, 7.5 + 0.9 * s), new Vec3d(p.x, -60.3, p.z + 1.2), 74, 0));
        take("kaluze", 1920, 1080, 7).time(4000).clear().at(72.5, -59, -40, 0).pitch(2).warm(140).on("Rain", "LivingSky").set("Rain.When=Always", "LivingSky.Day sky=Summer clouds")
                .tick((mc, n) -> { Rain.demo = n < 138; mc.world.setRainGradient(1); mc.options.forwardKey.setPressed(n > -30); })
                .cam((s, p) -> new Cam(p.add(-1.8, 1.0, -4.6), p.add(-1.2, 0.75, 4), 64 - 22 * ease(2.5, 5.5, s), 0));
    }

    // ---- crystals ----

    private static final String FLOOR = "fill -14 -60 -10 20 -60 16 obsidian", GRASS = "fill -14 -60 -10 20 -60 16 grass_block";

    private static void fight() {
        for (String kind : List.of("Laser", "Minecraft")) {
            boolean light = kind.equals("Laser");
            int n = light ? 9 : 10;
            double last = -3.3 + (n - 1) * 1.9;
            Take row = take("kr-rzad-" + id(kind), 1920, 1080, 9).at(0.5, -59, -9, 0).cmd("fill -14 -59 -10 20 -52 16 air", FLOOR).end(GRASS).on("Crystals").set("Crystals.Kind=" + kind)
                    .tick((mc, t) -> {
                        if (t == -30) for (int i = 0; i < n; i++) commands(mc, "summon end_crystal " + (-3.3 + i * 1.9) + " -59 4.6 {ShowBottom:0b}");
                        pl.krs.visuals.effect.Crystals.demo = t < 178 ? 0 : -1;
                    })
                    .cam((s, p) -> { double x = -2.4 + (last + 1.5) * ease(-1.5, 10.5, s); return orbit(new Vec3d(x, -57.9, 4.6), 14 - 28 * s / 9, 7, 3.9, 56); });
            if (light) row.night(); else row.time(1500).clear();
            String[] booms = light ? new String[]{"Shockwave", "Rays", "Spiral", "Implosion", "Lightning"} : new String[]{"Crystal pieces", "Pixel fire", "Hearts", "Stars", "Snowflakes", "Big skull"};
            String[] looks = light ? new String[]{"Tesseract", "Prism", "Double helix", "Black hole", "Plasma ball"} : new String[]{"Royal crystal", "Magma", "Heart", "Nether star", "Ice crystal", "Skull"};
            Take boom = take("kr-wybuch-" + id(kind), 1920, 1080, booms.length * 1.9).at(0.5, -59, -13, 0).cmd("fill -14 -59 -10 20 -52 16 air", FLOOR, "effect give @a resistance 120 255 true").end(GRASS, "effect clear @a").on("Crystals").set("Crystals.Kind=" + kind)
                    .tick((mc, t) -> {
                        int i = Math.max(0, t) / 38, f = Math.floorMod(t, 38);
                        if (i >= booms.length) return;
                        if (t == -10 || t > 0 && f == 0) {
                            for (String kv : new String[]{(light ? "Laser" : "Model") + " explosion=" + booms[i], (light ? "Laser crystal=" : "Crystal model=") + looks[i]})
                                for (var s : ModuleManager.getByName("Crystals").getSettings()) if (kv.startsWith(s.getName() + "=")) s.fromJson(new com.google.gson.JsonPrimitive(kv.substring(kv.indexOf('=') + 1)));
                            commands(mc, "tp @a 0.5 -59 -13 0 0", "summon end_crystal 0.5 -59 4.5 {ShowBottom:0b}");
                        }
                        if (t > 0 && f == 15) commands(mc, "damage @e[type=end_crystal,limit=1] 1 player_attack by @p");
                    })
                    .cam((s, p) -> orbit(new Vec3d(0.5, -57.9, 4.5), -16 + 32 * s / (booms.length * 1.9), 9, 5.6, 56));
            if (light) boom.night(); else boom.time(1500).clear();
        }
    }

    // ---- totems ----

    private static void totems() {
        for (boolean light : new boolean[]{false, true}) {
            String[] looks = light ? pl.krs.visuals.effect.TotemModels.LASERS : pl.krs.visuals.effect.TotemModels.MODELS;
            int n = looks.length + (light ? 0 : 1);
            Take row = take("to-dlon-" + (light ? "laser" : "minecraft"), 1920, 1080, n * 1.1).at(0.5, -59, 0, 180).cmd("fill -14 -59 -10 20 -52 16 air", FLOOR, "item replace entity @a weapon.offhand with totem_of_undying").item("totem_of_undying").end(GRASS, "clear @a").on("Totems").set("Totems.Kind=" + (light ? "Laser" : "Skin"))
                    .tick((mc, t) -> {
                        if (t < 0 || t % 22 != 0) return;
                        int i = Math.min(n - 1, t / 22) - (light ? 0 : 1);
                        if (i >= 0) { if (!light) Film.set("Totems.Kind=Minecraft"); Film.set((light ? "Totems.Laser totem=" : "Totems.Totem model=") + looks[i]); }
                    })
                    .cam((s, p) -> orbit(p.add(0, 0.95, -0.3), 16 * Math.sin(s / (n * 1.1) * TAU), 6, 1.9, 50));
            if (light) row.night(); else row.time(1500).clear();
        }
        String[] after = {"Leaving soul", "Golden shell", "Rising totem", "Ring of totems", "Rings of light", "Pillar of light", "Dome of light", "Phoenix"}, dust = {"In your colours", "Small totems", "Hearts", "Stars", "Sparks", "In your colours", "Small totems", "Sparks"};
        for (int half = 0; half < 2; half++) {
            int from = half * 4;
            Take use = take("to-uzycie-" + (half + 1), 1920, 1080, 4 * 1.9).at(0.5, -59, 0, 180).cmd("fill -14 -59 -10 20 -52 16 air", FLOOR).item("totem_of_undying").end(GRASS, "clear @a").on("Totems").set("Totems.Kind=Skin")
                    .tick((mc, t) -> {
                        int i = Math.max(0, t) / 38, f = Math.floorMod(t, 38);
                        if (i > 3) return;
                        if (t == -10 || t > 0 && f == 0) { Film.set("Totems.Effect after use=" + after[from + i]); Film.set("Totems.Totem particles=" + dust[from + i]); }
                        if (t >= 0 && f == 7) pl.krs.visuals.effect.Totems.pop(mc.player);
                    })
                    .cam((s, p) -> orbit(p.add(0, 1.55, 0), -20 + 40 * s / 7.6, 7, 5.4, 56));
            if (half == 1) use.night(); else use.time(1500).clear();
        }
        take("to-ostatni", 1920, 1080, 8.5).time(1500).clear().at(0.5, -59, -4, 0).pitch(4).hand().hud().item("diamond_sword").on("Totems", "TotemCount", "HeldArm").set("Totems.Kind=Skin", "Totems.Effect after use=Golden shell")
                .cmd("gamemode survival @a", "item replace entity @a weapon.offhand with totem_of_undying", "give @a totem_of_undying 1")
                .tick((mc, t) -> {
                    if (t == 14 || t == 80) commands(mc, "effect clear @a", "damage @p 100 generic");
                    if (t == 46) commands(mc, "clear @a totem_of_undying", "item replace entity @a weapon.offhand with totem_of_undying");
                }).end("effect clear @a", "effect give @a instant_health 1 10 true", "gamemode creative @a", "clear @a");
    }

    // ---- a clear view and the shield ----

    private static void clear() {
        for (boolean on : new boolean[]{false, true}) {
            Take t = take("cz-widok-" + (on ? "po" : "przed"), 1920, 1080, 7).time(1500).clear().at(0.5, -59, 0, 0).pitch(6).hand().hud().item("end_crystal")
                    .cmd("fill -14 -59 -10 20 -52 16 air", FLOOR, "effect give @a resistance 60 255 true", "effect give @a strength 60 1", "item replace entity @a weapon.offhand with shield")
                    .tick((mc, n) -> {
                        if (n < 0) return;
                        mc.player.setVelocity(0, 0, 0);
                        mc.player.setPosition(0.5, -59, 0.5);
                        if (n % 28 == 4 && n < 110) commands(mc, "summon end_crystal 0.5 -59 6.5 {ShowBottom:0b}");
                        if (n % 28 == 16 && n < 126) commands(mc, "damage @e[type=end_crystal,limit=1] 1 player_attack by @p");
                        if (n == 62) new net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket(mc.player, (byte) 35).apply(mc.getNetworkHandler());
                    }).end(GRASS, "effect clear @a", "clear @a");
            if (on) t.on("ClearView");
        }
        for (boolean light : new boolean[]{false, true}) {
            List<String> all = light ? List.of("Neon shield", "Honeycomb", "Energy disc", "Rune shield", "Winged shield", "Prism shield") : List.of("Royal shield", "Viking shield", "Dragon shield", "Obsidian shield", "Frost shield", "Magma shield", "Skull shield", "Golden sun");
            for (boolean eyes : new boolean[]{false, true}) {
                List<String> some = eyes ? light ? all.subList(1, 5) : List.of("Royal shield", "Dragon shield", "Frost shield", "Golden sun") : all;
                int each = 36;
                Take t = take("ta-" + (light ? "lasery" : "modele") + (eyes ? "-oczy" : ""), 1920, 1080, some.size() * each / 20.0).time(light ? 13800 : 1200).clear().at(0.5, -59, -4, eyes ? 0 : 180).item("diamond_sword")
                        .cmd("item replace entity @a weapon.offhand with shield").on("Shields").set("Shields.Kind=" + (light ? "Laser" : "Minecraft"))
                        .tick((mc, n) -> {
                            if (n < 0) return;
                            int i = Math.min(some.size() - 1, n / each);
                            if (n % each == 0) ((pl.krs.visuals.setting.ModeSetting) pl.krs.visuals.module.ModuleManager.get(pl.krs.visuals.effect.Shields.class).getSettings().stream().filter(s -> s.getName().equals(light ? "Laser shield" : "Shield model")).findFirst().orElseThrow()).set(some.get(i));
                            mc.options.useKey.setPressed(n % each >= 8 && n % each < 32 && n < some.size() * each - 2);
                        }).end("clear @a");
                if (eyes) t.pitch(4).hand().hud().on("HeldArm");
                else t.cam((s, p) -> orbit(p.add(0, 1.0, 0), -14 + 24 * Math.sin(s * 1.1), 5, 2.5, 50));
            }
        }
        // enchanted ones, raised by the visible arm
        for (boolean eyes : new boolean[]{true, false}) {
            List<String> some = List.of("Minecraft/Royal shield", "Minecraft/Obsidian shield", "Minecraft/Magma shield", "Laser/Neon shield", "Laser/Honeycomb", "Laser/Prism shield");
            Take t = take("ta-polysk" + (eyes ? "-oczy" : ""), 1920, 1080, some.size() * 2).time(eyes ? 1200 : 13200).clear().at(0.5, -59, -4, eyes ? 0 : 180).item("diamond_sword")
                    .cmd("item replace entity @a weapon.offhand with shield[enchantments={unbreaking:3}]").on("Shields", "EnchantGlint")
                    .tick((mc, n) -> {
                        if (n < 0) return;
                        String[] it = some.get(Math.min(some.size() - 1, n / 40)).split("/");
                        if (n % 40 == 0) for (var s : pl.krs.visuals.module.ModuleManager.get(pl.krs.visuals.effect.Shields.class).getSettings()) {
                            if (s.getName().equals("Kind")) ((pl.krs.visuals.setting.ModeSetting) s).set(it[0]);
                            if (s.getName().equals(it[0].equals("Laser") ? "Laser shield" : "Shield model")) ((pl.krs.visuals.setting.ModeSetting) s).set(it[1]);
                        }
                        mc.options.useKey.setPressed(n % 40 >= 10 && n % 40 < 32 && n < some.size() * 40 - 2);
                    }).end("clear @a");
            if (eyes) t.pitch(4).hand().hud().on("HeldArm");
            else t.cam((s, p) -> orbit(p.add(0, 1.0, 0), -14 + 24 * Math.sin(s * 1.1), 5, 2.5, 50));
        }
        java.util.function.BiConsumer<MinecraftClient, Integer> blow = (mc, n) -> {
            if (n == 70) commands(mc, "item replace entity @a weapon.offhand with shield[base_color=blue,banner_patterns=[{pattern:creeper,color:white}]]");
            if (n == 16 || n == 86) mc.player.getItemCooldownManager().set(new net.minecraft.item.ItemStack(net.minecraft.item.Items.SHIELD), 32);
        };
        take("ta-oczy", 1920, 1080, 7).time(1200).clear().at(0.5, -59, -4, 0).pitch(4).hand().hud().item("diamond_sword").cmd("item replace entity @a weapon.offhand with shield").on("ShieldColour", "HeldArm").tick(blow).end("clear @a");
        take("ta-postac", 1920, 1080, 7).time(1200).clear().at(0.5, -59, -4, 180).item("diamond_sword").cmd("item replace entity @a weapon.offhand with shield").on("ShieldColour").tick(blow)
                .cam((s, p) -> orbit(p.add(0, 1.05, 0), -48 + 20 * Math.sin(s / 7 * TAU), 6, 2.7, 50)).end("clear @a");
    }

    // ---- the visible arm ----

    private static Take held(String id, double s, String item, String other) {
        Take t = take("reka-" + id, 1920, 1080, s).time(1200).clear().at(0.5, -59, -4, 0).pitch(4).hand().item(item).on("HeldArm").end("gamemode creative @a", "clear @a");
        return other.isEmpty() ? t : t.cmd("item replace entity @a weapon.offhand with " + other);
    }

    private static void arm() {
        // each swing twice as in the game, then once slowly
        for (String m : List.of("Smooth", "Slide", "Sweep", "Chop", "Uppercut", "Push", "Spin", "Flip", "Double slash", "Whirlwind", "Hammer", "Reverse grip", "Thrust combo", "Backhand", "Meteor", "Katana"))
            held("m-" + id(m), 4.2, "diamond_sword", "").on("SwingAnimation").set("SwingAnimation.Mode=" + m)
                    .tick((mc, n) -> {
                        if (n < 0) Film.set("SwingAnimation.Duration=0.4");
                        if (n == 5 || n == 22) mc.player.swingHand(Hand.MAIN_HAND);
                        if (n == 42) { Film.set("SwingAnimation.Duration=1.0"); mc.player.swingHand(Hand.MAIN_HAND); }
                    });
        held("p-totem", 4, "diamond_sword", "totem_of_undying").tick((mc, n) -> { if (n == 14 || n == 32 || n == 50) mc.player.swingHand(Hand.MAIN_HAND); });
        held("p-luk", 5.5, "bow", "totem_of_undying").cmd("give @a arrow 16").tick((mc, n) -> { if (n >= 0) mc.options.useKey.setPressed(n >= 14 && n < 48 || n >= 66 && n < 98); });
        held("p-tarcza", 4, "diamond_sword", "shield").tick((mc, n) -> { mc.options.useKey.setPressed(n >= 14 && n < 40); if (n == 54) mc.player.swingHand(Hand.MAIN_HAND); });
        held("p-kilof", 3.5, "diamond_pickaxe", "torch").tick((mc, n) -> { if (n > 8 && n < 56 && n % 6 == 0) mc.player.swingHand(Hand.MAIN_HAND); });
        held("p-kusza", 5.5, "crossbow", "").cmd("give @a arrow 16").tick((mc, n) -> {
            pace(mc, n, 108);
            mc.options.useKey.setPressed(n >= 14 && n < 56 || n >= 78 && n < 81); });
        held("p-wlocznia", 4, "iron_spear", "").tick((mc, n) -> { mc.options.useKey.setPressed(n >= 40 && n < 66); if (n == 12 || n == 26) mc.player.swingHand(Hand.MAIN_HAND); });
        held("p-trojzab", 4, "trident", "").tick((mc, n) -> { mc.options.useKey.setPressed(n >= 34 && n < 62); if (n == 12) mc.player.swingHand(Hand.MAIN_HAND); });
        // the server runs faster than the film, so food and drink get a long time of use
        held("p-jedzenie", 3.5, "golden_apple[consumable={consume_seconds:90}]", "totem_of_undying").cmd("gamemode survival @a").tick((mc, n) -> mc.options.useKey.setPressed(n >= 14 && n < 54));
        held("p-picie", 3.5, "potion[potion_contents=healing,consumable={consume_seconds:90,animation:'drink'}]", "").cmd("gamemode survival @a").tick((mc, n) -> mc.options.useKey.setPressed(n >= 14 && n < 54));
        held("p-blok", 4, "cherry_planks", "").pitch(38).cmd("fill -3 -59 -3 3 -57 3 air").tick((mc, n) -> mc.options.useKey.setPressed(n == 16 || n == 34 || n == 52)).frame((mc, s) -> turn(mc, -16 + 16 * ease(1.0, 1.5, s) + 16 * ease(1.9, 2.4, s), 38)).end("fill -3 -59 -3 3 -57 3 air", "clear @a");
        held("p-kopanie", 4, "diamond_pickaxe", "torch").cmd("gamemode survival @a", "setblock 0 -58 -2 obsidian", "setblock 0 -59 -2 obsidian").tick((mc, n) -> mc.options.attackKey.setPressed(n >= 14 && n < 62)).end("setblock 0 -58 -2 air", "setblock 0 -59 -2 air", "gamemode creative @a", "clear @a");
    }

    // ---- the player and what they wear ----

    private static void wings() {
        String[][] all = {{"w1", "Model", "Stained glass"}, {"w2", "Model", "Sakura"}, {"w3", "Model", "Magma"}, {"w4", "Laser", "Phoenix"}, {"w5", "Laser", "Mechanical"}, {"w6", "Laser", "Bolts"}, {"t-w1", "Model", "Stained glass"}, {"t-w3", "Model", "Magma"}, {"t-w4", "Laser", "Phoenix"}, {"t-w6", "Laser", "Bolts"}};
        for (String[] m : all) {
            boolean laser = m[1].equals("Laser");
            Take t = take(m[0], m[0].startsWith("t") ? 1920 : 1296, 1080, 5.5).time(1200).at(0.5, -59, -2.5, 0).pitch(2).on("Wings").set("Wings.Kind=" + m[1], laser ? "Wings.Mode=" + m[2] : "Wings.Model wings=" + m[2])
                    .tick((mc, n) -> { if (n == 34) mc.player.jump(); })
                    .cam((s, p) -> orbit(p.add(0, 1.2, 0), 26 * Math.sin(s / 5 * TAU), 4 + 5 * Math.cos(s / 5 * TAU), 3.6, 46));
            if (laser) t.night();
        }
        // one long shot for the trailer: running through the clearing with wings
        take("t-bieg", 1920, 1080, 5).time(800).at(0.5, -59, -24, 0).pitch(2).on("Wings", "Trails", "Companion").set("Wings.Kind=Model", "Wings.Model wings=Sakura", "Trails.Mode=Blossom", "Trails.Length=30", "Companion.Pet=Dragon")
                .tick((mc, n) -> { boolean go = n > -20; mc.options.forwardKey.setPressed(go); mc.player.setSprinting(go); if (n == 40 || n == 78) mc.player.jump(); })
                .cam((s, p) -> orbit(p.add(0, 1.3, 0), 60 - 50 * ease(0, 5, s), 5, 4.6, 55));
    }

    private static Take portrait(String id, int w, int h, double head, double dist, boolean night) {
        Take t = take(id, w, h, 4.5).time(1200).at(0.5, -59, 0.5, 0).pitch(0).cam((s, p) -> orbit(p.add(0, head, 0), 180 + 30 * Math.sin(s / 4 * TAU), 4 + 3 * Math.cos(s / 4 * TAU), dist, 34));
        return night ? t.night() : t;
    }

    private static void cells() {
        for (String m : List.of("Royal crown", "Witch", "Propeller", "TNT")) portrait("xx-czapki-" + id(m), 512, 480, 1.95, 2.7, false).on("ConeHat").set("ConeHat.Hat=" + m);
        for (String m : List.of("Saturn", "Neon cat", "Fire", "Hologram")) portrait("xx-czapki-" + id(m), 512, 480, 1.95, 2.7, true).on("ConeHat").set("ConeHat.Kind=Laser", "ConeHat.Laser hat=" + m);
        for (String m : List.of("Golden halo", "Blaze rods", "Amethyst", "Enchanted books", "Ender eyes", "Flower wreath", "Rain cloud", "Block planets"))
            portrait("xx-aureole-" + id(m), 512, 440, 2.0, 2.9, false).on("Halo").set("Halo.Kind=Minecraft", "Halo.Halo model=" + m);
        for (String m : List.of("Creeper", "Lava", "Portal", "Underwater"))
            take("xx-peleryny-" + id(m), 480, 568, 4.5).time(1200).at(0.5, -59, 0.5, 0).pitch(0).on("Cape").set("Cape.Design=" + m)
                    .cam((s, p) -> orbit(p.add(0, 0.98, 0), 32 * Math.sin(s / 4 * TAU), 3, 3.0, 40));
        for (String m : List.of("Cherry petals", "Ore orbit", "Souls", "Music notes", "Hearts", "Redstone", "Bubbles", "Snowstorm"))
            take("xx-aury-" + id(m), 480, 552, 4.5).time(1200).at(0.5, -59, 0.5, 0).pitch(0).on("Aura").set("Aura.Kind=Minecraft", "Aura.Aura model=" + m)
                    .cam((s, p) -> orbit(p.add(0, 1.0, 0), 180 + 25 * Math.sin(s / 4 * TAU), 9, 4.6, 40));
        for (String m : Companion.names())
            take("xx-towarzysze-" + id(m), 256, 300, 5).time(List.of("Light orb", "Jellyfish", "Phoenix", "Ghost").contains(m) ? 18000 : 1200).at(0.5, -59, 0.5, 0).pitch(0).warm(70).on("Companion").set("Companion.Size=2", "Companion.Pet=" + m)
                    .tick((mc, n) -> Companion.demo = n < 60 ? null : "own")
                    .cam((s, p) -> orbit(p.add(-0.62, 1.6, 0), 180, 2, 4.3, 34));
        for (String m : List.of("Blossom", "Rainbow", "Crystals", "Fire", "Lightning", "Comet")) {
            Take t = take("xx-smugi-" + id(m), 640, 405, 4.5).time(1200).at(6.5, -59, 0.5, 0).pitch(2).warm(90).on("Trails").set("Trails.Length=30", "Trails.Mode=" + m)
                    .tick((mc, n) -> { mc.options.forwardKey.setPressed(true); mc.player.setSprinting(true); })
                    .frame((mc, s) -> turn(mc, mc.player.getYaw() + 48 / 60.0, 2))
                    .cam((s, p) -> { double y = MinecraftClient.getInstance().player.getYaw(); return orbit(p.add(0, 0.8, 0).subtract(dir(y, 0).multiply(2.0)), y + 74, 9, 5.0, 42); });
            if (List.of("Fire", "Lightning", "Comet").contains(m)) t.night();
        }
    }

    // ---- vehicles ----

    private static void cars() {
        for (String[] m : new String[][]{{"garaz", "Drift coupe"}, {"kabrio", "Car"}, {"t-moto-garaz", "Motorcycle"}})
            take(m[0], 1920, 1080, 8.5).time(12800).clear().at(0.5, -59, -6, 0).on("Ride").set("Ride.Garage=true", "Ride.Vehicle=" + m[1])
                    .tick((mc, n) -> {
                        if (n == -40) on("Ride", false);
                        if (n == 2) on("Ride", true);
                        mc.options.forwardKey.setPressed(n > 122);
                        mc.player.setSprinting(n > 128);
                    })
                    .cam((s, p) -> { double k = ease(1.2, 5.2, s), go = ease(5.8, 8.5, s); double yaw = 62 - 28 * k - 14 * go, side = 1.1 * ease(1.6, 2.8, s) * (1 - ease(3.6, 5.4, s)); return orbit(new Vec3d(0.5, -57.9, 0.2 - 4.6 * k).add(dir(yaw + 90, 0).multiply(side)).lerp(p.add(0, 1.1, 0), go), yaw, 8 + 2 * k, 7.8 - 1.2 * k + 2 * go, 55); });
    }

    private static final Vec3d ROAD = new Vec3d(72.5, -59, -70);

    /** Along the road, the camera beside it. */
    private static Take ride(String id, int w, int h, double s, String v, double yaw, double dist, double fov) {
        return take(id, w, h, s).time(12600).clear().at(ROAD.x, ROAD.y, ROAD.z, 0).pitch(4).warm(60).on("Ride").set("Ride.Garage=false", "Ride.Snowboard on snow=false", "Ride.Vehicle=" + v)
                .tick((mc, n) -> { mc.options.forwardKey.setPressed(true); mc.player.setSprinting(true); if (n == -60) Ride.demoTrick = 100; })
                .cam((q, p) -> orbit(new Vec3d(ROAD.x, ROAD.y + 0.95, p.z), yaw + 10 * Math.sin(q / (s - 0.5) * TAU), 6, dist, fov));
    }

    private static void drives() {
        ride("moto", 1920, 1080, 6, "Motorcycle", 72, 4.4, 52)
                .tick((mc, n) -> { mc.options.forwardKey.setPressed(true); mc.player.setSprinting(true); Ride.demoHold = n > 34 && n < 90; });
        for (String v : List.of("Quad", "Drift trike", "BMX", "Skateboard", "Electric wheel", "Hoverboard", "Light bike", "Electric scooter"))
            ride("xx-osiem-" + id(v), 480, 380, 5.5, v, 66, 4.7, 46)
                    .frame((mc, s) -> turn(mc, 16 * Math.sin(s / 2.5 * TAU), 4));
        // the later tricks, with a sword in the hand to show that it stays there
        tricks("k1", "BMX", 62, 4.3, 17, 12, 18, 13);
        tricks("k2", "Drift coupe", -58, 7.0, 22, 25, 23, 22);
        tricks("k3", "Skateboard", 112, 4.1, 20, 21, 7, 23);
        tricks("k4", "Motorcycle", 70, 4.9, 13, 16, 12, 14);
        tricks("k5", "Electric scooter", -68, 4.2, 12, 18, 5, 23);
        tricks("k6", "Quad", 118, 5.0, 22, 15, 11, 18);
        tricks("k7", "Hoverboard", 64, 4.2, 20, 12, 21, 19);
        tricks("k8", "Light bike", -62, 5.2, 22, 13, 9, 14);
        // drifts round the clearing
        take("drift", 1920, 1080, 7).time(12600).clear().at(7.5, -59, 0.5, 0).warm(80).on("Ride").set("Ride.Garage=false", "Ride.Vehicle=Drift coupe")
                .tick((mc, n) -> { mc.options.forwardKey.setPressed(true); mc.player.setSprinting(true); Ride.demoHold = n > -30 && n < 139; })
                .frame((mc, s) -> turn(mc, mc.player.getYaw() + 50 / 60.0, 4))
                .cam((s, p) -> orbit(p.add(0, 0.9, 0), 40 * s + 20, 13, 7.4, 52));
        take("xx-lot-1", 640, 432, 5.5).time(1200).at(-62, -60, -24, 0).warm(70).on("Ride").set("Ride.Garage=false")
                .tick((mc, n) -> { mc.options.forwardKey.setPressed(n > -40); mc.options.jumpKey.setPressed(true); })
                .frame((mc, s) -> turn(mc, 18 * Math.sin(s / 2.5 * TAU), 4))
                .cam((s, p) -> orbit(new Vec3d(p.x, -58.3, p.z), 58, 10, 4.3, 48));
        for (String v : List.of("Hang glider", "Jet pack"))
            take(v.startsWith("H") ? "xx-lot-2" : "xx-lot-3", 640, 432, 5.5).time(1200).at(20, 20, -120, 0).pitch(6).warm(60).cmd("item replace entity @a armor.chest with elytra").on("Ride").set("Ride.Garage=false", "Ride.In flight=" + v)
                    .tick((mc, n) -> fly(mc, n))
                    .frame((mc, s) -> turn(mc, 22 * Math.sin(s / 5 * TAU), 5))
                    .cam((s, p) -> orbit(p.add(0, 0.4, 0), 28 * Math.sin(s / 5 * TAU) + 14, 16, v.startsWith("H") ? 8 : 5, 52));
        take("t-lot", 1920, 1080, 6).time(1000).at(20, 26, -120, 0).pitch(8).warm(60).cmd("item replace entity @a armor.chest with elytra").on("Ride", "Trails").set("Ride.Garage=false", "Ride.In flight=Jet pack", "Trails.Mode=Comet", "Trails.Length=40")
                .tick((mc, n) -> fly(mc, n))
                .frame((mc, s) -> turn(mc, 26 * Math.sin(s / 6 * TAU), 9))
                .cam((s, p) -> orbit(p.add(0, 0.4, 0), 40 - 60 * ease(0, 6, s), 14, 5.5, 62));
    }

    /** One jump after another, each with the next trick of the list. */
    private static void tricks(String id, String v, double yaw, double dist, int... list) {
        take(id, 1920, 1080, 3).time(1500).clear().at(ROAD.x, ROAD.y, ROAD.z, 0).pitch(4).warm(60).item("diamond_sword").on("Ride", "LivingSky")
                .set("Ride.Garage=false", "Ride.Snowboard on snow=false", "Ride.Vehicle=" + v, "LivingSky.Day sky=Summer clouds")
                .tick((mc, n) -> {
                    mc.options.forwardKey.setPressed(true); mc.player.setSprinting(true);
                    int m = Math.floorMod(n, 15);
                    Ride.demoTrick = n > 58 ? -1 : list[Math.floorMod(Math.floorDiv(n, 15), list.length)];
                    mc.options.jumpKey.setPressed(n > -32 && m < 3);
                })
                .cam((s, p) -> orbit(new Vec3d(ROAD.x, ROAD.y + 1.65, p.z), yaw + 6 * s, 5, dist * 1.22, 54));
    }

    /** Lifted once more right before the take, because the player falls while the chunks are drawn. */
    private static void fly(MinecraftClient mc, int n) {
        if (n == -60) commands(mc, "tp @a 20 " + 14 + " -120 0 6");
        mc.options.jumpKey.setPressed(n == -48 || n == -47 || n == -44 || n == -43);
    }

    // ---- fights: the stand-in exists only on this screen ----

    private static OtherClientPlayerEntity dummy;

    private static void stand(MinecraftClient mc, double x, double z) {
        dummy = new OtherClientPlayerEntity(mc.world, new com.mojang.authlib.GameProfile(new java.util.UUID(4, 8), "Cel"));
        dummy.setId(-777_000);
        dummy.refreshPositionAndAngles(x, -59, z, 180, 0);
        dummy.setBodyYaw(180);
        dummy.setHeadYaw(180);
        mc.world.addEntity(dummy);
    }
    private static void gone(MinecraftClient mc) { if (dummy != null) mc.world.removeEntity(dummy.getId(), net.minecraft.entity.Entity.RemovalReason.KILLED); dummy = null; }

    private static void victim(MinecraftClient mc, int n) {
        if (n == -20) stand(mc, 0.5, 1.5);
        if (dummy == null) return;
        if (n == 8) { CombatEffects.onAttack(dummy, false); mc.player.swingHand(Hand.MAIN_HAND); dummy.setHealth(0); }
        if (n == 28) gone(mc);
    }

    private static void fatal() {
        // name, scene, height of the aim, distance, how far the aim lies towards the other figure
        Object[][] all = {{"f0", "Giant fist", -56.35, 7.0, 0.0}, {"f1", "Meat grinder", -57.5, 4.7, 0.0}, {"f2", "Kraken", -56.2, 7.4, 0.0}, {"f3", "Guillotine", -57.45, 4.9, 0.0}, {"smok", "Dragon bite", -57.2, 6.6, 1.5}, {"ogien", "Hellfire", -57.5, 5.8, 1.5}, {"t-f0", "Giant fist", -56.35, 7.0, 0.0}, {"t-f2", "Kraken", -56.2, 7.4, 0.0}, {"t-smok", "Dragon bite", -57.2, 6.6, 1.5}};
        for (Object[] m : all) {
            double y = (double) m[2], far = (double) m[3], side = (double) m[4];
            take((String) m[0], ((String) m[0]).startsWith("t") ? 1920 : 1350, 1080, 5.2).time(m[1].equals("Hellfire") ? 12900 : 1200).at(far > 6.8 ? -8 : 0.5, -59, -3.6, 0).item("diamond_sword").on("Fatality").set("Fatality.Volume=0", "Fatality.Fatality=" + m[1])
                    .tick((mc, n) -> victim(mc, n))
                    .cam((s, p) -> { double yaw = 17 + 16 * ease(0, 5.2, s); return orbit(new Vec3d(0.5, y, 1.4).add(dir(yaw - 90, 0).multiply(side)), yaw, 4, far * (1.04 - 0.09 * ease(0, 5.2, s)), 52); });
        }
    }

    private static Take fight(String id, int w, int h, double s, boolean night, int every) {
        Take t = take(id, w, h, s).time(1200).at(0.5, -59, -1.6, 0).item("diamond_axe")
                .tick((mc, n) -> {
                    if (n == -45) stand(mc, 0.5, 1.5);
                    if (n >= -10 && (n + 10) % every == 0 && dummy != null) { CombatEffects.onAttack(dummy, false); mc.player.swingHand(Hand.MAIN_HAND); }
                    if (n == (int) (s * 20) - 1) gone(mc);
                });
        return night ? t.night() : t;
    }

    private static void hits() {
        for (String m : List.of("Slash", "Hexagons")) fight("xx-trafienia-" + id(m), 512, 392, 4.5, true, 20).on("HitEffect").set("HitEffect.Mode=" + m).cam((s, p) -> orbit(new Vec3d(0.5, -57.9, 1.5), 28, 5, 3.4, 48));
        for (String m : List.of("Hearts", "Emeralds")) fight("xx-trafienia-" + id(m), 512, 392, 4.5, false, 20).on("HitEffect").set("HitEffect.Kind=Model", "HitEffect.Model effect=" + m).cam((s, p) -> orbit(new Vec3d(0.5, -57.9, 1.5), 28, 5, 3.4, 48));
        for (String m : List.of("Fireworks", "Coin fountain", "Soul", "Pixels")) {
            boolean laser = m.equals("Fireworks");
            Take t = take("xx-trafienia-" + id(m), 512, 392, 4.5).time(1200).at(0.5, -59, -3.6, 0).item("diamond_axe").on("DefeatEffect").set(laser ? "DefeatEffect.Mode=" + m : "DefeatEffect.Kind=Model", laser ? "" : "DefeatEffect.Model defeat=" + m)
                    .tick((mc, n) -> victim(mc, n)).cam((s, p) -> orbit(new Vec3d(0.5, -57.6, 1.5), 28, 5, 4.4, 48));
            if (laser) t.night();
        }
        for (String m : List.of("Magic circle", "Orbits", "Lightning cage", "Flame ring", "Diamond", "Crown")) {
            boolean model = m.equals("Diamond") || m.equals("Crown");
            fight("xx-cele-" + id(m), 640, 579, 4.5, !model, 20).on("TargetMarker").set(model ? "TargetMarker.Kind=Model" : "", model ? "TargetMarker.Model marker=" + m : "TargetMarker.Mode=" + m)
                    .cam((s, p) -> orbit(new Vec3d(0.5, -57.5, 1.5), 32 + 14 * Math.sin(s / 4 * TAU), 7, 4.5, 46));
        }
        for (String m : List.of("Sweep", "Chop", "Spin", "Flip", "Whirlwind", "Hammer", "Meteor", "Katana"))
            take("xx-uderz-" + id(m), 480, 320, 4.5).time(1200).at(0.5, -59, 0.5, 0).pitch(2).hand().item("diamond_sword").on("SwingAnimation").set("SwingAnimation.Mode=" + m)
                    .tick((mc, n) -> { if (Math.floorMod(n, 20) == 4) mc.player.swingHand(Hand.MAIN_HAND); });
        for (String m : List.of("Fire", "Petals", "Frost")) {
            Take t = take("xx-miecz-" + id(m), 960, 432, 4.7).time(1200).at(0.5, -59, 0.5, 0).pitch(0).item("diamond_sword").on("SwordTrail").set("SwordTrail.Trail style=" + m)
                    .tick((mc, n) -> { if (Math.floorMod(n, 14) == 2) mc.player.swingHand(Hand.MAIN_HAND); })
                    .cam((s, p) -> orbit(p.add(-0.15, 1.5, 0.3), 215, 3, 2.75, 46));
            if (!m.equals("Petals")) t.night();
        }
        take("blur", 1920, 1080, 5.5).time(1200).at(0.5, -59, 0.5, 0).pitch(3).hand().item("diamond_sword").on("MotionBlur").set("MotionBlur.Strength=0.7")
                .frame((mc, s) -> turn(mc, 70 * Math.sin(s / 2.5 * TAU), 3 + 3 * Math.sin(s / 1.25 * TAU)));
    }

    // ---- the sky and the world ----

    private static void skies() {
        for (String[] m : new String[][]{{"n1", "Galaxy"}, {"n2", "Aurora"}, {"n3", "Black hole"}, {"n4", "Planets"}})
            take(m[0], 1920, 1080, 7).night().at(0.5, -59, -6, 0).pitch(-12).on("LivingSky").set("LivingSky.Speed=2", "LivingSky.Mode=" + m[1])
                    .cam((s, p) -> { Vec3d eye = new Vec3d(0.5 - 1.2 * Math.sin(s / 6.5 * TAU), -58.3, -11); return new Cam(eye, eye.add(dir(-6 + 9 * Math.sin(s / 6.5 * TAU), -17)), 74, 0); });
        // the eight skies of the day, one after another in one film
        Object[][] days = {{"Summer clouds", 1500, -20}, {"Feather clouds", 3000, -20}, {"Little lambs", 1500, -20}, {"Rainbow", 1500, 160}, {"Sun halo", 2400, -105}, {"Pearl clouds", 3000, 60}, {"Planets by day", 1500, -20}, {"Silk ribbons", 3000, -20}};
        for (int i = 0; i < days.length; i++) {
            int yaw = (int) days[i][2];
            take("d" + (i + 1), 1920, 1080, 3).time((int) days[i][1]).clear().at(0.5, -59, 0.5, yaw).pitch(-10).on("LivingSky").set("LivingSky.Speed=3", "LivingSky.Day sky=" + days[i][0])
                    .tick((mc, n) -> { if (n == -49) skyTime(yaw == 60 ? 90 : 0); })
                    .cam((s, p) -> { double y = yaw - 5 + 10 * s / 3; Vec3d eye = p.add(0, 0.55, 0).subtract(dir(y, 0).multiply(5.2)).add(dir(y + 90, 0).multiply(1.1)); return new Cam(eye, eye.add(dir(y, -20)), 76, 0); });
        }
        // a whole day and night in one shot; after 17 s it is where it began, the rest is for the fade of the loop
        take("doba", 1920, 1080, 17.6).time((long) hour(0)).clear().at(0.5, -59, -2, 0).pitch(-6).on("LivingSky").set("LivingSky.Speed=2", "LivingSky.Mode=Galaxy", "LivingSky.Day sky=Summer clouds")
                .tick((mc, n) -> {
                    if (n == -49) skyTime(-12);
                    long t = Math.round(hour(Math.max(0, n) / 20.0));
                    mc.getServer().execute(() -> mc.getServer().getOverworld().setTimeOfDay(t));
                    mc.world.setTime(mc.world.getTime(), t, false);
                })
                .cam((s, p) -> { double y = look(s); Vec3d eye = p.add(0, 0.55, 0).subtract(dir(y, 0).multiply(5.2)).add(dir(y + 90, 0).multiply(1.1)); return new Cam(eye, eye.add(dir(y, -17)), 76, 0); });
    }

    /** The clouds and the turn of the sky depend on how long the effect has been on, so every take starts at the same moment. */
    private static void skyTime(double t) {
        try { var f = pl.krs.visuals.effect.LivingSky.class.getDeclaredField("time"); f.setAccessible(true); f.setDouble(ModuleManager.getByName("LivingSky"), t); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    /** The time of day in "doba": slow while the sky changes, quick at noon and at midnight. */
    private static double hour(double s) { return s > 17 ? hour(s - 17) + 24000 : along(s, new double[]{0, 2.5, 8, 11, 14.5, 17}, new double[]{7000, 11200, 14200, 22300, 23900, 31000}); }
    /** Where the camera of "doba" looks: after the sun when it sets, back for the night, to the east for the morning. */
    private static double look(double s) { return along(s % 17, new double[]{0, 4.5, 9, 12.8, 17}, new double[]{-6, 48, -6, -52, -6}); }
    private static double along(double s, double[] at, double[] v) {
        int i = 0;
        while (i < at.length - 2 && s > at[i + 1]) i++;
        double h = at[i + 1] - at[i], k = Math.max(0, Math.min(1, (s - at[i]) / h)), a = slope(i, at, v) * h, b = slope(i + 1, at, v) * h, q = k * k, c = q * k;
        return (2 * c - 3 * q + 1) * v[i] + (c - 2 * q + k) * a + (3 * q - 2 * c) * v[i + 1] + (c - q) * b;
    }
    private static double slope(int i, double[] at, double[] v) {
        int n = at.length - 1;
        double before = i > 0 ? (v[i] - v[i - 1]) / (at[i] - at[i - 1]) : (v[n] - v[n - 1]) / (at[n] - at[n - 1]), after = i < n ? (v[i + 1] - v[i]) / (at[i + 1] - at[i]) : (v[1] - v[0]) / (at[1] - at[0]);
        return before * after <= 0 ? 0 : 2 * before * after / (before + after);
    }

    private static void world() {
        take("mgla", 1920, 1080, 7).time(12700).clear().at(0.5, -59, -8, 0).pitch(0).on("Fog").set("Fog.Ground mist=1", "Fog.Distance=80")
                .tick((mc, n) -> mc.options.forwardKey.setPressed(n > -10))
                .cam((s, p) -> orbit(p.add(0, 1.2, 0), 20 - 5 * s, 5, 5.5, 60));
        List<String> meadow = new java.util.ArrayList<>();
        String[] plants = {"short_grass", "short_grass", "short_grass", "fern", "poppy", "dandelion", "oxeye_daisy", "cornflower", "azure_bluet", "red_tulip", "tall_grass", "peony"};
        var dice = new java.util.Random(7);
        for (int z = -11; z < 9; z++) for (int x = -9; x < 10; x++) {
            if (Math.abs(x) < 1 || dice.nextInt(100) > 38) continue;
            String p = plants[dice.nextInt(plants.length)];
            meadow.add("setblock " + x + " -59 " + z + " " + p);
            if (p.equals("tall_grass") || p.equals("peony")) meadow.add("setblock " + x + " -58 " + z + " " + p + "[half=upper]");
        }
        for (String air : List.of("slonce", "deszcz", "burza", "snieg")) {
            boolean storm = air.equals("burza"), wet = storm || air.equals("deszcz"), cold = air.equals("snieg");
            Take t = take("trawa-" + air, 1920, 1080, 5).time(air.equals("slonce") ? 1800 : 6000).clear().at(0.5, -59, -8, 0).pitch(0).warm(80).on("LivingGrass").set("Rain.When=Always", "Snow.When=Always")
                    .tick((mc, n) -> {
                        Rain.demo = wet && n < 98;
                        pl.krs.visuals.effect.Snow.demo = cold && n < 98;
                        pl.krs.visuals.module.ModuleManager.get(pl.krs.visuals.effect.LivingGrass.class).now(wet ? 1 : 0, storm ? 1 : 0, cold ? 1 : 0);
                        mc.options.forwardKey.setPressed(n > -10);
                    })
                    .cam((s, p) -> orbit(p.add(0, 0.75, 0), 24 - 5 * s, 6, 4.2, 58)).cmd(meadow.toArray(String[]::new)).end("fill -9 -59 -11 9 -58 8 air");
            if (wet) t.on("Rain");
            if (cold) t.on("Snow");
        }
        take("deszcz", 1920, 1080, 7).night().at(72.5, -59, -40, 0).pitch(2).warm(80).on("Rain", "LivingSky").set("Rain.When=Always", "Rain.Puddles=0.9", "LivingSky.Mode=Galaxy", "LivingSky.Speed=2")
                .tick((mc, n) -> { Rain.demo = n < 138; mc.options.forwardKey.setPressed(n > -30); })
                .cam((s, p) -> new Cam(p.add(-1.6, 1.0, -4.6), p.add(-1.0, 1.35, 4), 62, 0));
        take("snieg", 1920, 1080, 8).time(12000).clear().at(72.5, -59, -40, 0).pitch(2).warm(80).on("Snow", "Footprints").set("Snow.When=Always")
                .tick((mc, n) -> { pl.krs.visuals.effect.Snow.demo = n < 158; mc.options.forwardKey.setPressed(n > -30); })
                .cam((s, p) -> orbit(p.add(0, 1.25, 0), 24 - 6 * s, 7, 5.6, 62));
        take("platki", 1920, 1080, 6).time(800).at(0.5, -59, -3, 0).pitch(0).on("GlowMotes").set("GlowMotes.Mode=Petals", "GlowMotes.Amount=300", "GlowMotes.Range=9")
                .cam((s, p) -> orbit(p.add(0, 1.3, 0), 150 + 60 * Math.sin(s / 5.5 * TAU / 2), 3, 4.6, 58));
        take("szary", 1920, 1080, 6).time(1200).at(-3.5, -59, -24, 0).pitch(0).on("GreyWorld").set("GreyWorld.Colour radius=6")
                .tick((mc, n) -> { mc.options.forwardKey.setPressed(n > -10); mc.player.setSprinting(n > -10); })
                .cam((s, p) -> orbit(p.add(0, 1.2, 0), -26 + 9 * s, 14, 7.0, 62));
        String[] blocks = {"bookshelf", "amethyst_block", "gold_block", "cherry_planks", "sea_lantern", "diamond_block"};
        int k = 0;
        for (String m : List.of("From pixels", "Assemble", "Vortex", "Unfold", "Jelly wave", "From light")) {
            take("xx-stawianie-" + id(m), 640, 472, 4.2).time(1200).at(0.5, -59, 100.5, 0).pitch(33).cmd("fill -6 -59 94 6 -56 108 air").end("fill -6 -59 94 6 -56 108 air").item(blocks[k++] + " 64").on("PlaceAnimation").set("PlaceAnimation.Duration=0.9", "PlaceAnimation.Mode=" + m)
                    .tick((mc, n) -> {
                        int i = Math.floorDiv(n, 15);
                        turn(mc, i * 24 - 48 + 12, 33);
                        if (n >= 0 && n % 15 == 6 && mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult h) mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, h);
                    })
                    .cam((s, p) -> orbit(new Vec3d(0.5, -58.6, 102.4), 152, 24, 4.6, 46));
        }
    }

    private static void soils() {
        for (String b : List.of("sand", "snow_block", "mud"))
            take("xx-slady-" + id(b), 960, 432, 4.5).time(1200).at(0.5, -59, 91, 0).pitch(4).warm(60).cmd("fill -11 -59 86 11 -57 114 air", "fill -11 -60 86 11 -60 114 " + b).end("fill -11 -60 86 11 -60 114 grass_block").on("Footprints")
                    .tick((mc, n) -> { mc.options.forwardKey.setPressed(n > -30); })
                    .cam((s, p) -> orbit(p.add(0, 0.35, -0.9), 32, 24, 4.4, 46));
    }

    // ---- music ----

    private static void film(int n, int length) {
        if (n == -49) NowPlaying.demo("Poranek z klocków", "Przykładowy zespół", 185);
        Rhythm.demo(n < length - 1 ? 0.46 : 0, n < 30 ? 0.5 : 0.95, n == 60);
    }

    private static void music() {
        take("edit", 1920, 1080, 9).night().at(0.5, -59, 0.5, 0).on("LiveEdit").set("LiveEdit.Stop when you play=false", "LiveEdit.Song card=false", "LiveEdit.Film bars=false").tick((mc, n) -> film(n, 180));
        take("t-edit2", 1920, 1080, 9).night().at(0.5, -59, 0.5, 0).on("LiveEdit", "Wings").set("Wings.Kind=Laser", "Wings.Mode=Mechanical", "LiveEdit.Stop when you play=false", "LiveEdit.Song card=false", "LiveEdit.Film bars=false", "LiveEdit.Dance style=Hard rap").tick((mc, n) -> film(n, 180));
        for (int i = 0; i < 2; i++) {
            int move = i == 0 ? 98 : 101; // two whole phrases of eight beats
            take("xx-pop-" + (i + 1), 960, 954, 7.22).night().at(0.5, -59, 0.5, 0).on("LiveEdit").set("LiveEdit.Stop when you play=false", "LiveEdit.Camera shake=0", "LiveEdit.Picture effects=0", "LiveEdit.Afterimages=false", "LiveEdit.Film bars=false", "LiveEdit.Song card=false")
                    .tick((mc, n) -> {
                        boolean end = n >= 144;
                        LiveEdit.demoStill = !end;
                        Dance.demoMove = end ? -1 : move;
                        Rhythm.demoClub(end ? 1 : 0);
                        Rhythm.demo(end ? 0 : 0.42, 0.6, false);
                    })
                    .cam((s, p) -> orbit(p.add(0, 0.95, 0), 180 + 22 * Math.sin(s / 6.72 * TAU), 5, 4.2, 40));
        }
        String words = "[00:03.00]Klocek po klocku rośnie ten świt\n[00:05.60]źdźbła trawy drżą, gdy ruszam przez noc\n[00:08.40]Hej, hej!\n[00:09.80]\n";
        take("tekst", 1920, 1080, 7).night().at(0.5, -59, -9, 0).pitch(0).first().warm(50).on("SongText", "LivingSky").set("LivingSky.Mode=Nebula", "SongText.Song title=false", "SongText.Letter style=Colour", "SongText.Size=1.5")
                .tick((mc, n) -> {
                    if (n == -50) { NowPlaying.demo("Poranek z klocków", "Film", 185); Lyrics.demo(NowPlaying.song(), words); }
                    mc.options.forwardKey.setPressed(n > 70 && n < 130);
                })
                .frame((mc, s) -> turn(mc, 12 * Math.sin(s / 6.5 * TAU), -1));
    }

    // ---- windows of the mod ----

    // the ways of the mouse over the panel, in parts of the screen
    private static final java.util.function.Consumer<Cursor> PANEL = c -> c.go(1.1, 0.8, 0.225, 0.285).click(1.25).go(2.4, 0.6, 0.085, 0.331).click(2.55).go(3.8, 0.8, 0.951, 0.063).click(3.95).go(5.0, 0.8, 0.85, 0.404).press(5.2).go(6.6, 1.2, 0.93, 0.404).release(6.7).go(8.2, 0.9, 0.339, 0.057).click(8.4).click(9.0).click(9.6), SETS = c -> c.go(1.1, 0.8, 0.43, 0.055).click(1.25).go(2.6, 0.7, 0.641, 0.396).click(2.8).go(6.2, 0.9, 0.339, 0.057).click(6.4), GAME = c -> c.go(1.1, 0.8, 0.592, 0.055).click(1.25).go(2.9, 0.9, 0.225, 0.285).click(3.05).go(4.3, 0.6, 0.225, 0.378).click(4.45);

    /** The panel opened on the wings, used by a mouse; closed again on the last tick, so the next take starts clean. */
    private static Take window(String id, double s, boolean polish, Cursor c) {
        return take(id, 1920, 1080, s).night().clear().at(0.5, -59, -6, 0).gui(5).hud()
                .tick((mc, n) -> {
                    if (n == -30) { pl.krs.visuals.util.Lang.choose(polish); SettingsScreen.openForTest(null, "Wings"); }
                    if (n == (int) (s * 20) - 1) { mc.setScreen(null); Cursor.stop(); pl.krs.visuals.util.Lang.choose(true); }
                }).frame(c::frame);
    }

    private static final List<net.minecraft.client.network.OtherClientPlayerEntity> OTHERS = new ArrayList<>();

    /** Other players with the mod: figures that exist only here, dressed as if the page had told us. */
    private static void others(MinecraftClient mc) {
        double[][] at = {{-4.4, 1.0, 160}, {-2.5, 1.5, 172}, {2.5, 1.5, 188}, {4.4, 1.0, 200}};
        int[] looks = {0, 2, 3, 4};
        for (int i = 0; i < at.length; i++) {
            var id = net.minecraft.util.Uuids.getOfflinePlayerUuid("Gracz" + looks[i]);
            var p = new net.minecraft.client.network.OtherClientPlayerEntity(mc.world, new com.mojang.authlib.GameProfile(id, "Gracz" + looks[i]));
            stand(mc, p, at[i][0], at[i][1], (float) at[i][2]);
            var look = Together.look(looks[i]);
            look.remove("ride");
            ((pl.krs.visuals.effect.SharedEffects) ModuleManager.getByName("SharedEffects")).demo(id, look);
        }
    }

    private static void stand(MinecraftClient mc, net.minecraft.client.network.OtherClientPlayerEntity p, double x, double z, float yaw) {
        p.refreshPositionAndAngles(mc.player.getX() + x, mc.player.getY(), mc.player.getZ() + z, yaw, 0);
        p.setBodyYaw(yaw); p.setHeadYaw(yaw);
        p.lastBodyYaw = p.bodyYaw; p.lastHeadYaw = p.headYaw;
        p.setOnGround(true);
        mc.world.addEntity(p);
        OTHERS.add(p);
    }

    private static void rider(MinecraftClient mc, String vehicle) {
        var id = net.minecraft.util.Uuids.getOfflinePlayerUuid(NICK + "2"); // not the number of the player who films
        stand(mc, new net.minecraft.client.network.OtherClientPlayerEntity(mc.world, new com.mojang.authlib.GameProfile(id, NICK)), 0, 4.6, 140);
        ((pl.krs.visuals.effect.SharedEffects) ModuleManager.getByName("SharedEffects")).demo(id, com.google.gson.JsonParser.parseString("{\"ride\":{\"Vehicle\":\"" + vehicle + "\"}}").getAsJsonObject());
    }

    private static void company() {
        take("gracze", 1920, 1080, 8).time(12100).clear().at(0.5, -59, 0.5, 180).pitch(2).warm(80).on("SharedEffects", "LivingSky", "Wings", "ConeHat").set("LivingSky.Mode=Aurora", "Wings.Kind=Model", "Wings.Model wings=Sakura", "ConeHat.Hat=Royal crown")
                .tick((mc, n) -> { if (n == -70) others(mc); if (n == 159) { for (var p : OTHERS) p.discard(); OTHERS.clear(); } })
                .cam((s, p) -> orbit(p.add(0, 1.4, 0.8), 14 * Math.sin(s / 8 * TAU), 5, 7.6, 52));
        for (String v : List.of("Drift coupe", "Motorcycle"))
            take("zeskok-" + id(v), 1920, 1080, 4.5).time(1200).clear().at(0.5, -59, -4, 0).pitch(5).hand().warm(70).item("diamond_sword").on("SharedEffects")
                    .tick((mc, n) -> { if (n == -60) rider(mc, v); if (n == 30) mc.player.swingHand(Hand.MAIN_HAND); if (n == 89) { for (var p : OTHERS) p.discard(); OTHERS.clear(); } });
    }

    private static void panels() {
        take("t-pusty", 1920, 1080, 0.2).gui(5).warm(20); // the window takes its size and scale
        for (boolean polish : new boolean[]{true, false}) {
            String end = polish ? "" : "-en";
            // marks, a row, a slider and the settings of the halo, then everything is undone and the loop starts again
            Cursor a = new Cursor();
            PANEL.accept(a);
            window("panel" + end, 11, polish, a).on("LivingSky", "Wings").set("LivingSky.Mode=Galaxy", "Wings.Kind=Model", "Wings.Model wings=Sakura");
            Cursor b = new Cursor();
            SETS.accept(b);
            window("zestawy" + end, 8.5, polish, b).on("LivingSky", "Halo").set("LivingSky.Mode=Nebula", "Wings.Kind=Model", "Wings.Model wings=Galaxy");
            Cursor c = new Cursor();
            GAME.accept(c);
            window("moja-gra" + end, 9, polish, c).on("Wings").set("Wings.Kind=Model", "Wings.Model wings=Magma").time(1200);
        }
        take("celowniki", 1920, 1080, 7).time(12300).clear().at(0.5, -59, -6, 0).gui(5).on("Crosshair")
                .tick((mc, n) -> {
                    if (n == -20) { CrosshairScreen.show(0); mc.setScreen(new CrosshairScreen(null)); }
                    int[] pick = {1, 5, 9, 14, 17};
                    if (n >= 8 && n < 78 && (n - 8) % 14 == 0) pl.krs.visuals.effect.Crosshair.get().apply(pl.krs.visuals.effect.CrosshairStyle.READY.get(pick[(n - 8) / 14]).style());
                    if (n == 84) { CrosshairScreen.show(2); pl.krs.visuals.effect.Crosshair.get().apply(pl.krs.visuals.effect.CrosshairStyle.READY.get(20).style()); }
                    if (n == 139) { CrosshairScreen.show(0); mc.setScreen(null); }
                });
        take("mp3", 1920, 1080, 7).night().at(0.5, -59, -6, 0).pitch(-14).gui(5).on("LivingSky").set("LivingSky.Mode=Nebula", "LivingSky.Speed=2")
                .tick((mc, n) -> {
                    if (n == -45) {
                        List<Player.Track> list = new ArrayList<>();
                        String[] names = {"Poranek z klocków|Przykładowy zespół", "Szary poranek|Przykładowy zespół", "Deszcz na dachu|Kwadraty", "Pixelowa noc|Kwadraty", "Droga do kopalni|Redstone Trio", "Ostatnia pochodnia|Redstone Trio", "Śnieg w tundrze|Biomy", "Pod lodem|Biomy", "Rym z klocków|MC Kilof", "Zachód nad wioską|MC Kilof"};
                        for (int i = 0; i < names.length; i++) { String[] q = names[i].split("\\|"); list.add(new Player.Track(java.nio.file.Path.of(i + ".mp3"), q[0], q[1], 140 + i * 17 % 90)); }
                        Player.demo(list, 3);
                        NowPlaying.demo("Pixelowa noc", "Kwadraty", 191);
                    }
                    if (n == -40) mc.setScreen(new PlayerScreen(null));
                    if (n == 139) mc.setScreen(null);
                });
    }

    private static void menuSky(String s) { set("GameMenu.Menu sky=" + s); }
    private static void press(MinecraftClient mc, int key) { mc.currentScreen.keyPressed(new net.minecraft.client.input.KeyInput(key, 0, 0)); }

    // an example of a later version, only to show the window
    private static final String NEWS_PL = "### Dodane\n- **Przykład:** tu gracz czyta, co doszło w nowej wersji.\n\n### Poprawione\n- Tu widzi, co zostało naprawione.", NEWS_EN = "### Added\n- **Example:** here you read what is new in the version.\n\n### Fixed\n- And here what has been repaired.";
    private static final java.util.function.Consumer<Cursor> UPDATE = c -> c.go(1.6, 0.9, 0.88, 0.09).click(1.8);

    /** Outside a world; fakeservers.py answers for the invented servers. */
    private static void menus() {
        int down = org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN, up = org.lwjgl.glfw.GLFW.GLFW_KEY_UP;
        take("t-pusty", 1920, 1080, 0.2).menu().gui(5).warm(20);
        take("menu", 1920, 1080, 8).menu().gui(5).warm(40)
                .tick((mc, n) -> {
                    if (n == -40) { pl.krs.visuals.effect.CustomSkin.get().choose(SKIN); menuSky("Black hole"); mc.setScreen(new net.minecraft.client.gui.screen.TitleScreen()); }
                    if (n == 50 || n == 72 || n == 94) press(mc, down);
                    if (n == 120 || n == 138) press(mc, up);
                });
        take("t-menu2", 1920, 1080, 5).menu().gui(5).warm(40)
                .tick((mc, n) -> { if (n == -40) { pl.krs.visuals.effect.CustomSkin.get().choose(SKIN); menuSky("Planets"); mc.setScreen(new net.minecraft.client.gui.screen.TitleScreen()); } });
        take("serwery", 1920, 1080, 7.5).menu().gui(5).warm(60)
                .tick((mc, n) -> {
                    if (n == -60) { menuSky("Galaxy"); mc.setScreen(new net.minecraft.client.gui.screen.TitleScreen()); }
                    if (n == -36) mc.setScreen(new net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen(new net.minecraft.client.gui.screen.TitleScreen()));
                    if (n == 60 || n == 84 || n == 104) press(mc, down);
                    if (n == 126) press(mc, up);
                });
        for (boolean polish : new boolean[]{true, false}) {
            Cursor u = new Cursor();
            UPDATE.accept(u);
            take("aktualizacja" + (polish ? "" : "-en"), 1920, 1080, 8).menu().gui(5).warm(60)
                    .tick((mc, n) -> {
                        if (n == -60) {
                            pl.krs.visuals.util.Lang.choose(polish);
                            pl.krs.visuals.effect.CustomSkin.get().choose(SKIN); menuSky("Aurora");
                            pl.krs.visuals.update.Updater.pretend(pl.krs.visuals.update.Updater.State.READY, "1.1.0", polish ? NEWS_PL : NEWS_EN, 1);
                            mc.setScreen(new net.minecraft.client.gui.screen.TitleScreen());
                        }
                        if (n == 159) { Cursor.stop(); pl.krs.visuals.util.Lang.choose(true); pl.krs.visuals.update.Updater.pretend(pl.krs.visuals.update.Updater.State.NONE, "", "", 0); }
                    }).frame(u::frame);
        }
        take("laczenie", 1920, 1080, 6).menu().gui(5).warm(60)
                .tick((mc, n) -> {
                    if (n == -60) { menuSky("Galaxy"); mc.setScreen(new net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen(new net.minecraft.client.gui.screen.TitleScreen())); }
                    if (n == -20) press(mc, down);
                    if (n == 12) press(mc, org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER);
                });
    }

    /** A stream of the new menus with real servers; -Dkrs.film.menu=2. Nobody is joined: the last picture is made with an address on this computer that never answers. */
    private static void tour() {
        String[] worn = {"Wings.Kind=Model", "Wings.Model wings=Sakura", "Companion.Pet=Dragon", "Trails.Mode=Blossom", "Trails.Length=26"};
        Runnable dress = () -> { for (String m : List.of("Wings", "Companion", "Trails", "Halo")) on(m, true); for (String w : worn) set(w); pl.krs.visuals.effect.CustomSkin.get().choose(SKIN); MinecraftClient.getInstance().options.skipMultiplayerWarning = true; };
        var title = (java.util.function.Supplier<net.minecraft.client.gui.screen.Screen>) net.minecraft.client.gui.screen.TitleScreen::new;
        Cursor a = new Cursor();
        a.go(4.2, 0.9, 0.20, 0.36).go(5.0, 0.5, 0.12, 0.52).go(5.6, 0.45, 0.13, 0.60).go(6.2, 0.45, 0.13, 0.68).go(6.8, 0.45, 0.14, 0.76).go(7.9, 0.8, 0.70, 0.56).click(8.1).go(8.9, 0.3, 0.74, 0.6).press(9.0).go(10.6, 1.5, 0.92, 0.55).go(12.2, 1.5, 0.66, 0.62).release(12.3);
        take("t-pusty", 1920, 1080, 0.2).menu().gui(5).warm(20); // the window takes its size and scale
        take("n-start", 1920, 1080, 16).menu().gui(5).warm(1).tick((mc, n) -> { if (n == -1) { dress.run(); menuSky("Aurora"); try { var f = pl.krs.visuals.render.MenuScene.class.getDeclaredField("shown"); f.setAccessible(true); f.setDouble(null, 0); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); } mc.setScreen(title.get()); } }).frame(a::frame);

        Cursor b = new Cursor();
        b.go(0.9, 0.7, 0.12, 0.60).click(1.05).go(2.4, 0.8, 0.30, 0.37).go(3.2, 0.5, 0.34, 0.50).click(3.3).go(4.3, 0.6, 0.30, 0.765).click(4.4)
                .go(5.6, 0.8, 0.672, 0.097).click(5.75).go(7.4, 0.5, 0.727, 0.097).click(7.5).go(9.1, 0.6, 0.59, 0.097).click(9.2)
                .go(10.4, 0.7, 0.36, 0.765).press(10.6).go(11.8, 1.1, 0.36, 0.36).release(12.0).go(12.8, 0.6, 0.30, 0.6).wheel(13.0, -2).wheel(13.12, -2).wheel(13.24, -2).go(14.9, 0.5, 0.33, 0.52).click(15.0);
        take("n-serwery", 1920, 1080, 17).menu().gui(5).warm(110).tick((mc, n) -> { if (n == -110) { dress.run(); menuSky("Galaxy"); mc.setScreen(title.get()); } }).frame(b::frame);

        Cursor c = new Cursor();
        c.go(1.2, 0.8, 0.80, 0.88).at(1.5, () -> join(MinecraftClient.getInstance()));
        take("n-laczenie", 1920, 1080, 6.5).menu().gui(5).warm(160).tick((mc, n) -> { if (n == -160) { dress.run(); menuSky("Galaxy"); mc.setScreen(new net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen(title.get())); } }).frame(c::frame);

        Cursor e = new Cursor();
        e.go(0.9, 0.7, 0.13, 0.68).click(1.05).go(2.2, 0.7, 0.08, 0.203).click(2.35).go(3.4, 0.7, 0.60, 0.45).wheel(3.6, -2).wheel(3.75, -2).wheel(3.9, -2).wheel(5.0, 4).wheel(5.1, 3).go(6.1, 0.7, 0.08, 0.26).click(6.25).go(7.2, 0.6, 0.45, 0.42).go(8.2, 0.7, 0.75, 0.5).go(9.0, 0.6, 0.08, 0.434).click(9.15).go(10.3, 0.8, 0.06, 0.948).click(10.5).click(11.7);
        take("n-opcje", 1920, 1080, 14).menu().gui(5).warm(110).tick((mc, n) -> { if (n == -110) { dress.run(); menuSky("Nebula"); mc.setScreen(title.get()); } }).frame(e::frame);

        Cursor d = new Cursor();
        d.go(0.9, 0.7, 0.13, 0.52).click(1.05).go(2.3, 0.8, 0.30, 0.36).go(3.0, 0.5, 0.33, 0.47).click(3.1).go(4.2, 0.6, 0.31, 0.25).click(4.3).go(5.4, 0.7, 0.80, 0.88).click(5.7);
        take("n-swiaty", 1920, 1080, 10).menu().gui(5).warm(110).tick((mc, n) -> { if (n == -110) { dress.run(); menuSky("Aurora"); mc.setScreen(title.get()); } }).frame(d::frame);
    }

    /** The picture, name and light of the chosen server, but the address of this computer. */
    private static void join(MinecraftClient mc) {
        try {
            var menu = mc.currentScreen;
            Class<?> cards = menu.getClass().getSuperclass();
            var chosen = cards.getDeclaredField("chosen"); chosen.setAccessible(true);
            var picture = menu.getClass().getDeclaredField("picture"); picture.setAccessible(true);
            var color = menu.getClass().getDeclaredMethod("color", net.minecraft.client.network.ServerInfo.class); color.setAccessible(true);
            var from = pl.krs.visuals.gui.JoinShow.class.getDeclaredMethod("from", float.class, float.class, float.class, int.class); from.setAccessible(true);
            var s = (net.minecraft.client.network.ServerInfo) chosen.get(menu);
            float[] p = (float[]) picture.get(menu);
            from.invoke(null, p[0], p[1], p[2], color.invoke(menu, s));
            net.minecraft.client.gui.screen.multiplayer.ConnectScreen.connect(menu, mc, net.minecraft.client.network.ServerAddress.parse("127.0.0.1:25701"), s, false, null);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
}
