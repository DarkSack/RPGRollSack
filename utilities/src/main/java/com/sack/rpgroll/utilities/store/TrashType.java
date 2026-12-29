package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Papelera (tipo {@code trash}): borra objetos, un fluido o energía. Por la red solo recibe lo que se le marca y después que nadie; sin
 * marcas, nada. Lo que se mete a mano se queda hasta pulsar «Borrar».
 */
public final class TrashType implements DeviceType {
    public enum Of {
        ITEM, FLUID, ENERGY;

        public static Of of(String s) {
            for (Of o : values()) if (o.name().toLowerCase(java.util.Locale.ROOT).equals(s)) return o;
            return null;
        }
    }

    /** Las casillas para lo que se mete a mano. */
    public static final int SLOTS = 18;
    private static final String FLUID = "fluid";
    private static final String ON = "burns";

    private final BlockDef def;
    private final Of of;
    private final Supplier<BlockLook> look;
    private final Supplier<FluidsConfig> fluids;
    private final Supplier<RecipeItems> items;
    private final Stacks stacks;
    private final TrashLog log;
    private final Consumer<Device> touched;
    private final List<TankSpec> tanks;
    private final EnergySpec energy;

    /** @param touched recibe la papelera cuando un jugador cambia lo que hay dentro */
    public TrashType(BlockDef def, Supplier<BlockLook> look, Supplier<FluidsConfig> fluids, Supplier<RecipeItems> items, Stacks stacks,
            TrashLog log, Consumer<Device> touched) {
        this.def = def;
        this.of = Of.of(def.only());
        this.look = look;
        this.fluids = fluids;
        this.items = items;
        this.stacks = stacks;
        this.log = log;
        this.touched = touched;
        long rate = def.numbers().getOrDefault("rate", 0L);
        this.tanks = of == Of.FLUID ? List.of(new TankSpec(FluidRole.INPUT, rate * tickInterval())) : List.of();
        this.energy = of == Of.ENERGY ? new EnergySpec(rate * 1_200, rate, 0, EnergyRole.SINK, 0) : null;
    }

    public Of of() { return of; }

    public void changed(Device d) { touched.accept(d); }

    /** Si ese objeto está marcado, con sus mismos datos. */
    public boolean marked(DeviceView d, ItemStack s) {
        return of == Of.ITEM && Filter.rules(d, Filter.BASIC, false, items.get(), stacks).of(s) != null;
    }

    /** Lo que llega por una tubería: se borra entero o no entra nada. */
    public int burn(Device d, ItemStack s) {
        if (!marked(d, s)) return 0;
        log.burned(d, stacks.withAmount(s, 1), s.getAmount());
        return s.getAmount();
    }

    /** El fluido marcado, o null. */
    public String fluid(DeviceView d) {
        String f = d.data(FLUID);
        return fluids.get().get(f) == null ? null : f;
    }

    public void nextFluid(DeviceView d, int step) { d.data(FLUID, fluids.get().next(fluid(d), step)); }

    /** Si gasta la energía que sobra. Viene apagada. */
    public static boolean burns(DeviceView d) { return d.data(ON) != null; }

    public static void toggle(DeviceView d) { d.data(ON, burns(d) ? null : "1"); }

    /** La energía que le dio un ciclo. */
    public void burned(Device d, long re) { log.burned(d, "RE", re); }

    @Override public void tick(DeviceView d, long elapsed) {
        boolean works = of == Of.ENERGY ? burns(d) : of == Of.FLUID ? fluid(d) != null : Filter.marks(d, Filter.BASIC).stream().anyMatch(Objects::nonNull);
        if (of == Of.FLUID && d.fluids().amount(0) > 0) {
            String what = d.fluids().fluid(0);
            log.burned((Device) d, what, d.fluids().drain(0, d.fluids().amount(0), false));
        }
        DeviceState next = works ? DeviceState.ON : DeviceState.OFF;
        if (d.state() != next) d.setState(next);
    }

    @Override public boolean acceptsFluid(DeviceView d, int tank, String fluid) { return fluid.equals(fluid(d)); }

    /** Con marca o sin ella: si no, cambiarla la soltaría de sus conductos. */
    @Override public boolean usesFluid(DeviceView d, String fluid) { return of == Of.FLUID && fluids.get().get(fluid) != null; }

    /** Una máquina pegada no le mete nada: solo la red y las manos. */
    @Override public boolean accepts(DeviceView d, int slot, ItemStack s) { return false; }
    @Override public int inventorySize() { return of == Of.ITEM ? SLOTS : 0; }
    @Override public List<TankSpec> tanks() { return tanks; }
    @Override public EnergySpec energy() { return energy; }
    @Override public int tickInterval() { return 10; }
    @Override public boolean essential() { return false; }
    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : null; }
    @Override public LimitGroup limitGroup() { return LimitGroup.STORAGE; }
}
