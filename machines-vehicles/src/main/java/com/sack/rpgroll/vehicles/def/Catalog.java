package com.sack.rpgroll.vehicles.def;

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
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Los vehículos y los módulos leídos de sus carpetas. Un archivo malo se omite y se avisa; los demás siguen. */
public record Catalog(Map<String, VehicleDef> vehicles, Map<String, ModuleDef> modules, List<String> problems) {
    /** La bodega más grande que se guarda y se enseña. */
    public static final int MAX_STORAGE = 45;
    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");

    public static Catalog load(Path vehicles, Path modules) {
        List<String> problems = new ArrayList<>();
        Map<String, ModuleDef> m = new LinkedHashMap<>();
        each(modules, problems, (id, y) -> m.put(id, module(id, y)));
        Map<String, VehicleDef> v = new LinkedHashMap<>();
        each(vehicles, problems, (id, y) -> v.put(id, vehicle(id, y, m)));
        return new Catalog(Map.copyOf(v), Map.copyOf(m), List.copyOf(problems));
    }

    /** Por qué ese módulo no va en ese vehículo (la cola de una clave de idioma), o vacío si encaja. */
    public Optional<String> incompatible(VehicleDef v, SlotType slot, ModuleDef m) {
        if (m.slot() != slot) return Optional.of("slot");
        ModuleDef.Size room = v.slots().get(slot);
        if (room == null) return Optional.of("no_slot");
        return m.size().compareTo(room) > 0 ? Optional.of("size") : Optional.empty();
    }

    private interface Reader {
        void read(String id, ConfigurationSection y);
    }

    private static void each(Path folder, List<String> problems, Reader reader) {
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
                reader.read(id, y);
            } catch (IOException | InvalidConfigurationException | IllegalArgumentException e) {
                String why = String.valueOf(e.getMessage()).lines().findFirst().orElse("");
                problems.add(folder.getFileName() + "/" + name + ": " + why);
            }
        }
    }

    private static ModuleDef module(String id, ConfigurationSection y) {
        SlotType slot = SlotType.of(y.getString("slot", ""));
        if (slot == null) throw new IllegalArgumentException("slot desconocido: " + y.getString("slot"));
        Map<String, Double> stats = new HashMap<>();
        ConfigurationSection s = y.getConfigurationSection("stats");
        if (s != null) for (String k : s.getKeys(false)) stats.put(k, number(s, k, 0, 1_000_000));
        return new ModuleDef(id, slot, size(y.getString("size", "small")), whole(y, "tier", 1, 5), parts(y, "parts"), Map.copyOf(stats));
    }

    private static VehicleDef vehicle(String id, ConfigurationSection y, Map<String, ModuleDef> modules) {
        Map<SlotType, ModuleDef.Size> slots = new EnumMap<>(SlotType.class);
        section(y, "slots").getValues(false).forEach((k, v) -> slots.put(slot(k), size(String.valueOf(v))));
        Map<SlotType, String> defaults = new EnumMap<>(SlotType.class);
        section(y, "default-modules").getValues(false).forEach((k, v) -> defaults.put(slot(k), String.valueOf(v)));
        for (SlotType t : SlotType.values()) {
            if (t.required() && (!slots.containsKey(t) || !defaults.containsKey(t))) {
                throw new IllegalArgumentException("faltan la ranura o el módulo de serie de " + t.key());
            }
        }
        VehicleDef def = new VehicleDef(id, whole(y, "tier", 1, 5), number(y, "drive.forward", 0.1, 20), number(y, "drive.reverse", 0, 20),
                number(y, "drive.acceleration", 0.1, 100), number(y, "drive.turn", 1, 720), whole(y, "drive.energy", 0, 100_000),
                number(y, "size.width", 0.5, 9), number(y, "size.height", 0.5, 9), number(y, "size.length", 0.5, 12),
                number(y, "size.seat", 0, 8), whole(y, "tunnel.width", 1, 9), whole(y, "tunnel.height", 1, 9),
                number(y, "tunnel.start", 0, 12), number(y, "tunnel.reach", 0, 14), whole(y, "battery", 1, 1_000_000_000),
                whole(y, "storage", 1, MAX_STORAGE), Map.copyOf(slots), Map.copyOf(defaults), parts(y, "body"));
        Catalog all = new Catalog(Map.of(), modules, List.of());
        defaults.forEach((slot, module) -> {
            ModuleDef m = modules.get(module);
            if (m == null) throw new IllegalArgumentException("módulo de serie desconocido: " + module);
            all.incompatible(def, slot, m).ifPresent(why -> {
                throw new IllegalArgumentException("el módulo de serie " + module + " no encaja: " + why);
            });
        });
        return def;
    }

    private static List<Part> parts(ConfigurationSection y, String key) {
        List<Part> out = new ArrayList<>();
        for (Map<?, ?> p : y.getMapList(key)) {
            if (!(p.get("model") instanceof String model) || org.bukkit.NamespacedKey.fromString(model) == null) {
                throw new IllegalArgumentException(key + ": modelo no válido: " + p.get("model"));
            }
            if (!(p.get("at") instanceof List<?> at) || at.size() != 3 || !at.stream().allMatch(Number.class::isInstance)) {
                throw new IllegalArgumentException(key + ": at tiene que ser [x, y, z]");
            }
            Object spin = p.get("spin");
            out.add(new Part(model, spin == null ? Part.Spin.NONE : constant(Part.Spin.class, spin.toString()),
                    ((Number) at.get(0)).doubleValue(), ((Number) at.get(1)).doubleValue(), ((Number) at.get(2)).doubleValue()));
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

    private static int whole(ConfigurationSection y, String key, int min, int max) {
        return (int) number(y, key, min, max);
    }
}
