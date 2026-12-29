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
    /** El único líquido que admite, elegido en su menú; sin él, cualquiera. */
    public static final String FIXED = "fluid";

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

    /** El de su archivo, que no se cambia en el menú; null si no lo trae. */
    public String only() { return def.only(); }

    /** A qué líquido está fijado, o null; uno que ya no está en fluids.yml no cuenta. */
    public String fixed(DeviceView d) {
        String f = only() == null ? d.data(FIXED) : only();
        return fluids().get(f) == null ? null : f;
    }

    /** Pasa al siguiente ({@code step} 1) o al anterior (-1), con «cualquiera» en medio; el primer clic fija lo que hay dentro. */
    public void fix(DeviceView d, int step) {
        String now = fixed(d);
        String inside = d.fluids().fluid(0);
        d.data(FIXED, now == null && step > 0 && fluids().get(inside) != null ? inside : fluids().next(now, step));
    }

    @Override public boolean acceptsFluid(DeviceView d, int tank, String fluid) {
        String fixed = fixed(d);
        return super.acceptsFluid(d, tank, fluid) && (only() == null ? fixed == null || fixed.equals(fluid) : only().equals(fluid));
    }

    /** Fijado o no: si no, cambiarlo lo soltaría de sus conductos. */
    @Override public boolean usesFluid(DeviceView d, String fluid) { return fluids().get(fluid) != null && (only() == null || only().equals(fluid)); }

    @Override public void tick(DeviceView d, long elapsed) {
        buckets(d);
        push.accept(d);
        DeviceState next = d.fluids().amount(0) > 0 ? DeviceState.ON : DeviceState.OFF;
        if (d.state() != next) d.setState(next);
    }
}
