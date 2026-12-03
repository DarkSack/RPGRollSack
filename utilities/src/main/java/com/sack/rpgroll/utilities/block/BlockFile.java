package com.sack.rpgroll.utilities.block;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * El archivo YAML de un bloque: qué es y, para las máquinas, sus recetas en el formato de recipes.yml. Puro: sin servidor
 * ni archivos.
 */
public final class BlockFile {
    /** Los tipos que un archivo puede crear; los demás comportamientos son código. */
    static final List<String> TYPES = List.of("machine");
    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");
    private static final Pattern MODEL = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final int MAX_SLOTS = 6;

    /** El bloque, o el primer motivo por el que se omite; uno de los dos es null. */
    public record Result(BlockDef def, String reason) {}

    private static final class Skip extends Exception {
        private Skip(String reason) {
            super(reason, null, false, false);
        }
    }

    private BlockFile() {}

    public static Result parse(String id, ConfigurationSection y) {
        try {
            check(ID.matcher(id).matches(), "id");
            Object type = y.get("type");
            check(type instanceof String t && TYPES.contains(t), "type");
            Long tier = whole(y.get("tier"));
            check(tier != null && tier >= 1 && tier <= 3, "tier");
            ConfigurationSection slots = y.getConfigurationSection("slots");
            check(slots != null, "slots");
            int inputs = slot(slots.get("inputs"));
            int outputs = slots.contains("outputs") ? slot(slots.get("outputs")) : MAX_SLOTS;
            Object one = slots.get("one_per_ingredient", false);
            check(one instanceof Boolean, "slots");
            Map<String, String> names = names(y);
            String model = text(y, "model", MODEL, "model");
            String modelOn = text(y, "model_on", MODEL, "model");
            String menu = text(y, "menu", ID, "menu");
            check(!y.contains("craft") || y.isConfigurationSection("craft"), "craft");
            Object enabled = y.get("enabled", true);
            check(enabled instanceof Boolean, "enabled");
            return new Result(new BlockDef(id, (String) type, (Boolean) enabled, tier.intValue(), names, model, modelOn,
                    menu, inputs, outputs, (Boolean) one, y), null);
        } catch (Skip e) {
            return new Result(null, e.getMessage());
        }
    }

    /**
     * Sus recetas como las lee {@code RecipesConfig}: {@code recipes.<id>} con {@code craft} y {@code machines.<id>} con
     * ticks, energy, import y recipes, con los multiplicadores aplicados.
     */
    public static YamlConfiguration recipeSection(BlockDef d, double energyMultiplier, double timeMultiplier) {
        YamlConfiguration out = new YamlConfiguration();
        ConfigurationSection y = d.yaml();
        if (y.isConfigurationSection("craft")) out.createSection("recipes." + d.id(), copy(y.getConfigurationSection("craft")));
        ConfigurationSection m = out.createSection("machines." + d.id());
        scaled(y, m, energyMultiplier, timeMultiplier);
        if (y.contains("import")) m.set("import", y.get("import"));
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
