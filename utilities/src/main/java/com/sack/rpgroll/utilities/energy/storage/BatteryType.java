package com.sack.rpgroll.utilities.energy.storage;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.energy.EnergyConfig;

import java.util.function.Supplier;

/** Batería (tipo {@code battery}): solo almacena. Sin inventario ni tick. */
public final class BatteryType implements DeviceType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final EnergySpec spec;

    /** {@code capacity} y {@code transfer} del archivo; los que falten, los de su nivel en {@code energy.yml}. */
    public BatteryType(BlockDef def, EnergyConfig c, Supplier<BlockLook> look) {
        EnergyConfig.Tier t = c.tier(def.tier());
        long transfer = def.numbers().getOrDefault("transfer", t.transfer());
        this.def = def;
        this.look = look;
        this.spec = new EnergySpec(def.numbers().getOrDefault("capacity", t.capacity()), transfer, transfer,
                EnergyRole.STORAGE, 0);
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public EnergySpec energy() { return spec; }
}
