package com.sack.rpgroll.utilities.energy.generator;

import com.sack.rpgroll.utilities.energy.EnergyConfig;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.function.Function;

/** Generador de lava T1: un cubo da {@code re-per-bucket} RE y devuelve el cubo vacío. */
public final class LavaGenerator extends FuelGenerator {
    private final long perBucket;
    private final Function<Material, ItemStack> factory;

    public LavaGenerator(EnergyConfig c) { this(c, ItemStack::new); }

    LavaGenerator(EnergyConfig c, Function<Material, ItemStack> factory) {
        super(c, c.generator("lava.re-per-tick"));
        perBucket = c.generator("lava.re-per-bucket") / c.generator("lava.re-per-tick");
        this.factory = factory;
    }

    @Override public String id() { return "gen_lava"; }

    @Override long burnTicks(Material m) { return m == Material.LAVA_BUCKET ? perBucket : 0; }
    @Override Material leftover(Material m) { return Material.BUCKET; }
    @Override ItemStack stackOf(Material m) { return factory.apply(m); }
}
