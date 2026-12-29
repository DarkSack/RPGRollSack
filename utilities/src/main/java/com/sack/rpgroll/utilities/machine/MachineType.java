package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.ItemHandler;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.multiblock.Body;
import com.sack.rpgroll.utilities.multiblock.Multiblocks;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.fluid.Buckets;
import com.sack.rpgroll.utilities.fluid.FluidTanks;
import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/**
 * Toda máquina de recetas. Los ingredientes se gastan al terminar, junto con la salida: en ningún momento hay ítems fuera
 * del inventario, y lo único más que se guarda es la operación en marcha ({@link MachineJob}).
 */
public final class MachineType implements WorkMachine {
    public static final int INPUT = 0;
    public static final int OUTPUT = 6;
    public static final int UPGRADE = 12;
    public static final int UPGRADES = 4;
    /** Ranuras de cubo: el que se vacía o se llena, y donde queda. */
    public static final int BUCKET_IN = 16;
    public static final int BUCKET_OUT = 17;
    /** El id de la receta que eligió el dueño entre las {@link #options}; sin él, la primera que se pueda hacer. */
    public static final String PICK = "pick";
    static final String JOB = "job";

    private final MachineSpec spec;
    private final EnergySpec energy;
    private final Supplier<MachineRecipes> recipes;
    private final Supplier<RecipeItems> items;
    private final Consumer<DeviceView> push;
    private final Supplier<BlockLook> look;
    private final Supplier<FluidsConfig> fluids;
    private final Supplier<RandomGenerator> random;
    private final boolean wet; // si tiene algún depósito que se vea
    private final boolean strict;
    private final Body body;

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
        this(spec, energy, recipes, items, push, look, () -> FluidsConfig.NONE, RandomGenerator::getDefault);
    }

    /**
     * @param fluids los de fluids.yml, para los cubos; se pide en cada uso
     * @param random la suerte de las salidas extra
     */
    public MachineType(MachineSpec spec, EnergyConfig energy, Supplier<MachineRecipes> recipes, Supplier<RecipeItems> items,
                       Consumer<DeviceView> push, Supplier<BlockLook> look, Supplier<FluidsConfig> fluids,
                       Supplier<RandomGenerator> random) {
        this(spec, energy, recipes, items, push, look, fluids, random, false);
    }

    /** @param strict con una receta elegida solo hace esa, y se elige entre todas las que gastan lo que hay dentro */
    public MachineType(MachineSpec spec, EnergyConfig energy, Supplier<MachineRecipes> recipes, Supplier<RecipeItems> items,
                       Consumer<DeviceView> push, Supplier<BlockLook> look, Supplier<FluidsConfig> fluids,
                       Supplier<RandomGenerator> random, boolean strict) {
        this(spec, energy, recipes, items, push, look, fluids, random, strict, null);
    }

    /** @param body su forma si es de varios bloques, o null */
    public MachineType(MachineSpec spec, EnergyConfig energy, Supplier<MachineRecipes> recipes, Supplier<RecipeItems> items,
                       Consumer<DeviceView> push, Supplier<BlockLook> look, Supplier<FluidsConfig> fluids,
                       Supplier<RandomGenerator> random, boolean strict, Body body) {
        this.body = body;
        this.strict = strict;
        EnergyConfig.Tier t = energy.tier(spec.tier());
        this.spec = spec;
        this.energy = new EnergySpec(t.capacity(), t.transfer(), 0, EnergyRole.CONSUMER, 0);
        this.recipes = recipes;
        this.items = items;
        this.push = push;
        this.look = look;
        this.fluids = fluids;
        this.wet = spec.tanks().stream().anyMatch(k -> k.capacity() > 0);
        this.random = random;
    }

    public MachineSpec spec() { return spec; }

    /** Operaciones a la vez sin mejoras. */
    private int batch() { return body == null ? 1 : body.batch(); }

    /** Su forma si es de varios bloques; null si es de uno. */
    public Body body() { return body; }

    /** La operación en marcha, o null. */
    public static MachineJob job(DeviceView d) { return MachineJob.decode(d.data(JOB)); }

    @Override public String id() { return spec.id(); }
    @Override public int tier() { return spec.tier(); }
    @Override public int inputSlots() { return spec.inputSlots(); }
    @Override public int outputSlots() { return spec.outputSlots(); }
    /** De varios bloques, como sus piezas: con una rejilla se vería a través del modelo grande. */
    @Override public Material carrier() { return body == null ? WorkMachine.super.carrier() : Material.BARRIER; }
    @Override public int tickInterval() { return 10; }
    @Override public boolean essential() { return false; }
    @Override public EnergySpec energy() { return energy; }
    @Override public List<TankSpec> tanks() { return spec.tanks(); }

    /** Los de entrada, solo lo que pide alguna receta; los de salida los llena la máquina. */
    @Override public boolean acceptsFluid(DeviceView d, int tank, String fluid) {
        if (spec.tanks().get(tank).role() != FluidRole.INPUT) return true;
        Turn.Held held = Turn.held(d);
        return held == null ? recipes.get().fluids(id()).contains(fluid) : asks(held, fluid);
    }

    /** Si la receta de un pedido gasta ese líquido. */
    private boolean asks(Turn.Held held, String fluid) {
        return recipe(held.recipe()).filter(r -> liquids(r).contains(fluid)).isPresent();
    }

    /** Lo que pide o da alguna de sus recetas. */
    @Override public boolean usesFluid(DeviceView d, String fluid) {
        return wet && (recipes.get().fluids(id()).contains(fluid)
                || recipes.get().of(id()).stream().anyMatch(r -> r.fluidOutputs().containsKey(fluid)));
    }

    @Override public String model(DeviceState s) {
        return s == DeviceState.PROCESSING ? look.get().modelOn() : null;
    }
    @Override public String itemModel() { return look.get().model(); }

    /** Si, montada, un modelo grande sustituye a sus piezas. */
    public boolean big() { return body != null && body.hidePieces() && look.get().whole() != null; }

    /** El modelo de una de varios bloques: el conjunto solo si está montada. Con arte del conjunto, suelta nunca trabaja. */
    public String shown(DeviceView d) {
        BlockLook l = look.get();
        boolean on = d.state() == DeviceState.PROCESSING;
        if (d.data(Multiblocks.WHOLE) != null && big()) return on ? l.modelOn() : l.whole();
        return on && l.whole() == null ? l.modelOn() : l.model();
    }

    @Override public boolean wet() { return wet; } // se pregunta en cada tick

    @Override public String menu() { return look.get().menu(); }

    /** Entradas: lo que gasta alguna receta. Mejoras: solo mejoras. La salida la llena la máquina, sin este filtro. */
    @Override
    public boolean accepts(DeviceView d, int slot, ItemStack item) {
        if (slot == BUCKET_IN) return wet && Turn.held(d) == null && Buckets.accepts(d, item, fluids.get(), items.get()); // seca: sin mirar el ítem
        boolean upgrade = slot >= UPGRADE && slot < UPGRADE + UPGRADES;
        if (!upgrade && slot >= INPUT + spec.inputSlots()) return false; // antes de mirar el ítem: pasa por todas las ranuras
        if (!upgrade && Turn.held(d) != null) return false; // sus entradas son del pedido
        String key = items.get().keyOf(item);
        if (key == null) return false;
        if (upgrade) return Upgrades.IDS.contains(key);
        if (!recipes.get().ingredients(id()).contains(key)) return false;
        // Reciclar una pieza con nombre o encantamientos los perdería
        if (recipes.get().recycled(id(), key) && !items.get().clean(item, key)) return false;
        if (!spec.oneSlotPerIngredient()) return true;
        for (int i = INPUT; i < INPUT + spec.inputSlots(); i++) {
            if (i != slot && key.equals(items.get().keyOf(d.items().get(i)))) return false;
        }
        return true;
    }

    /**
     * Por tubería llega de todo y sin orden: un ingrediente que necesita otros solo entra si alguna receta lo usa junto con
     * lo que ya hay, y en una sola ranura, para que siempre quepan los que faltan. Lo que se procesa solo entra como siempre.
     */
    @Override public IntPredicate pipeSlots(DeviceView d, ItemStack item) {
        IntPredicate usual = WorkMachine.super.pipeSlots(d, item);
        String key = items.get().keyOf(item);
        if (key == null || !recipes.get().ingredients(id()).contains(key)) return usual; // un cubo
        List<UtilRecipe> all = candidates(d);
        if (all.stream().anyMatch(r -> r.inputs().size() == 1 && uses(r, key) && fits(d, r, all))) return usual;
        Set<String> waiting = waiting(d, all);
        if (all.stream().noneMatch(r -> uses(r, key) && waiting.stream().allMatch(k -> uses(r, k)) && fits(d, r, all))) return i -> false;
        int hole = -1;
        for (int i = INPUT; i < INPUT + spec.inputSlots(); i++) {
            String there = items.get().keyOf(d.items().get(i));
            if (key.equals(there)) {
                int only = i;
                return s -> s == only;
            }
            if (there == null && hole < 0 && d.items().get(i).getAmount() == 0) hole = i;
        }
        int only = hole;
        return s -> s == only;
    }

    /**
     * Uno que alguna receta gasta solo, siempre. Los demás, si alguna los usa junto con lo que hay dentro. Vacía, solo si no
     * cabe duda de cuál hará falta: si no, el primero que llega ocuparía el depósito y lo de las otras recetas no entraría nunca.
     */
    @Override public boolean pipeFluid(DeviceView d, String fluid) {
        Turn.Held held = Turn.held(d);
        if (held != null) return asks(held, fluid);
        if (fluids(d).inInputs(fluid) > 0) return true;
        List<UtilRecipe> all = candidates(d);
        if (alone(all, fluid)) return true;
        Set<String> inside = have(d).keySet();
        Set<String> waiting = waiting(d, all);
        boolean sure = !inside.isEmpty() || elected(d) || inputTanks() >= recipes.get().fluids(id()).size()
                || all.stream().map(MachineType::liquids).allMatch(l -> l.isEmpty() || l.contains(fluid));
        return sure && all.stream().anyMatch(r -> liquids(r).contains(fluid) && waiting.stream().allMatch(k -> uses(r, k)) && fits(d, r, all)
                && (r.free() || inside.isEmpty() || elected(d) || inside.stream().anyMatch(k -> uses(r, k))));
    }

    /** Si con una receta elegida no cuentan las demás. */
    private boolean elected(DeviceView d) {
        UtilRecipe pick = picked(d);
        return pick != null && (strict || !pick.free());
    }

    /** Las recetas que puede llegar a hacer con lo que le traigan. */
    private List<UtilRecipe> candidates(DeviceView d) {
        if (elected(d)) return List.of(picked(d));
        List<UtilRecipe> free = choices(d);
        if (free.isEmpty()) return recipes.get().of(id());
        List<UtilRecipe> out = new ArrayList<>(recipes.get().of(id()));
        out.addAll(free);
        return out;
    }

    /** Lo de dentro que espera a otro ingrediente; con una receta elegida, solo importa ella. */
    private Set<String> waiting(DeviceView d, List<UtilRecipe> all) {
        Set<String> out = new java.util.HashSet<>(elected(d) ? Set.of() : have(d).keySet());
        out.removeIf(k -> all.stream().anyMatch(r -> r.inputs().size() == 1 && uses(r, k))); // se irán solos
        return out;
    }

    /** Si los líquidos que le faltan a esa receta tienen depósito: uno vacío o con algo que se gasta solo. */
    private boolean fits(DeviceView d, UtilRecipe r, List<UtilRecipe> all) {
        Set<String> need = liquids(r);
        if (need.isEmpty()) return true;
        FluidTanks tanks = fluids(d);
        int room = 0;
        for (int i = 0; i < tanks.size(); i++) {
            if (tanks.role(i) != FluidRole.INPUT || tanks.capacity(i) == 0) continue;
            String there = tanks.fluid(i);
            if (there != null && need.remove(there)) continue;
            if (there == null || alone(all, there)) room++;
        }
        return need.size() <= room;
    }

    private int inputTanks() {
        return (int) spec.tanks().stream().filter(t -> t.role() == FluidRole.INPUT && t.capacity() > 0).count();
    }

    /** Si alguna receta gasta ese líquido sin necesitar nada más. */
    private static boolean alone(List<UtilRecipe> all, String fluid) {
        return all.stream().anyMatch(r -> r.free() && r.catalyst().isEmpty() && r.fluidInputs().keySet().equals(Set.of(fluid)));
    }

    /** Los que tiene que haber dentro, se gasten o no. */
    private static Set<String> liquids(UtilRecipe r) {
        Set<String> out = new java.util.HashSet<>(r.fluidInputs().keySet());
        out.addAll(r.catalyst().keySet());
        return out;
    }

    private static boolean uses(UtilRecipe r, String key) {
        for (Part p : r.inputs()) if (p.key().equals(key)) return true;
        return false;
    }

    @Override
    public void tick(DeviceView d, long elapsed) {
        Device self = (Device) d; // la base crea todos los dispositivos
        if (!self.usable()) { // le falta algo: no gasta, no avanza y no pasa nada a sus vecinas
            DeviceState stopped = self.standing == Device.Standing.INCOMPLETE ? DeviceState.INCOMPLETE : DeviceState.OFF;
            if (d.state() != stopped) d.setState(stopped);
            return;
        }
        if (wet) Buckets.transfer(d, BUCKET_IN, BUCKET_OUT, fluids.get(), items.get());
        String before = d.data(JOB);
        MachineJob job = job(d);
        if (job != null && job.operations() > batch() * Upgrades.MAX_OPERATIONS) job = null; // no pudo empezarla ella
        long stored = EnergySpec.stored(d);
        long left = elapsed;
        boolean worked = false;
        DeviceState stop = DeviceState.NO_INPUT;
        while (left > 0) {
            UtilRecipe recipe = job == null ? null : recipes.get().byId(job.recipe()).orElse(null);
            if (recipe == null || affordable(d, recipe, 1, have(d)) == 0) {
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
        UtilRecipe pick = picked(d);
        Map<String, Integer> have = have(d);
        Turn.Held turn = Turn.of(d).orElse(null);
        if (turn != null && turn.phase() == Turn.Phase.HELD) {
            UtilRecipe r = turn.todo() == 0 ? null : recipe(turn.recipe()).orElse(null);
            return r == null ? new Start(null, stop) : attempt(d, r, upgrades(d), have, turn.todo());
        }
        // Lo que no gasta ítems no se acaba nunca: si le pidieron el turno, no lo empieza
        if (strict && pick != null) return turn != null && pick.free() ? new Start(null, stop) : attempt(d, pick, upgrades(d), have, Long.MAX_VALUE);
        List<UtilRecipe> rivals = pick == null || pick.free() ? List.of() : recipes.get().variants(pick);
        for (String key : have.keySet()) {
            for (UtilRecipe r : recipes.get().of(id())) {
                if (r.inputs().stream().noneMatch(p -> p.key().equals(key))) continue;
                if (r != pick && rivals.contains(r)) continue; // con lo mismo se eligió otra
                if (up == null) up = upgrades(d);
                Start s = attempt(d, r, up, have, Long.MAX_VALUE);
                if (s.job != null) return s;
                if (s.stop == DeviceState.OUTPUT_FULL) stop = s.stop;
            }
        }
        for (UtilRecipe r : turn == null ? choices(d) : List.<UtilRecipe>of()) {
            if (up == null) up = upgrades(d);
            Start s = attempt(d, r, up, have, Long.MAX_VALUE);
            if (s.job != null) return s;
            if (s.stop == DeviceState.OUTPUT_FULL) stop = s.stop;
        }
        return new Start(null, stop);
    }

    private Start attempt(DeviceView d, UtilRecipe r, Upgrades up, Map<String, Integer> have, long most) {
        int wanted = affordable(d, r, (int) Math.min(most, up.operations() * batch()), have);
        if (wanted == 0) return new Start(null, DeviceState.NO_INPUT);
        int operations = fitting(d, r, wanted);
        if (operations == 0) return new Start(null, DeviceState.OUTPUT_FULL);
        return new Start(new MachineJob(r.id(), operations, up.duration(r.ticks()),
                up.perTick(r.energy(), r.ticks()) * operations, 0), null);
    }

    /** Las recetas sin ítems que puede empezar: la elegida por el dueño o, si no hay elección, todas en su orden. */
    private List<UtilRecipe> choices(DeviceView d) {
        List<UtilRecipe> free = recipes.get().free(id());
        UtilRecipe pick = picked(d);
        return pick == null || !pick.free() ? free : List.of(pick);
    }

    /**
     * La receta elegida; null = automática (sin elegir, o la elegida ya no existe o ya no tiene rival). Sigue elegida
     * aunque la entrada se vacíe o tenga otra cosa: solo decide entre las que gastan lo mismo que ella.
     */
    public UtilRecipe picked(DeviceView d) {
        String id = d.data(PICK);
        return id == null ? null : recipes.get().byId(id).filter(r -> r.station().equals(id())
                && (strict || r.free() || recipes.get().variants(r).size() > 1)).orElse(null);
    }

    @Override public boolean canPick(DeviceView d) { return picked(d) != null || !options(d).isEmpty(); }

    @Override public Component picked(DeviceView d, Function<UtilRecipe, Component> recipe) {
        UtilRecipe pick = picked(d);
        return pick == null ? null : recipe.apply(pick);
    }

    /** Entre qué se puede elegir ahora: lo que sale de lo que hay en la entrada, si da varias cosas, y las recetas sin ítems. */
    public List<UtilRecipe> options(DeviceView d) {
        if (strict) return strictOptions(d);
        Set<UtilRecipe> out = new java.util.LinkedHashSet<>();
        for (int i = INPUT; i < INPUT + spec.inputSlots(); i++) {
            String key = items.get().keyOf(d.items().get(i));
            if (key == null) continue;
            for (UtilRecipe r : recipes.get().of(id())) {
                if (r.inputs().stream().noneMatch(p -> p.key().equals(key))) continue;
                List<UtilRecipe> same = recipes.get().variants(r);
                if (same.size() > 1) out.addAll(same);
            }
        }
        out.addAll(recipes.get().free(id()));
        return List.copyOf(out);
    }

    /** Las que gastan todo lo que hay dentro o, si no hay ninguna, algo de lo que hay: cuanto más metes, menos salen. */
    private List<UtilRecipe> strictOptions(DeviceView d) {
        Set<String> inside = have(d).keySet();
        List<UtilRecipe> any = recipes.get().of(id()).stream()
                .filter(r -> r.inputs().stream().anyMatch(p -> inside.contains(p.key()))).toList();
        List<UtilRecipe> all = any.stream().filter(r -> inside.stream()
                .allMatch(k -> r.inputs().stream().anyMatch(p -> p.key().equals(k)))).toList();
        List<UtilRecipe> out = new ArrayList<>(all.isEmpty() ? any : all);
        out.addAll(recipes.get().free(id()));
        return out;
    }

    /**
     * Avanza {@code step} por automática y cada una de las {@link #options}, en círculo; sin ninguna, vuelve a automática.
     * Lo que ya está en marcha sigue.
     */
    @Override public void pick(DeviceView d, int step) {
        List<UtilRecipe> options = options(d);
        if (options.isEmpty() && d.data(PICK) == null) return;
        UtilRecipe pick = picked(d);
        int next = Math.floorMod((pick == null ? 0 : options.indexOf(pick) + 1) + step, options.size() + 1);
        d.data(PICK, next == 0 ? null : options.get(next - 1).id());
    }

    private Upgrades upgrades(DeviceView d) {
        List<String> ids = new ArrayList<>();
        for (int i = UPGRADE; i < UPGRADE + UPGRADES; i++) ids.add(items.get().keyOf(d.items().get(i)));
        return Upgrades.of(ids);
    }

    /** Cuánto hay de cada cosa en las entradas, en el orden de las ranuras. */
    private Map<String, Integer> have(DeviceView d) {
        Map<String, Integer> out = new java.util.LinkedHashMap<>();
        for (int i = INPUT; i < INPUT + spec.inputSlots(); i++) {
            ItemStack s = d.items().get(i);
            String key = items.get().keyOf(s);
            if (key != null) out.merge(key, s.getAmount(), Integer::sum);
        }
        return out;
    }

    /** Cuántas veces alcanzan las entradas, como mucho {@code max}. */
    private int affordable(DeviceView d, UtilRecipe r, int max, Map<String, Integer> have) {
        int out = max;
        for (Part p : r.inputs()) out = Math.min(out, have.getOrDefault(p.key(), 0) / p.amount());
        FluidTanks tanks = fluids(d);
        for (Map.Entry<String, Long> c : r.catalyst().entrySet()) {
            if (tanks.inInputs(c.getKey()) < c.getValue()) return 0; // tiene que estar, pero no se gasta
        }
        for (Map.Entry<String, Long> f : r.fluidInputs().entrySet()) {
            long left = tanks.inInputs(f.getKey()) - r.catalyst().getOrDefault(f.getKey(), 0L);
            out = (int) Math.min(out, left / f.getValue());
        }
        return out;
    }

    /** Cuántas caben en la salida, como mucho {@code max}; 0 también si la salida no se puede crear. */
    private int fitting(DeviceView d, UtilRecipe r, int max) {
        if (!fits(d, r, 1)) return 0; // lo primero: una máquina llena pasa por aquí en cada tick
        if (max == 1 || fits(d, r, max)) return max;
        int yes = 1;
        int no = max;
        while (no - yes > 1) { // por mitades: una grande hace hasta 256 a la vez
            int n = (yes + no) / 2;
            if (fits(d, r, n)) yes = n; else no = n;
        }
        return yes;
    }

    /** Con todas las extras: si no cabe lo más que puede salir, no empieza, y así al acabar nunca se pierde nada. */
    private boolean fits(DeviceView d, UtilRecipe r, int operations) {
        List<Integer> most = r.extras().stream().map(e -> e.amount() * operations).toList();
        List<ItemStack> out = outputs(r, operations, most);
        return out != null && inventory(d).insertAll(out, OUTPUT, OUTPUT + spec.outputSlots(), true)
                && fluids(d).fitsOutputs(fluidOutputs(r, operations));
    }

    /**
     * Las pilas que salen; null si alguna no se puede crear (un error de configuración).
     *
     * @param extras cuántas salen de cada {@link UtilRecipe#extras()}
     */
    private List<ItemStack> outputs(UtilRecipe r, int operations, List<Integer> extras) {
        List<Part> parts = new ArrayList<>();
        if (!r.output().equals(Part.EMPTY)) parts.add(new Part(r.output().key(), r.output().amount() * operations));
        for (int i = 0; i < extras.size(); i++) {
            if (extras.get(i) > 0) parts.add(new Part(r.extras().get(i).key(), extras.get(i)));
        }
        List<ItemStack> out = new ArrayList<>();
        for (Part p : parts) {
            List<ItemStack> made = items.get().outputs(p);
            if (made.isEmpty()) return null;
            out.addAll(made);
        }
        return out;
    }

    private static Map<String, Long> fluidOutputs(UtilRecipe r, int operations) {
        Map<String, Long> out = new HashMap<>();
        r.fluidOutputs().forEach((f, n) -> out.put(f, n * operations));
        return out;
    }

    /** La suerte de cada extra, una tirada por operación. */
    private List<Integer> roll(UtilRecipe r, int operations) {
        List<Integer> out = new ArrayList<>();
        for (UtilRecipe.Extra e : r.extras()) {
            int n = 0;
            for (int i = 0; i < operations; i++) if (random.get().nextDouble() < e.chance()) n += e.amount();
            out.add(n);
        }
        return out;
    }

    /** Cambia las entradas por la salida; falso, sin tocar nada, si no cabe. */
    private boolean finish(DeviceView d, UtilRecipe r, int planned) {
        int operations = affordable(d, r, planned, have(d));
        Map<String, Long> fluidOut = fluidOutputs(r, operations);
        // Se mira el máximo antes de tirar la suerte: si solo cupiera una mala tirada, esperar daría la buena gratis
        if (operations == 0 || !fits(d, r, operations)) return false;
        List<ItemStack> out = outputs(r, operations, roll(r, operations));
        if (out == null || !inventory(d).insertAll(out, OUTPUT, OUTPUT + spec.outputSlots(), false)) return false;
        fluids(d).fillOutputs(fluidOut);
        ItemHandler inv = d.items();
        for (Part p : r.inputs()) {
            int left = p.amount() * operations;
            for (int i = INPUT; i < INPUT + spec.inputSlots() && left > 0; i++) {
                if (p.key().equals(items.get().keyOf(inv.get(i)))) left -= inv.extract(i, left, false).getAmount();
            }
        }
        r.fluidInputs().forEach((f, n) -> fluids(d).drainInputs(f, n * operations));
        Turn.Held held = Turn.held(d);
        if (held != null) Turn.set(d, held.did(operations));
        d.markDirty();
        return true;
    }

    // --- Para los pedidos ---

    /** Una receta suya; vacío si ya no existe. */
    public Optional<UtilRecipe> recipe(String id) { return recipes.get().byId(id).filter(r -> r.station().equals(id())); }

    /** Cuántas veces hace una receta en cada tanda. */
    public int cycle(DeviceView d) { return upgrades(d).operations() * batch(); }

    /** Por cuántas vale de las que no llevan mejoras y hacen una sola operación. */
    public double pace(DeviceView d) {
        Upgrades up = upgrades(d);
        return up.operations() * batch() * 1_000.0 / up.duration(1_000);
    }

    /** Si no tiene nada en las entradas ni en las salidas, ni nada a medias. */
    public boolean vacant(DeviceView d) { return job(d) == null && stuff(d, INPUT).isEmpty() && stuff(d, OUTPUT).isEmpty(); }

    /** Lo que hay en las entradas o en las salidas, por ranura. */
    public Map<Integer, ItemStack> stuff(DeviceView d, int from) {
        Map<Integer, ItemStack> out = new java.util.LinkedHashMap<>();
        int end = from + (from == INPUT ? spec.inputSlots() : spec.outputSlots());
        for (int i = from; i < end; i++) if (d.items().get(i).getAmount() > 0) out.put(i, d.items().get(i));
        return out;
    }

    /** Si vacía puede hacer esa: sus líquidos tienen depósito y lo que da, sitio. */
    public boolean ready(DeviceView d, UtilRecipe r) { return fits(d, r, List.of()) && fits(d, r, 1); }

    /** Si tiene los ítems para hacerla al menos una vez. */
    public boolean stocked(DeviceView d, UtilRecipe r) {
        Map<String, Integer> have = have(d);
        return r.inputs().stream().allMatch(p -> have.getOrDefault(p.key(), 0) >= p.amount());
    }

    /** El primer líquido que le falta para hacerla; null si no le falta ninguno. */
    public String dry(DeviceView d, UtilRecipe r) {
        for (String f : new java.util.TreeSet<>(liquids(r))) {
            if (fluids(d).inInputs(f) < r.catalyst().getOrDefault(f, 0L) + r.fluidInputs().getOrDefault(f, 0L)) return f;
        }
        return null;
    }

    /** Mete eso en las entradas, en los huecos que hagan falta, o nada. */
    public boolean load(DeviceView d, List<ItemStack> all, boolean simulate) {
        return inventory(d).insertAll(all, INPUT, INPUT + spec.inputSlots(), simulate);
    }

    /** Olvida lo que tuviera a medias. */
    public static void drop(DeviceView d) { d.data(JOB, null); }

    private static FluidTanks fluids(DeviceView d) {
        return (FluidTanks) d.fluids();
    }

    private static DeviceInventory inventory(DeviceView d) {
        return (DeviceInventory) d.items(); // la base crea todos los dispositivos
    }
}
