package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Una máquina que trabaja con ítems concretos: su {@link ItemWork} dice qué toca y aquí van el tiempo, la energía, las
 * mejoras y el guardado, como en {@link MachineType}. Hace una operación cada vez: la mejora de paralelo no entra.
 */
public final class ItemMachineType implements WorkMachine {
    private final BlockDef def;
    private final EnergySpec energy;
    private final ItemWork work;
    private final Supplier<RecipeItems> items;
    private final Consumer<DeviceView> push;
    private final Supplier<BlockLook> look;

    /** @param push saca lo terminado; se llama al final de cada pasada, también con la máquina parada */
    public ItemMachineType(BlockDef def, EnergyConfig energy, ItemWork work, Supplier<RecipeItems> items,
                           Consumer<DeviceView> push, Supplier<BlockLook> look) {
        EnergyConfig.Tier t = energy.tier(def.tier());
        this.def = def;
        this.energy = new EnergySpec(t.capacity(), t.transfer(), 0, EnergyRole.CONSUMER, 0);
        this.work = work;
        this.items = items;
        this.push = push;
        this.look = look;
    }

    public ItemWork work() { return work; }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public int inputSlots() { return def.inputs(); }
    @Override public int outputSlots() { return def.outputs(); }
    @Override public int tickInterval() { return 10; }
    @Override public boolean essential() { return false; }
    @Override public EnergySpec energy() { return energy; }
    @Override public List<TankSpec> tanks() { return def.tanks(); }
    @Override public boolean wet() { return false; } // la experiencia no va en cubos
    @Override public boolean experience() { return work.experience(); }
    @Override public boolean front() { return work.front(); }
    @Override public boolean redstone() { return work.front(); }
    @Override public boolean acceptsFluid(DeviceView d, int tank, String fluid) { return experience() && fluid.equals(Experience.FLUID); }
    @Override public String model(DeviceState s) { return s == DeviceState.PROCESSING ? look.get().modelOn() : null; }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String menu() { return look.get().menu(); }
    @Override public boolean canPick(DeviceView d) { return work.canPick(d); }
    @Override public Component picked(DeviceView d, Function<UtilRecipe, Component> recipe) { return work.picked(d); }
    @Override public void pick(DeviceView d, int step) { work.pick(d, step); }

    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) {
        if (slot >= MachineType.UPGRADE && slot < MachineType.UPGRADE + MachineType.UPGRADES) return Upgrades.serial(items.get().keyOf(item));
        return slot < def.inputs() && work.accepts(d, slot, item);
    }

    @Override public void tick(DeviceView d, long elapsed) {
        String before = d.data(MachineType.JOB);
        MachineJob job = MachineJob.decode(before);
        long stored = EnergySpec.stored(d);
        long left = elapsed;
        boolean worked = false;
        DeviceState stop = DeviceState.NO_INPUT;
        while (left > 0) {
            ItemWork.Step step = work.next(d);
            ItemWork.Plan plan = step.plan();
            if (plan == null) {
                job = null;
                stop = step.stop();
                break;
            }
            if (job == null || !job.recipe().equals(plan.key())) { // otra cosa dentro: lo hecho no vale para ella
                Upgrades up = upgrades(d);
                job = new MachineJob(plan.key(), 1, up.duration(plan.ticks()), up.perTick(plan.energy(), plan.ticks()), 0);
            }
            int n = (int) Math.min(left, job.duration() - job.progress());
            if (job.perTick() > 0) n = (int) Math.min(n, stored / job.perTick());
            if (n > 0) {
                stored -= n * job.perTick();
                left -= n;
                job = job.advance(n);
                worked = true;
            }
            if (!job.done()) {
                stop = DeviceState.NO_ENERGY; // solo cuenta si no avanzó nada
                break;
            }
            if (!plan.commit().getAsBoolean()) {
                ItemWork.Step now = work.next(d); // si dejó de poder hacerse, el motivo es suyo
                stop = now.plan() == null ? now.stop() : DeviceState.OUTPUT_FULL;
                break;
            }
            d.markDirty();
            job = null;
        }
        EnergySpec.setStored(d, stored);
        String after = job == null ? null : job.encode();
        if (!Objects.equals(before, after)) d.data(MachineType.JOB, after);
        DeviceState next = worked ? DeviceState.PROCESSING : stop;
        if (d.state() != next) d.setState(next);
        push.accept(d);
    }

    private Upgrades upgrades(DeviceView d) {
        List<String> ids = new ArrayList<>();
        for (int i = MachineType.UPGRADE; i < MachineType.UPGRADE + MachineType.UPGRADES; i++) ids.add(items.get().keyOf(d.items().get(i)));
        return Upgrades.of(ids);
    }
}
