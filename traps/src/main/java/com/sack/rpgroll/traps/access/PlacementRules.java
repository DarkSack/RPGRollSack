package com.sack.rpgroll.traps.access;

import java.util.Optional;

/** Si un jugador puede colocar una trampa: la clave de idioma del rechazo, o vacío si puede. */
public final class PlacementRules {

    private PlacementRules() {
    }

    public static Optional<String> check(boolean trapKnown, boolean trapAlreadyThere, int ownedCount, int max,
                                         boolean bypass) {
        if (!trapKnown) {
            return Optional.of("trap.place.unknown");
        }
        // Nunca dos trampas en un bloque, ni con el permiso de límite.
        if (trapAlreadyThere) {
            return Optional.of("trap.place.occupied");
        }
        if (!bypass && ownedCount >= max) {
            return Optional.of("trap.place.limit");
        }
        return Optional.empty();
    }
}
