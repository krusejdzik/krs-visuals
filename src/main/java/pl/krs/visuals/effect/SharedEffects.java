package pl.krs.visuals.effect;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Recorded;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.Vtx;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.setting.Setting;
import pl.krs.visuals.share.Relay;
import pl.krs.visuals.util.Lang;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What other players with this mod have put on: from wings and hats to vehicles and emotes, as they set it. Every such player gets own copies of the effects here
 * ({@link Module#wornBy}), so what is drawn is what they see on themselves. The settings travel through our page ({@link Relay}), never through the game server.
 * Nobody is moved from where the game shows them: a vehicle comes without its garage and stays where the player is.
 * The trail behind a running player is not shown: the author found it too bright on others.
 * A fatality needs no message at all: this game sees the death and who dealt it, and only has to know which scene the killer chose.
 */
public class SharedEffects extends Module {
    private final BoolSetting mine = add(new BoolSetting("Show mine to others", true));
    private final BoolSetting wings = add(new BoolSetting("Wings of others", true));
    private final BoolSetting hats = add(new BoolSetting("Hats of others", true));
    private final BoolSetting glow = add(new BoolSetting("Auras and halos of others", true));
    private final BoolSetting capes = add(new BoolSetting("Capes of others", true));
    private final BoolSetting pets = add(new BoolSetting("Companions of others", true));
    private final BoolSetting blades = add(new BoolSetting("Sword trails of others", true));
    private final BoolSetting rides = add(new BoolSetting("Vehicles of others", true));
    private final BoolSetting emotes = add(new BoolSetting("Emotes of others", true));
    private final BoolSetting kills = add(new BoolSetting("Fatalities of others", true));
    private final NumberSetting range = add(new NumberSetting("Seen from", 48, 16, 96, 8));

    /** What stays on this computer: these are about the one who watches. */
    private static final Set<String> PRIVATE = Set.of("Others", "Volume", "Whose kills", "Mobs too", "First person", "In view", "Engine volume", "Garage");

    /** The effects of one player; null where they have none. */
    static final class Outfit {
        Wings wings;
        ConeHat hat;
        Halo halo;
        Aura aura;
        Cape cape;
        Companion pet;
        JumpCircles jumps;
        SwordTrail sword;
        Ride ride;
        Emotes emotes;
        Fatality fatality;
        /** What each part was made of, so that a change of one leaves the others as they are. */
        final Map<String, JsonObject> sent = new HashMap<>();
        Dance.Body body = new Dance.Body();
        AbstractClientPlayerEntity who;
        boolean chosen = true;

        Module[] parts() { return new Module[]{wings, hat, halo, aura, cape, pet, jumps, sword, ride, emotes}; }
        void worn(AbstractClientPlayerEntity by) { who = by; for (Module m : parts()) if (m != null) m.wornBy(by); }
        boolean moulded() { return wings != null || hat != null || halo != null || aura != null; }

        final Recorded drawing = new Recorded();
        long at = Long.MIN_VALUE / 2;
        int what;
        Vec3d feet;
        double yaw;
    }

    /** So many of the nearest are always drawn with everything. The rest too, as long as the game runs smoothly. Not a setting: nobody wants to think about it. */
    static final int ALWAYS = 8;
    private static final int EVERYBODY = 1000;
    private int crowd = EVERYBODY, wait;
    private static final Vector3f ANYWHERE = new Vector3f();
    private final List<Outfit> shown = new ArrayList<>();
    private final Set<RenderLayer> layers = new java.util.LinkedHashSet<>();

    private record Scene(Fatality of, long until) {}

    private final Map<UUID, Outfit> outfits = new HashMap<>();
    /** Those of them who are around now, by the number the game gives an entity. */
    private final Map<Integer, Outfit> near = new HashMap<>();
    /** Scenes that have started are played to the end, also when the killer has left. */
    private final List<Scene> scenes = new ArrayList<>();
    private Object world;

    public SharedEffects() {
        super("SharedEffects", "Players with KRS Visuals see what the others have put on: wings, hats, capes, companions, vehicles, emotes and more. Your settings go to api.krusejd.pl, never to the game server.", Category.PLAYER);
        setEnabled(true); // the author wants friends to see each other at once; SECURITY.md says what is sent
    }

    @Override public void leaveWorld() {
        super.leaveWorld();
        for (Outfit outfit : outfits.values()) {
            for (Module part : outfit.parts()) if (part != null) part.leaveWorld();
            outfit.who = null;
        }
        world = null;
        scenes.clear();
        near.clear();
        shown.clear();
        layers.clear();
    }

    public static void disconnected() {
        SharedEffects m = ModuleManager.get(SharedEffects.class);
        if (m != null) m.clearSession();
    }

    @Override protected void onDisable() { clearSession(); }

    private void clearSession() {
        Relay.stop();
        undress();
        scenes.clear();
        shown.clear();
        layers.clear();
        world = null;
    }

    @Override
    public void onTick() {
        if (world != mc.world) { world = mc.world; scenes.clear(); near.clear(); }
        Relay.tick(mine.isOn() ? SharedEffects::look : null, this::wear);
        if (!outfits.isEmpty() && Relay.state() == Relay.State.ALONE && !testing) undress();
        around();
    }

    private void undress() {
        for (Outfit o : outfits.values()) if (o.cape != null) o.cape.close();
        outfits.clear();
        near.clear();
    }

    /** Effects with a life of their own take a step for everybody close enough. */
    private void around() {
        if (outfits.isEmpty()) return;
        Map<Integer, Outfit> before = new HashMap<>(near);
        near.clear();
        double far = (range.get() + 6) * (range.get() + 6);
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            Outfit o = p == mc.player ? null : outfits.get(p.getUuid());
            if (o == null || p.squaredDistanceTo(mc.gameRenderer.getCamera().getCameraPos()) > far) continue;
            near.put(p.getId(), o);
            if (before.remove(p.getId()) != o) o.body = new Dance.Body();
            try {
                if (o.who != p) o.worn(p);
                if (o.cape != null) o.cape.step();
                if (o.jumps != null && blades.isOn()) o.jumps.onTick();
                if (o.ride != null && rides.isOn()) o.ride.onTick();
                if (o.emotes != null && emotes.isOn()) o.emotes.onTick();
                else o.body.emote(null, 0, false, false);
            } catch (RuntimeException e) { broken(o, e); }
        }
        choose();
        paintCapes();
    }

    /** How many may be drawn after this second: fewer when the game slows down, more when it runs well again. */
    static int crowd(int now, int around, int fps, int limit) {
        int smooth = Math.min(50, limit * 85 / 100);
        if (fps < smooth) return Math.max(ALWAYS, Math.min(now, around) - 2);
        return fps < smooth + 5 && smooth == 50 || now >= around ? now : now + 1;
    }

    /** In a crowd on a slow computer only the nearest are drawn with everything; one already chosen keeps the place until somebody is clearly nearer. */
    private void choose() {
        if (--wait <= 0) {
            int was = crowd;
            crowd = near.size() <= ALWAYS ? EVERYBODY : crowd(crowd, near.size(), mc.getCurrentFps(), mc.options.getMaxFps().getValue());
            wait = crowd > was ? 100 : 30; // back slowly, or they would come and go
        }
        if (near.size() <= crowd) { for (Outfit o : near.values()) o.chosen = true; return; }
        Map<Outfit, Double> away = new HashMap<>();
        for (Outfit o : near.values()) away.put(o, o.who.isInvisible() ? 1e9 : o.who.distanceTo(mc.player) - (o.chosen ? 2 : 0));
        List<Outfit> all = new ArrayList<>(away.keySet());
        all.sort(java.util.Comparator.comparing(away::get));
        for (int i = 0; i < all.size(); i++) all.get(i).chosen = i < crowd;
    }

    /** Painting a cape and handing it to the graphics card costs something, so at most two are renewed in one tick, the near ones more often. */
    private void paintCapes() {
        if (!capes.isOn()) return;
        for (int i = 0; i < 2; i++) {
            Outfit next = null;
            double worst = 0.05;
            for (Outfit o : near.values()) {
                if (o.cape == null || !o.chosen || o.who.isInvisible()) continue;
                double waits = (System.nanoTime() - o.cape.paintedAt) / 1e9 / Math.max(1, o.who.distanceTo(mc.player) / 6);
                if (waits > worst) { worst = waits; next = o; }
            }
            if (next == null) return;
            next.cape.paintLater();
        }
    }

    /** Whatever cannot be drawn is taken off, and the rest of the game goes on. */
    private static void broken(Outfit o, RuntimeException e) {
        KrsVisuals.LOGGER.error("KRS shared effects of a player cannot be drawn", e);
        if (o.cape != null) o.cape.close();
        o.wings = null; o.hat = null; o.halo = null; o.aura = null; o.cape = null; o.pet = null; o.jumps = null; o.sword = null; o.ride = null; o.emotes = null;
        o.body = new Dance.Body();
    }

    @Override
    public String getDisplayInfo() {
        return switch (Relay.state()) {
            case ALONE -> Lang.t("poza serwerem", "not on a server");
            case WAITING -> Lang.t("łączenie", "connecting");
            case FAILING -> Lang.t("brak połączenia", "no connection");
            case UNSIGNED -> Lang.t("konto niepotwierdzone", "account not confirmed");
            case ON -> String.valueOf(outfits.size());
        };
    }

    @Override
    public String getNote() {
        if (!isEnabled()) return Lang.t("Wyłączone. Włącz przełącznik na tym pasku, żeby widzieć efekty innych i żeby inni widzieli Twoje.", "Off. Turn on the switch on this bar to see what others wear and to let them see yours.");
        String seen = !mine.isOn() ? Lang.t(" Inni nie widzą Twoich efektów.", " Others do not see your effects.") : "";
        return switch (Relay.state()) {
            case ALONE -> Lang.t("Włączone. Zacznie działać na serwerze.", "On. It starts working on a server.");
            case WAITING -> Lang.t("Łączę…", "Connecting…");
            case FAILING -> Lang.t("Brak połączenia z api.krusejd.pl. Mod spróbuje ponownie sam.", "No connection to api.krusejd.pl. The mod will try again by itself.");
            case UNSIGNED -> Lang.t("Połączono, ale gra nie ma klucza Twojego konta, więc inni nie widzą Twoich efektów. Uruchom grę ponownie z launchera.", "Connected, but the game has no key of your account, so others do not see your effects. Start the game again from the launcher.");
            case ON -> Lang.t("Połączono. Gracze z KRS Visuals obok Ciebie: ", "Connected. Players with KRS Visuals near you: ") + outfits.size() + "." + seen;
        };
    }

    // ------------------------------------------------------------------ settings on their way

    /** What this player wears, for the others. */
    public static JsonObject look() {
        JsonObject o = new JsonObject();
        Wings w = ModuleManager.get(Wings.class);
        if (w != null && w.isKnownToAll()) put(o, "wings", w);
        put(o, "hat", ModuleManager.get(ConeHat.class));
        put(o, "halo", ModuleManager.get(Halo.class));
        put(o, "aura", ModuleManager.get(Aura.class));
        put(o, "cape", ModuleManager.get(Cape.class));
        put(o, "pet", ModuleManager.get(Companion.class));
        put(o, "jump", ModuleManager.get(JumpCircles.class));
        put(o, "sword", ModuleManager.get(SwordTrail.class));
        if (Ride.shared()) put(o, "ride", ModuleManager.get(Ride.class));
        put(o, "fatality", ModuleManager.get(Fatality.class));
        JsonObject emote = Emotes.shared();
        if (emote != null) o.add("emote", emote);
        return o;
    }
    private static void put(JsonObject o, String name, Module m) { if (m != null && m.isEnabled()) o.add(name, pack(m)); }

    /** Only what differs from the usual setting. The colours of the theme are written down as the effect's own, because the other player has another theme. */
    static JsonObject pack(Module m) {
        JsonObject o = new JsonObject();
        boolean theme = false;
        for (Setting<?> s : m.getSettings()) if (s.getName().equals("Use theme")) theme = ((BoolSetting) s).isOn();
        for (Setting<?> s : m.getSettings()) {
            if (PRIVATE.contains(s.getName()) || s.getName().equals("Use theme") || !s.isShown()) continue;
            if (theme && s.getName().equals("Colour")) o.add("Colour", Bridges.STYLE.asColour());
            else if (!s.isDefault()) o.add(s.getName(), s.toJson());
        }
        return o;
    }

    /** Fills a copy with what came from outside: unknown names are passed over, every value stays within the limits of its setting. */
    static <M extends Module> M unpack(M copy, JsonObject from) {
        for (Setting<?> s : copy.getSettings()) {
            if (s.getName().equals("Use theme")) { ((BoolSetting) s).set(false); continue; }
            JsonElement e = from.get(s.getName());
            if (PRIVATE.contains(s.getName())) continue;
            s.reset();
            if (e == null) continue;
            if (s instanceof NumberSetting && !(e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() && Double.isFinite(e.getAsDouble()))) continue;
            s.fromJson(e);
        }
        return copy;
    }

    /** The effect as it is told now: the one already worn when there is one, so a vehicle or a companion does not start anew. */
    private static <M extends Module> M part(Outfit o, M worn, JsonObject look, String name, java.util.function.Supplier<M> make) {
        if (!look.has(name) || !look.get(name).isJsonObject()) return null;
        JsonObject told = look.getAsJsonObject(name);
        if (worn != null && told.equals(o.sent.get(name))) return worn;
        o.sent.put(name, told);
        return unpack(worn == null ? make.get() : worn, told);
    }

    void wear(UUID who, JsonObject look) {
        if (look == null) { off(who); return; }
        try {
            Outfit o = outfits.computeIfAbsent(who, k -> new Outfit());
            o.wings = part(o, o.wings, look, "wings", Wings::new);
            o.hat = part(o, o.hat, look, "hat", ConeHat::new);
            o.halo = part(o, o.halo, look, "halo", Halo::new);
            o.aura = part(o, o.aura, look, "aura", Aura::new);
            Cape cape = part(o, o.cape, look, "cape", Cape::ofOther);
            if (cape == null && o.cape != null) o.cape.close();
            o.cape = cape;
            o.pet = part(o, o.pet, look, "pet", Companion::new);
            o.jumps = part(o, o.jumps, look, "jump", JumpCircles::new);
            o.sword = part(o, o.sword, look, "sword", SwordTrail::new);
            o.ride = part(o, o.ride, look, "ride", Ride::new);
            // a scene that plays now keeps the settings it began with
            JsonElement f = look.get("fatality");
            o.fatality = part(o, f != null && f.equals(o.sent.get("fatality")) ? o.fatality : null, look, "fatality", Fatality::new);
            Emotes doing = part(o, o.emotes, look, "emote", Emotes::new);
            if (doing != null) o.emotes = doing;
            if (o.emotes != null) o.emotes.mimic(doing == null ? null : look.getAsJsonObject("emote"));
            if (o.who != null) o.worn(o.who);
            o.at = Long.MIN_VALUE / 2;
        } catch (RuntimeException e) {
            off(who); // somebody sends nonsense
            KrsVisuals.LOGGER.warn("KRS shared effects: a look that cannot be read ({})", e.toString());
        }
    }

    private void off(UUID who) {
        Outfit o = outfits.remove(who);
        if (o == null) return;
        near.values().remove(o);
        if (o.cape != null) o.cape.close();
    }

    // ------------------------------------------------------------------ drawing

    private static SharedEffects on() { return ModuleManager.get(SharedEffects.class) instanceof SharedEffects m && m.isEnabled() ? m : null; }

    /** The effects a player chose themselves; then nothing of ours is put on them. */
    static Outfit of(Entity e) {
        SharedEffects m = on();
        return m == null || e == mc.player || m.outfits.isEmpty() ? null : m.outfits.get(e.getUuid());
    }

    private static Outfit near(int id) { SharedEffects m = on(); return m == null || m.near.isEmpty() || ModuleManager.onStage() ? null : m.near.get(id); }
    /** Whether this figure around us has effects of its own, whatever they are. */
    static boolean dressed(int id) { return near(id) != null; }
    static Dance.Body body(int id) { Outfit o = near(id); return o == null ? null : o.body; }
    static Ride ride(int id) { Outfit o = near(id); return o == null || !on().rides.isOn() ? null : o.ride; }
    static Emotes emotes(int id) { Outfit o = near(id); return o == null || !on().emotes.isOn() ? null : o.emotes; }
    static SwordTrail sword(int id) { Outfit o = near(id); return o == null || !on().blades.isOn() ? null : o.sword; }
    static Cape cape(PlayerEntity p) { Outfit o = near(p.getId()); return o == null || !on().capes.isOn() ? null : o.cape; }

    /** True when kills of other people have to be watched. */
    static boolean watches() { SharedEffects m = on(); return m != null && m.kills.isOn() && !m.outfits.isEmpty(); }

    @Override public boolean hasWorldWork() { return !outfits.isEmpty() || !scenes.isEmpty(); }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        if (!outfits.isEmpty()) {
            Vector3f look = new Vector3f(mc.gameRenderer.getCamera().getHorizontalPlane());
            double wide = (double) mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getFramebufferHeight());
            // the corner of the screen, with room for sprinting, which widens the view
            double corner = Math.tan(Math.toRadians(Math.min(160, mc.options.getFov().getValue() * 1.3) / 2)) * Math.sqrt(1 + wide * wide), reach = range.get() * range.get();
            float spin = ConeHat.spin();
            long now = System.nanoTime();
            shown.clear();
            for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
                Outfit o = p == mc.player ? null : outfits.get(p.getUuid());
                if (o == null || p.isInvisible()) continue;
                boolean seen = inView(p, c, look, corner, reach);
                if (o.who == p && near.get(p.getId()) == o) try {
                    // these leave something behind, or fly on their own: worked out for every picture
                    if (blades.isOn()) {
                        if (o.jumps != null) o.jumps.onWorldRender(c);
                        if (o.sword != null) o.sword.onWorldRender(c);
                    }
                    if (o.ride != null && rides.isOn()) o.ride.render(c, seen);
                    if (o.emotes != null && emotes.isOn()) o.emotes.onWorldRender(c);
                    if (o.pet != null && pets.isOn() && seen && o.chosen) o.pet.onWorldRender(c);
                } catch (RuntimeException e) { broken(o, e); }
                if (!seen || !o.chosen || !o.moulded()) continue;
                o.feet = Render3D.lerpPos(p, c.tickDelta);
                o.yaw = Math.toRadians(MathHelper.lerpAngleDegrees(c.tickDelta, p.lastBodyYaw, p.bodyYaw));
                // near ones are worked out for every picture; further away the drawing only moves with the player for a few hundredths of a second
                double d = o.feet.distanceTo(c.camera), rest = d < 6 ? 0 : d < 14 ? 1 / 90.0 : d < 28 ? 1 / 45.0 : 1 / 30.0;
                int what = (wings.isOn() ? 1 : 0) + (hats.isOn() ? 2 : 0) + (glow.isOn() ? 4 : 0);
                if (now - o.at >= rest * 1e9 || what != o.what) {
                    o.at = now;
                    o.what = what;
                    try {
                        Render3D.Ctx pen = c.into(o.drawing.begin(c.camera, o.feet, o.yaw));
                        Vtx.look(ANYWHERE); // it may be shown after the eye has turned
                        if (o.wings != null && wings.isOn()) o.wings.render(pen, p);
                        if (o.hat != null && hats.isOn()) o.hat.render(pen, p, spin);
                        if (o.halo != null && glow.isOn()) o.halo.render(pen, p);
                        if (o.aura != null && glow.isOn()) o.aura.render(pen, p);
                    } catch (RuntimeException e) {
                        broken(o, e);
                        continue;
                    } finally { Vtx.look(look); }
                }
                shown.add(o);
            }
            // layer by layer, so that all players go in one draw
            layers.clear();
            for (Outfit o : shown) layers.addAll(o.drawing.layers());
            for (RenderLayer layer : layers) {
                VertexConsumer to = c.buffer(layer);
                for (Outfit o : shown) o.drawing.draw(layer, to, c.camera, o.feet, o.yaw);
            }
        }
        long time = System.nanoTime();
        scenes.removeIf(s -> time > s.until);
        for (Scene s : scenes) s.of.onWorldRender(c);
    }

    private static boolean inView(PlayerEntity p, Render3D.Ctx c, Vector3f look, double corner, double most) {
        Vec3d to = Render3D.lerpPos(p, c.tickDelta).add(0, 1.2, 0).subtract(c.camera);
        if (to.lengthSquared() > most) return false;
        double ahead = to.x * look.x + to.y * look.y + to.z * look.z, aside = Math.sqrt(Math.max(0, to.lengthSquared() - ahead * ahead));
        return aside - 3 < (ahead + 3) * corner; // wings reach about two blocks
    }

    /** True when the killer has a fatality of their own; it plays here with their settings, as loud as this player likes. */
    static boolean onDeath(LivingEntity victim, Entity killer) {
        SharedEffects m = on();
        Outfit o = killer == null || m == null || !m.kills.isOn() ? null : of(killer);
        if (o == null || o.fatality == null || !Figure.fits(victim) || victim.squaredDistanceTo(mc.player) > 64 * 64) return false;
        o.fatality.playFor(victim);
        m.scenes.removeIf(s -> s.of == o.fatality);
        m.scenes.add(new Scene(o.fatality, System.nanoTime() + 16_000_000_000L));
        if (m.scenes.size() > 4) m.scenes.remove(0);
        return true;
    }

    // ------------------------------------------------------------------ for the scenes of dev/

    private boolean testing;

    /** Puts a look on somebody without asking the page. */
    public void demo(UUID who, JsonObject look) { testing = true; wear(who, look); }
}
