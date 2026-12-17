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
    // Se leen, pero llegan con sus integraciones (fase 8).
    DUNGEON, EVENT, PLAYER_RUN;

    /** ¿Sale solo cerca de los jugadores? */
    public boolean natural() {
        return switch (this) {
            case WANDERING, BIOME, DIMENSION, UNDERGROUND, STRUCTURE -> true;
            default -> false;
        };
    }

    public boolean supported() {
        return switch (this) {
            case DUNGEON, EVENT, PLAYER_RUN -> false;
            default -> true;
        };
    }
}
