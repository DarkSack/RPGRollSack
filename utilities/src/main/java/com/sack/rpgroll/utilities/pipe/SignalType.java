package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import org.bukkit.Material;

import java.util.function.Supplier;

/** Cable de señales (tipo {@code signal} de blocks/): lleva si le llega redstone a las piezas que toca. Su estado lo pone {@link Signals}. */
public final class SignalType implements DeviceType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;

    public SignalType(BlockDef def, Supplier<BlockLook> look) {
        this.def = def;
        this.look = look;
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : look.get().model(); }
    @Override public Material carrier() { return Material.BARRIER; }
    @Override public boolean plainDrop() { return true; }
    @Override public float displayScale() { return 1.0f; }
}
