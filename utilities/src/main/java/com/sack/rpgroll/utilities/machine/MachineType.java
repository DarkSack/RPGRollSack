package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.ItemHandler;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Toda máquina de recetas. Los ingredientes se gastan al terminar, junto con la salida: en ningún momento hay ítems fuera
 * del inventario, y lo único más que se guarda es la operación en marcha ({@link MachineJob}).
 */
public final class MachineType implements DeviceType {
    public static final int INPUT = 0;
    public static final int OUTPUT = 6;
    public static final int UPGRADE = 12;
    public static final int UPGRADES = 4;
    static final String JOB = "job";

    private final MachineSpec spec;
    private final EnergySpec energy;
    private final Supplier<MachineRecipes> recipes;
    private final Supplier<RecipeItems> items;
    private final Consumer<DeviceView> push;
    private final Supplier<BlockLook> look;

    /** Con el aspecto de la 4A: el arte con su id. */
    public MachineType(MachineSpec spec, EnergyConfig energy, Supplier<MachineRecipes> recipes, Supplier<RecipeItems> items,
                       Consumer<DeviceView> push) {
        this(spec, energy, recipes, items, push, () -> BlockLook.of(spec.id()));
    }

    /**
     * @param push saca lo terminado por las caras de salida; se llama al final de cada tick, también con la máquina parada
     * @param look se pide en cada uso: cambia con {@code /rpgu reload}
     */
    public MachineType(MachineSpec spec, EnergyConfig energy, Supplier<MachineRecipes> recipes, Supplier<RecipeItems> items,
                       Consumer<DeviceView> push, Supplier<BlockLook> look) {
        EnergyConfig.Tier t = energy.tier(spec.tier());
        this.spec = spec;
        this.energy = new EnergySpec(t.capacity(), t.transfer(), 0, EnergyRole.CONSUMER, 0);
        this.recipes = recipes;
        this.items = items;
        this.push = push;
        this.look = look;
    }

    public MachineSpec spec() { return spec; }

    /** La operación en marcha, o null. */
    public static MachineJob job(DeviceView d) { return MachineJob.decode(d.data(JOB)); }

    @Override public String id() { return spec.id(); }
    @Override public int tier() { return spec.tier(); }
    @Override public int inventorySize() { return 18; }
    @Override public int tickInterval() { return 10; }
    @Override public boolean essential() { return false; }
    @Override public EnergySpec energy() { return energy; }
    @Override public String model(DeviceState s) {
        return s == DeviceState.PROCESSING ? look.get().modelOn() : null;
    }
    @Override public String itemModel() { return look.get().model(); }

    /**
     * Las entradas y salidas que su archivo ya no tiene: lo que haya en ellas no se ve ni se procesa, pero sigue en la
     * base y vuelve si el tamaño vuelve.
     */
    public java.util.Set<Integer> hiddenSlots() {
        java.util.Set<Integer> out = new java.util.TreeSet<>();
        for (int i = INPUT + spec.inputSlots(); i < OUTPUT; i++) out.add(i);
        for (int i = OUTPUT + spec.outputSlots(); i < UPGRADE; i++) out.add(i);
        return out;
    }

    /** El fondo de su menú, sin el prefijo del módulo. */
    public String menu() { return look.get().menu(); }

    /** Entradas: lo que gasta alguna receta. Mejoras: solo mejoras. La salida la llena la máquina, sin este filtro. */
    @Override
    public boolean accepts(DeviceView d, int slot, ItemStack item) {
        boolean upgrade = slot >= UPGRADE && slot < UPGRADE + UPGRADES;
        if (!upgrade && slot >= INPUT + spec.inputSlots()) return false; // antes de mirar el ítem: pasa por todas las ranuras
        String key = items.get().keyOf(item);
        if (key == null) return false;
        if (upgrade) return Upgrades.IDS.contains(key);
        if (!recipes.get().ingredients(id()).contains(key)) return false;
        if (!spec.oneSlotPerIngredient()) return true;
        for (int i = INPUT; i < INPUT + spec.inputSlots(); i++) {
            if (i != slot && key.equals(items.get().keyOf(d.items().get(i)))) return false;
        }
        return true;
    }

    @Override
    public void tick(DeviceView d, long elapsed) {
        String before = d.data(JOB);
        MachineJob job = job(d);
        long stored = EnergySpec.stored(d);
        long left = elapsed;
        boolean worked = false;
        DeviceState stop = DeviceState.NO_INPUT;
        while (left > 0) {
            UtilRecipe recipe = job == null ? null : recipes.get().byId(job.recipe()).orElse(null);
            if (recipe == null || affordable(d, recipe, 1) == 0) {
                // Nada en marcha, o la receta ya no existe, o se llevaron lo que se procesaba: no se gasta ningún ítem
                Start s = start(d);
                job = s.job;
                if (job == null) {
                    stop = s.stop;
                    break;
                }
                recipe = recipes.get().byId(job.recipe()).orElseThrow();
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
            if (!finish(d, recipe, job.operations())) {
                stop = DeviceState.OUTPUT_FULL;
                break;
            }
            job = null;
        }
        EnergySpec.setStored(d, stored);
        String after = job == null ? null : job.encode();
        if (!Objects.equals(before, after)) d.data(JOB, after);
        DeviceState next = worked ? DeviceState.PROCESSING : stop;
        if (d.state() != next) d.setState(next);
        push.accept(d);
    }

    /** La operación que empieza, o por qué no empieza ninguna. */
    private record Start(MachineJob job, DeviceState stop) {}

    /** La primera receta que se puede hacer entera, mirando las ranuras en orden. */
    private Start start(DeviceView d) {
        Upgrades up = null;
        DeviceState stop = DeviceState.NO_INPUT;
        Set<String> seen = new HashSet<>();
        for (int i = INPUT; i < INPUT + spec.inputSlots(); i++) {
            String key = items.get().keyOf(d.items().get(i));
            if (key == null || !seen.add(key)) continue; // otra ranura con lo mismo da el mismo resultado
            for (UtilRecipe r : recipes.get().of(id())) {
                if (r.inputs().stream().noneMatch(p -> p.key().equals(key))) continue;
                if (up == null) up = upgrades(d);
                int wanted = affordable(d, r, up.operations());
                if (wanted == 0) continue;
                int operations = fitting(d, r, wanted);
                if (operations == 0) {
                    stop = DeviceState.OUTPUT_FULL;
                    continue;
                }
                return new Start(new MachineJob(r.id(), operations, up.duration(r.ticks()),
                        up.perTick(r.energy(), r.ticks()) * operations, 0), null);
            }
        }
        return new Start(null, stop);
    }

    private Upgrades upgrades(DeviceView d) {
        List<String> ids = new ArrayList<>();
        for (int i = UPGRADE; i < UPGRADE + UPGRADES; i++) ids.add(items.get().keyOf(d.items().get(i)));
        return Upgrades.of(ids);
    }

    /** Cuántas veces alcanzan las entradas, como mucho {@code max}. */
    private int affordable(DeviceView d, UtilRecipe r, int max) {
        int out = max;
        for (Part p : r.inputs()) {
            int have = 0;
            for (int i = INPUT; i < INPUT + spec.inputSlots(); i++) {
                ItemStack s = d.items().get(i);
                if (p.key().equals(items.get().keyOf(s))) have += s.getAmount();
            }
            out = Math.min(out, have / p.amount());
        }
        return out;
    }

    /** Cuántas caben en la salida, como mucho {@code max}; 0 también si la salida no se puede crear. */
    private int fitting(DeviceView d, UtilRecipe r, int max) {
        if (!fits(d, r, 1)) return 0; // lo primero: una máquina llena pasa por aquí en cada tick
        int n = max;
        while (n > 1 && !fits(d, r, n)) n--;
        return n;
    }

    private boolean fits(DeviceView d, UtilRecipe r, int operations) {
        List<ItemStack> out = outputs(r, operations);
        return !out.isEmpty() && inventory(d).insertAll(out, OUTPUT, OUTPUT + spec.outputSlots(), true);
    }

    private List<ItemStack> outputs(UtilRecipe r, int operations) {
        return items.get().outputs(new Part(r.output().key(), r.output().amount() * operations));
    }

    /** Cambia las entradas por la salida; falso, sin tocar nada, si no cabe. */
    private boolean finish(DeviceView d, UtilRecipe r, int planned) {
        int operations = affordable(d, r, planned);
        List<ItemStack> out = outputs(r, operations);
        if (out.isEmpty() || !inventory(d).insertAll(out, OUTPUT, OUTPUT + spec.outputSlots(), false)) return false;
        ItemHandler inv = d.items();
        for (Part p : r.inputs()) {
            int left = p.amount() * operations;
            for (int i = INPUT; i < INPUT + spec.inputSlots() && left > 0; i++) {
                if (p.key().equals(items.get().keyOf(inv.get(i)))) left -= inv.extract(i, left, false).getAmount();
            }
        }
        d.markDirty();
        return true;
    }

    private static DeviceInventory inventory(DeviceView d) {
        return (DeviceInventory) d.items(); // la base crea todos los dispositivos
    }
}
