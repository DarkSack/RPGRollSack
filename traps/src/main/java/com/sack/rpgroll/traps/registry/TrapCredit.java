package com.sack.rpgroll.traps.registry;

import java.util.Locale;
import java.util.logging.Logger;

/**
 * A quién se atribuye el daño de una trampa (parámetro {@code credit} de DAMAGE).
 * {@code NONE}: daño sin causante. {@code XP}: sin causante, pero el mob suelta la experiencia de una muerte a
 * manos de un jugador. {@code OWNER}: el daño lo hace el dueño (experiencia, botín y muerte a su nombre).
 */
public enum TrapCredit {
    NONE, XP, OWNER;

    private static final Logger LOGGER = Logger.getLogger("RPGRoll-Traps");

    /** Sin parámetro: OWNER si la trampa tiene dueño, NONE si no (las de mapa siguen como antes). */
    public static TrapCredit parse(String raw, boolean owned) {

        TrapCredit fallback = owned ? OWNER : NONE;

        if (raw == null || raw.isBlank()) {
            return fallback;
        }

        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            LOGGER.warning("✘ credit inválido en DAMAGE: '" + raw + "' (none|xp|owner); se usa " + fallback + ".");
            return fallback;
        }
    }

    /**
     * Con el dueño desconectado no hay a quién atribuir la muerte: un {@code credit: owner} explícito cae a la
     * experiencia; el implícito, a sin causante.
     */
    public static TrapCredit effective(TrapCredit credit, boolean explicit, boolean ownerOnline) {
        return credit == OWNER && !ownerOnline ? (explicit ? XP : NONE) : credit;
    }
}
