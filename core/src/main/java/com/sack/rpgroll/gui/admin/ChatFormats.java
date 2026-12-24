package com.sack.rpgroll.gui.admin;

import com.sack.rpgroll.api.stats.StatType;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.config.DefinitionFiles;
import com.sack.rpgroll.gameplay.job.JobReward;

import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/** Lo que se escribe por chat en los editores. Lo que no se entiende lanza {@link IllegalArgumentException}. */
final class ChatFormats {

    private ChatFormats() {
    }

    /** Pasa a {@code action} lo que entiende {@code parser}; si no lo entiende, se lo dice al jugador. */
    static <T> void read(Player player, LangManager lang, String line, Function<String, T> parser,
            Consumer<T> action) {
        T value;
        try {
            value = parser.apply(line);
        } catch (IllegalArgumentException e) {
            lang.send(player, "chat_prompt_manager.invalid_value", "value", e.getMessage());
            return;
        }
        action.accept(value);
    }

    static String id(String line) {
        String id = line.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (!DefinitionFiles.isId(id)) {
            throw new IllegalArgumentException(line);
        }
        return id;
    }

    /** {@code STR=3,CON=2}; "" es ninguno. Antes, lo que no se entendía se perdía sin avisar. */
    static Map<StatType, Integer> attributes(String line) {
        Map<StatType, Integer> attributes = new EnumMap<>(StatType.class);
        for (String part : list(line, ",")) {
            String[] pair = part.split("=", 2);
            StatType stat = StatType.fromString(pair[0].trim());
            if (stat == null || pair.length != 2) {
                throw new IllegalArgumentException(part);
            }
            attributes.put(stat, whole(pair[1]));
        }
        return attributes;
    }

    /** Lo que hay entre cada {@code separator}, sin espacios ni trozos vacíos. */
    static List<String> list(String line, String separator) {
        return Arrays.stream(line.split(separator)).map(String::trim).filter(part -> !part.isEmpty()).toList();
    }

    /** {@code TARGET;oro;xp}. */
    static Map.Entry<String, JobReward> reward(String line) {
        String[] parts = parts(line, ";", 3);
        if (parts[0].isEmpty() || parts[0].contains(".")) { // el punto parte la clave del YAML en dos
            throw new IllegalArgumentException(line);
        }
        return Map.entry(parts[0].toUpperCase(Locale.ROOT), new JobReward(money(parts[1]), count(parts[2])));
    }

    static String[] parts(String line, String separator, int amount) {
        String[] parts = line.trim().split("\\s*" + separator + "\\s*", -1);
        if (parts.length != amount) {
            throw new IllegalArgumentException(line);
        }
        return parts;
    }

    static int whole(String text) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(text);
        }
    }

    static int count(String text) {
        int value = whole(text);
        if (value < 0) {
            throw new IllegalArgumentException(text);
        }
        return value;
    }

    /** Sin «NaN» ni infinitos, que Java acepta como número. */
    static double decimal(String text) {
        try {
            double value = Double.parseDouble(text.trim());
            if (Double.isFinite(value)) {
                return value;
            }
        } catch (NumberFormatException e) {
            // Se avisa abajo.
        }
        throw new IllegalArgumentException(text);
    }

    static double money(String text) {
        double value = decimal(text);
        if (value < 0) {
            throw new IllegalArgumentException(text);
        }
        return value;
    }

    /** {@code value + step} sin la cola binaria: 0.1 tres veces daba 0.30000000000000004. */
    static double step(double value, double step, double min) {
        return Math.max(min, BigDecimal.valueOf(value).add(BigDecimal.valueOf(step))
                .setScale(4, RoundingMode.HALF_UP).doubleValue());
    }
}
