package com.sack.rpgroll.traders.registry;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * {@code reputation.yml}: los niveles y cómo se ganan puntos.
 *
 * @param levels del peor al mejor; los cerrados, si los hay, son los primeros
 */
public record ReputationSettings(List<Level> levels, double min, double max, double factionShare,
                                 double recoveryPerDay, double perTrade, double perMoney, double dailyCap,
                                 double dailyGreeting, List<QuestRule> quests) {

    /**
     * @param from     puntos desde los que vale; el primero, {@code -Infinity}
     * @param discount fracción a favor del jugador
     * @param closed   no se le vende ni se le compra nada
     */
    public record Level(String id, String name, double from, double discount, Material icon, boolean closed) {
    }

    /** @param quest id de la misión; {@code *} vale por cualquier texto */
    public record QuestRule(String quest, String target, double points) {

        public boolean matches(String id) {
            String regex = Arrays.stream(quest.split("\\*", -1)).map(Pattern::quote).collect(Collectors.joining(".*"));
            return id.toLowerCase(Locale.ROOT).matches(regex);
        }
    }

    /** Los valores de fábrica, los del archivo que trae el jar. */
    public static ReputationSettings bundled() {
        return parse(YamlConfiguration.loadConfiguration(new InputStreamReader(Objects.requireNonNull(
                ReputationSettings.class.getResourceAsStream("/reputation.yml")), StandardCharsets.UTF_8)));
    }

    public static ReputationSettings parse(ConfigurationSection c) {
        double min = number(c, "range.min", -500);
        double max = number(c, "range.max", 10_000);
        if (!(min <= 0 && max >= 0 && min < max)) {
            throw bad("range", "min tiene que ser menor que max, y el 0 (con el que se empieza) estar entre los dos");
        }
        double share = number(c, "faction-share", 0.5);
        if (!(share >= 0 && share <= 1)) {
            throw bad("faction-share", "debe estar entre 0 y 1 (0.5 = la mitad)");
        }
        return new ReputationSettings(levels(c.getConfigurationSection("levels")), min, max, share,
                positive(c, "recovery-per-day", 10), positive(c, "sources.trade.per-trade", 1),
                positive(c, "sources.trade.per-money", 0.02), positive(c, "sources.trade.daily-cap", 40),
                positive(c, "sources.daily-greeting", 2), quests(c.getMapList("sources.quests")));
    }

    private static List<Level> levels(ConfigurationSection s) {
        List<Level> out = new ArrayList<>();
        for (String key : s == null ? List.<String>of() : List.copyOf(s.getKeys(false))) {
            String path = "levels." + key;
            Level last = out.isEmpty() ? null : out.getLast();
            if (last == null && s.isSet(key + ".from")) {
                throw bad(path + ".from", "sobra: el primer nivel es todo lo que quede por debajo del segundo");
            }
            if (last != null && !s.isSet(key + ".from")) {
                throw bad(path + ".from", "falta");
            }
            double from = last == null ? Double.NEGATIVE_INFINITY : number(s, key + ".from", path + ".from", 0);
            if (last != null && from <= last.from()) {
                throw bad(path + ".from", "tiene que ser mayor que el del nivel anterior");
            }
            double discount = number(s, key + ".discount", path + ".discount", 0);
            if (!(discount > -1 && discount < 1)) {
                throw bad(path + ".discount", "debe estar entre -1 y 1, sin llegar (0.1 = 10 %)");
            }
            String icon = s.getString(key + ".icon", "PAPER");
            Material material = Material.matchMaterial(icon.toUpperCase(Locale.ROOT));
            if (material == null) {
                throw bad(path + ".icon", "no es un ítem de Minecraft: " + icon);
            }
            boolean closed = s.getBoolean(key + ".closed");
            if (closed && (last != null && !last.closed() || from > 0)) {
                throw bad(path + ".closed", "solo puede llevarlo el nivel más bajo, o los más bajos");
            }
            out.add(new Level(key.toLowerCase(Locale.ROOT), s.getString(key + ".name", key.toLowerCase(Locale.ROOT)),
                    from, discount, material, closed));
        }
        if (out.size() < 2) {
            throw bad("levels", "necesita al menos dos niveles");
        }
        Level start = at(out, 0);
        if (start.closed()) {
            throw bad("levels." + start.id() + ".closed", "es el nivel de 0 puntos, en el que empiezan todos");
        }
        return List.copyOf(out);
    }

    private static List<QuestRule> quests(List<Map<?, ?>> list) {
        List<QuestRule> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            Map<?, ?> m = list.get(i);
            String path = "sources.quests[" + i + "]";
            if (!(m.get("points") instanceof Number points) || !Double.isFinite(points.doubleValue())) {
                throw bad(path + ".points", "falta o no es un número");
            }
            out.add(new QuestRule(text(m, "quest", path), text(m, "target", path), points.doubleValue()));
        }
        return List.copyOf(out);
    }

    private static String text(Map<?, ?> m, String key, String path) {
        Object value = m.get(key);
        if (value == null || value.toString().isBlank()) {
            throw bad(path + "." + key, "falta");
        }
        return value.toString().trim().toLowerCase(Locale.ROOT);
    }

    private static double positive(ConfigurationSection c, String path, double def) {
        double v = number(c, path, def);
        if (v < 0) {
            throw bad(path, "no puede ser negativo");
        }
        return v;
    }

    private static double number(ConfigurationSection c, String path, double def) {
        return number(c, path, path, def);
    }

    private static double number(ConfigurationSection c, String key, String path, double def) {
        double v = c.isSet(key) ? c.getDouble(key, Double.NaN) : def;
        if (!Double.isFinite(v)) {
            throw bad(path, "no es un número válido");
        }
        return v;
    }

    private static IllegalArgumentException bad(String path, String why) {
        return new IllegalArgumentException("reputation.yml: " + path + " " + why);
    }

    private static Level at(List<Level> levels, double points) {
        Level found = levels.getFirst();
        for (Level l : levels) {
            if (points >= l.from()) {
                found = l;
            }
        }
        return found;
    }

    public Level levelAt(double points) {
        return at(levels, points);
    }

    public Optional<Level> next(Level level) {
        return levels.stream().filter(l -> l.from() > level.from()).findFirst();
    }

    public Optional<Level> level(String id) {
        return levels.stream().filter(l -> l.id().equals(id)).findFirst();
    }

    /** Un nivel que no existe no lo cumple nadie: borrar uno no abre lo que lo pedía. */
    public boolean atLeast(double points, String level) {
        return level(level).filter(l -> points >= l.from()).isPresent();
    }

    /** Los puntos a los que se vuelve a comerciar. */
    public double opensAt() {
        return levels.stream().filter(l -> !l.closed()).findFirst().orElseThrow().from();
    }
}
