package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.energy.EnergyConfig;

import java.util.function.Supplier;

/**
 * Mesa de recetas T1-T4: toma los ingredientes del jugador y nunca guarda ítems. La T1 no usa energía; las otras
 * tienen el búfer y la transferencia de su nivel.
 */
public final class TableType implements DeviceType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final EnergySpec spec;

    /** {@code BlockFile} ya comprobó que el id es el de la mesa de ese nivel. */
    public TableType(BlockDef def, EnergyConfig c, Supplier<BlockLook> look) {
        EnergyConfig.Tier t = c.tier(def.tier());
        this.def = def;
        this.look = look;
        this.spec = def.tier() == 1 ? null : new EnergySpec(t.capacity(), t.transfer(), 0, EnergyRole.CONSUMER, 0);
    }

    /** El único sitio con los ids de las mesas. */
    public static String id(int tier) {
        return switch (tier) {
            case 1 -> "station_tech_basic";
            case 2 -> "station_industrial";
            case 3 -> "station_advanced";
            case 4 -> "station_quantum";
            default -> throw new IllegalArgumentException("nivel sin mesa: " + tier);
        };
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }

    /** El fondo de su menú. */
    public String menu() { return look.get().menu(); }
    @Override public EnergySpec energy() { return spec; }
}
