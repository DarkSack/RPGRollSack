package com.sack.rpgroll.traders.integration;

import org.bukkit.Location;

import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/** Lo que pasa ahora en el mundo y cambia precios y apariciones: la estación y los eventos en marcha. */
public interface Moments {

    Moments NONE = of(at -> Optional.empty(), world -> Set.of());

    /** Vacío sin RPGRoll-Seasons o sin sitio ({@code at} puede ser null). */
    Optional<String> season(Location at);

    Set<String> events(String world);

    static Moments of(Function<Location, Optional<String>> season, Function<String, Set<String>> events) {
        return new Moments() {
            @Override
            public Optional<String> season(Location at) {
                return season.apply(at);
            }

            @Override
            public Set<String> events(String world) {
                return events.apply(world);
            }
        };
    }
}
