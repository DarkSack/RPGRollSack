package com.sack.rpgroll.mobs.attack;

import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobParser;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lee y escribe el bloque {@code attacks:} de una criatura. */
public final class AttackParser {

    /** 0,6 s: por debajo no da tiempo a apartarse. */
    public static final int MIN_WARN_TICKS = 12;
    /** Hay que ver el refugio y llegar a él. */
    private static final int MIN_SAFE_TICKS = 40;
    private static final int MAX_SCATTER = 24;
    private static final long DEFAULT_EVERY = 4000;
    private static final Pattern DURATION = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(ms|s|m|h|d)?");

    private AttackParser() {
    }

    public static AttackSet parse(ConfigurationSection section) {

        ConfigurationSection list = section == null ? null : section.getConfigurationSection("list");
        if (list == null) {
            return AttackSet.EMPTY;
        }
        List<AttackDefinition> attacks = new ArrayList<>();
        for (String id : list.getKeys(false)) {
            ConfigurationSection attack = list.getConfigurationSection(id);
            if (attack != null) {
                attacks.add(attack(id, attack));
            }
        }
        return new AttackSet(millis(section.getString("every"), DEFAULT_EVERY), attacks);
    }

    private static AttackDefinition attack(String id, ConfigurationSection yaml) {

        String shape = yaml.getString("shape", "CIRCLE").trim().toUpperCase(Locale.ROOT);
        AttackDefinition.Shape parsed;
        try {
            parsed = AttackDefinition.Shape.valueOf(shape);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("ataque '" + id + "': no existe la forma " + shape);
        }
        double[] range = range(yaml.getString("range", "0-16"), id);
        MobParser actions = new MobParser();
        return new AttackDefinition(id, yaml.getDouble("weight", 10), millis(yaml.getString("cooldown"), 0), range[0],
                range[1], parsed, "TARGET".equalsIgnoreCase(yaml.getString("at")), yaml.getDouble("size", 4),
                yaml.getDouble("width", 2), yaml.getDouble("angle", 90), yaml.getDouble("inner", 2),
                yaml.getInt("max-marks", 8),
                (int) Math.max(parsed == AttackDefinition.Shape.SAFE ? MIN_SAFE_TICKS : MIN_WARN_TICKS,
                        millis(yaml.getString("warn"), 1200) / 50),
                yaml.getString("particle", "CRIT"), yaml.getString("sound"), yaml.getString("animation"),
                actions.parseActions(yaml.getList("start")), actions.parseActions(yaml.getList("hit")),
                actions.parseActions(yaml.getList("end")), when(yaml.getConfigurationSection("when")),
                yaml.getString("then"), Math.clamp(yaml.getInt("scatter", 0), 0, MAX_SCATTER),
                Math.clamp(yaml.getDouble("lead", 0), 0, 1), where(yaml.getString("while"), id));
    }

    private static AttackDefinition.Where where(String raw, String id) {
        try {
            return raw == null ? AttackDefinition.Where.GROUND
                    : AttackDefinition.Where.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("ataque '" + id + "': while '" + raw + "' no es GROUND, AIR ni ANY");
        }
    }

    private static Map<String, Double> when(ConfigurationSection yaml) {
        Map<String, Double> when = new LinkedHashMap<>();
        if (yaml != null) {
            yaml.getKeys(false).forEach(fact -> when.put(fact.toLowerCase(Locale.ROOT), Math.max(0, yaml.getDouble(fact))));
        }
        return when;
    }

    private static double[] range(String raw, String id) {
        String[] parts = raw.trim().split("\\s*-\\s*");
        try {
            return parts.length == 1 ? new double[] {0, Double.parseDouble(parts[0])}
                    : new double[] {Double.parseDouble(parts[0]), Double.parseDouble(parts[1])};
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("ataque '" + id + "': range '" + raw + "' no es un número ni un rango");
        }
    }

    /** Como {@code DurationParser}, y además con decimales ({@code 1.2s}). Sin unidad, segundos. */
    public static long millis(String raw, long fallback) {

        Matcher matcher = raw == null ? null : DURATION.matcher(raw.trim().toLowerCase(Locale.ROOT));
        if (matcher == null || !matcher.matches()) {
            return fallback;
        }
        long unit = switch (matcher.group(2) == null ? "s" : matcher.group(2)) {
            case "ms" -> 1;
            case "m" -> 60_000;
            case "h" -> 3_600_000;
            case "d" -> 86_400_000;
            default -> 1000;
        };
        return Math.round(Double.parseDouble(matcher.group(1)) * unit);
    }

    /** Inverso de {@link #parse}; {@code actions} pasa una lista de acciones a YAML. */
    public static Map<String, Object> toYaml(AttackSet set,
            java.util.function.Function<List<MobAction>, List<Map<String, Object>>> actions) {

        Map<String, Object> list = new LinkedHashMap<>();
        for (AttackDefinition attack : set.list()) {
            Map<String, Object> yaml = new LinkedHashMap<>();
            yaml.put("weight", attack.weight());
            yaml.put("cooldown", attack.cooldownMillis() + "ms");
            yaml.put("range", attack.minRange() + "-" + attack.maxRange());
            yaml.put("shape", attack.shape().name());
            yaml.put("at", attack.atTarget() ? "TARGET" : "SELF");
            yaml.put("size", attack.size());
            yaml.put("width", attack.width());
            yaml.put("angle", attack.angle());
            yaml.put("inner", attack.inner());
            yaml.put("max-marks", attack.maxMarks());
            if (attack.scatter() > 0) {
                yaml.put("scatter", attack.scatter());
            }
            if (attack.lead() > 0) {
                yaml.put("lead", attack.lead());
            }
            if (attack.stage() != AttackDefinition.Where.GROUND) {
                yaml.put("while", attack.stage().name());
            }
            yaml.put("warn", attack.warnTicks() * 50 + "ms");
            yaml.put("particle", attack.particle());
            if (attack.sound() != null) {
                yaml.put("sound", attack.sound());
            }
            if (attack.animation() != null) {
                yaml.put("animation", attack.animation());
            }
            if (!attack.when().isEmpty()) {
                yaml.put("when", attack.when());
            }
            if (attack.then() != null) {
                yaml.put("then", attack.then());
            }
            yaml.put("start", actions.apply(attack.start()));
            yaml.put("hit", actions.apply(attack.hit()));
            yaml.put("end", actions.apply(attack.end()));
            list.put(attack.id(), yaml);
        }
        Map<String, Object> yaml = new LinkedHashMap<>();
        yaml.put("every", set.everyMillis() + "ms");
        yaml.put("list", list);
        return yaml;
    }

}
