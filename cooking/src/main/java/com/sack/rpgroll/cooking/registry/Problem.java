package com.sack.rpgroll.cooking.registry;

import java.util.List;

/**
 * Algo mal en el contenido.
 *
 * @param where id del ítem o de la receta, o el archivo
 * @param key   motivo; su texto es {@code problem.<key>} en lang/
 * @param args  datos del motivo, en el orden {@code {0}}, {@code {1}}
 */
public record Problem(Level level, String where, String key, List<String> args) {

    /** ERROR: la entrada se omite. WARNING: carga, pero conviene mirarlo. */
    public enum Level { ERROR, WARNING }

    /** El archivo entero no se pudo leer. */
    public boolean unreadable() {
        return key.equals("yaml");
    }

    public static Problem error(String where, String key, Object... args) {
        return new Problem(Level.ERROR, where, key, List.of(args).stream().map(String::valueOf).toList());
    }

    public static Problem warning(String where, String key, Object... args) {
        return new Problem(Level.WARNING, where, key, List.of(args).stream().map(String::valueOf).toList());
    }
}
