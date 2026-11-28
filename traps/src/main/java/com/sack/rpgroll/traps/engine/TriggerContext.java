package com.sack.rpgroll.traps.engine;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/**
 * Quién/qué disparó el intento de activación: un jugador o un mob. {@code target}
 * puede ser null (ej. TIMER, o REDSTONE activado sin nadie cerca) — las
 * acciones y condiciones que dependen de un objetivo simplemente no aplican
 * en ese caso.
 */
public record TriggerContext(LivingEntity target) {

    public static TriggerContext of(LivingEntity target) {
        return new TriggerContext(target);
    }

    public static TriggerContext none() {
        return new TriggerContext(null);
    }

    /** El objetivo si es jugador; null si es un mob o no hay nadie. */
    public Player triggeringPlayer() {
        return target instanceof Player p ? p : null;
    }

}
