package com.sack.rpgroll.licensing;

import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * Comprueba la RPGRoll-Lib del servidor, que se instala aparte: con una más vieja que la que usa el módulo, este
 * fallaría a mitad del arranque o al abrir un menú. No puede vivir en la Lib, porque la vieja no la tendría; va aquí
 * porque {@code :licensing} viaja dentro de cada jar.
 */
public final class LibVersion {

    private static final Pattern NUMBER = Pattern.compile("\\d+");

    private LibVersion() {
    }

    /** Si la Lib es {@code min} o más nueva; si no, lo dice en la consola y el módulo debe deshabilitarse. */
    public static boolean atLeast(Plugin module, String min) {
        if (has(module, min)) {
            return true;
        }
        module.getLogger().severe("✘ " + module.getName() + " necesita RPGRoll-Lib " + min + " o más; hay " + version(module)
                + ". Se desactiva.");
        return false;
    }

    /** Si la Lib es {@code min} o más nueva, sin decir nada: para lo que el módulo puede hacer sin ella. */
    public static boolean has(Plugin module, String min) {
        return Arrays.compare(numbers(version(module)), numbers(min)) >= 0;
    }

    private static String version(Plugin module) {
        Plugin lib = module.getServer().getPluginManager().getPlugin("RPGRoll-Lib");
        return lib == null ? "ninguna" : lib.getPluginMeta().getVersion();
    }

    /** {@code 1.1.15-dev} → 1, 1, 15. */
    private static int[] numbers(String version) {
        return NUMBER.matcher(version).results().limit(3).mapToInt(n -> Integer.parseInt(n.group())).toArray();
    }
}
