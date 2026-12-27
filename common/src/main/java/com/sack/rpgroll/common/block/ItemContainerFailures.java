package com.sack.rpgroll.common.block;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.logging.Level;

/** Los plugins cuyo {@link ItemContainers} ya falló: se les pregunta cada segundo y llenarían el log. */
final class ItemContainerFailures {

    private static final Set<Plugin> LOGGED = Collections.newSetFromMap(new WeakHashMap<>());

    private ItemContainerFailures() {
    }

    static void log(Plugin plugin, Throwable failure) {
        if (LOGGED.add(plugin)) {
            Bukkit.getLogger().log(Level.WARNING, "Los contenedores de " + plugin.getName()
                    + " fallan y se saltan; no se repite este aviso.", failure);
        }
    }
}
