package com.sack.rpgroll.chat.gui;

import com.sack.rpgroll.common.lang.LangManager;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Lo que se escribe por chat en los editores. Un valor que no se entiende es una {@link IllegalArgumentException} con
 * ese valor de mensaje: guardarlo dejaba un canal con un color, un icono o un sonido que no existen, sin avisar.
 */
final class ChatFormats {

    // Nadie puede mandar un mensaje vacío: quien no use el clic derecho puede escribir una de estas palabras.
    private static final Set<String> NOTHING = Set.of("", "ninguno", "ninguna", "none", "nenhum", "nenhuma");

    private ChatFormats() {
    }

    /** Pasa a {@code action} lo que entiende {@code parser}; si no lo entiende, se lo dice al jugador. */
    static <T> void read(Player player, LangManager lang, String line, Function<String, T> parser,
            Consumer<T> action) {
        T value;
        try {
            value = parser.apply(line);
        } catch (IllegalArgumentException e) {
            lang.send(player, "gui.invalid_value", "value", e.getMessage());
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

    /** El texto, o "" si se deja vacío. */
    static String optional(String line) {
        String value = line.trim();
        return NOTHING.contains(value.toLowerCase(Locale.ROOT)) ? "" : value;
    }

    /** Valores separados por comas; nada escrito es la lista vacía. */
    static List<String> list(String line) {
        return Arrays.stream(optional(line).split(",")).map(String::trim).filter(value -> !value.isEmpty()).toList();
    }

    /** Uno de los 16 colores con nombre, o #RRGGBB. */
    static String color(String line) {
        if (colorOrNull(line) == null) {
            throw new IllegalArgumentException(line);
        }
        return line.trim().toUpperCase(Locale.ROOT);
    }

    static TextColor colorOrNull(String raw) {
        String color = raw.trim().toLowerCase(Locale.ROOT);
        return color.startsWith("#") ? TextColor.fromCSSHexString(color) : NamedTextColor.NAMES.value(color);
    }

    /** Un material que se pueda tener en la mano. */
    static String icon(String line) {
        Material material = itemOrNull(line);
        if (material == null) {
            throw new IllegalArgumentException(line);
        }
        return material.name();
    }

    /** null también para el aire y los bloques sin ítem, como WATER, que no se pueden enseñar en un menú. */
    static Material itemOrNull(String name) {
        Material material = Material.matchMaterial(name.trim());
        return material == null || material.isAir() || !material.isItem() ? null : material;
    }

    /** El sonido, como lo lee el canal al sonar, o "". Admite también el nombre del juego: entity.villager.yes. */
    static String sound(String line) {
        String sound = optional(line);
        if (sound.isEmpty()) {
            return "";
        }
        String name = sound.toUpperCase(Locale.ROOT).replace("MINECRAFT:", "").replace('.', '_');
        try {
            Sound.valueOf(name);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(sound);
        }
        return name;
    }

    /** Sin {message}, el canal mandaría líneas sin lo que escribió nadie. */
    static String format(String line) {
        if (!line.contains("{message}")) {
            throw new IllegalArgumentException(line);
        }
        return line;
    }

    /** Un solo carácter. Un emoji ocupa dos y, cortado, salía como «?» o un cuadro. */
    static char character(String line) {
        String value = line.trim();
        if (value.length() != 1) {
            throw new IllegalArgumentException(line);
        }
        return value.charAt(0);
    }
}
