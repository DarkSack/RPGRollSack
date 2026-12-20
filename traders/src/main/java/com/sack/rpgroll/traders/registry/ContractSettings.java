package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.contract.ContractDef;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * {@code contracts.yml}: los tableros y los encargos que salen en ellos.
 *
 * @param failureShare  qué parte de la reputación del encargo se resta al fallarlo
 * @param rerollsPerDay 0 = no se puede volver a sortear
 * @param weights       por rareza
 */
public record ContractSettings(int maxActive, double failureShare, double rerollPrice, String rerollCurrency,
                               int rerollsPerDay, Map<String, Integer> weights, List<ContractDef> contracts,
                               Map<String, BoardDef> boards, boolean givePaper) {

    /** Las casillas de una fila de los menús. */
    public static final int ROW = 7;

    /**
     * @param problems recibe cada plantilla, variante o tablero que se salta, y por qué
     * @throws IllegalArgumentException si lo roto es un ajuste general
     */
    public static ContractSettings parse(ConfigurationSection c, Consumer<String> problems) {
        int maxActive = c.getInt("max-active", 3);
        if (maxActive < 1 || maxActive > ROW) {
            throw ContractParser.bad("max-active", "debe estar entre 1 y " + ROW);
        }
        double share = c.getDouble("failure-share", 0.5);
        if (!(share >= 0 && share <= 1)) {
            throw ContractParser.bad("failure-share", "debe estar entre 0 y 1 (0.5 = la mitad)");
        }
        double price = c.getDouble("reroll.price", 50);
        if (!(price >= 0 && Double.isFinite(price))) {
            throw ContractParser.bad("reroll.price", "no es un número válido, de 0 o más");
        }
        int perDay = c.getInt("reroll.per-day", 2);
        if (perDay < 0) {
            throw ContractParser.bad("reroll.per-day", "no puede ser negativo");
        }
        Map<String, Integer> weights = weights(c.getConfigurationSection("weights"));
        List<ContractDef> contracts = ContractParser.templates(c.getConfigurationSection("templates"), problems);
        contracts.stream().map(ContractDef::rarity).distinct().filter(r -> !weights.containsKey(r))
                .forEach(r -> problems.accept("contracts.yml: la rareza " + r + " no está en weights; pesa 1."));
        return new ContractSettings(maxActive, share, price, c.getString("reroll.currency"), perDay, weights, contracts,
                boards(c.getConfigurationSection("boards"), contracts, problems), c.getBoolean("give-paper", true));
    }

    private static Map<String, Integer> weights(ConfigurationSection s) {
        if (s == null) {
            return Map.of("common", 1);
        }
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String key : s.getKeys(false)) {
            int weight = s.getInt(key, -1);
            if (weight < 0) {
                throw ContractParser.bad("weights." + key, "debe ser un entero de 0 o más");
            }
            out.put(key.toLowerCase(Locale.ROOT), weight);
        }
        return Map.copyOf(out);
    }

    private static Map<String, BoardDef> boards(ConfigurationSection s, List<ContractDef> contracts,
                                                Consumer<String> problems) {
        Map<String, BoardDef> out = new LinkedHashMap<>();
        for (String key : s == null ? List.<String>of() : List.copyOf(s.getKeys(false))) {
            String path = "boards." + key;
            try {
                ContractParser.requireId(key, path);
                ConfigurationSection b = ContractParser.section(s, key, path);
                int daily = b.getInt("daily", 2);
                int weekly = b.getInt("weekly", 1);
                double special = b.getDouble("special-chance", 0);
                if (daily < 0 || weekly < 0) {
                    throw ContractParser.bad(path, "daily y weekly no pueden ser negativos");
                }
                if (!(special >= 0 && special <= 1)) {
                    throw ContractParser.bad(path + ".special-chance", "debe estar entre 0 y 1");
                }
                List<String> templates = new ArrayList<>();
                for (String raw : b.getStringList("templates")) {
                    String id = raw.toLowerCase(Locale.ROOT);
                    if (contracts.stream().noneMatch(c -> c.template().equals(id))) {
                        problems.accept("contracts.yml: " + path + " pide la plantilla " + id
                                + ", que no existe o está mal. Se salta.");
                    } else if (!templates.contains(id)) {
                        templates.add(id);
                    }
                }
                out.put(key, new BoardDef(key, b.getString("name", key), Math.min(ROW, daily), Math.min(ROW, weekly),
                        special, List.copyOf(templates)));
            } catch (IllegalArgumentException e) {
                problems.accept(e.getMessage() + ". Se salta.");
            }
        }
        return java.util.Collections.unmodifiableMap(out);
    }

    public int weight(String rarity) {
        return weights.getOrDefault(rarity, 1);
    }

    public Optional<ContractDef> contract(String id) {
        return contracts.stream().filter(c -> c.id().equals(id)).findFirst();
    }
}
