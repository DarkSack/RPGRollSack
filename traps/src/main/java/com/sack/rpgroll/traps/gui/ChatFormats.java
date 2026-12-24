package com.sack.rpgroll.traps.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traps.core.TrapAction;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Lo que se escribe por chat en los editores. Un valor que no se entiende es una {@link IllegalArgumentException} con
 * ese valor de mensaje.
 */
public final class ChatFormats {

    private ChatFormats() {
    }

    /** Pasa a {@code action} lo que entiende {@code parser}; si no lo entiende, se lo dice al jugador. */
    public static <T> void read(Player player, LangManager lang, String line, Function<String, T> parser,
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
    public static String id(String line) {
        String id = line.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (!id.matches("[\\p{L}\\p{N}][\\p{L}\\p{N}_-]*")) {
            throw new IllegalArgumentException(line);
        }
        return id;
    }

    public static Material material(String line) {
        Material material = Material.matchMaterial(line.trim());
        if (material == null) {
            throw new IllegalArgumentException(line);
        }
        return material;
    }

    /** Como {@link #material}, pero "" es ninguno. */
    static Material materialOrNone(String line) {
        return line.isEmpty() ? null : material(line);
    }

    /** {@code TIPO clave=valor clave2=valor2}. Lo que venga sin «=» se perdía sin avisar. */
    public static TrapAction action(String line) {
        String[] tokens = line.trim().split("\\s+");
        Map<String, String> params = new LinkedHashMap<>();
        for (int i = 1; i < tokens.length; i++) {
            int equals = tokens[i].indexOf('=');
            if (equals < 1) {
                throw new IllegalArgumentException(tokens[i]);
            }
            params.put(tokens[i].substring(0, equals), tokens[i].substring(equals + 1));
        }
        if (tokens[0].isEmpty() || tokens[0].contains("=")) {
            throw new IllegalArgumentException(line);
        }
        return new TrapAction(tokens[0].toUpperCase(Locale.ROOT), params);
    }
}
