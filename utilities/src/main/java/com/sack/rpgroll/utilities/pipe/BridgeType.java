package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyConfig;

import java.util.function.Predicate;
import java.util.function.Supplier;

/** Puente (tipo {@code bridge} de blocks/): lo que tiene detrás pasa a lo que tiene delante, y no al revés. */
public final class BridgeType implements Crossing {
    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final Predicate<Device> working;
    private final EnergySpec energy;

    /** @param working si ahora deja pasar */
    public BridgeType(BlockDef def, EnergyConfig config, Supplier<BlockLook> look, Predicate<Device> working) {
        this.def = def;
        this.look = look;
        this.working = working;
        this.energy = Crossing.reserve(config, def.tier());
    }

    @Override public void tick(DeviceView d, long elapsed) {
        DeviceState is = working.test((Device) d) ? DeviceState.ON : DeviceState.OFF; // la base crea todos los dispositivos
        if (d.state() != is) d.setState(is);
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : look.get().model(); }
    @Override public int tickInterval() { return 10; }
    @Override public LimitGroup limitGroup() { return LimitGroup.TRANSPORT; }
    @Override public EnergySpec energy() { return energy; }
}
