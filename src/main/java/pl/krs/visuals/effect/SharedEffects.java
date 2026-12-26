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
 * Wings, hats and fatalities of other players who have this mod, as they set them. Every such player gets own copies of the effects here,
 * so what is drawn is exactly what they see on themselves. The settings travel through our page ({@link Relay}), never through the game server.
 * A fatality needs no message at all: this game sees the death and who dealt it, and only has to know which scene the killer chose.
 */
public class SharedEffects extends Module {
    private final BoolSetting mine = add(new BoolSetting("Show mine to others", true));
    private final BoolSetting wings = add(new BoolSetting("Wings of others", true));
    private final BoolSetting hats = add(new BoolSetting("Hats of others", true));
    private final BoolSetting kills = add(new BoolSetting("Fatalities of others", true));
    private final NumberSetting range = add(new NumberSetting("Seen from", 48, 16, 96, 8));

    /** What stays on this computer: these are about the one who watches. */
    private static final Set<String> PRIVATE = Set.of("Others", "Volume", "Whose kills", "Mobs too");

    /** The effects of one player; null where they have none. */
    static final class Outfit {
        Wings wings;
        ConeHat hat;
        Fatality fatality;

        final Recorded drawing = new Recorded();
        long at = Long.MIN_VALUE / 2;
        int what;
        Vec3d feet;
        double yaw;
    }

    private static final Vector3f ANYWHERE = new Vector3f();
    private final List<Outfit> shown = new ArrayList<>();
    private final Set<RenderLayer> layers = new java.util.LinkedHashSet<>();

    private record Scene(Fatality of, long until) {}

    private final Map<UUID, Outfit> outfits = new HashMap<>();
    /** Scenes that have started are played to the end, also when the killer has left. */
    private final List<Scene> scenes = new ArrayList<>();
    private Object world;

    public SharedEffects() {
        super("SharedEffects", "Players with KRS Visuals see each other's wings, hats and fatalities. Your settings go to api.krusejd.pl, never to the game server.", Category.PLAYER);
    }

    @Override
    protected void onDisable() {
        Relay.stop();
        outfits.clear();
        scenes.clear();
    }

    @Override
    public void onTick() {
        if (world != mc.world) { world = mc.world; scenes.clear(); }
        Relay.tick(mine.isOn() ? look() : null, this::wear);
        if (Relay.state() == Relay.State.ALONE && !testing) outfits.clear();
    }

    @Override
    public String getDisplayInfo() {
        return switch (Relay.state()) {
            case ALONE -> Lang.t("poza serwerem", "not on a server");
            case WAITING -> Lang.t("łączenie", "connecting");
            case FAILING -> Lang.t("brak połączenia", "no connection");
            case ON -> String.valueOf(outfits.size());
        };
    }

    // ------------------------------------------------------------------ settings on their way

    /** What this player wears, for the others. */
    public static JsonObject look() {
        JsonObject o = new JsonObject();
        Wings w = ModuleManager.get(Wings.class);
        if (w != null && w.isEnabled() && w.isKnownToAll()) o.add("wings", pack(w));
        ConeHat h = ModuleManager.get(ConeHat.class);
        if (h != null && h.isEnabled()) o.add("hat", pack(h));
        Fatality f = ModuleManager.get(Fatality.class);
        if (f != null && f.isEnabled()) o.add("fatality", pack(f));
        return o;
    }

    /** The colours of the theme are written down as the effect's own, because the other player has another theme. */
    static JsonObject pack(Module m) {
        JsonObject o = new JsonObject();
        boolean theme = false;
        for (Setting<?> s : m.getSettings()) if (s.getName().equals("Use theme")) theme = ((BoolSetting) s).isOn();
        for (Setting<?> s : m.getSettings()) {
            if (PRIVATE.contains(s.getName()) || s.getName().equals("Use theme") || !s.isShown()) continue;
            o.add(s.getName(), theme && s.getName().equals("Colour") ? Theme.asColour() : s.toJson());
        }
        return o;
    }

    /** Fills a copy with what came from outside: unknown names are passed over, every value stays within the limits of its setting. */
    static <M extends Module> M unpack(M copy, JsonObject from) {
        for (Setting<?> s : copy.getSettings()) {
            if (s.getName().equals("Use theme")) { ((BoolSetting) s).set(false); continue; }
            JsonElement e = from.get(s.getName());
            if (e == null || PRIVATE.contains(s.getName())) continue;
            if (s instanceof NumberSetting && !(e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() && Double.isFinite(e.getAsDouble()))) continue;
            s.fromJson(e);
        }
        return copy;
    }

    private static <M extends Module> M part(JsonObject look, String name, java.util.function.Supplier<M> make) {
        return look.has(name) && look.get(name).isJsonObject() ? unpack(make.get(), look.getAsJsonObject(name)) : null;
    }

    void wear(UUID who, JsonObject look) {
        if (look == null) { outfits.remove(who); return; }
        try {
            Outfit o = new Outfit();
            o.wings = part(look, "wings", Wings::new);
            o.hat = part(look, "hat", ConeHat::new);
            o.fatality = part(look, "fatality", Fatality::new);
            outfits.put(who, o);
        } catch (RuntimeException e) {
            outfits.remove(who); // somebody sends nonsense
            KrsVisuals.LOGGER.warn("KRS shared effects: a look that cannot be read ({})", e.toString());
        }
    }

    // ------------------------------------------------------------------ drawing

    private static SharedEffects on() { return ModuleManager.get(SharedEffects.class) instanceof SharedEffects m && m.isEnabled() ? m : null; }

    /** The effects a player chose themselves; then nothing of ours is put on them. */
    static Outfit of(Entity e) {
        SharedEffects m = on();
        return m == null || e == mc.player || m.outfits.isEmpty() ? null : m.outfits.get(e.getUuid());
    }

    /** True when kills of other people have to be watched. */
    static boolean watches() { SharedEffects m = on(); return m != null && m.kills.isOn() && !m.outfits.isEmpty(); }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        if (!outfits.isEmpty()) {
            Vector3f look = new Vector3f(mc.gameRenderer.getCamera().getHorizontalPlane());
            double wide = (double) mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getFramebufferHeight());
            // the corner of the screen, with room for sprinting, which widens the view
            double corner = Math.tan(Math.toRadians(Math.min(160, mc.options.getFov().getValue() * 1.3) / 2)) * Math.sqrt(1 + wide * wide), most = range.get() * range.get();
            float spin = ConeHat.spin();
            long now = System.nanoTime();
            shown.clear();
            for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
                Outfit o = p == mc.player ? null : outfits.get(p.getUuid());
                if (o == null || o.wings == null && o.hat == null || p.isInvisible() || !inView(p, c, look, corner, most)) continue;
                o.feet = Render3D.lerpPos(p, c.tickDelta);
                o.yaw = Math.toRadians(MathHelper.lerpAngleDegrees(c.tickDelta, p.lastBodyYaw, p.bodyYaw));
                // near ones are worked out for every picture; further away the drawing only moves with the player for a few hundredths of a second
                double d = o.feet.distanceTo(c.camera), rest = d < 6 ? 0 : d < 14 ? 1 / 90.0 : d < 28 ? 1 / 45.0 : 1 / 30.0;
                int what = (wings.isOn() ? 1 : 0) + (hats.isOn() ? 2 : 0);
                if (now - o.at >= rest * 1e9 || what != o.what) {
                    o.at = now;
                    o.what = what;
                    try {
                        Render3D.Ctx pen = c.into(o.drawing.begin(c.camera, o.feet, o.yaw));
                        Vtx.look(ANYWHERE); // it may be shown after the eye has turned
                        if (o.wings != null && wings.isOn()) o.wings.render(pen, p);
                        if (o.hat != null && hats.isOn()) o.hat.render(pen, p, spin);
                    } catch (RuntimeException e) {
                        KrsVisuals.LOGGER.error("KRS shared effects of a player cannot be drawn", e);
                        o.wings = null;
                        o.hat = null;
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
