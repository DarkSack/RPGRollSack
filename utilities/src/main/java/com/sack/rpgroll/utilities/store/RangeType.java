package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;

import java.util.function.Supplier;

/** Transmisor de alcance (tipo {@code range}): unido a la red de una terminal, sus inalámbricas valen también a su alrededor. */
public final class RangeType implements DeviceType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;

    public RangeType(BlockDef def, Supplier<BlockLook> look) {
        this.def = def;
        this.look = look;
    }

    /** Bloques en línea recta. */
    public long range() { return def.numbers().get("range"); }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return look.get().model(); }
    @Override public LimitGroup limitGroup() { return LimitGroup.STORAGE; }
}
