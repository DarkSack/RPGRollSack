package com.sack.rpgroll.combat.mastery;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** {@code mastery.yml}. */
public record MasterySettings(boolean enabled, MasteryCurve curve, int pointsPerLevel, double damagePerLevel,
        double staminaPerLevel, Experience experience, boolean resetEnabled, long resetCooldownMs, MasteryTree tree) {

    /** De dónde sale la experiencia y sus topes; ver {@code mastery.yml}. */
    public record Experience(double perDamage, double kill, double perTarget, double perMinute, double spawner,
            double players, boolean noAi) {
    }

    public static final MasterySettings DISABLED = from(new MemoryConfiguration()).off();

    private MasterySettings off() {
        return new MasterySettings(false, curve, pointsPerLevel, damagePerLevel, staminaPerLevel, experience,
                resetEnabled, resetCooldownMs, tree);
    }

    public static MasterySettings from(ConfigurationSection c) {

        ConfigurationSection xp = section(c, "experience");
        ConfigurationSection reset = section(c, "reset");
        ConfigurationSection perLevel = section(c, "per-level");
        return new MasterySettings(c.getBoolean("enabled", true),
                new MasteryCurve(c.getInt("max-level", 30), c.getDouble("base", 100), c.getDouble("growth", 1.12)),
                Math.max(0, c.getInt("points-per-level", 1)), perLevel.getDouble("damage", 0.002),
                perLevel.getDouble("stamina", 0.005),
                new Experience(xp.getDouble("per-damage", 1), xp.getDouble("kill", 0.5), xp.getDouble("per-target", 1.5),
                        xp.getDouble("per-minute", 400), xp.getDouble("spawner", 0.25), xp.getDouble("players", 0),
                        xp.getBoolean("no-ai", false)),
                reset.getBoolean("enabled", true), (long) (reset.getDouble("cooldown-hours", 24) * 3_600_000),
                tree(section(c, "tree")));
    }

    /** Nivel con esta experiencia y los puntos que da. */
    public int points(int level) {
        return (level - 1) * pointsPerLevel;
    }

    private static MasteryTree tree(ConfigurationSection c) {
        List<MasteryNode> nodes = new ArrayList<>();
        for (String id : c.getKeys(false)) {
            ConfigurationSection n = section(c, id);
            Map<Bonus, Double> bonus = new EnumMap<>(Bonus.class);
            ConfigurationSection b = section(n, "bonus");
            for (String key : b.getKeys(false)) {
                try {
                    bonus.put(Bonus.valueOf(key.toUpperCase(Locale.ROOT)), b.getDouble(key));
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("mastery.yml, nodo " + id + ": el bono «" + key
                            + "» no existe (damage, stamina, guard, parry, dodge, technique)");
                }
            }
            nodes.add(new MasteryNode(id, n.getString("branch", "general"), n.getInt("max-rank", 1), n.getInt("cost", 1),
                    n.getStringList("requires"), n.getInt("branch-points", 0), n.getBoolean("capstone"), bonus));
        }
        return new MasteryTree(nodes);
    }

    private static ConfigurationSection section(ConfigurationSection c, String key) {
        ConfigurationSection s = c.getConfigurationSection(key);
        return s != null ? s : new MemoryConfiguration();
    }
}
