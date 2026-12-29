package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Indexador (tipo {@code indexer} de blocks/) o terminal ({@code terminal}, que además guarda): enseña los cofres de su red. Sin inventario; encendido mientras alguien lo mira. */
public final class IndexerType implements DeviceType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final Map<UUID, Integer> watching = new HashMap<>();

    public IndexerType(BlockDef def, Supplier<BlockLook> look) {
        this.def = def;
        this.look = look;
    }

    /** Si es una terminal. */
    public boolean stows() { return def.type().equals("terminal"); }

    /** A cuántos bloques de ella vale una inalámbrica. */
    public long range() { return def.numbers().get("range"); }

    /** Alguien abrió o cerró su menú. */
    public void watch(DeviceView d, boolean in) {
        watching.merge(d.id(), in ? 1 : -1, (a, b) -> a + b == 0 ? null : a + b);
        show(d);
    }

    private void show(DeviceView d) {
        DeviceState is = watching.containsKey(d.id()) ? DeviceState.ON : DeviceState.OFF;
        if (d.state() != is) d.setState(is);
    }

    /** El que se guardó encendido se apaga. */
    @Override public void tick(DeviceView d, long elapsed) { show(d); }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : look.get().model(); }
    @Override public LimitGroup limitGroup() { return stows() ? LimitGroup.STORAGE : LimitGroup.TRANSPORT; }
    @Override public int tickInterval() { return 20; }
}
