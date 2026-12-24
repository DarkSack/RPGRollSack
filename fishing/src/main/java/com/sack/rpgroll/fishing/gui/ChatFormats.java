package com.sack.rpgroll.fishing.gui;

import com.sack.rpgroll.common.lang.LangManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lo que se escribe por chat en el Magic Studio. Un valor que no se entiende es una {@link IllegalArgumentException}
 * con ese valor de mensaje: guardarlo dejaba iconos, colores y reactivos que no existen.
 */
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
            lang.send(player, "gui.common.invalid_value", "value", e.getMessage());
            return;
        }
        action.accept(value);
    }

    /** Un id nuevo es también el nombre de su archivo: sin barras ni puntos, y sin «_» delante, que no se carga. */
    static String id(String line) {
        String id = line.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (!id.matches("[\\p{L}\\p{N}][\\p{L}\\p{N}_-]*")) {
            throw new IllegalArgumentException(line);
        }
        return id;
    }

    /** Lo que pedían escribir los textos de antes; en inglés y portugués se guardaba la palabra como si fuera un id. */
    private static final Set<String> NONE = Set.of("", "ninguno", "ninguna", "none", "nenhum", "nenhuma");

    /** "" (clic derecho) es ninguno. */
    static String orNone(String line) {
        String value = line.trim();
        return NONE.contains(value.toLowerCase(Locale.ROOT)) ? null : value;
    }

    /** El id de algo que ya existe, o ninguno. */
    static Function<String, String> idOrNone(Predicate<String> exists) {
        return line -> {
            String id = orNone(line);
            if (id == null) {
                return null;
            }
            id = id.toLowerCase(Locale.ROOT);
            if (!exists.test(id)) {
                throw new IllegalArgumentException(line);
            }
            return id;
        };
    }

    static String material(String line) {
        Material material = Material.matchMaterial(line.trim());
        if (material == null) {
            throw new IllegalArgumentException(line);
        }
        return material.name();
    }

    /** {@code MATERIAL,CANTIDAD}; sin cantidad, 1. */
    static Map.Entry<String, Integer> reward(String line) {
        String[] parts = line.split(",", 2);
        int amount = 1;
        if (parts.length > 1) {
            try {
                amount = Integer.parseInt(parts[1].trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(parts[1]);
            }
        }
        if (amount < 1) {
            throw new IllegalArgumentException(parts[1]);
        }
        return Map.entry(material(parts[0]), amount);
    }

    /** Una lista separada por comas, en minúsculas; "" es vacía. */
    static Set<String> words(String line) {
        Set<String> words = new LinkedHashSet<>();
        for (String word : line.split(",")) {
            if (!word.isBlank()) {
                words.add(word.trim().toLowerCase(Locale.ROOT));
            }
        }
        return words;
    }

    /** Biomas como los compara el motor: sin «minecraft:». */
    static Set<String> biomes(String line) {
        return words(line).stream().map(biome -> biome.substring(biome.indexOf(':') + 1).replace(' ', '_'))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** Una lista de valores de {@code type}. El que no exista se perdía sin avisar. */
    static <E extends Enum<E>> Function<String, Set<E>> enums(Class<E> type) {
        return line -> {
            Set<E> values = EnumSet.noneOf(type);
            for (String word : words(line)) {
                try {
                    values.add(Enum.valueOf(type, word.toUpperCase(Locale.ROOT).replace(' ', '_')));
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException(word);
                }
            }
            return values;
        };
    }

    /** {@code MIN MAX}. */
    static double[] range(String line) {
        String[] parts = line.trim().split("\s+");
        try {
            double[] range = { Double.parseDouble(parts[0]), Double.parseDouble(parts[1]) };
            if (parts.length == 2 && range[0] >= 0 && range[0] <= range[1] && Double.isFinite(range[1])) {
                return range;
            }
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
            // Se avisa abajo.
        }
        throw new IllegalArgumentException(line);
    }

    /** {@code value + step} sin la cola binaria: 0.1 tres veces daba 0.30000000000000004. */
    static double step(double value, double step, double min) {
        return Math.max(min, BigDecimal.valueOf(value).add(BigDecimal.valueOf(step))
                .setScale(4, RoundingMode.HALF_UP).doubleValue());
    }
}
