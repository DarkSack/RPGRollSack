package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import org.bukkit.Material;

import java.util.function.Supplier;

/**
 * Cable de energía (tipo {@code cable} de blocks/): una barrera con un solo display cuyos brazos dibuja
 * {@link CableDisplays}. No guarda energía ni contenido, así que al romperlo sale un ítem normal que se apila
 * ({@code plainDrop}). Cables de archivos distintos se conectan entre sí.
 */
public final class CableType implements DeviceType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final EnergySpec spec;

    /** La transferencia es la del archivo o, si falta, la de su nivel en {@code energy.yml}. */
    public CableType(BlockDef def, EnergyConfig config, Supplier<BlockLook> look) {
        long transfer = def.numbers().getOrDefault("transfer", config.tier(def.tier()).transfer());
        this.def = def;
        this.look = look;
        this.spec = new EnergySpec(0, transfer, transfer, EnergyRole.CABLE, 0);
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public Material carrier() { return Material.BARRIER; }
    @Override public EnergySpec energy() { return spec; }
    @Override public boolean plainDrop() { return true; }
    @Override public float displayScale() { return 1.0f; }
}
