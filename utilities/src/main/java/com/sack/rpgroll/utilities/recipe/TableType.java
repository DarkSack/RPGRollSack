package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.energy.EnergyConfig;

import java.util.List;

/**
 * Mesa de recetas T1-T3: toma los ingredientes del jugador y nunca guarda ítems. La T1 no usa energía; las otras
 * tienen el búfer y la transferencia de su nivel.
 */
public final class TableType implements DeviceType {
    private final int tier;
    private final EnergySpec spec;

    /** Un nivel fuera de 1..3 lanza IllegalArgumentException. */
    public TableType(int tier, EnergyConfig c) {
        EnergyConfig.Tier t = c.tier(tier);
        this.tier = tier;
        this.spec = tier == 1 ? null : new EnergySpec(t.capacity(), t.transfer(), 0, EnergyRole.CONSUMER, 0);
    }

    public static List<DeviceType> all(EnergyConfig c) {
        return List.of(new TableType(1, c), new TableType(2, c), new TableType(3, c));
    }

    /** El único sitio con los ids de las mesas. */
    public static String id(int tier) {
        return switch (tier) {
            case 1 -> "station_tech_basic";
            case 2 -> "station_industrial";
            case 3 -> "station_advanced";
            default -> throw new IllegalArgumentException("nivel sin mesa: " + tier);
        };
    }

    @Override public String id() { return id(tier); }
    @Override public int tier() { return tier; }
    @Override public EnergySpec energy() { return spec; }
}
