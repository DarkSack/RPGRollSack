package com.sack.rpgroll.magic.gui;

import com.sack.rpgroll.common.lang.LangManager;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import org.bukkit.Sound;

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

    /** "" (clic derecho) es ninguno, y también «ninguno» y «ninguna», que es lo que pedían los textos de antes. */
    static String orNone(String line) {
        String value = line.trim();
        return value.isEmpty() || value.equalsIgnoreCase("ninguno") || value.equalsIgnoreCase("ninguna") ? null
                : value;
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

    static String color(String line) {
        String name = line.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (NamedTextColor.NAMES.value(name) == null) {
            throw new IllegalArgumentException(line);
        }
        return name.toUpperCase(Locale.ROOT);
    }

    /** Un sonido de Minecraft, como lo busca el motor al lanzar el hechizo, o ninguno. */
    static String sound(String line) {
        String name = orNone(line);
        if (name == null) {
            return null;
        }
        name = name.toUpperCase(Locale.ROOT).replace('.', '_').replace(' ', '_');
        try {
            Sound.valueOf(name);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(line);
        }
        return name;
    }

    /** {@code MATERIAL,CANTIDAD}; sin cantidad, 1. */
    static Map.Entry<String, Integer> reagent(String line) {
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

    /** {@code clave=valor,clave2=valor2}; "" es nada. Lo que venga sin «=» se perdía sin avisar. */
    static Map<String, String> params(String line) {
        Map<String, String> params = new LinkedHashMap<>();
        for (String pair : line.isBlank() ? new String[0] : line.split(",")) {
            int equals = pair.indexOf('=');
            if (equals < 1 || pair.substring(0, equals).isBlank()) {
                throw new IllegalArgumentException(pair);
            }
            params.put(pair.substring(0, equals).trim(), pair.substring(equals + 1).trim());
        }
        return params;
    }

    /** {@code id=fracción,id2=fracción2}. */
    static Map<String, Double> fractions(String line) {
        Map<String, Double> fractions = new LinkedHashMap<>();
        params(line).forEach((key, value) -> {
            double fraction;
            try {
                fraction = Double.parseDouble(value);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(value);
            }
            if (!Double.isFinite(fraction)) {
                throw new IllegalArgumentException(value);
            }
            fractions.put(key.toLowerCase(Locale.ROOT), fraction);
        });
        return fractions;
    }

    /** {@code value + step} sin la cola binaria: 0.1 tres veces daba 0.30000000000000004. */
    static double step(double value, double step, double min) {
        return Math.max(min, BigDecimal.valueOf(value).add(BigDecimal.valueOf(step))
                .setScale(4, RoundingMode.HALF_UP).doubleValue());
    }
}
