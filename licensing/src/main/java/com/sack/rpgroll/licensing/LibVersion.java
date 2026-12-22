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
        Plugin lib = module.getServer().getPluginManager().getPlugin("RPGRoll-Lib");
        String version = lib == null ? "ninguna" : lib.getPluginMeta().getVersion();
        if (Arrays.compare(numbers(version), numbers(min)) >= 0) {
            return true;
        }
        module.getLogger().severe("✘ " + module.getName() + " necesita RPGRoll-Lib " + min + " o más; hay " + version
                + ". Se desactiva.");
        return false;
    }

    /** {@code 1.1.15-dev} → 1, 1, 15. */
    private static int[] numbers(String version) {
        return NUMBER.matcher(version).results().limit(3).mapToInt(n -> Integer.parseInt(n.group())).toArray();
    }
}
