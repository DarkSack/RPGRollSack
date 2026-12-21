package com.sack.rpgroll.traders.model;

/** Cómo aparece un comerciante. */
public enum SpawnType {
    /** Lo pone un admin y se queda. */
    PERMANENT,
    /** Cerca de un jugador, en superficie. */
    WANDERING,
    /** Solo por comando o {@code /invocar}. */
    TEMPORARY,
    BIOME, DIMENSION, UNDERGROUND, STRUCTURE,
    /** Al usar un ítem. */
    SUMMONED,
    /** Lo trae la acción TRADER de una sala de RPGRoll-Dungeons, y se va con la partida. */
    DUNGEON,
    /** Mientras dura un evento del mundo ({@code /rpgtraders event}). */
    EVENT,
    /** El de un puesto de jugador. Se lee, pero los puestos llegan en la 0.7.1. */
    PLAYER_RUN;

    /** ¿Sale solo cerca de los jugadores? */
    public boolean natural() {
        return switch (this) {
            case WANDERING, BIOME, DIMENSION, UNDERGROUND, STRUCTURE -> true;
            default -> false;
        };
    }
}
