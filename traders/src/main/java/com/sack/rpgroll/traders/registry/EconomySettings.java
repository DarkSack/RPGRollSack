package com.sack.rpgroll.traders.registry;

import org.bukkit.configuration.ConfigurationSection;

import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** {@code economy.yml}: cómo se mueven los precios y qué hacer con los ciclos que dan dinero sin fin. */
public record EconomySettings(double maxPrice, double maxDiscount, double minSpread, double stockFactor, Demand demand,
                              Map<String, Double> rarities, TreeMap<Integer, Double> levels, boolean auditOnStart,
                              boolean disableCycles) {

    /** Todo en fracciones del precio: 0.01 = 1 %. */
    public record Demand(boolean enabled, double perTrade, double max, Duration halfLife, double maxPerHour) {
    }

    public static EconomySettings parse(ConfigurationSection c) {
        double maxPrice = c.getDouble("max-price", 1_000_000);
        if (!(maxPrice > 0 && Double.isFinite(maxPrice))) {
            throw bad("max-price", "debe ser mayor que 0");
        }
        Duration halfLife;
        try {
            halfLife = TraderParser.duration(c.getString("demand.half-life", "6h"));
        } catch (IllegalArgumentException e) {
            throw bad("demand.half-life", e.getMessage());
        }
        Map<String, Double> rarities = new HashMap<>();
        TreeMap<Integer, Double> levels = new TreeMap<>();
        for (String key : keys(c, "rarities")) {
            rarities.put(key.toLowerCase(Locale.ROOT), multiplier(c, "rarities." + key));
        }
        for (String key : keys(c, "levels")) {
            try {
                levels.put(Integer.parseInt(key), multiplier(c, "levels." + key));
            } catch (NumberFormatException e) {
                throw bad("levels." + key, "el nivel tiene que ser un número entero");
            }
        }
        // Los multiplicadores en 1 no cambian nada: sin ellos, dos archivos que dicen lo mismo son iguales.
        rarities.values().removeIf(v -> v == 1.0);
        if (levels.values().stream().allMatch(v -> v == 1.0)) {
            levels.clear();
        }
        String onCycle = c.getString("arbitrage.on-cycle", "warn").toLowerCase(Locale.ROOT);
        if (!onCycle.equals("warn") && !onCycle.equals("disable")) {
            throw bad("arbitrage.on-cycle", "debe ser warn o disable: " + onCycle);
        }
        return new EconomySettings(maxPrice, fraction(c, "max-discount", 0.40), fraction(c, "min-spread", 0.10),
                fraction(c, "stock-factor", 0.25),
                new Demand(c.getBoolean("demand.enabled", true), fraction(c, "demand.per-trade", 0.01),
                        fraction(c, "demand.max", 0.50), halfLife, fraction(c, "demand.max-change-per-hour", 0.10)),
                Map.copyOf(rarities), levels, c.getBoolean("arbitrage.on-start", true), onCycle.equals("disable"));
    }

    private static Iterable<String> keys(ConfigurationSection c, String path) {
        ConfigurationSection s = c.getConfigurationSection(path);
        return s == null ? java.util.Set.of() : s.getKeys(false);
    }

    private static double multiplier(ConfigurationSection c, String path) {
        double v = c.getDouble(path, Double.NaN);
        if (!(v > 0 && Double.isFinite(v))) {
            throw bad(path, "debe ser mayor que 0");
        }
        return v;
    }

    private static double fraction(ConfigurationSection c, String path, double def) {
        double v = c.getDouble(path, def);
        if (!(v >= 0 && v < 1)) {
            throw bad(path, "debe estar entre 0 y 1, sin llegar a 1 (0.1 = 10 %)");
        }
        return v;
    }

    private static IllegalArgumentException bad(String path, String why) {
        return new IllegalArgumentException("economy.yml: " + path + " " + why);
    }

    public double rarity(String id) {
        return rarities.getOrDefault(id, 1.0);
    }

    /** El de ese nivel o, si no tiene línea, el del nivel inferior más cercano. */
    public double level(int level) {
        Map.Entry<Integer, Double> e = levels.floorEntry(level);
        return e == null ? 1.0 : e.getValue();
    }
}
