package com.sack.rpgroll.utilities.energy.generator;

import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.fluid.Buckets;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Function;

/** Generador de lava T1: un cubo da {@code re-per-bucket} RE y devuelve el cubo vacío; 1 000 mB de su depósito, lo mismo. */
public final class LavaGenerator extends FuelGenerator {
    private static final String FLUID = "lava"; // de fluids.yml
    private static final List<TankSpec> TANKS = List.of(new TankSpec(FluidRole.INPUT, 4_000));
    private final long perBucket;
    private final Function<Material, ItemStack> factory;

    public LavaGenerator(EnergyConfig c) { this(c, ItemStack::new); }

    LavaGenerator(EnergyConfig c, Function<Material, ItemStack> factory) {
        super(c, c.generator("lava.re-per-tick"));
        perBucket = c.generator("lava.re-per-bucket") / c.generator("lava.re-per-tick");
        this.factory = factory;
    }

    @Override public String id() { return "gen_lava"; }
    @Override public List<TankSpec> tanks() { return TANKS; }
    @Override public boolean acceptsFluid(DeviceView d, int tank, String fluid) { return fluid.equals(FLUID); }

    @Override long drink(DeviceView d) {
        if (d.fluids().drain(0, Buckets.BUCKET, true) < Buckets.BUCKET) return 0;
        d.fluids().drain(0, Buckets.BUCKET, false);
        d.markDirty();
        return perBucket;
    }

    @Override long burnTicks(Material m) { return m == Material.LAVA_BUCKET ? perBucket : 0; }
    @Override Material leftover(Material m) { return Material.BUCKET; }
    @Override ItemStack stackOf(Material m) { return factory.apply(m); }
}
