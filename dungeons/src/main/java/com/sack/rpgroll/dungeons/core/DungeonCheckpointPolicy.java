package com.sack.rpgroll.dungeons.core;

/**
 * Cada sala alcanzada es implícitamente un checkpoint — no hay una lista
 * separada de puntos de guardado, la política define qué pasa al morir
 * el grupo (o quedarse sin reintentos) respecto de la última sala
 * alcanzada.
 *
 * @param retryDelayMillis lo que la sala tarda en volver a empezar tras caer el grupo; 0 = al momento
 */
public record DungeonCheckpointPolicy(CheckpointMode mode, boolean sharedLives, int maxRetries,
        long retryDelayMillis) {

    /** Para las mazmorras que no escriben {@code retry-delay}. */
    public static final long DEFAULT_RETRY_DELAY_MILLIS = 5_000;

    public DungeonCheckpointPolicy {
        mode = mode == null ? CheckpointMode.REVIVE_AT_CHECKPOINT : mode;
        maxRetries = maxRetries < 0 ? -1 : maxRetries;
        retryDelayMillis = Math.max(0, retryDelayMillis);
    }

    public static DungeonCheckpointPolicy defaultPolicy() {
        return new DungeonCheckpointPolicy(CheckpointMode.REVIVE_AT_CHECKPOINT, false, -1,
                DEFAULT_RETRY_DELAY_MILLIS);
    }

    /** @return true si {@code maxRetries} es ilimitado (negativo). */
    public boolean unlimitedRetries() {
        return maxRetries < 0;
    }

}
