package pl.krs.visuals.effect;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.render.Fx;

/** Tells every effect about an attack you made. */
public final class CombatEffects {
    private CombatEffects() {}

    public static boolean isCritical(PlayerEntity player, Entity target) { return Fx.critical(player, target); }

    public static void onAttack(Entity target, boolean critical) {
        Bridges.SCREEN.hit(critical);
        TargetMarker.onAttack(target);
        HitColor.onAttack(target);
        HitEffect.onAttack(target, critical);
        Deaths.onAttack(target);
    }

    /** A hit on the stage of the preview, where no death is waited for. */
    public static void showAttack(Entity target, boolean critical) {
        TargetMarker.onAttack(target);
        HitColor.onAttack(target);
        HitEffect.onAttack(target, critical);
    }

    /** A defeat on the stage of the preview. */
    public static void showDefeat(net.minecraft.entity.LivingEntity e) {
        if (!Fatality.onDeath(e, true)) DefeatEffect.onDefeat(e);
    }
}
