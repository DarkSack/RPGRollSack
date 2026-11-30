package com.sack.rpgroll.utilities.energy.storage;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.energy.EnergyConfig;

import java.util.List;

/** Batería T1-T3: solo almacena; capacidad y transferencia salen de la tabla de niveles. Sin inventario ni tick. */
public final class BatteryType implements DeviceType {
    private final String id;
    private final int tier;
    private final EnergySpec spec;

    private BatteryType(String id, int tier, EnergyConfig c) {
        EnergyConfig.Tier t = c.tier(tier);
        this.id = id;
        this.tier = tier;
        this.spec = new EnergySpec(t.capacity(), t.transfer(), t.transfer(), EnergyRole.STORAGE, 0);
    }

    public static List<BatteryType> all(EnergyConfig c) {
        return List.of(new BatteryType("energy_cell", 1, c),
                new BatteryType("battery_bank", 2, c),
                new BatteryType("accumulator_industrial", 3, c));
    }

    @Override public String id() { return id; }
    @Override public int tier() { return tier; }
    @Override public EnergySpec energy() { return spec; }
}
