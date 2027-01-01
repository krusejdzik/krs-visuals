package pl.krs.visuals.effect;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;

/**
 * Who around here fights another player, told only from what the game shows anyway: a blow aimed at somebody, or a wound dealt by somebody.
 * {@link Ride} asks, because a vehicle in a fight hides where the player really stands.
 */
final class Duel {
    /** After so many ticks without a blow the fight is over. */
    static final int LASTS = 160;
    private static final double REACH = 5;

    private static final Map<Integer, Integer> until = new HashMap<>();
    private static Object world;
    private static int tick = -1;

    private Duel() {}

    static void forget() { world = null; until.clear(); tick = -1; }

    static boolean fights(PlayerEntity p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return false;
        if (world != mc.world) { world = mc.world; until.clear(); tick = -1; }
        if (tick != mc.player.age) { tick = mc.player.age; watch(mc); }
        Integer end = until.get(p.getId());
        return end != null && still(end, tick);
    }

    /** The age of the player starts anew after a death; an end too far ahead is from the life before. */
    static boolean still(int end, int now) { return now < end && end - now <= LASTS; }

    private static void watch(MinecraftClient mc) {
        if (!until.isEmpty()) until.values().removeIf(end -> !still(end, tick));
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p.hurtTime > 0) {
                DamageSource by = p.getRecentDamageSource();
                if (by != null && by.getAttacker() instanceof PlayerEntity other && other != p) fight(p, other);
            }
            if (p.handSwinging && !p.isSpectator()) {
                PlayerEntity other = aimed(mc, p);
                if (other != null) fight(p, other);
            }
        }
    }

    private static void fight(PlayerEntity a, PlayerEntity b) {
        until.put(a.getId(), tick + LASTS);
        until.put(b.getId(), tick + LASTS);
    }

    /** The player a blow goes at, also when it misses by a little. A block before them means somebody digs or builds. Nobody invisible is ever given away. */
    private static PlayerEntity aimed(MinecraftClient mc, PlayerEntity p) {
        Vec3d eye = p.getEyePos(), end = eye.add(p.getRotationVec(1).multiply(REACH));
        PlayerEntity best = null;
        double near = REACH * REACH;
        for (PlayerEntity o : mc.world.getPlayers()) {
            if (o == p || !o.isAlive() || o.isSpectator() || o.isInvisible() || o.squaredDistanceTo(p) > 49) continue;
            var box = o.getBoundingBox().expand(0.5);
            double d = box.contains(eye) ? 0 : box.raycast(eye, end).map(eye::squaredDistanceTo).orElse(Double.MAX_VALUE);
            if (d < near) { near = d; best = o; }
        }
        if (best == null) return null;
        HitResult wall = p.raycast(REACH, 1, false);
        return wall.getType() != HitResult.Type.MISS && wall.getPos().squaredDistanceTo(eye) < near ? null : best;
    }
}
