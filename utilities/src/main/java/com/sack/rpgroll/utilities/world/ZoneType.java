package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.machine.Upgrades;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Una máquina que trabaja en su zona, una pasada por segundo: su {@link ZoneWork} dice qué hace y aquí van la energía, que se
 * cobra por cada cosa hecha, las mejoras y las paradas. La mejora de velocidad sube cuántas hace por pasada.
 */
public final class ZoneType implements WorkMachine {
    private final BlockDef def;
    private final EnergySpec energy;
    private final ZoneWork work;
    private final WorldAccess world;
    private final Supplier<RecipeItems> items;
    private final Consumer<DeviceView> push;
    private final Supplier<BlockLook> look;

    /** @param push saca lo recogido; se llama al final de cada pasada, también con la máquina parada */
    public ZoneType(BlockDef def, EnergyConfig energy, ZoneWork work, WorldAccess world, Supplier<RecipeItems> items,
                    Consumer<DeviceView> push, Supplier<BlockLook> look) {
        EnergyConfig.Tier t = energy.tier(def.tier());
        this.def = def;
        this.energy = new EnergySpec(t.capacity(), t.transfer(), 0, EnergyRole.CONSUMER, 0);
        this.work = work;
        this.world = world;
        this.items = items;
        this.push = push;
        this.look = look;
    }

    public ZoneWork work() { return work; }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public int inputSlots() { return def.inputs(); }
    @Override public int outputSlots() { return def.outputs(); }
    @Override public int tickInterval() { return 20; }
    @Override public boolean essential() { return false; }
    @Override public EnergySpec energy() { return energy; }
    @Override public List<TankSpec> tanks() { return def.tanks(); }
    @Override public boolean wet() { return false; } // la experiencia no va en cubos
    @Override public boolean experience() { return def.world().experience(); }
    @Override public boolean redstone() { return true; }
    @Override public boolean acceptsFluid(DeviceView d, int tank, String fluid) { return experience() && fluid.equals(Experience.FLUID); }
    @Override public String model(DeviceState s) { return s == DeviceState.PROCESSING ? look.get().modelOn() : null; }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String menu() { return look.get().menu(); }

    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) {
        if (slot >= MachineType.UPGRADE && slot < MachineType.UPGRADE + MachineType.UPGRADES) return Upgrades.serial(items.get().keyOf(item));
        return slot < def.inputs() && work.accepts(d, slot, item);
    }

    @Override public void tick(DeviceView d, long elapsed) {
        DeviceState next = pass(d);
        if (d.state() != next) d.setState(next);
        push.accept(d);
    }

    private DeviceState pass(DeviceView d) {
        if (!world.online(d.owner())) return DeviceState.LOCKED;
        if (!Redstone.of(d).runs(world, ((Device) d).pos)) return DeviceState.OFF; // la base crea todos los dispositivos
        Upgrades up = upgrades(d);
        long cost = up.perTick(def.world().energy(), 1);
        long stored = EnergySpec.stored(d);
        int max = Math.clamp(cost == 0 ? Long.MAX_VALUE : stored / cost, 0, up.faster(def.world().rate()));
        if (max == 0) return DeviceState.NO_ENERGY;
        ZoneWork.Pass p = work.pass(d, max);
        if (p.done() == 0) return p.stop();
        EnergySpec.setStored(d, stored - p.done() * cost);
        d.markDirty();
        return DeviceState.PROCESSING;
    }

    private Upgrades upgrades(DeviceView d) {
        List<String> ids = new ArrayList<>();
        for (int i = MachineType.UPGRADE; i < MachineType.UPGRADE + MachineType.UPGRADES; i++) ids.add(items.get().keyOf(d.items().get(i)));
        return Upgrades.of(ids);
    }
}
