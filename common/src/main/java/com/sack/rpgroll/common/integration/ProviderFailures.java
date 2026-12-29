package com.sack.rpgroll.common.integration;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/** Los plugins que ya fallaron al ofrecer algo a los demás: se les pregunta cada segundo y llenarían el log. */
public final class ProviderFailures {

    private static final Map<Plugin, Set<String>> LOGGED = new WeakHashMap<>();

    private ProviderFailures() {
    }

    /** @param what lo que ofrecen, en plural y masculino, como «contenedores» */
    public static void log(Plugin plugin, String what, Throwable failure) {
        if (LOGGED.computeIfAbsent(plugin, p -> ConcurrentHashMap.newKeySet()).add(what)) {
            Bukkit.getLogger().log(Level.WARNING, "Los " + what + " de " + plugin.getName()
                    + " fallan y se saltan; no se repite este aviso.", failure);
        }
    }
}
