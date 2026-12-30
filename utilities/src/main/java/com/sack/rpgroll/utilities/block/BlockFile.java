package com.sack.rpgroll.utilities.block;

import com.sack.rpgroll.utilities.store.TrashType;
import com.sack.rpgroll.utilities.pipe.Carry;
import com.sack.rpgroll.utilities.pipe.LinkType;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.multiblock.Body;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntToLongFunction;
import java.util.regex.Pattern;

/**
 * El archivo YAML de un bloque: qué es y, para las máquinas, sus recetas en el formato de recipes.yml. Puro: sin servidor
 * ni archivos.
 */
public final class BlockFile {
    /** Los tipos que un archivo puede crear; los demás comportamientos son código. */
    static final List<String> TYPES = List.of("machine", "tank", "pump", "cable", "generator_fuel", "solar",
            "generator_lava", "generator_combustion", "battery", "charging_station", "table", "repairer", "enchanter",
            "disenchanter", "crafter", "sorter", "miner", "placer", "user", "fisher", "collector", "feeder", "detector",
            "frame", "multiblock", "pipe", "extractor", "inserter", "transfer_node", "switch", "conduit", "valve",
            "link", "bridge", "signal", "indexer", "drawer", "drawer_controller", "chest", "trash",
            "disk", "drive", "terminal", "wireless", "range", "monitor", "crafting_processor");
    /** Los que son un ítem y no se colocan. */
    public static final java.util.Set<String> ITEMS = java.util.Set.of("disk", "wireless");
    /** Las cuatro mesas, con su nivel: el tipo {@code table} no admite otras. No hay mesa T5. */
    public static final Map<String, Integer> TABLES = Map.of("station_tech_basic", 1, "station_industrial", 2,
            "station_advanced", 3, "station_quantum", 4);
    private static final long MAX_TRANSFER = 1_000_000_000L;
    private static final long MAX_CAPACITY = 1_000_000_000_000L;
    private static final int MAX_FUELS = 64;
    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");
    private static final Pattern MODEL = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern TOOL = Pattern.compile("(WOODEN|STONE|COPPER|IRON|GOLDEN|DIAMOND|NETHERITE)_(PICKAXE|AXE|SHOVEL|HOE)|SHEARS");
    private static final int MAX_SLOTS = 6;
    private static final int MAX_MACHINE_TANK = 1_000_000;
    private static final int MAX_OPERATIONS = 64;

    /**
     * El bloque, o el primer motivo por el que se omite; uno de los dos es null. {@code unknownMaterials}: los
     * materiales que esta versión de Minecraft no tiene y se saltaron.
     */
    public record Result(BlockDef def, String reason, List<String> unknownMaterials) {}

    /** Las cifras de un generador que, si faltan en un archivo de serie, salen del jar. */
    private static final List<String> GENERATOR_NUMBERS = List.of("re-per-tick", "re-per-bucket", "mb-per-tick");

    private static final class Skip extends Exception {
        private Skip(String reason) {
            super(reason, null, false, false);
        }
    }

    private BlockFile() {}

    /** @param energy el búfer de un nivel, lo más que puede pedir una bomba por fuente */
    public static Result parse(String id, ConfigurationSection y, IntToLongFunction energy) {
        try {
            check(ID.matcher(id).matches(), "id");
            Object type = y.get("type");
            check(type instanceof String t && TYPES.contains(t), "type");
            Long tier = whole(y.get("tier"));
            check(tier != null && tier >= 1 && tier <= 5, "tier");
            int inputs = 0;
            int outputs = 0;
            Object one = false;
            List<TankSpec> tanks = List.of();
            PumpSpec pump = null;
            WorkSpec work = null;
            Map<String, Long> numbers = new HashMap<>();
            Map<String, Long> fuels = Map.of();
            List<String> unknown = new ArrayList<>();
            WorldSpec world = null;
            Body body = null;
            long buffer = energy.applyAsLong(tier.intValue());
            switch ((String) type) {
                case "cable" -> optional(y, numbers, "transfer", 1, MAX_TRANSFER);
                case "battery", "charging_station" -> {
                    optional(y, numbers, "capacity", 1, MAX_CAPACITY);
                    optional(y, numbers, "transfer", 1, MAX_TRANSFER);
                }
                case "generator_fuel" -> {
                    numbers.put("re-per-tick", number(y, "re-per-tick", null, 1, buffer, "re-per-tick"));
                    fuels = fuels(y, unknown);
                }
                case "solar" -> numbers.put("re-per-tick", number(y, "re-per-tick", null, 1, buffer, "re-per-tick"));
                case "generator_lava" -> {
                    long rate = number(y, "re-per-tick", null, 1, buffer, "re-per-tick");
                    long bucket = number(y, "re-per-bucket", null, 1, MAX_TRANSFER, "re-per-bucket");
                    check(bucket % rate == 0, "re-per-bucket"); // el quemado sería fraccionario
                    numbers.put("re-per-tick", rate);
                    numbers.put("re-per-bucket", bucket);
                }
                case "generator_combustion" -> {
                    numbers.put("re-per-tick", number(y, "re-per-tick", null, 1, buffer, "re-per-tick"));
                    numbers.put("mb-per-tick", number(y, "mb-per-tick", null, 1, 8_000, "mb-per-tick"));
                }
                case "table" -> {
                    check(tier.intValue() == TABLES.getOrDefault(id, 0), "id");
                    check(Boolean.TRUE.equals(y.get("enabled", true)), "enabled");
                }
                case "tank" -> {
                    tanks = List.of(new TankSpec(FluidRole.BUFFER, number(y, "capacity", null, 1, TankSpec.MAX, "capacity")));
                    check(!y.contains("fluid") || y.get("fluid") instanceof String f && ID.matcher(f).matches(), "fluid");
                }
                case "trash" -> {
                    TrashType.Of of = y.get("of") instanceof String s ? TrashType.Of.of(s) : null;
                    check(of != null, "of");
                    if (of != TrashType.Of.ITEM) numbers.put("rate", number(y, "rate", null, 1, of == TrashType.Of.FLUID ? 8_000 : MAX_TRANSFER, "rate"));
                }
                case "pump" -> {
                    tanks = List.of(new TankSpec(FluidRole.OUTPUT, number(y, "capacity", 8_000L, 1_000, 1_000_000, "capacity")));
                    check(!y.contains("radius") || y.isConfigurationSection("radius"), "radius");
                    pump = new PumpSpec((int) number(y, "radius.horizontal", 8L, 1, 16, "radius"),
                            (int) number(y, "radius.down", 16L, 1, 64, "radius"),
                            (int) number(y, "interval", 20L, 1, 1_200, "interval"),
                            number(y, "energy", 200L, 0, energy.applyAsLong(tier.intValue()), "energy"));
                }
                case "frame", "pipe", "switch", "inserter", "valve", "bridge", "signal", "indexer" -> { }
                case "wireless", "monitor", "crafting_processor" -> { }
                case "terminal", "range" -> numbers.put("range", number(y, "range", 64L, 8, 512, "range"));
                case "link" -> {
                    check(LinkType.Role.of(y.get("role")) != null, "role");
                    check("world".equals(y.get("reach")) || "dimensional".equals(y.get("reach")), "reach");
                }
                case "conduit" -> {
                    List<?> carries = y.getList("carries", List.of());
                    check(!carries.isEmpty() && carries.stream().allMatch(c -> Carry.of(c) != null)
                            && carries.stream().distinct().count() == carries.size(), "carries");
                }
                case "drawer" -> {
                    check(y.get("compacting", false) instanceof Boolean, "compacting");
                    boolean compacting = y.getBoolean("compacting");
                    long bins = number(y, "bins", compacting ? 1L : null, 1, 4, "bins");
                    check(bins == 1 || bins == 4 && !compacting, "bins");
                    if (compacting) numbers.put("compacting", 1L);
                    numbers.put("bins", bins);
                    numbers.put("capacity", number(y, "capacity", null, 1, 1_000_000, "capacity"));
                }
                case "chest" -> {
                    long slots = number(y, "slots", null, 45, 270, "slots");
                    check(slots % 45 == 0, "slots"); // páginas enteras
                    numbers.put("slots", slots);
                }
                case "drive" -> {
                    numbers.put("energy", number(y, "energy", 8L, 0, buffer / 200, "energy"));
                    numbers.put("energy-per-disk", number(y, "energy-per-disk", 2L, 0, buffer / 2_000, "energy-per-disk"));
                }
                case "disk" -> numbers.put("bytes", number(y, "bytes", null, 64, 1L << 40, "bytes"));
                case "extractor", "transfer_node" -> numbers.put("rate", number(y, "rate", null, 1, 1_024, "rate"));
                case "machine", "multiblock" -> {
                    ConfigurationSection slots = y.getConfigurationSection("slots");
                    check(slots != null, "slots");
                    inputs = slot(slots.get("inputs"));
                    outputs = slots.contains("outputs") ? slot(slots.get("outputs")) : MAX_SLOTS;
                    one = slots.get("one_per_ingredient", false);
                    check(one instanceof Boolean, "slots");
                    tanks = machineTanks(y);
                    if (type.equals("multiblock")) body = body(y);
                }
                case "repairer", "enchanter", "disenchanter", "crafter", "sorter" -> {
                    ConfigurationSection slots = y.getConfigurationSection("slots");
                    check(slots != null, "slots");
                    inputs = slot(slots.get("inputs"));
                    boolean sorter = type.equals("sorter");
                    boolean pair = type.equals("repairer") || type.equals("enchanter") || type.equals("disenchanter");
                    check(!pair || inputs >= 2, "slots"); // el ítem y lo que se gasta en él
                    check(!sorter || !slots.contains("outputs"), "slots"); // saca directamente de las entradas
                    outputs = sorter ? 0 : slots.contains("outputs") ? slot(slots.get("outputs")) : MAX_SLOTS;
                    tanks = machineTanks(y);
                    boolean xp = type.equals("enchanter") || type.equals("disenchanter");
                    check(xp == tanks.stream().anyMatch(t -> t.role() == FluidRole.INPUT && t.capacity() > 0)
                            && tanks.stream().noneMatch(t -> t.role() == FluidRole.OUTPUT && t.capacity() > 0), "fluids");
                    work = work(y, sorter, buffer);
                }
                case "miner", "placer", "user", "fisher", "collector", "feeder", "detector" -> {
                    boolean orbs = false;
                    if (type.equals("collector")) {
                        orbs = "experience".equals(y.get("collects"));
                        check(orbs || "items".equals(y.get("collects")), "collects");
                    }
                    check(!y.contains("slots") || y.isConfigurationSection("slots"), "slots");
                    inputs = side(y, "slots.inputs", List.of("placer", "user", "feeder").contains(type));
                    outputs = side(y, "slots.outputs", List.of("miner", "user", "fisher").contains(type)
                            || type.equals("collector") && !orbs);
                    if (orbs) { // de entrada y de salida a la vez, donde una máquina tiene su primera salida
                        TankSpec none = new TankSpec(FluidRole.INPUT, 0);
                        tanks = List.of(none, none, new TankSpec(FluidRole.BUFFER, number(y, "capacity", 64_000L, 1_000,
                                MAX_MACHINE_TANK, "capacity")), new TankSpec(FluidRole.OUTPUT, 0));
                    }
                    world = world(y, (String) type, orbs, buffer, unknown);
                }
            }
            Map<String, String> names = names(y);
            String model = text(y, "model", MODEL, "model");
            String modelOn = text(y, "model_on", MODEL, "model");
            text(y, "model_whole", MODEL, "model");
            text(y, "model_receive", MODEL, "model");
            String menu = text(y, "menu", ID, "menu");
            check(!y.contains("craft") || y.isConfigurationSection("craft"), "craft");
            Object enabled = y.get("enabled", true);
            check(enabled instanceof Boolean, "enabled");
            check(!y.contains("pick") || recipes((String) type) && "strict".equals(y.get("pick")), "pick");
            check(!y.contains("disable-with") || !type.equals("table") && y.get("disable-with") instanceof List<?> l
                    && l.stream().allMatch(String.class::isInstance), "disable-with");
            return new Result(new BlockDef(id, (String) type, (Boolean) enabled, tier.intValue(), names, model, modelOn,
                    menu, inputs, outputs, (Boolean) one, tanks, pump, y, numbers, fuels, work, world, body), null,
                    List.copyOf(unknown));
        } catch (Skip e) {
            return new Result(null, e.getMessage(), List.of());
        }
    }

    /**
     * Copia en {@code y} las cifras de generador que no trae desde {@code stock}, su archivo de serie del jar, si los dos
     * son del mismo type. Solo las cifras: lo demás que falte sigue faltando.
     */
    public static void fillFromStock(ConfigurationSection y, ConfigurationSection stock) {
        if (stock == null || !java.util.Objects.equals(y.get("type"), stock.get("type"))) return;
        for (String k : GENERATOR_NUMBERS) if (!y.contains(k) && stock.contains(k)) y.set(k, stock.get(k));
    }

    /**
     * Sus recetas como las lee {@code RecipesConfig}: {@code recipes.<id>} con {@code craft} y, si es una máquina,
     * {@code machines.<id>} con ticks, energy, import, recycle y recipes, con los multiplicadores aplicados.
     */
    public static YamlConfiguration recipeSection(BlockDef d, double energyMultiplier, double timeMultiplier) {
        YamlConfiguration out = new YamlConfiguration();
        ConfigurationSection y = d.yaml();
        if (y.isConfigurationSection("craft")) out.createSection("recipes." + d.id(), copy(y.getConfigurationSection("craft")));
        if (!recipes(d.type())) {
            if (!out.contains("recipes")) out.createSection("recipes"); // sin ninguna sección, el archivo daría error
            return out;
        }
        ConfigurationSection m = out.createSection("machines." + d.id());
        scaled(y, m, energyMultiplier, timeMultiplier);
        if (y.contains("import")) m.set("import", y.get("import"));
        if (d.body() != null && y.contains("from")) m.set("from", y.getStringList("from"));
        ConfigurationSection recycle = y.getConfigurationSection("recycle");
        if (recycle != null) m.createSection("recycle", copy(recycle));
        else if (y.contains("recycle")) m.set("recycle", y.get("recycle")); // RecipesConfig dirá que no vale
        ConfigurationSection recipes = y.getConfigurationSection("recipes");
        if (recipes != null) {
            ConfigurationSection to = m.createSection("recipes");
            for (String name : recipes.getKeys(false)) {
                ConfigurationSection r = recipes.getConfigurationSection(name);
                if (r == null) {
                    to.set(name, recipes.get(name)); // RecipesConfig dirá por qué no vale
                    continue;
                }
                ConfigurationSection c = to.createSection(name, copy(r));
                scaled(r, c, energyMultiplier, timeMultiplier);
            }
        }
        return out;
    }

    /** Un multiplicador de config.yml: 1.0 si falta o si no es un número finito mayor que 0 (esto último, con aviso). */
    public static double multiplier(Object raw, Consumer<String> warn) {
        if (raw == null) return 1.0;
        if (raw instanceof Number n && Double.isFinite(n.doubleValue()) && n.doubleValue() > 0) return n.doubleValue();
        warn.accept(String.valueOf(raw));
        return 1.0;
    }

    /** ticks redondeado al más cercano y energy hacia arriba; lo que no es número se copia tal cual. */
    private static void scaled(ConfigurationSection from, ConfigurationSection to, double energy, double time) {
        if (from.contains("ticks")) {
            Object t = from.get("ticks");
            to.set("ticks", t instanceof Number n ? (Object) Math.round(n.doubleValue() * time) : t);
        }
        if (from.contains("energy")) {
            Object e = from.get("energy");
            // El margen evita que 1000 × 1.1 = 1100.0000000000002 suba a 1101
            to.set("energy", e instanceof Number n ? (Object) (long) Math.ceil(n.doubleValue() * energy - 1e-9) : e);
        }
    }

    private static Map<String, Object> copy(ConfigurationSection s) {
        Map<String, Object> out = new LinkedHashMap<>(); // el orden de los ingredientes se ve en el recetario
        for (String k : s.getKeys(false)) {
            Object v = s.get(k);
            out.put(k, v instanceof ConfigurationSection c ? copy(c) : v);
        }
        return out;
    }

    /** Si es de las que hacen recetas. */
    private static boolean recipes(String type) {
        return type.equals("machine") || type.equals("multiblock");
    }

    /** {@code operations}, {@code pattern}, {@code pieces} y {@code hide-pieces}; {@code from} lo lee RecipesConfig. */
    private static Body body(ConfigurationSection y) throws Skip {
        int batch = (int) number(y, "operations", null, 1, MAX_OPERATIONS, "operations");
        ConfigurationSection p = y.getConfigurationSection("pieces");
        check(p != null && !p.getKeys(false).isEmpty(), "pieces");
        Map<Character, String> pieces = new HashMap<>();
        for (String k : p.getKeys(false)) {
            check(k.length() == 1 && !k.equals("C") && !k.equals(" ") && p.get(k) instanceof String s && ID.matcher(s).matches(), "pieces");
            pieces.put(k.charAt(0), p.getString(k));
        }
        check(y.get("pattern") instanceof List<?>, "pattern");
        List<List<String>> layers = new ArrayList<>();
        for (Object o : y.getList("pattern")) {
            check(o instanceof List<?> rows && rows.stream().allMatch(String.class::isInstance), "pattern");
            layers.add(((List<?>) o).stream().map(String.class::cast).toList());
        }
        com.sack.rpgroll.utilities.multiblock.Pattern pattern = com.sack.rpgroll.utilities.multiblock.Pattern.parse(layers, pieces);
        check(pattern != null, "pattern");
        check(!y.contains("from") || y.get("from") instanceof List<?> l && !l.isEmpty()
                && l.stream().allMatch(o -> o instanceof String s && ID.matcher(s).matches()), "from");
        return new Body(pattern, batch, bool(y, "hide-pieces"));
    }

    /** Las cifras de una máquina sin recetas; un clasificador cobra por ítem y no tarda. */
    private static WorkSpec work(ConfigurationSection y, boolean sorter, long buffer) throws Skip {
        int ticks = sorter ? 0 : (int) number(y, "ticks", null, 5, 72_000, "ticks");
        long energy = number(y, "energy", null, 0, sorter ? buffer / 20 / 64 : buffer / 20 * ticks, "energy");
        return new WorkSpec(ticks, energy, (int) number(y, "xp-per-level", 40L, 0, 10_000, "xp-per-level"),
                keys(y, "enchantments.deny", List.of(), "enchantments").stream()
                        .map(k -> k.contains(":") ? k : "minecraft:" + k).collect(java.util.stream.Collectors.toSet()),
                java.util.Set.copyOf(keys(y, "namespaces", List.of("minecraft"), "namespaces")),
                bool(y, "mending"), bool(y, "foreign-items"), (int) number(y, "rate", 16L, 1, 64, "rate"));
    }

    /** Hasta seis ranuras; si el tipo no usa ese lado, 0 y nada más. */
    private static int side(ConfigurationSection y, String path, boolean used) throws Skip {
        if (used) return y.contains(path) ? slot(y.get(path)) : MAX_SLOTS;
        return (int) number(y, path, 0L, 0, 0, "slots");
    }

    private static WorldSpec world(ConfigurationSection y, String type, boolean orbs, long buffer, List<String> unknown) throws Skip {
        boolean zone = List.of("collector", "feeder", "detector").contains(type);
        int ticks = zone ? 0 : (int) number(y, "ticks", null, 5, 72_000, "ticks");
        String tool = "IRON_PICKAXE";
        if (y.contains("tool")) {
            check(y.get("tool") instanceof String, "tool");
            tool = y.getString("tool").trim().toUpperCase(Locale.ROOT);
            check(TOOL.matcher(tool).matches() && Material.getMaterial(tool) != null, "tool");
        }
        Set<String> deny = new HashSet<>();
        for (String k : keys(y, "deny", List.of(), "deny")) material(k, unknown).ifPresent(deny::add);
        Set<String> actions = Set.copyOf(keys(y, "actions", List.copyOf(WorldSpec.ACTIONS), "actions"));
        check(!actions.isEmpty() && WorldSpec.ACTIONS.containsAll(actions), "actions");
        return new WorldSpec((int) number(y, "radius", 4L, 1, 16, "radius"), ticks,
                number(y, "energy", null, 0, buffer / 20 * Math.max(1, ticks), "energy"),
                (int) number(y, "rate", 16L, 1, 64, "rate"), tool, deny, actions,
                (int) number(y, "min-water", 12L, 1, 64, "min-water"), type.equals("fisher") ? loot(y, unknown) : null,
                (int) number(y, "max-animals", 24L, 1, 256, "max-animals"), orbs, bool(y, "foreign-items"));
    }

    /** {@code loot}: junk y treasure en tanto por ciento, y tres listas de material → peso. */
    private static LootTable loot(ConfigurationSection y, List<String> unknown) throws Skip {
        ConfigurationSection l = y.getConfigurationSection("loot");
        check(l != null, "loot");
        long junk = number(l, "junk", 10L, 0, 100, "loot");
        long treasure = number(l, "treasure", 5L, 0, 100 - junk, "loot");
        return new LootTable(junk / 100.0, treasure / 100.0, weights(l, "fish", unknown), weights(l, "junk-items", unknown),
                weights(l, "treasure-items", unknown));
    }

    private static Map<String, Integer> weights(ConfigurationSection l, String key, List<String> unknown) throws Skip {
        ConfigurationSection s = l.getConfigurationSection(key);
        check(s != null, "loot");
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String k : s.getKeys(false)) {
            int weight = (int) number(s, k, null, 1, 10_000, "loot");
            material(k, unknown).ifPresent(m -> out.put(m, weight));
        }
        check(!out.isEmpty(), "loot");
        return out;
    }

    /** El nombre del material; nada, y a {@code unknown}, si esta versión de Minecraft lo quitó o lo renombró. */
    private static Optional<String> material(String raw, List<String> unknown) {
        String name = raw.trim().toUpperCase(Locale.ROOT);
        if (Material.getMaterial(name) != null) return Optional.of(name);
        unknown.add(name);
        return Optional.empty();
    }

    /** Una lista de textos, en minúsculas. */
    private static List<String> keys(ConfigurationSection y, String path, List<String> def, String reason) throws Skip {
        if (!y.contains(path)) return def;
        check(y.get(path) instanceof List<?> l && l.stream().allMatch(String.class::isInstance), reason);
        return y.getStringList(path).stream().map(s -> s.trim().toLowerCase(java.util.Locale.ROOT)).toList();
    }

    /** Verdadero si falta. */
    private static boolean bool(ConfigurationSection y, String key) throws Skip {
        check(y.get(key, true) instanceof Boolean, key);
        return y.getBoolean(key, true);
    }

    /** {@code fluids}: hasta dos de cada papel, en los índices fijos de una máquina; los que falten, con capacidad 0. */
    private static List<TankSpec> machineTanks(ConfigurationSection y) throws Skip {
        List<Long> in = new ArrayList<>();
        List<Long> out = new ArrayList<>();
        if (y.contains("fluids")) {
            check(y.get("fluids") instanceof List<?>, "fluids");
            for (Object o : y.getList("fluids")) {
                check(o instanceof Map<?, ?> m && ("input".equals(m.get("role")) || "output".equals(m.get("role"))), "fluids");
                Long n = whole(((Map<?, ?>) o).get("capacity"));
                check(n != null && n >= 1 && n <= MAX_MACHINE_TANK, "fluids");
                List<Long> side = "input".equals(((Map<?, ?>) o).get("role")) ? in : out;
                side.add(n);
                check(side.size() <= 2, "fluids");
            }
        }
        while (in.size() < 2) in.add(0L);
        while (out.size() < 2) out.add(0L);
        List<TankSpec> tanks = new ArrayList<>();
        in.forEach(n -> tanks.add(new TankSpec(FluidRole.INPUT, n)));
        out.forEach(n -> tanks.add(new TankSpec(FluidRole.OUTPUT, n)));
        return tanks;
    }

    /** Un número que, si falta, vale el de su nivel: solo entra en {@code numbers} si el archivo lo trae. */
    private static void optional(ConfigurationSection y, Map<String, Long> numbers, String key, long min, long max) throws Skip {
        if (y.contains(key)) numbers.put(key, number(y, key, null, min, max, key));
    }

    /**
     * {@code fuels}: de 1 a 64 ítems, cada uno con sus ticks de quemado (1 a 1000000). Los que esta versión de Minecraft no
     * tiene se saltan y van a {@code unknown}; si no queda ninguno, el bloque no vale.
     */
    private static Map<String, Long> fuels(ConfigurationSection y, List<String> unknown) throws Skip {
        ConfigurationSection f = y.getConfigurationSection("fuels");
        check(f != null && !f.getKeys(false).isEmpty() && f.getKeys(false).size() <= MAX_FUELS, "fuels");
        Map<String, Long> out = new LinkedHashMap<>();
        for (String k : f.getKeys(false)) {
            long ticks = number(f, k, null, 1, 1_000_000, "fuels");
            material(k, unknown).ifPresent(m -> out.put(m, ticks));
        }
        check(!out.isEmpty(), "fuels");
        return out;
    }

    /** Un entero en [min, max]; {@code def} si falta, y si {@code def} es null, obligatorio. */
    private static long number(ConfigurationSection y, String path, Long def, long min, long max, String reason) throws Skip {
        Long n = y.contains(path) || def == null ? whole(y.get(path)) : def;
        check(n != null && n >= min && n <= max, reason);
        return n;
    }

    private static int slot(Object raw) throws Skip {
        Long n = whole(raw);
        check(n != null && n >= 1 && n <= MAX_SLOTS, "slots");
        return n.intValue();
    }

    private static Map<String, String> names(ConfigurationSection y) throws Skip {
        if (!y.contains("name")) return Map.of();
        ConfigurationSection n = y.getConfigurationSection("name");
        check(n != null, "name");
        Map<String, String> out = new HashMap<>();
        for (String k : n.getKeys(false)) {
            check(n.get(k) instanceof String, "name");
            out.put(k, n.getString(k));
        }
        return out;
    }

    private static String text(ConfigurationSection y, String key, Pattern p, String reason) throws Skip {
        if (!y.contains(key)) return null;
        check(y.get(key) instanceof String s && p.matcher(s).matches(), reason);
        return y.getString(key);
    }

    private static Long whole(Object o) {
        return o instanceof Integer || o instanceof Long ? ((Number) o).longValue() : null;
    }

    private static void check(boolean ok, String reason) throws Skip {
        if (!ok) throw new Skip(reason);
    }
}
