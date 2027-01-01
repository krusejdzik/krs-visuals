package pl.krs.visuals.effect;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Notices deaths the game itself shows (health at zero) and hands them to the fatality or, for your own kills, to the defeat effect.
 * Somebody who merely leaves the view or logs out does not count. Only reads what is already on this computer.
 */
public final class Deaths {
    /** Effects of a kill are for players only for now; mobs wait for scenes of their own. This brings back the option too. */
    static final boolean MOBS = false;
    /** A hit still counts as yours for this long. */
    private static final long MEMORY = 6000;
    private static final Map<LivingEntity, Long> HITS = new HashMap<>();
    private static final Set<LivingEntity> ALIVE = new HashSet<>();
    /** Bodies replaced by an effect; until when. */
    private static final Map<Integer, Long> HIDDEN = new HashMap<>();
    private static Object world;

    private Deaths() {}

    static void forget() { world = null; HITS.clear(); ALIVE.clear(); HIDDEN.clear(); }

    static void init() { ClientTickEvents.END_CLIENT_TICK.register(Deaths::tick); }

    public static void onAttack(Entity target) {
        if (target instanceof LivingEntity e && e != MinecraftClient.getInstance().player && (MOBS || Figure.fits(e))) {
            HITS.put(e, System.currentTimeMillis());
            if (!e.isDead()) ALIVE.add(e); // it may be dead by the next tick
        }
    }

    static void hide(Entity e) { HIDDEN.put(e.getId(), System.currentTimeMillis() + 2500); }

    /** True for a dead body whose place is taken by an effect; living entities are always drawn. */
    public static boolean isHidden(Entity e) {
        return !HIDDEN.isEmpty() && e instanceof LivingEntity l && l.isDead() && HIDDEN.containsKey(e.getId());
    }

    private static void tick(MinecraftClient mc) {
        if (mc.world != world) { world = mc.world; HITS.clear(); ALIVE.clear(); HIDDEN.clear(); }
        if (mc.world == null || mc.player == null) return;
        Fatality fatality = pl.krs.visuals.module.ModuleManager.get(Fatality.class);
        // other players only matter for fatalities
        if (fatality != null && fatality.isEnabled() || SharedEffects.watches())
            for (PlayerEntity p : mc.world.getPlayers()) if (p != mc.player && !p.isDead()) ALIVE.add(p);
        if (HIDDEN.isEmpty() && HITS.isEmpty() && ALIVE.isEmpty()) return;
        long now = System.currentTimeMillis();
        if (!HIDDEN.isEmpty()) HIDDEN.values().removeIf(t -> now > t);
        for (LivingEntity e : HITS.keySet()) if (!e.isDead() && !e.isRemoved()) ALIVE.add(e);
        for (Iterator<LivingEntity> it = ALIVE.iterator(); it.hasNext(); ) {
            LivingEntity e = it.next();
            if (e.isDead()) {
                it.remove();
                Long hit = HITS.remove(e);
                boolean mine = hit != null && now - hit < MEMORY;
                var source = e.getRecentDamageSource(); // arrows and other things you threw
                if (source != null && source.getAttacker() == mc.player) mine = true;
                if (e.getEntityWorld() != mc.world || e.isInvisible()) continue;
                if (!MOBS && !Figure.fits(e)) continue;
                if (!mine && source != null && SharedEffects.onDeath(e, source.getAttacker())) continue;
                if (Fatality.onDeath(e, mine)) continue;
                if (mine) DefeatEffect.onDefeat(e);
            } else if (e.isRemoved()) it.remove();
        }
        if (!HITS.isEmpty()) HITS.entrySet().removeIf(x -> now - x.getValue() > MEMORY || x.getKey().isRemoved());
    }
}
