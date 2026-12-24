package com.sack.rpgroll.magic.engine;

import com.sack.rpgroll.common.integration.SoftDepend;
import com.sack.rpgroll.fx.api.RPGRollFXAPI;
import com.sack.rpgroll.fx.core.EffectDefinition;
import com.sack.rpgroll.fx.core.EffectTarget;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Comparator;

/** Los efectos de RPGRoll-FX de un hechizo de criatura. FX solo admite jugadores como lanzador: aquí hace de espectador. */
final class CreatureVisuals {

    private static final double VIEW = 48;

    private CreatureVisuals() {
    }

    static void play(String effectId, SpellCastContext context, Location at) {

        if (!SoftDepend.enabled("RPGRoll-FX") || !RPGRollFXAPI.isReady()
                || RPGRollFXAPI.get().getEffectManager().get(effectId).filter(effect -> !tied(effect)).isEmpty()) {
            return;
        }
        at.getWorld().getPlayers().stream()
                .filter(player -> context.reaches(player) && player.getLocation().distanceSquared(at) <= VIEW * VIEW)
                .min(Comparator.comparingDouble((Player player) -> player.getLocation().distanceSquared(at)))
                .ifPresent(viewer -> RPGRollFXAPI.get().play(effectId, viewer, at));
    }

    /** Va pegado al lanzador: con una criatura saldría encima de su víctima. */
    static boolean tied(EffectDefinition effect) {
        return effect.steps().stream().map(step -> step.paramTarget("target", EffectTarget.SELF))
                .anyMatch(target -> target == EffectTarget.SELF || target == EffectTarget.ALL_NEARBY);
    }

}
