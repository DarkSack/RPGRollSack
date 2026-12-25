package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;

import com.sack.rpgroll.utilities.math.SafeMath;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntToLongFunction;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Las recetas de las mesas ({@code recipes:}) y de las máquinas ({@code machines:}) de recipes.yml y de los archivos de
 * las expansiones. Una que incumple una regla se omite y queda en {@link #problems()} con el primer motivo: id, tier,
 * ingredients, output, amount, energy y cycle en las mesas; machine, id, ingredients, output, amount, ticks, energy,
 * fluid, extra, yield, conflict, gain y recycle en las máquinas.
 *
 * @param imported las que una máquina toma de otro sitio (horno, compresión): funcionan, pero no se enseñan
 */
public record RecipesConfig(List<UtilRecipe> recipes, List<UtilRecipe> imported, List<Problem> problems) {
    /** El archivo de la base; sus {@code energy.2} y {@code energy.3} valen para las mesas de todos. */
    static final String BASE_FILE = "recipes.yml";

    /** Qué falla ({@code reason}), en qué receta y de qué archivo. */
    public record Problem(String file, String recipe, String reason) {
        public Problem(String recipe, String reason) {
            this(BASE_FILE, recipe, reason);
        }
    }

    /** Un archivo ya leído, con el nombre que sale en los avisos. */
    public record Source(String file, ConfigurationSection yaml) {}

    /** Lo que una máquina registrada permite a sus recetas; {@code tanks}, sus depósitos (los de capacidad 0, escondidos). */
    public record Machine(int tier, int inputSlots, long capacity, List<TankSpec> tanks) {
        public Machine {
            tanks = List.copyOf(tanks);
        }

        /** Sin depósitos. */
        public Machine(int tier, int inputSlots, long capacity) {
            this(tier, inputSlots, capacity, List.of());
        }

        /** El depósito más grande de ese papel; 0 si no tiene. */
        long biggest(FluidRole role) {
            return tanks.stream().filter(t -> t.role() == role).mapToLong(TankSpec::capacity).max().orElse(0);
        }

        /** Cuántos depósitos de ese papel se usan (capacidad mayor que 0). */
        long count(FluidRole role) {
            return tanks.stream().filter(t -> t.role() == role && t.capacity() > 0).count();
        }
    }

    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");
    // Material.isAir() necesita registros; sin servidor no hay
    private static final Set<Material> AIRS = Set.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR);
    private static final long[] DEFAULT_ENERGY = {0, 0, 1000, 10000, 100000};
    private static final int MIN_TICKS = 5;
    private static final int MAX_TICKS = 72_000;
    /** BALANCE: lo más que da un mineral bruto, contando las extras con suerte. Se cambia con max-yield-per-raw. */
    private static final int DEFAULT_YIELD = 4;
    /** Lo que da la recicladora por lo que se pierde. */
    private static final String SCRAP = "scrap";
    /** Con más, la chatarra podría valer más de lo que se pierde. */
    private static final long MAX_RETURN = 75;
    /** Las salidas de una máquina: con más clases de cosas, la receta no cabría nunca. */
    private static final int MAX_OUTPUTS = 6;

    /** Solo recipes.yml, sin máquinas. */
    public static RecipesConfig load(ConfigurationSection y, Predicate<String> ingredient, Predicate<String> output,
                                     Set<String> reservedIds, IntToLongFunction capacity, Predicate<Material> isItem) {
        return load(List.of(new Source(BASE_FILE, y)), ingredient, output, reservedIds, capacity, isItem,
                id -> Optional.empty(), Map.of(), List.of());
    }

    /**
     * @param sources    recipes.yml y los archivos de las expansiones, en orden
     * @param ingredient ids de Utilities que valen de ingrediente (materiales y comprimidos)
     * @param output     ids de Utilities que valen de salida (los anteriores, dispositivos, batería y medidor)
     * @param reservedIds ids de la mesa vanilla, que una receta de aquí no puede usar
     * @param capacity   búfer de la mesa de cada nivel
     * @param isItem     {@code Material::isItem}; va aparte porque sin servidor no hay registros que lo respondan
     * @param machine    la máquina registrada con ese id
     * @param imports    lo que se puede poner en {@code import}, con sus recetas originales
     * @param fixed      las recetas que existen siempre; solo cuentan para {@code gain}
     */
    public static RecipesConfig load(List<Source> sources, Predicate<String> ingredient, Predicate<String> output,
                                     Set<String> reservedIds, IntToLongFunction capacity, Predicate<Material> isItem,
                                     Function<String, Optional<Machine>> machine, Map<String, List<UtilRecipe>> imports,
                                     List<UtilRecipe> fixed) {
        return load(sources, ingredient, output, reservedIds, capacity, isItem, machine, imports, fixed, f -> false);
    }

    /** @param fluid los ids de fluids.yml */
    public static RecipesConfig load(List<Source> sources, Predicate<String> ingredient, Predicate<String> output,
                                     Set<String> reservedIds, IntToLongFunction capacity, Predicate<Material> isItem,
                                     Function<String, Optional<Machine>> machine, Map<String, List<UtilRecipe>> imports,
                                     List<UtilRecipe> fixed, Predicate<String> fluid) {
        Loader l = new Loader(ingredient, output, reservedIds, capacity, isItem, machine, imports, fixed, fluid);
        sources.stream().filter(s -> s.file().equals(BASE_FILE)).forEach(l::defaults);
        sources.forEach(l::tables); // antes que las máquinas: así una de mesa nunca se omite por una de máquina
        sources.forEach(l::machines);
        l.pendingImports.forEach(Runnable::run); // después de todas las propias, que mandan
        l.inherit(); // y luego las de otras máquinas, ya con sus importadas
        l.recycle(); // al final: mira todas las recetas que hacen cada pieza
        return new RecipesConfig(List.copyOf(l.accepted), List.copyOf(l.imported), List.copyOf(l.problems));
    }

    /** El primer motivo por el que una receta se omite. */
    private static final class Skip extends Exception {
        private Skip(String reason) {
            super(reason, null, false, false);
        }
    }

    private static final class Loader {
        private final Predicate<String> ingredient;
        private final Predicate<String> output;
        private final Set<String> reserved;
        private final IntToLongFunction capacity;
        private final Predicate<Material> isItem;
        private final Function<String, Optional<Machine>> machine;
        private final Map<String, List<UtilRecipe>> imports;
        private final Predicate<String> fluid;
        private final long[] defaults = DEFAULT_ENERGY.clone();
        private long maxYield = DEFAULT_YIELD;
        private final List<Problem> problems = new ArrayList<>();
        private final List<UtilRecipe> accepted = new ArrayList<>();
        private final List<UtilRecipe> imported = new ArrayList<>();
        private final List<Runnable> pendingImports = new ArrayList<>();
        private final List<Recycler> recyclers = new ArrayList<>();
        private final List<Heir> heirs = new ArrayList<>();
        private final Set<String> ids = new HashSet<>();
        private final Map<String, List<String>> deps = new HashMap<>(); // salida -> ingredientes de Utilities, solo mesas
        private final Map<String, Set<Set<String>>> machineKeys = new HashMap<>(); // ingredientes ya usados en cada máquina
        /** Todo lo que transforma algo, para {@link GainCheck}; las importadas existen aunque ninguna máquina las pida. */
        private final GainCheck gain = new GainCheck();

        private Loader(Predicate<String> ingredient, Predicate<String> output, Set<String> reserved, IntToLongFunction capacity,
                       Predicate<Material> isItem, Function<String, Optional<Machine>> machine,
                       Map<String, List<UtilRecipe>> imports, List<UtilRecipe> fixed, Predicate<String> fluid) {
            this.fluid = fluid;
            this.ingredient = ingredient;
            this.output = output;
            this.reserved = reserved;
            this.capacity = capacity;
            this.isItem = isItem;
            this.machine = machine;
            this.imports = imports;
            fixed.forEach(gain::add);
            imports.values().forEach(l -> l.forEach(gain::add));
        }

        private void defaults(Source s) {
            if (s.yaml().contains("max-yield-per-raw")) {
                Long y = whole(s.yaml().get("max-yield-per-raw"));
                if (y != null && y >= 1) {
                    maxYield = y;
                } else {
                    problems.add(new Problem(s.file(), "max-yield-per-raw", "yield"));
                }
            }
            for (int t = 2; t <= 4; t++) {
                if (!s.yaml().contains("energy." + t)) continue; // ausente: el de por defecto, sin aviso
                Long e = whole(s.yaml().get("energy." + t));
                if (e != null && e >= 0) {
                    defaults[t] = e;
                } else {
                    problems.add(new Problem(s.file(), "energy." + t, "energy"));
                }
            }
        }

        // ---- mesas ----

        private void tables(Source s) {
            ConfigurationSection section = s.yaml().getConfigurationSection("recipes");
            if (section == null) return;
            for (String id : section.getKeys(false)) {
                try {
                    UtilRecipe r = table(id, section.getConfigurationSection(id));
                    if (r == null) continue; // la misma receta que ya trajo otro archivo
                    accept(r);
                    deps.computeIfAbsent(r.output().key(), k -> new ArrayList<>()).addAll(utilKeys(r));
                } catch (Skip e) {
                    problems.add(new Problem(s.file(), id, e.getMessage()));
                }
            }
        }

        private void accept(UtilRecipe r) {
            ids.add(r.id());
            accepted.add(r);
            gain.add(r);
        }

        /** null si otro archivo leído antes ya trae esta misma receta. */
        private UtilRecipe table(String id, ConfigurationSection r) throws Skip {
            check(ID.matcher(id).matches() && !reserved.contains(id), "id");
            boolean repeated = ids.contains(id);
            try {
                UtilRecipe recipe = tableRecipe(id, r);
                if (repeated) return same(recipe);
                check(!closesCycle(recipe, deps), "cycle");
                return recipe;
            } catch (Skip e) {
                throw repeated ? new Skip("duplicate") : e;
            }
        }

        private UtilRecipe tableRecipe(String id, ConfigurationSection r) throws Skip {
            Long tier = r == null ? null : whole(r.get("tier"));
            check(tier != null && tier >= 1 && tier <= 4, "tier"); // no hay mesa T5
            int t = tier.intValue();
            List<Part> inputs = inputs(r, 9);
            String out = outputKey(id, r);
            check(output.test(out), "output");
            int amount = amount(r);
            Long energy = r.contains("energy") ? whole(r.get("energy")) : Long.valueOf(defaults[t]);
            check(energy != null && energy >= 0 && energy <= capacity.applyAsLong(t) && (t > 1 || energy == 0), "energy");
            return new UtilRecipe(id, TableType.id(t), t, 0, inputs, new Part(out, amount), energy);
        }

        /**
         * Un id que ya trajo otro archivo (recipes.yml va primero y gana): si la receta es la misma, null y sin aviso;
         * si es otra, el motivo {@code duplicate}.
         */
        private UtilRecipe same(UtilRecipe r) throws Skip {
            check(accepted.contains(r), "duplicate");
            return null;
        }

        // ---- máquinas ----

        private void machines(Source s) {
            ConfigurationSection section = s.yaml().getConfigurationSection("machines");
            if (section == null) return;
            for (String id : section.getKeys(false)) {
                ConfigurationSection y = section.getConfigurationSection(id);
                Machine m = machine.apply(id).orElse(null);
                Object from = y == null ? null : y.get("import");
                if (y == null || m == null || (from != null && !(from instanceof String f && imports.containsKey(f)))) {
                    problems.add(new Problem(s.file(), id, "machine"));
                    continue;
                }
                ConfigurationSection recipes = y.getConfigurationSection("recipes");
                for (String name : recipes == null ? Set.<String>of() : recipes.getKeys(false)) {
                    try {
                        UtilRecipe r = machineRecipe(id, name, m, y, recipes.getConfigurationSection(name));
                        if (r == null) continue; // la misma receta que ya trajo otro archivo
                        accept(r);
                        if (!r.free()) machineKeys.computeIfAbsent(id, k -> new HashSet<>()).add(keys(r));
                    } catch (Skip e) {
                        problems.add(new Problem(s.file(), id + "/" + name, e.getMessage()));
                    }
                }
                if (from != null) {
                    pendingImports.add(() -> importAll(s.file(), id, m, y, imports.get((String) from)));
                }
                if (y.contains("from")) heirs.add(new Heir(s.file(), id, m, y.getStringList("from")));
                if (y.contains("recycle")) recyclers.add(new Recycler(s.file(), id, m, y));
            }
        }

        /** null si otro archivo leído antes ya trae esta misma receta. */
        private UtilRecipe machineRecipe(String machineId, String name, Machine m, ConfigurationSection defaults,
                                         ConfigurationSection r) throws Skip {
            String id = machineId + "/" + name;
            check(ID.matcher(name).matches(), "id");
            if (!ids.contains(id)) {
                UtilRecipe recipe = newMachineRecipe(id, machineId, name, m, defaults, r);
                check(!overYield(recipe), "yield");
                check(recipe.free() || !machineKeys.getOrDefault(machineId, Set.of()).contains(keys(recipe)), "conflict");
                check(!gain.gains(recipe), "gain");
                return recipe;
            }
            try {
                return same(newMachineRecipe(id, machineId, name, m, defaults, r));
            } catch (Skip e) {
                throw new Skip("duplicate");
            }
        }

        private UtilRecipe newMachineRecipe(String id, String machineId, String name, Machine m, ConfigurationSection defaults,
                                            ConfigurationSection r) throws Skip {
            check(r != null, "ingredients");
            boolean fluidsOrCatalyst = r.contains("fluid_inputs") || r.contains("catalyst");
            List<Part> inputs = r.contains("ingredients") || !fluidsOrCatalyst ? inputs(r, m.inputSlots()) : List.of();
            Part main = Part.EMPTY;
            if (r.contains("output") || !r.contains("fluid_outputs")) {
                String out = outputKey(name, r);
                check(isOutput(out), "output");
                main = new Part(out, amount(r));
            }
            Map<String, Long> fluidIn = fluids(r, "fluid_inputs", m.biggest(FluidRole.INPUT));
            Map<String, Long> fluidOut = fluids(r, "fluid_outputs", m.biggest(FluidRole.OUTPUT));
            Map<String, Long> catalyst = fluids(r, "catalyst", m.biggest(FluidRole.INPUT));
            Set<String> distinct = new HashSet<>(fluidIn.keySet());
            distinct.addAll(catalyst.keySet());
            check(distinct.size() <= m.count(FluidRole.INPUT) && fluidOut.size() <= m.count(FluidRole.OUTPUT), "fluid");
            List<UtilRecipe.Extra> extras = extras(r);
            int ticks = ticks(r.contains("ticks") ? r : defaults);
            long energy = machineEnergy(r.contains("energy") ? r : defaults, m, ticks);
            return new UtilRecipe(id, machineId, m.tier(), 0, inputs, main, energy, ticks, fluidIn, fluidOut, catalyst, extras);
        }

        private void importAll(String file, String machineId, Machine m, ConfigurationSection y, List<UtilRecipe> from) {
            int ticks;
            long energy;
            try {
                ticks = ticks(y);
                energy = machineEnergy(y, m, ticks);
            } catch (Skip e) {
                problems.add(new Problem(file, machineId, e.getMessage()));
                return;
            }
            // Solo contra las propias: de un mismo bloque el cortapiedras saca varias cosas, y se elige en el menú
            Set<Set<String>> own = machineKeys.getOrDefault(machineId, Set.of());
            for (UtilRecipe r : from) {
                if (r.fluidInputs().size() > m.count(FluidRole.INPUT) || r.fluidInputs().entrySet().stream()
                        .anyMatch(f -> !fluid.test(f.getKey()) || f.getValue() > m.biggest(FluidRole.INPUT))) continue;
                List<Part> inputs = GainCheck.amounts(r).entrySet().stream().map(e -> new Part(e.getKey(), e.getValue())).toList();
                int steps = Math.min(Math.max(1, r.ticks()), MAX_TICKS / ticks); // las de brewing dicen cuántos pasos son
                UtilRecipe copy = new UtilRecipe(machineId + "/" + r.id().replace('/', '_'), machineId, m.tier(), 0, inputs,
                        r.output(), energy * steps, ticks * steps, r.fluidInputs(), Map.of(), Map.of(), List.of());
                if (inputs.size() <= m.inputSlots() && !own.contains(keys(copy)) && ids.add(copy.id())) imported.add(copy);
            }
        }

        // ---- heredadas ----

        /** Una máquina con {@code from}: hace también las recetas de esas otras, a su mismo coste. */
        private record Heir(String file, String id, Machine machine, List<String> from) {}

        /** De una sola vuelta: lo que la otra hereda no se copia. Lo que no cabe en esta máquina se salta, como al importar. */
        private void inherit() {
            List<UtilRecipe> shown = new ArrayList<>();
            List<UtilRecipe> hidden = new ArrayList<>();
            for (Heir h : heirs) {
                Set<String> from = new java.util.LinkedHashSet<>();
                for (String id : h.from()) {
                    if (!id.equals(h.id()) && machine.apply(id).isPresent()) from.add(id);
                    else problems.add(new Problem(h.file(), h.id(), "from"));
                }
                for (String id : from) {
                    copy(h, id, accepted, shown);
                    copy(h, id, imported, hidden);
                }
            }
            accepted.addAll(shown);
            imported.addAll(hidden);
        }

        private void copy(Heir h, String from, List<UtilRecipe> all, List<UtilRecipe> out) {
            for (UtilRecipe r : all) {
                if (!r.station().equals(from) || !fits(r, h.machine())) continue;
                String name = r.id().substring(from.length() + 1);
                String mine = h.id() + "/" + (ids.contains(h.id() + "/" + name) ? from + "_" : "") + name;
                if (ids.add(mine)) out.add(new UtilRecipe(mine, h.id(), h.machine().tier(), 0, r.inputs(), r.output(), r.energy(),
                        r.ticks(), r.fluidInputs(), r.fluidOutputs(), r.catalyst(), r.extras()));
            }
        }

        private static boolean fits(UtilRecipe r, Machine m) {
            Set<String> in = new HashSet<>(r.fluidInputs().keySet());
            in.addAll(r.catalyst().keySet());
            return r.inputs().size() <= m.inputSlots() && in.size() <= m.count(FluidRole.INPUT)
                    && r.fluidOutputs().size() <= m.count(FluidRole.OUTPUT)
                    && java.util.stream.Stream.of(r.fluidInputs(), r.catalyst()).flatMap(f -> f.values().stream()).allMatch(n -> n <= m.biggest(FluidRole.INPUT))
                    && r.fluidOutputs().values().stream().allMatch(n -> n <= m.biggest(FluidRole.OUTPUT));
        }

        // ---- recicladora ----

        /** Una máquina con {@code recycle: {return-percent, scrap, items}}. */
        private record Recycler(String file, String id, Machine machine, ConfigurationSection yaml) {}

        private void recycle() {
            List<UtilRecipe> makers = List.copyOf(accepted); // sin las recicladas, que se añaden ahora
            for (Recycler r : recyclers) {
                try {
                    ConfigurationSection c = r.yaml().getConfigurationSection("recycle");
                    check(c != null && c.get("items") instanceof List<?>, "recycle");
                    Long percent = c.contains("return-percent") ? whole(c.get("return-percent")) : Long.valueOf(50);
                    Long scrap = c.contains("scrap") ? whole(c.get("scrap")) : Long.valueOf(1);
                    check(percent != null && percent >= 0 && percent <= MAX_RETURN && scrap != null && scrap >= 0 && scrap <= 64
                            && (scrap == 0 || output.test(SCRAP)), "recycle");
                    int ticks = ticks(r.yaml());
                    long energy = machineEnergy(r.yaml(), r.machine(), ticks);
                    for (Object item : c.getList("items")) {
                        try {
                            recyclePiece(r, item, makers, percent, scrap.intValue(), ticks, energy);
                        } catch (Skip e) {
                            problems.add(new Problem(r.file(), recycleId(r.id(), String.valueOf(item)), e.getMessage()));
                        }
                    }
                } catch (Skip e) {
                    problems.add(new Problem(r.file(), r.id(), e.getMessage()));
                }
            }
        }

        /**
         * La pieza al revés: de cada ingrediente de su receta de mesa, {@code percent} de lo mínimo que gasta cualquier
         * receta que la haga, hacia abajo. Así fabricarla y reciclarla pierde siempre de todo, y {@code gain}, que mira cada
         * ingrediente como si los demás fueran gratis, solo tiene que mirar la chatarra.
         */
        private void recyclePiece(Recycler r, Object item, List<UtilRecipe> makers, long percent, int scrap, int ticks,
                                  long energy) throws Skip {
            check(item instanceof String s && ID.matcher(s).matches() && ingredient.test(s), "recycle");
            String piece = (String) item;
            List<UtilRecipe> making = makers.stream().filter(m -> GainCheck.outputs(m).containsKey(piece)).toList();
            UtilRecipe table = making.stream().filter(m -> m.ticks() == 0).findFirst().orElseThrow(() -> new Skip("recycle"));
            List<Part> back = new ArrayList<>();
            for (String key : GainCheck.amounts(table).keySet()) {
                double least = making.stream().mapToDouble(m -> GainCheck.amounts(m).getOrDefault(key, 0)
                        / (double) GainCheck.outputs(m).get(piece)).min().orElse(0);
                int n = (int) Math.floor(least * percent / 100 + 1e-9);
                if (n > 0) back.add(new Part(key, n));
            }
            if (scrap > 0) back.add(new Part(SCRAP, scrap));
            check(!back.isEmpty() && back.size() <= MAX_OUTPUTS, "recycle");
            String id = recycleId(r.id(), piece);
            List<Part> in = List.of(new Part(piece, 1));
            UtilRecipe recipe = new UtilRecipe(id, r.id(), r.machine().tier(), 0, in, back.get(0), energy, ticks, Map.of(), Map.of(),
                    Map.of(), back.stream().skip(1).map(p -> new UtilRecipe.Extra(p.key(), p.amount(), 1)).toList());
            Set<Set<String>> used = machineKeys.computeIfAbsent(r.id(), k -> new HashSet<>());
            check(!ids.contains(id) && !used.contains(keys(recipe)), "conflict");
            if (scrap > 0) {
                UtilRecipe waste = new UtilRecipe(id, r.id(), r.machine().tier(), 0, in, new Part(SCRAP, scrap), energy, ticks);
                check(!gain.gains(waste), "gain");
                gain.add(waste);
            }
            ids.add(id);
            used.add(keys(recipe));
            accepted.add(recipe);
        }

        private boolean isOutput(String key) {
            return ID.matcher(key).matches() ? output.test(key) : vanilla(key);
        }

        /** Un mapa {@code fluido: mB} de fluidos conocidos, cada uno de 1 al depósito más grande de su papel. */
        private Map<String, Long> fluids(ConfigurationSection r, String path, long biggest) throws Skip {
            if (!r.contains(path)) return Map.of();
            ConfigurationSection f = r.getConfigurationSection(path);
            check(f != null && !f.getKeys(false).isEmpty(), "fluid");
            Map<String, Long> out = new java.util.LinkedHashMap<>();
            for (String key : f.getKeys(false)) {
                Long n = whole(f.get(key));
                check(fluid.test(key) && n != null && n >= 1 && n <= biggest, "fluid");
                out.put(key, n);
            }
            return out;
        }

        /** {@code extra: [{item, amount (1-64, 1 por defecto), chance (0 < chance <= 1)}]}. */
        private List<UtilRecipe.Extra> extras(ConfigurationSection r) throws Skip {
            if (!r.contains("extra")) return List.of();
            check(r.get("extra") instanceof List<?>, "extra");
            List<UtilRecipe.Extra> out = new ArrayList<>();
            for (Object o : (List<?>) r.get("extra")) {
                check(o instanceof Map<?, ?>, "extra");
                Map<?, ?> e = (Map<?, ?>) o;
                Object item = e.get("item");
                Long amount = e.containsKey("amount") ? whole(e.get("amount")) : Long.valueOf(1);
                Object chance = e.get("chance");
                check(item instanceof String key && isOutput(key) && amount != null && amount >= 1 && amount <= 64
                        && chance instanceof Number c && c.doubleValue() > 0 && c.doubleValue() <= 1, "extra");
                out.add(new UtilRecipe.Extra((String) item, amount.intValue(), ((Number) chance).doubleValue()));
            }
            return List.copyOf(out);
        }

        /**
         * Lo más que da por mineral bruto (cada ítem de salida, con sus extras) supera {@link #maxYield}. Cuentan los
         * {@code RAW_*} (un {@code RAW_*_BLOCK} son 9); los bloques de mineral no, porque sueltan varios brutos.
         */
        private boolean overYield(UtilRecipe r) {
            long raws = 0;
            for (Part p : r.inputs()) {
                if (p.key().startsWith("RAW_")) raws += (long) p.amount() * (p.key().endsWith("_BLOCK") ? 9 : 1);
            }
            if (raws == 0) return false;
            for (Map.Entry<String, Long> o : GainCheck.outputs(r).entrySet()) {
                if (!o.getKey().startsWith(GainCheck.FLUID) && o.getValue() > SafeMath.mul(maxYield, raws)) return true;
            }
            return false;
        }

        private static int ticks(ConfigurationSection r) throws Skip {
            Long ticks = whole(r.get("ticks"));
            check(ticks != null && ticks >= MIN_TICKS && ticks <= MAX_TICKS, "ticks");
            return ticks.intValue();
        }

        /**
         * Por tick, como mucho 1/20 del búfer: con las mejoras el gasto se multiplica por 11 (4 operaciones y velocidad)
         * y así un tick siempre cabe en un búfer lleno.
         */
        private static long machineEnergy(ConfigurationSection r, Machine m, int ticks) throws Skip {
            Long energy = whole(r.get("energy"));
            check(energy != null && energy >= 0 && energy <= m.capacity()
                    && SafeMath.mul(energy, 20) <= SafeMath.mul(m.capacity(), ticks), "energy");
            return energy;
        }

        // ---- comunes ----

        private static void check(boolean ok, String reason) throws Skip {
            if (!ok) throw new Skip(reason);
        }

        private List<Part> inputs(ConfigurationSection r, int max) throws Skip {
            ConfigurationSection ing = r.getConfigurationSection("ingredients");
            check(ing != null && !ing.getKeys(false).isEmpty() && ing.getKeys(false).size() <= max, "ingredients");
            List<Part> inputs = new ArrayList<>();
            for (String key : ing.getKeys(false)) {
                Long n = whole(ing.get(key));
                check(n != null && n >= 1 && n <= 64 && (ID.matcher(key).matches() ? ingredient.test(key) : vanilla(key)),
                        "ingredients");
                inputs.add(new Part(key, n.intValue()));
            }
            return List.copyOf(inputs);
        }

        private static String outputKey(String id, ConfigurationSection r) throws Skip {
            Object raw = r.get("output");
            check(raw == null || raw instanceof String, "output");
            return raw == null ? id : (String) raw;
        }

        private static int amount(ConfigurationSection r) throws Skip {
            Long amount = r.contains("amount") ? whole(r.get("amount")) : Long.valueOf(1);
            check(amount != null && amount >= 1 && amount <= 64, "amount");
            return amount.intValue();
        }

        /** Un material en MAYÚSCULAS que sea ítem y no aire ni {@code LEGACY_*}. */
        private boolean vanilla(String key) {
            if (!key.equals(key.toUpperCase(Locale.ROOT))) return false;
            Material m = Material.getMaterial(key);
            return m != null && !AIRS.contains(m) && !m.isLegacy() && isItem.test(m);
        }
    }

    /** El id de la receta con la que esa máquina recicla esa pieza. */
    static String recycleId(String machine, String piece) {
        return machine + "/recycle_" + piece;
    }

    /** Lo que hace que una receta empiece: ítems, fluidos que gasta y catalizador. */
    static Set<String> keys(UtilRecipe r) {
        Set<String> keys = new HashSet<>(GainCheck.spend(r).keySet());
        r.catalyst().keySet().forEach(k -> keys.add("catalyst:" + k));
        return Set.copyOf(keys);
    }

    /** Un entero de verdad: ni texto ni decimal. Un long fuera de rango lo rechaza el límite de cada regla. */
    private static Long whole(Object o) {
        return o instanceof Integer || o instanceof Long ? ((Number) o).longValue() : null;
    }

    private static List<String> utilKeys(UtilRecipe r) {
        return r.inputs().stream().map(Part::key).filter(k -> ID.matcher(k).matches()).toList();
    }

    /** DFS de la salida a las entradas por lo ya aceptado: ¿se vuelve a la salida? */
    private static boolean closesCycle(UtilRecipe candidate, Map<String, List<String>> deps) {
        String target = candidate.output().key();
        Set<String> seen = new HashSet<>();
        List<String> stack = new ArrayList<>(utilKeys(candidate));
        while (!stack.isEmpty()) {
            String k = stack.remove(stack.size() - 1);
            if (k.equals(target)) return true;
            if (seen.add(k)) stack.addAll(deps.getOrDefault(k, List.of()));
        }
        return false;
    }
}
