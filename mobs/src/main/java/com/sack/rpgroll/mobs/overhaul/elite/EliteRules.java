package com.sack.rpgroll.mobs.overhaul.elite;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@code elites/_rules.yml}: cuántos modificadores trae cada rareza, cuáles no van juntos y los límites.
 *
 * @param forbidden nunca todos los de un grupo a la vez
 * @param lootTable una tirada de esta tabla por modificador
 */
public record EliteRules(Map<String, Tier> tiers, List<Set<String>> forbidden, Limits limits,
        String lootTable) {

    private static final String LOOT_TABLE = "elite_rewards";

    /** @param chance de 0 a 100; si toca, entre {@code min} y {@code max} modificadores */
    public record Tier(double chance, int min, int max) {
    }

    /** @param hit golpe de referencia; {@code maxSeconds}, lo que puede aguantarlo una criatura */
    public record Limits(double hit, double hitsPerSecond, double maxSeconds, double maxDamageMultiplier,
            double maxScale) {

        public static final Limits DEFAULTS = new Limits(7, 1.6, 45, 2.0, 1.6);
    }

    public static EliteRules from(ConfigurationSection file) {

        if (file == null) {
            return new EliteRules(Map.of(), List.of(), Limits.DEFAULTS, LOOT_TABLE);
        }

        Map<String, Tier> tiers = new HashMap<>();
        ConfigurationSection list = file.getConfigurationSection("tiers");
        if (list != null) {
            for (String id : list.getKeys(false)) {
                ConfigurationSection tier = list.getConfigurationSection(id);
                if (tier != null) {
                    tiers.put(id, tier(tier.getDouble("chance", 100), tier.getString("count", "1")));
                }
            }
        }

        List<Set<String>> forbidden = new ArrayList<>();
        for (Object line : file.getList("forbidden", List.of())) {
            if (line instanceof List<?> ids && ids.size() > 1) {
                forbidden.add(ids.stream().map(id -> String.valueOf(id).trim().toLowerCase(Locale.ROOT))
                        .collect(Collectors.toUnmodifiableSet()));
            }
        }

        Limits d = Limits.DEFAULTS;
        return new EliteRules(Map.copyOf(tiers), List.copyOf(forbidden), new Limits(
                positive(file, "hit", d.hit()), positive(file, "hits-per-second", d.hitsPerSecond()),
                positive(file, "max-seconds", d.maxSeconds()),
                positive(file, "max-damage-multiplier", d.maxDamageMultiplier()),
                positive(file, "max-scale", d.maxScale())), file.getString("loot-table", LOOT_TABLE));
    }

    /** {@code count} es un número o un rango: 2-3. Mal escrito, 1. */
    private static Tier tier(double chance, String count) {
        String[] parts = count.trim().split("\\s*-\\s*", 2);
        try {
            int a = Math.max(0, Integer.parseInt(parts[0]));
            int b = parts.length == 1 ? a : Math.max(0, Integer.parseInt(parts[1]));
            return new Tier(chance, Math.min(a, b), Math.max(a, b));
        } catch (NumberFormatException e) {
            return new Tier(chance, 1, 1);
        }
    }

    private static double positive(ConfigurationSection file, String key, double def) {
        double value = file.getDouble("limits." + key, def);
        return value > 0 ? value : def;
    }

}
