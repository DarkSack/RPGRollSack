package com.sack.rpgroll.utilities.energy.generator;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.fluid.OneTankType;
import com.sack.rpgroll.utilities.math.SafeMath;
import com.sack.rpgroll.utilities.recipe.RecipeItems;

import java.util.function.Supplier;

/** Generador de combustión T2: quema el {@code fuel} de su depósito. */
public final class CombustionGenerator extends OneTankType {
    private static final String FLUID = "fuel"; // de fluids.yml
    private final EnergySpec spec;
    private final long rate;
    private final long use;

    public CombustionGenerator(EnergyConfig c, Supplier<FluidsConfig> fluids, Supplier<RecipeItems> items) {
        super(new TankSpec(FluidRole.INPUT, 8_000), fluids, items);
        EnergyConfig.Tier t = c.tier(2);
        spec = new EnergySpec(t.capacity(), 0, t.transfer(), EnergyRole.PRODUCER, 0);
        rate = c.generator("combustion.re-per-tick");
        use = c.generator("combustion.mb-per-tick");
    }

    @Override public String id() { return "gen_combustion"; }
    @Override public int tier() { return 2; }
    @Override public EnergySpec energy() { return spec; }
    @Override public String menu() { return "fluid_device"; }
    @Override public boolean acceptsFluid(DeviceView d, int tank, String fluid) { return fluid.equals(FLUID); }
    @Override public String model(DeviceState s) {
        return s == DeviceState.ON ? "rpgroll_utilities:gen_combustion_on" : null;
    }

    @Override public void tick(DeviceView d, long elapsed) {
        buckets(d);
        long stored = EnergySpec.stored(d);
        long space = SafeMath.sub(spec.capacity(), stored);
        long n = Math.min(elapsed, Math.min(space / rate, d.fluids().amount(0) / use));
        if (n > 0) {
            d.fluids().drain(0, n * use, false); // n * use no pasa de lo que hay, ni n * rate del búfer
            EnergySpec.setStored(d, stored + n * rate);
            d.markDirty();
        }
        DeviceState next = n > 0 ? DeviceState.ON : DeviceState.OFF;
        if (d.state() != next) d.setState(next);
    }
}
