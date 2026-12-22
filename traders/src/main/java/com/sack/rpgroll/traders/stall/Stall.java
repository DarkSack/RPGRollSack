package com.sack.rpgroll.traders.stall;

import org.bukkit.block.BlockFace;

import java.util.UUID;

/**
 * Un puesto comercial puesto en el mundo. Su comerciante no se guarda: sale de aquí cada vez que hace falta.
 *
 * @param shop  la tienda de Economy que enseña; null hasta que su dueño elige una
 * @param yaw   hacia dónde mira el comerciante
 * @param chest el lado en el que tiene pegado su cofre comercial; null = no tiene
 */
public record Stall(UUID id, UUID owner, UUID shop, String world, int x, int y, int z, float yaw, BlockFace chest) {

    /** Sin cofre. */
    public Stall(UUID id, UUID owner, UUID shop, String world, int x, int y, int z, float yaw) {
        this(id, owner, shop, world, x, y, z, yaw, null);
    }

    Stall with(UUID shop) {
        return new Stall(id, owner, shop, world, x, y, z, yaw, chest);
    }

    Stall with(BlockFace chest) {
        return new Stall(id, owner, shop, world, x, y, z, yaw, chest);
    }
}
