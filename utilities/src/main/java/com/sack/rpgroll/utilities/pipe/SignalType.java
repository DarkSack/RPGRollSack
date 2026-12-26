package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.Material;

import java.util.function.Predicate;
import java.util.function.Supplier;

/** Cable de señales (tipo {@code signal} de blocks/): lleva si le llega redstone a las piezas que toca. */
public final class SignalType implements DeviceType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final Predicate<Device> on;

    /** @param on si su red está encendida */
    public SignalType(BlockDef def, Supplier<BlockLook> look, Predicate<Device> on) {
        this.def = def;
        this.look = look;
        this.on = on;
    }

    @Override public void tick(DeviceView d, long elapsed) {
        DeviceState is = on.test((Device) d) ? DeviceState.ON : DeviceState.OFF; // la base crea todos los dispositivos
        if (d.state() != is) d.setState(is);
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : look.get().model(); }
    @Override public int tickInterval() { return 10; }
    @Override public Material carrier() { return Material.BARRIER; }
    @Override public boolean plainDrop() { return true; }
    @Override public float displayScale() { return 1.0f; }
}
