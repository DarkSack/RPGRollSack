package com.sack.rpgroll.structures.api;

import org.bukkit.Bukkit;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;

/** Por dónde salen los eventos de la API; los servicios lo reciben por constructor para probarlos sin servidor. */
@FunctionalInterface
public interface EventSink {

    /** true = sigue; false = un listener lo canceló. */
    boolean fire(Event e);

    /** El de fábrica: el PluginManager de Bukkit. Sin servidor (pruebas) nadie escucha y todo sigue. */
    EventSink BUKKIT = e -> {
        if (Bukkit.getServer() == null) {
            return true;
        }
        Bukkit.getPluginManager().callEvent(e);
        return !(e instanceof Cancellable c && c.isCancelled());
    };
}
