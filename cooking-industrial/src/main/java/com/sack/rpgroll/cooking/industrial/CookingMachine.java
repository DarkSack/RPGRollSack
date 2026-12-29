package com.sack.rpgroll.cooking.industrial;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.plan.CookPlan;
import com.sack.rpgroll.cooking.station.AutoCook;
import com.sack.rpgroll.cooking.station.Kitchen;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.machine.MachineJob;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.machine.Upgrades;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Una máquina con energía que hace las recetas de unas estaciones de Cooking, menos las que hay que aprender y las que piden más
 * de seis cosas distintas, que no le caben. El menú, las caras y el paso de ítems los pone la base, porque su inventario es el de {@link WorkMachine}. Como en {@link MachineType}, los
 * ingredientes se gastan al terminar, junto con la salida: nunca hay nada fuera del inventario.
 */
final class CookingMachine implements WorkMachine {

    static final String WATER = "water";
    static final String MILK = "milk";
    static final int INPUTS = 6;
    private static final int OUTPUTS = 6;
    private static final long BUCKET = 1000;
    /** Medidas de un cubo. */
    private static final int MEASURES = 3;
    /** La clave y el formato con que {@link MachineType#job} lee la operación en marcha: así el menú de la base enseña el progreso. */
    private static final String JOB = "job";

    /**
     * Lo que pone la base.
     *
     * @param key    el id de Utilities de un ítem, o null
     * @param fluid  el líquido que lleva un cubo
     * @param bucket un cubo vacío
     * @param push   saca lo terminado por las caras de salida
     */
    record Base(Function<ItemStack, String> key, Function<ItemStack, Optional<String>> fluid, Supplier<ItemStack> bucket, Consumer<DeviceView> push) {
    }

    /** Las recetas de esta máquina y lo que gastan, de una lectura de los YAML. */
    private record Book(Kitchen from, List<Recipe> recipes, Set<ItemRef> used) {
    }

    /**
     * Lo que se cocinaría ahora.
     *
     * @param taken cuántos salen de cada entrada
     */
    private record Batch(int operations, int[] taken, List<ItemStack> out) {
    }

    private final MachineDef def;
    private final EnergySpec energy;
    private final List<TankSpec> tanks;
    private final Supplier<Optional<Kitchen>> kitchen;
    private final BiConsumer<UUID, Recipe> cooked;
    private final Base base;
    private Book book;

    /**
     * @param kitchen se pide en cada uso: cambia al recargar Cooking
     * @param cooked  por cada tanda acabada, con el dueño
     */
    CookingMachine(MachineDef def, Supplier<Optional<Kitchen>> kitchen, BiConsumer<UUID, Recipe> cooked, Base base) {
        this.def = def;
        this.energy = new EnergySpec(def.capacity(), def.transfer(), 0, EnergyRole.CONSUMER, 0);
        long room = def.wet() ? 4 * BUCKET : 0;
        // Los cuatro de siempre: el menú de máquina mira las cuatro casillas.
        this.tanks = List.of(new TankSpec(FluidRole.INPUT, room), new TankSpec(FluidRole.INPUT, room), new TankSpec(FluidRole.OUTPUT, 0),
                new TankSpec(FluidRole.OUTPUT, 0));
        this.kitchen = kitchen;
        this.cooked = cooked;
        this.base = base;
    }

    @Override
    public String id() {
        return def.id();
    }

    @Override
    public int tier() {
        return def.tier();
    }

    @Override
    public int inputSlots() {
        return INPUTS;
    }

    @Override
    public int outputSlots() {
        return OUTPUTS;
    }

    @Override
    public int tickInterval() {
        return 10;
    }

    @Override
    public boolean essential() {
        return false;
    }

    @Override
    public EnergySpec energy() {
        return energy;
    }

    @Override
    public List<TankSpec> tanks() {
        return tanks;
    }

    @Override
    public boolean wet() {
        return def.wet();
    }

    /** El agua, en el primero; la leche, en el segundo. */
    @Override
    public boolean acceptsFluid(DeviceView d, int tank, String fluid) {
        return tank == 0 && WATER.equals(fluid) || tank == 1 && MILK.equals(fluid);
    }

    @Override
    public String model(DeviceState s) {
        return s == DeviceState.PROCESSING ? itemModel() + "_on" : null;
    }

    @Override
    public String menu() {
        return "machine_" + def.id();
    }

    private Optional<Book> book() {
        Kitchen now = kitchen.get().orElse(null);
        if (now == null) {
            return Optional.empty();
        }
        if (book == null || book.from() != now) {
            // Con lo mismo dentro, antes la que gasta más cosas: con harina y agua sola no se haría nunca lo que además lleva huevo.
            List<Recipe> recipes = def.stations().stream().sorted().flatMap(k -> now.content().recipesAt(k).stream())
                    .filter(r -> r.unlock() == null && CookPlan.costs(r).size() <= INPUTS && now.items().create(r.output(), 1).isPresent())
                    .sorted(Comparator.comparingInt((Recipe r) -> -CookPlan.costs(r).size()).thenComparing(Recipe::id)).toList();
            book = new Book(now, recipes, recipes.stream().flatMap(r -> CookPlan.costs(r).stream()).flatMap(p -> p.options().stream())
                    .collect(Collectors.toUnmodifiableSet()));
        }
        return Optional.of(book);
    }

    private static boolean input(int slot) {
        return slot >= MachineType.INPUT && slot < MachineType.INPUT + INPUTS;
    }

    private static boolean upgrade(int slot) {
        return slot >= MachineType.UPGRADE && slot < MachineType.UPGRADE + MachineType.UPGRADES;
    }

    @Override
    public boolean accepts(DeviceView d, int slot, ItemStack item) {
        if (slot == MachineType.BUCKET_IN) {
            return wet() && base.fluid().apply(item).filter(f -> f.equals(WATER) || f.equals(MILK)).isPresent();
        }
        if (upgrade(slot)) {
            String key = base.key().apply(item);
            return key != null && Upgrades.IDS.contains(key);
        }
        return input(slot) && book().filter(b -> b.from().matcher().ref(item).filter(b.used()::contains).isPresent()).isPresent();
    }

    /**
     * Por tubería llega de todo: solo entra lo que alguna receta, o la elegida, usa junto con lo que ya hay, y sin quitarle el sitio a lo
     * que le falta.
     */
    @Override
    public IntPredicate pipeSlots(DeviceView d, ItemStack item) {
        IntPredicate usual = WorkMachine.super.pipeSlots(d, item);
        Book b = book().orElse(null);
        ItemRef ref = b == null ? null : b.from().matcher().ref(item).filter(b.used()::contains).orElse(null);
        if (ref == null) {
            return usual; // un cubo
        }
        ItemRef[] there = refs(d, b);
        Set<ItemRef> inside = inside(there);
        int free = (int) Arrays.stream(there).filter(Objects::isNull).count();
        Recipe pick = picked(d);
        // Los huecos que sobrarían con todo lo de la receta dentro; -1, ninguna lo usa junto con lo que hay.
        long spare = (pick == null ? b.recipes() : List.of(pick)).stream().map(CookPlan::costs)
                .filter(costs -> costs.stream().anyMatch(p -> p.accepts(ref)) && inside.stream().allMatch(i -> costs.stream().anyMatch(p -> p.accepts(i))))
                .mapToLong(costs -> free - costs.stream().filter(p -> !p.accepts(ref) && inside.stream().noneMatch(p::accepts)).count()).max().orElse(-1);
        int hole = spare > 0 && (!inside.contains(ref) || lonely(d, b, ref)) ? Arrays.asList(there).indexOf(null) : -1;
        return i -> spare >= 0 && input(i) && (ref.equals(there[i]) || i == hole);
    }

    /** Si lo que hay de eso no llega para una tanda de ninguna receta: de otra calidad no se apila, y se quedaría esperando. */
    private boolean lonely(DeviceView d, Book b, ItemRef ref) {
        int have = have(d, b).getOrDefault(ref, 0);
        Recipe pick = picked(d);
        return (pick == null ? b.recipes() : List.of(pick)).stream().flatMap(r -> CookPlan.costs(r).stream()).filter(p -> p.accepts(ref))
                .mapToInt(Part::amount).max().orElse(0) > have;
    }

    private static Set<ItemRef> inside(ItemRef[] refs) {
        Set<ItemRef> out = new HashSet<>(Arrays.asList(refs));
        out.remove(null);
        return out;
    }

    /** Qué es lo de cada entrada; null, nada o algo que no vale (una comida que se pasó dentro). */
    private static ItemRef[] refs(DeviceView d, Book b) {
        ItemRef[] out = new ItemRef[INPUTS];
        for (int i = 0; i < INPUTS; i++) {
            ItemStack item = d.items().get(MachineType.INPUT + i);
            out[i] = item.getAmount() == 0 ? null : b.from().matcher().ref(item).orElse(null);
        }
        return out;
    }

    private static Map<ItemRef, Integer> have(DeviceView d, Book b) {
        ItemRef[] refs = refs(d, b);
        Map<ItemRef, Integer> out = new HashMap<>();
        for (int i = 0; i < INPUTS; i++) {
            if (refs[i] != null) {
                out.merge(refs[i], d.items().get(MachineType.INPUT + i).getAmount(), Integer::sum);
            }
        }
        return out;
    }

    @Override
    public void tick(DeviceView d, long elapsed) {
        Book b = book().orElse(null);
        if (b == null) {
            return;
        }
        if (wet()) {
            pour(d);
        }
        String before = d.data(JOB);
        MachineJob job = MachineType.job(d);
        long stored = EnergySpec.stored(d);
        long left = elapsed;
        boolean worked = false;
        DeviceState stop = DeviceState.NO_INPUT;
        while (left > 0) {
            String doing = job == null ? null : job.recipe();
            Recipe recipe = b.recipes().stream().filter(r -> r.id().equals(doing)).findFirst().orElse(null);
            if (recipe == null || selections(d, b, recipe, 1).isEmpty()) { // nada en marcha, o se llevaron lo que se cocinaba
                job = null;
                recipe = null;
                Upgrades up = upgrades(d);
                for (Recipe r : wanted(d, b)) {
                    Batch batch = batch(d, b, r, up.operations());
                    if (batch == null) {
                        continue;
                    }
                    if (batch.operations() == 0) {
                        stop = DeviceState.OUTPUT_FULL;
                        continue;
                    }
                    int ticks = Math.max(1, (int) Math.ceil(r.ticks() / def.speed()));
                    job = new MachineJob(r.id(), batch.operations(), up.duration(ticks), up.perTick(def.energy() * ticks, ticks) * batch.operations(), 0);
                    recipe = r;
                    break;
                }
                if (job == null) {
                    break;
                }
            }
            int n = (int) Math.min(left, job.duration() - job.progress());
            if (job.perTick() > 0) {
                n = (int) Math.min(n, stored / job.perTick());
            }
            if (n > 0) {
                stored -= n * job.perTick();
                left -= n;
                job = new MachineJob(job.recipe(), job.operations(), job.duration(), job.perTick(), job.progress() + n);
                worked = true;
            }
            if (job.progress() < job.duration()) {
                stop = DeviceState.NO_ENERGY; // solo cuenta si no avanzó nada
                break;
            }
            if (!finish(d, b, recipe, job.operations())) {
                stop = DeviceState.OUTPUT_FULL;
                break;
            }
            job = null;
        }
        EnergySpec.setStored(d, stored);
        String after = job == null ? null
                : job.recipe() + "|" + job.operations() + "|" + job.duration() + "|" + job.perTick() + "|" + job.progress();
        if (!Objects.equals(before, after)) {
            d.data(JOB, after);
        }
        DeviceState next = worked ? DeviceState.PROCESSING : stop;
        if (d.state() != next) {
            d.setState(next);
        }
        base.push().accept(d);
    }

    /** Vacía el cubo de su ranura si cabe entero y hay sitio para el vacío. */
    private void pour(DeviceView d) {
        ItemStack item = d.items().get(MachineType.BUCKET_IN);
        String fluid = item.getAmount() == 0 ? null : base.fluid().apply(item).orElse(null);
        if (fluid == null || d.fluids().fill(fluid, BUCKET, true) < BUCKET
                || !inventory(d).insertAll(List.of(base.bucket().get()), MachineType.BUCKET_OUT, MachineType.BUCKET_OUT + 1, false)) {
            return;
        }
        d.fluids().fill(fluid, BUCKET, false);
        d.items().extract(MachineType.BUCKET_IN, 1, false);
        d.markDirty();
    }

    private Collection<Recipe> wanted(DeviceView d, Book b) {
        Recipe pick = picked(d);
        if (pick != null) {
            return List.of(pick);
        }
        Set<ItemRef> inside = inside(refs(d, b));
        return b.recipes().stream().filter(r -> CookPlan.costs(r).stream().allMatch(p -> inside.stream().anyMatch(p::accepts))).toList();
    }

    /** Lo que gastaría cada tanda, como mucho {@code max}. */
    private List<Map<ItemRef, Integer>> selections(DeviceView d, Book b, Recipe r, int max) {
        long most = Math.min(max, Math.min(times(d, 0, r.water()), times(d, 1, r.milk())));
        return most == 0 ? List.of() : CookPlan.selections(r, have(d, b), (int) most);
    }

    private static long times(DeviceView d, int tank, int measures) {
        return measures == 0 ? Integer.MAX_VALUE : d.fluids().amount(tank) / mB(measures);
    }

    /** Hacia arriba: un cubo da justo tres medidas de una vez. */
    static long mB(int measures) {
        return Math.ceilDiv(measures * BUCKET, MEASURES);
    }

    /** Lo que se puede cocinar y cabe; null si falta algo, y sin tandas si lo que no hay es sitio. */
    private Batch batch(DeviceView d, Book b, Recipe r, int max) {
        List<Map<ItemRef, Integer>> uses = selections(d, b, r, max);
        if (uses.isEmpty()) {
            return null;
        }
        ItemRef[] refs = refs(d, b);
        int[] taken = new int[INPUTS];
        List<ItemStack> out = new ArrayList<>();
        int done = 0;
        for (Map<ItemRef, Integer> use : uses) {
            int[] now = taken.clone();
            List<ItemStack> made = new ArrayList<>(out);
            made.addAll(AutoCook.results(b.from(), r, take(d, refs, now, use)));
            if (!inventory(d).insertAll(made, MachineType.OUTPUT, MachineType.OUTPUT + OUTPUTS, true)) {
                break;
            }
            taken = now;
            out = made;
            done++;
        }
        return new Batch(done, taken, out);
    }

    private static List<ItemStack> take(DeviceView d, ItemRef[] refs, int[] taken, Map<ItemRef, Integer> use) {
        List<ItemStack> out = new ArrayList<>();
        use.forEach((ref, amount) -> {
            int left = amount;
            for (int i = 0; i < INPUTS && left > 0; i++) {
                ItemStack item = ref.equals(refs[i]) ? d.items().get(MachineType.INPUT + i) : null;
                int n = item == null ? 0 : Math.min(left, item.getAmount() - taken[i]);
                if (n > 0) {
                    item.setAmount(n); // get da una copia
                    out.add(item);
                    taken[i] += n;
                    left -= n;
                }
            }
        });
        return out;
    }

    /** Cambia las entradas por la salida; falso, sin tocar nada, si no cabe lo que se empezó. */
    private boolean finish(DeviceView d, Book b, Recipe r, int operations) {
        Batch batch = batch(d, b, r, operations);
        // Si quitaron parte de lo que había, sale lo que quede; si no cabe entero, espera.
        if (batch == null || batch.operations() < Math.min(operations, selections(d, b, r, operations).size())
                || !inventory(d).insertAll(batch.out(), MachineType.OUTPUT, MachineType.OUTPUT + OUTPUTS, false)) {
            return false;
        }
        for (int i = 0; i < INPUTS; i++) {
            if (batch.taken()[i] > 0) {
                d.items().extract(MachineType.INPUT + i, batch.taken()[i], false);
            }
        }
        if (r.water() > 0) {
            d.fluids().drain(0, mB(r.water()) * batch.operations(), false);
        }
        if (r.milk() > 0) {
            d.fluids().drain(1, mB(r.milk()) * batch.operations(), false);
        }
        d.markDirty();
        for (int i = 0; i < batch.operations(); i++) {
            cooked.accept(d.owner(), r);
        }
        return true;
    }

    private Upgrades upgrades(DeviceView d) {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < MachineType.UPGRADES; i++) {
            ItemStack item = d.items().get(MachineType.UPGRADE + i);
            ids.add(item.getAmount() == 0 ? null : base.key().apply(item));
        }
        return Upgrades.of(ids);
    }

    /** La receta elegida; null = automática. */
    private Recipe picked(DeviceView d) {
        String id = d.data(MachineType.PICK);
        return id == null ? null : book().flatMap(b -> b.recipes().stream().filter(r -> r.id().equals(id)).findFirst()).orElse(null);
    }

    /** Las que gastan todo lo que hay dentro o, si no hay ninguna, algo de lo que hay. */
    private List<Recipe> options(DeviceView d) {
        Book b = book().orElse(null);
        Set<ItemRef> inside = b == null ? Set.of() : inside(refs(d, b));
        if (inside.isEmpty()) {
            return List.of();
        }
        List<Recipe> any = b.recipes().stream().filter(r -> CookPlan.costs(r).stream().anyMatch(p -> inside.stream().anyMatch(p::accepts))).toList();
        List<Recipe> all = any.stream().filter(r -> inside.stream().allMatch(i -> CookPlan.costs(r).stream().anyMatch(p -> p.accepts(i)))).toList();
        return all.isEmpty() ? any : all;
    }

    @Override
    public boolean canPick(DeviceView d) {
        return picked(d) != null || !options(d).isEmpty();
    }

    @Override
    public Component picked(DeviceView d, Function<UtilRecipe, Component> recipe) {
        Recipe pick = picked(d);
        return pick == null ? null : kitchen.get().flatMap(k -> k.items().create(pick.output(), 1)).map(ItemStack::effectiveName)
                .orElseGet(() -> Component.text(pick.id()));
    }

    @Override
    public void pick(DeviceView d, int step) {
        List<Recipe> options = options(d);
        Recipe pick = picked(d);
        int next = Math.floorMod((pick == null ? 0 : options.indexOf(pick) + 1) + step, options.size() + 1);
        d.data(MachineType.PICK, next == 0 ? null : options.get(next - 1).id());
    }

    private static DeviceInventory inventory(DeviceView d) {
        return (DeviceInventory) d.items(); // la base crea todos los dispositivos
    }
}
