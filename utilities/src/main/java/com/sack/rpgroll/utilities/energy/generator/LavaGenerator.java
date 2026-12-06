package com.sack.rpgroll.utilities.energy.generator;

import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.fluid.Buckets;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/** Generador de lava (tipo {@code generator_lava}): un cubo da {@code re-per-bucket} RE y devuelve el cubo vacío; 1 000 mB de su depósito, lo mismo. */
public final class LavaGenerator extends FuelGenerator {
    private static final String FLUID = "lava"; // de fluids.yml
    private static final List<TankSpec> TANKS = List.of(new TankSpec(FluidRole.INPUT, 4_000));
    private final long perBucket;
    private final Function<Material, ItemStack> factory;

    public LavaGenerator(BlockDef def, EnergyConfig c, Supplier<BlockLook> look) { this(def, c, look, ItemStack::new); }

    LavaGenerator(BlockDef def, EnergyConfig c, Supplier<BlockLook> look, Function<Material, ItemStack> factory) {
        super(def, c, look);
        perBucket = def.numbers().get("re-per-bucket") / def.numbers().get("re-per-tick"); // BlockFile exige múltiplo
        this.factory = factory;
    }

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
