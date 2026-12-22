package com.sack.rpgroll.cooking.station;

import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;

/** Una estación puesta en el mundo, con su chunk cargado. */
public final class Station {

    private final Block block;
    private final StationState<ItemStack> state;
    private final int facing;
    private boolean lit;

    /**
     * @param state  null si sus datos son de una versión más nueva: ni se usa ni se toca
     * @param facing hacia dónde mira, en cuartos de vuelta desde el sur
     */
    Station(Block block, StationState<ItemStack> state, int facing) {
        this.block = block;
        this.state = state;
        this.facing = facing;
    }

    public Block block() {
        return block;
    }

    public StationState<ItemStack> state() {
        return state;
    }

    public boolean locked() {
        return state == null;
    }

    public int facing() {
        return facing;
    }

    /** Está cocinando: se ve encendida. */
    public boolean lit() {
        return lit;
    }

    void lit(boolean value) {
        lit = value;
    }
}
