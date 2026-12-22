package com.sack.rpgroll.traders.spawn;

import java.util.UUID;

/**
 * Un comerciante puesto en el mundo. Es lo que existe de verdad: su entidad se crea y se quita según esté cargado su
 * chunk, y nunca se guarda con el mundo.
 *
 * @param expiresAt milisegundos; 0 = permanente
 */
public record TraderInstance(UUID id, String traderId, String world, double x, double y, double z, float yaw,
                             long createdAt, long expiresAt) {

    TraderInstance until(long expiresAt) {
        return new TraderInstance(id, traderId, world, x, y, z, yaw, createdAt, expiresAt);
    }

    public boolean permanent() {
        return expiresAt == 0;
    }

    public int chunkX() {
        return (int) Math.floor(x) >> 4;
    }

    public int chunkZ() {
        return (int) Math.floor(z) >> 4;
    }
}
