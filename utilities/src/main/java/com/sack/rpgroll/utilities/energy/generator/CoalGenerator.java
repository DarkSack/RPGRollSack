package com.sack.rpgroll.utilities.energy.generator;

import com.sack.rpgroll.utilities.energy.EnergyConfig;
import org.bukkit.Material;

/** Generador de carbón T1: carbón y carbón vegetal por ítem, bloque de carbón por bloque. */
public final class CoalGenerator extends FuelGenerator {
    private final long perItem;
    private final long perBlock;

    public CoalGenerator(EnergyConfig c) {
        super(c, c.generator("coal.re-per-tick"));
        perItem = c.generator("coal.ticks-per-item");
        perBlock = c.generator("coal.ticks-per-block");
    }

    @Override public String id() { return "gen_coal"; }

    @Override long burnTicks(Material m) {
        return switch (m) {
            case COAL, CHARCOAL -> perItem;
            case COAL_BLOCK -> perBlock;
            default -> 0;
        };
    }
}
