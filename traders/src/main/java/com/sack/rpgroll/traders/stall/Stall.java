package com.sack.rpgroll.traders.stall;

import java.util.UUID;

/**
 * Un puesto comercial puesto en el mundo. Su comerciante no se guarda: sale de aquí cada vez que hace falta.
 *
 * @param shop la tienda de Economy que enseña; null hasta que su dueño elige una
 * @param yaw  hacia dónde mira el comerciante
 */
public record Stall(UUID id, UUID owner, UUID shop, String world, int x, int y, int z, float yaw) {

    Stall with(UUID shop) {
        return new Stall(id, owner, shop, world, x, y, z, yaw);
    }
}
