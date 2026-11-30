package com.sack.rpgroll.utilities.energy.generator;

import com.sack.rpgroll.utilities.energy.EnergyConfig;
import org.bukkit.Material;

import java.util.Set;

/** Generador de biomasa T1: solo quema lo de {@code energy.yml: biomass.items}. */
public final class BiomassGenerator extends FuelGenerator {
    private final long perItem;
    private final Set<Material> items;

    public BiomassGenerator(EnergyConfig c) {
        super(c, c.generator("biomass.re-per-tick"));
        perItem = c.generator("biomass.ticks-per-item");
        items = c.biomassItems();
    }

    @Override public String id() { return "gen_biomass"; }
    @Override long burnTicks(Material m) { return items.contains(m) ? perItem : 0; }
}
