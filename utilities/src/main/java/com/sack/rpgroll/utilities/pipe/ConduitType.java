package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import org.bukkit.Material;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Supplier;

/** Conducto (tipo {@code conduit} de blocks/): une en las redes de lo que lleva y no guarda nada. */
public final class ConduitType implements DeviceType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final Set<Carry> carries;
    private final EnergySpec energy;

    /** Con energía es, además, un cable de su nivel. */
    public ConduitType(BlockDef def, EnergyConfig config, Supplier<BlockLook> look) {
        this.def = def;
        this.look = look;
        EnumSet<Carry> all = EnumSet.noneOf(Carry.class);
        for (Object c : def.yaml().getList("carries")) all.add(Carry.of(c)); // BlockFile ya los miró
        this.carries = Collections.unmodifiableSet(all);
        long transfer = config.tier(def.tier()).transfer();
        this.energy = all.contains(Carry.ENERGY) ? new EnergySpec(0, transfer, transfer, EnergyRole.CABLE, 0) : null;
    }

    public Set<Carry> carries() { return carries; }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public Material carrier() { return Material.BARRIER; }
    @Override public EnergySpec energy() { return energy; }
    @Override public boolean plainDrop() { return true; }
    @Override public float displayScale() { return 1.0f; }
}
