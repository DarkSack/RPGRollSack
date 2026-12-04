package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.recipe.RecipeItems;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Un bloque {@code tank}: recibe por las caras de entrada y empuja por las de salida. Con líquido se ve encendido. */
public final class TankType extends OneTankType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final Consumer<DeviceView> push;

    public TankType(BlockDef def, Supplier<BlockLook> look, Supplier<FluidsConfig> fluids, Supplier<RecipeItems> items,
                    Consumer<DeviceView> push) {
        super(def.tanks().get(0), fluids, items);
        this.def = def;
        this.look = look;
        this.push = push;
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public boolean essential() { return false; }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : null; }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String menu() { return look.get().menu(); }

    @Override public void tick(DeviceView d, long elapsed) {
        buckets(d);
        push.accept(d);
        DeviceState next = d.fluids().amount(0) > 0 ? DeviceState.ON : DeviceState.OFF;
        if (d.state() != next) d.setState(next);
    }
}
