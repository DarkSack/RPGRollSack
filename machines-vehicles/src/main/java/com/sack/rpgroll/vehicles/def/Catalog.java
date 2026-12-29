package com.sack.rpgroll.vehicles.def;

import com.sack.rpgroll.vehicles.vehicle.ArmMode;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Los vehículos y los módulos leídos de sus carpetas. Un archivo malo se omite y se avisa; los demás siguen. */
public final class Catalog {
    /** La bodega más grande que se guarda y se enseña. */
    public static final int MAX_STORAGE = 135;
    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");
    private static final Pattern TURN = Pattern.compile("([A-Za-z_]+)(?: ([1-9]|1[0-6]))?");
    private static final List<String> LOCALES = List.of("es", "en", "pt_BR");

    private Map<String, VehicleDef> vehicles;
    private Map<String, ModuleDef> modules;
    private List<String> problems;
    /** {@code <id>.name} y {@code <id>.lore} de los archivos que los traen: un texto por idioma. */
    private Map<String, Map<String, String>> texts;

    private Catalog(Map<String, VehicleDef> vehicles, Map<String, ModuleDef> modules, List<String> problems, Map<String, Map<String, String>> texts) {
        this.vehicles = vehicles;
        this.modules = modules;
        this.problems = problems;
        this.texts = texts;
    }

    public Map<String, VehicleDef> vehicles() { return vehicles; }
    public Map<String, ModuleDef> modules() { return modules; }
    public List<String> problems() { return problems; }

    /** Pasa a ser {@code next}, para quienes ya lo tienen: una recarga. */
    public void become(Catalog next) {
        vehicles = next.vehicles;
        modules = next.modules;
        problems = next.problems;
        texts = next.texts;
    }

    /** El nombre o la descripción que trae el propio archivo, o null: entonces sale de lang/. */
    public String text(String idAndField, String locale) {
        Map<String, String> t = texts.get(idAndField);
        return t == null ? null : t.getOrDefault(locale, t.values().iterator().next());
    }

    public static Catalog load(Path vehicles, Path modules) {
        List<String> problems = new ArrayList<>();
        Map<String, Map<String, String>> texts = new HashMap<>();
        Map<String, ModuleDef> m = new LinkedHashMap<>();
        each(modules, problems, texts, (id, y) -> m.put(id, module(id, y)));
        Map<String, VehicleDef> v = new LinkedHashMap<>();
        each(vehicles, problems, texts, (id, y) -> v.put(id, vehicle(id, y, m)));
        return new Catalog(java.util.Collections.unmodifiableMap(v), java.util.Collections.unmodifiableMap(m), List.copyOf(problems), texts);
    }

    /** Por qué ese módulo no va en ese vehículo (la cola de una clave de idioma), o vacío si encaja. */
    public static Optional<String> incompatible(VehicleDef v, ModuleDef m) {
        SlotDef room = v.slots().get(m.slot());
        if (room == null) return Optional.of("no_slot");
        if (!room.accepts().isEmpty() && !room.accepts().contains(m.kind())) return Optional.of("kind");
        if (m.kind().equals("road") && v.offroad() == 0) return Optional.of("kind"); // lo de los coches, solo en los coches
        return m.size().compareTo(room.size()) > 0 ? Optional.of("size") : Optional.empty();
    }

    private interface Reader {
        void read(String id, ConfigurationSection y);
    }

    private static void each(Path folder, List<String> problems, Map<String, Map<String, String>> texts, Reader reader) {
        List<Path> files;
        try (Stream<Path> s = Files.list(folder)) {
            files = s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        } catch (IOException e) {
            problems.add(folder + ": " + e);
            return;
        }
        for (Path f : files) {
            String name = f.getFileName().toString();
            String id = name.substring(0, name.length() - 4);
            try {
                if (!ID.matcher(id).matches()) throw new IllegalArgumentException("el nombre solo admite a-z, 0-9 y _");
                YamlConfiguration y = new YamlConfiguration();
                y.loadFromString(Files.readString(f));
                if (!y.getBoolean("enabled", true)) continue;
                reader.read(id, y);
                for (String field : List.of("name", "lore")) text(y, field).ifPresent(t -> texts.put(id + "." + field, t));
            } catch (IOException | InvalidConfigurationException | IllegalArgumentException e) {
                String why = String.valueOf(e.getMessage()).lines().findFirst().orElse("");
                problems.add(folder.getFileName() + "/" + name + ": " + why);
            }
        }
    }

    /** Un texto suelto, el mismo en todos los idiomas, o uno por idioma. */
    private static Optional<Map<String, String>> text(ConfigurationSection y, String field) {
        Map<String, String> out = new LinkedHashMap<>();
        ConfigurationSection each = y.getConfigurationSection(field);
        if (each != null) for (String l : LOCALES) if (each.getString(l) != null) out.put(l, each.getString(l));
        if (each == null && y.getString(field) != null) out.put(LOCALES.getFirst(), y.getString(field));
        return out.isEmpty() ? Optional.empty() : Optional.of(out);
    }

    private static ModuleDef module(String id, ConfigurationSection y) {
        SlotType slot = SlotType.of(y.getString("slot", ""));
        if (slot == null) throw new IllegalArgumentException("slot desconocido: " + y.getString("slot"));
        Map<String, Double> stats = new HashMap<>();
        ConfigurationSection s = y.getConfigurationSection("stats");
        if (s != null) for (String k : s.getKeys(false)) {
            if (!Stats.KEYS.containsKey(k)) throw new IllegalArgumentException("stats: no existe " + k + "; valen " + Stats.KEYS.keySet());
            stats.put(k, number(s, k, 0, 1_000_000_000));
        }
        Map<String, Integer> effects = new HashMap<>();
        ConfigurationSection e = y.getConfigurationSection("effects");
        if (e != null) for (String k : e.getKeys(false)) effects.put(k.toLowerCase(Locale.ROOT), whole(e, k, 1, 10));
        Map<String, Integer> fuels = new HashMap<>();
        ConfigurationSection f = y.getConfigurationSection("fuels");
        if (f != null) for (String k : f.getKeys(false)) fuels.put(k, whole(f, k, 1, 100_000));
        return new ModuleDef(id, slot, size(y.getString("size", "small")), whole(y, "tier", 1, 5), y.getString("kind", ""), model(y, id), parts(y, "parts"),
                Map.copyOf(stats), work(y.getConfigurationSection("work"), slot), new Materials(y.getStringList("items")), turns(y.getConfigurationSection("turns")), Map.copyOf(fuels), Map.copyOf(effects));
    }

    private static Work work(ConfigurationSection y, SlotType slot) {
        if (y == null) {
            if (slot.tool()) throw new IllegalArgumentException("falta work: es una herramienta");
            return null;
        }
        Work.Type type = constant(Work.Type.class, y.getString("type", ""));
        if (!slot.tool() || (type == Work.Type.HEAD) != (slot == SlotType.TOOL)) throw new IllegalArgumentException("work: head va en la ranura tool, y los demás en front o rear");
        Map<Material, Material> convert = new HashMap<>();
        if (type == Work.Type.CONVERT) section(y, "convert").getValues(false).forEach((a, b) -> convert.put(block(a), block(String.valueOf(b))));
        if (type == Work.Type.MIX) section(y, "convert").getValues(false).forEach((a, b) -> convert.put(block(a), block(String.valueOf(b))));
        Map<Material, Integer> with = new HashMap<>();
        if (type == Work.Type.MIX) for (String k : section(y, "with").getKeys(false)) with.put(block(k), whole(y, "with." + k, 1, 64));
        boolean place = type == Work.Type.PLACE;
        int width = or(y, "width", type == Work.Type.HEAD || place ? 1 : 0, 0, 15);
        boolean arm = type == Work.Type.ARM;
        List<String> recipes = List.copyOf(y.getStringList("recipes"));
        if (type == Work.Type.PROCESS && recipes.isEmpty()) throw new IllegalArgumentException("work: process necesita recipes, los ids de las máquinas de Utilities");
        return new Work(type, width, or(y, "height", type == Work.Type.HEAD || place ? 1 : 0, 0, place ? 32 : 9), or(y, "from", 0, place ? -32 : -9, 9), new Materials(y.getStringList("only")),
                y.getBoolean("fill"), Map.copyOf(convert), arm || type == Work.Type.WINCH || type == Work.Type.PLATFORM ? number(y, "boom", .2, 40) : type == Work.Type.SORT ? number(y, "reach", 1, 16) : 0, arm ? number(y, "stick", .2, 40) : 0, constant(Work.Shape.class, y.getString("shape", y.getBoolean("cable") ? "cable" : "jointed")),
                y.getBoolean("fell"), y.getBoolean("replant"), y.getBoolean("lift"), or(y, "load", 0, 0, 3), y.getBoolean("hoist"),
                y.getBoolean("level"), y.getBoolean("pour"), y.getBoolean("swap"), y.getBoolean("once"), List.copyOf(y.getStringList("devices")),
                type == Work.Type.MIX ? new Work.Mix(Map.copyOf(with), y.getString("fluid", "water"), whole(y, "water", 0, 100_000), whole(y, "amount", 1, 64)) : null,
                recipes, or(y, "batch", 1, 1, 64));
    }

    /** {@code OAK_LOG: OAK_PLANKS 4} */
    private static Map<Material, ModuleDef.Turn> turns(ConfigurationSection y) {
        Map<Material, ModuleDef.Turn> out = new HashMap<>();
        if (y != null) y.getValues(false).forEach((from, to) -> {
            Matcher m = TURN.matcher(String.valueOf(to));
            if (!m.matches()) throw new IllegalArgumentException("turns: " + from + " tiene que ser MATERIAL o MATERIAL cantidad (1 a 16)");
            out.put(block(from), new ModuleDef.Turn(block(m.group(1)), m.group(2) == null ? 1 : Integer.parseInt(m.group(2))));
        });
        return Map.copyOf(out);
    }

    private static Material block(String name) {
        Material m = Material.matchMaterial(name);
        if (m == null) throw new IllegalArgumentException("material desconocido: " + name);
        return m;
    }

    private static String model(ConfigurationSection y, String id) {
        String model = y.getString("item", "rpgroll_vehicles:" + id);
        if (org.bukkit.NamespacedKey.fromString(model) == null) throw new IllegalArgumentException("item: modelo no válido: " + model);
        return model;
    }

    private static VehicleDef vehicle(String id, ConfigurationSection y, Map<String, ModuleDef> modules) {
        Map<SlotType, SlotDef> slots = new EnumMap<>(SlotType.class);
        ConfigurationSection each = section(y, "slots");
        for (String k : each.getKeys(false)) {
            ConfigurationSection s = each.getConfigurationSection(k);
            if (s == null) throw new IllegalArgumentException("slots." + k + " tiene que ser {size, at, scale}");
            double[] at = vector(s.get("at"), "slots." + k + ".at");
            slots.put(slot(k), new SlotDef(size(s.getString("size", "small")), at[0], at[1], at[2], s.contains("scale") ? number(s, "scale", .05, 20) : 1,
                    s.contains("yaw") ? number(s, "yaw", -360, 360) : 0, List.copyOf(s.getDoubleList("axles")), Set.copyOf(s.getStringList("accepts"))));
        }
        Map<SlotType, String> defaults = new EnumMap<>(SlotType.class);
        section(y, "default-modules").getValues(false).forEach((k, v) -> defaults.put(slot(k), String.valueOf(v)));
        if (!slots.containsKey(SlotType.MOTION)) throw new IllegalArgumentException("falta la ranura motion");
        for (SlotType t : slots.keySet()) {
            if (t.required() && !defaults.containsKey(t)) throw new IllegalArgumentException("falta el módulo de serie de " + t.key());
        }
        double width = number(y, "size.width", 0.5, 15), height = number(y, "size.height", 0.5, 24), length = number(y, "size.length", 0.5, 12);
        double start = y.contains("tunnel.start") ? number(y, "tunnel.start", 0, 12) : length / 2 - .12;
        VehicleDef def = new VehicleDef(id, whole(y, "tier", 1, 5), model(y, id), number(y, "drive.forward", 0.1, 20), number(y, "drive.reverse", 0, 20),
                number(y, "drive.acceleration", 0.1, 100), number(y, "drive.turn", 1, 720), whole(y, "drive.energy", 0, 100_000),
                width, height, length, number(y, "size.seat", 0, 24), y.contains("size.seat-x") ? number(y, "size.seat-x", -6, 6) : 0, y.contains("size.seat-z") ? number(y, "size.seat-z", -6, 6) : 0, seats(y), or(y, "tunnel.width", (int) Math.ceil(width), 1, 15),
                or(y, "tunnel.height", Math.min(9, (int) Math.ceil(height)), 1, 9), start, y.contains("tunnel.reach") ? number(y, "tunnel.reach", 0, 14) : start + 1.35,
                whole(y, "battery", 1, 1_000_000_000), whole(y, "storage", 1, MAX_STORAGE), number(y, "cooling", 0, 1000), y.getBoolean("turret"), constant(ArmMode.class, y.getString("arm", "bite")), y.getBoolean("rails"), y.getBoolean("fixed"), y.contains("size.legs") ? number(y, "size.legs", .1, 4) : 0,
                y.contains("drive.offroad") ? number(y, "drive.offroad", 0.1, 20) : 0, y.contains("horn") ? number(y, "horn", .5, 2) : 0, paint(y.getString("paint")),
                java.util.Collections.unmodifiableMap(slots), Map.copyOf(defaults), parts(y, "body"));
        defaults.forEach((slot, module) -> {
            ModuleDef m = modules.get(module);
            if (m == null) throw new IllegalArgumentException("módulo de serie desconocido: " + module);
            if (m.slot() != slot) throw new IllegalArgumentException("el módulo de serie " + module + " no es de " + slot.key());
            incompatible(def, m).ifPresent(why -> {
                throw new IllegalArgumentException("el módulo de serie " + module + " no encaja: " + why);
            });
        });
        return def;
    }

    private static int paint(String hex) {
        if (hex == null) return -1;
        if (!hex.matches("#[0-9a-fA-F]{6}")) throw new IllegalArgumentException("paint tiene que ser \"#rrggbb\": " + hex);
        return Integer.parseInt(hex.substring(1), 16);
    }

    private static List<VehicleDef.Seat> seats(ConfigurationSection y) {
        List<?> each = y.getList("seats", List.of());
        if (each.size() > 7) throw new IllegalArgumentException("seats: como mucho 7");
        return each.stream().map(o -> {
            double[] at = vector(o, "seats");
            return new VehicleDef.Seat(at[0], at[1], at[2]);
        }).toList();
    }

    private static double[] vector(Object at, String key) {
        if (!(at instanceof List<?> l) || l.size() != 3 || !l.stream().allMatch(Number.class::isInstance)) throw new IllegalArgumentException(key + " tiene que ser [x, y, z]");
        return l.stream().mapToDouble(n -> ((Number) n).doubleValue()).toArray();
    }

    private static List<Part> parts(ConfigurationSection y, String key) {
        List<Part> out = new ArrayList<>();
        for (Map<?, ?> p : y.getMapList(key)) {
            if (!(p.get("model") instanceof String model) || org.bukkit.NamespacedKey.fromString(model) == null) {
                throw new IllegalArgumentException(key + ": modelo no válido: " + p.get("model"));
            }
            double[] at = p.containsKey("at") ? vector(p.get("at"), key + ": at") : new double[3];
            Object spin = p.get("spin");
            out.add(new Part(model, spin == null ? Part.Spin.NONE : constant(Part.Spin.class, spin.toString()), at[0], at[1], at[2],
                    p.get("scale") instanceof Number n ? n.doubleValue() : 1, p.get("radius") instanceof Number n ? n.doubleValue() : .35, Boolean.TRUE.equals(p.get("fixed"))));
        }
        return List.copyOf(out);
    }

    private static ConfigurationSection section(ConfigurationSection y, String key) {
        ConfigurationSection s = y.getConfigurationSection(key);
        if (s == null) throw new IllegalArgumentException("falta " + key);
        return s;
    }

    private static SlotType slot(String key) {
        SlotType t = SlotType.of(key);
        if (t == null) throw new IllegalArgumentException("ranura desconocida: " + key);
        return t;
    }

    private static ModuleDef.Size size(String s) {
        return constant(ModuleDef.Size.class, s);
    }

    private static <E extends Enum<E>> E constant(Class<E> type, String s) {
        try {
            return Enum.valueOf(type, s.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("valor desconocido: " + s);
        }
    }

    private static double number(ConfigurationSection y, String key, double min, double max) {
        if (!(y.get(key) instanceof Number n)) throw new IllegalArgumentException("falta el número " + key);
        double v = n.doubleValue();
        if (!(v >= min && v <= max)) throw new IllegalArgumentException(key + " tiene que estar entre " + min + " y " + max + ": " + v);
        return v;
    }

    private static int or(ConfigurationSection y, String key, int missing, int min, int max) {
        return y.contains(key) ? whole(y, key, min, max) : missing;
    }

    private static int whole(ConfigurationSection y, String key, int min, int max) {
        return (int) number(y, key, min, max);
    }
}
