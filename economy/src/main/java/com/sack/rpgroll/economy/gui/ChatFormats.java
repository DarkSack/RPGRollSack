package com.sack.rpgroll.economy.gui;

import com.sack.rpgroll.common.lang.LangManager;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Lo que se escribe por chat en el Economy Studio. Un valor que no se entiende es una {@link IllegalArgumentException}
 * con ese valor de mensaje: guardarlo dejaba iconos y colores que no existen.
 */
final class ChatFormats {

    // Los lang/ de servidores que ya existen piden escribir una de estas palabras para dejar el campo vacío.
    private static final Set<String> NOTHING = Set.of("", "ninguno", "ninguna", "none", "nenhum", "nenhuma", "default");

    private ChatFormats() {
    }

    /** Pasa a {@code action} lo que entiende {@code parser}; si no lo entiende, se lo dice al jugador. */
    static <T> void read(Player player, LangManager lang, String line, Function<String, T> parser,
            Consumer<T> action) {
        T value;
        try {
            value = parser.apply(line);
        } catch (IllegalArgumentException e) {
            lang.send(player, "common.invalid_value", "value", e.getMessage());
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

    /** Los productos del mercado se llaman como su material, en mayúsculas. */
    static String productId(String line) {
        return id(line).toUpperCase(Locale.ROOT);
    }

    static String text(String line) {
        if (line.isBlank()) {
            throw new IllegalArgumentException(line);
        }
        return line.trim();
    }

    /** El texto, o null si se deja vacío. */
    static String optional(String line) {
        String value = line.trim();
        return NOTHING.contains(value.toLowerCase(Locale.ROOT)) ? null : value;
    }

    /** Valores separados por comas; "" es la lista vacía. */
    static List<String> list(String line) {
        return Arrays.stream(line.split(",")).map(String::trim).filter(value -> !value.isEmpty()).toList();
    }

    static String material(String line) {
        Material material = Material.matchMaterial(line.trim());
        if (material == null) {
            throw new IllegalArgumentException(line);
        }
        return material.name();
    }

    /** Un color de Minecraft (GOLD) o #rrggbb. */
    static String color(String line) {
        String value = line.trim().replace(' ', '_');
        if (value.startsWith("#") && TextColor.fromCSSHexString(value) != null) {
            return value;
        }
        if (NamedTextColor.NAMES.value(value.toLowerCase(Locale.ROOT)) == null) {
            throw new IllegalArgumentException(line);
        }
        return value.toUpperCase(Locale.ROOT);
    }

    /** {@code value + step} sin la cola binaria: 0.1 tres veces daba 0.30000000000000004. */
    static double step(double value, double step, double min) {
        return Math.max(min, BigDecimal.valueOf(value).add(BigDecimal.valueOf(step))
                .setScale(4, RoundingMode.HALF_UP).doubleValue());
    }
}
