package com.sack.rpgroll.workers.gui;

import com.sack.rpgroll.common.lang.LangManager;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lo que se escribe por chat en el Worker Studio. Un valor que no se entiende es una {@link IllegalArgumentException}
 * con ese valor de mensaje: guardarlo dejaba iconos y entidades que no existen.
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

    static String text(String line) {
        if (line.isBlank()) {
            throw new IllegalArgumentException(line);
        }
        return line.trim();
    }

    /** Ids separados por comas; "" es el conjunto vacío. */
    static Set<String> ids(String line) {
        return Arrays.stream(line.split(",")).map(String::trim).filter(value -> !value.isEmpty())
                .map(value -> value.toLowerCase(Locale.ROOT)).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    static String material(String line) {
        Material material = Material.matchMaterial(line.trim());
        if (material == null) {
            throw new IllegalArgumentException(line);
        }
        return material.name();
    }

    /** Una criatura que se pueda poner en el mundo: con otra cosa el worker no aparece. */
    static String entity(String line) {
        try {
            EntityType type = EntityType.valueOf(line.trim().toUpperCase(Locale.ROOT).replace(' ', '_'));
            if (type.isAlive() && type.isSpawnable()) {
                return type.name();
            }
        } catch (IllegalArgumentException e) {
            // La de abajo lleva lo que se escribió.
        }
        throw new IllegalArgumentException(line);
    }

    static int integer(String line) {
        try {
            return Integer.parseInt(line.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(line);
        }
    }

    /** {@code value + step} sin la cola binaria: 0.1 tres veces daba 0.30000000000000004. */
    static double step(double value, double step, double min) {
        return Math.max(min, BigDecimal.valueOf(value).add(BigDecimal.valueOf(step))
                .setScale(4, RoundingMode.HALF_UP).doubleValue());
    }
}
