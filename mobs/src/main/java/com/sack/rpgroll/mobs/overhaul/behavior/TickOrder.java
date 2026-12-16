package com.sack.rpgroll.mobs.overhaul.behavior;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A quién le toca en cada pasada del ticker. Las variantes que persiguen a un
 * jugador van primero (su mecha y sus saltos no pueden esperar turno) y pueden
 * ocupar hasta tres cuartos del presupuesto; el resto rota en lo que queda.
 */
final class TickOrder {

    private int engagedCursor;
    private int restCursor;

    List<UUID> next(Collection<UUID> loaded, Set<UUID> engaged, int budget) {

        List<UUID> first = new ArrayList<>();
        List<UUID> rest = new ArrayList<>();
        for (UUID id : loaded) {
            (engaged.contains(id) ? first : rest).add(id);
        }

        int firstSlots = Math.min(first.size(), Math.max(budget * 3 / 4, budget - rest.size()));
        int restSlots = Math.min(rest.size(), budget - firstSlots);

        List<UUID> batch = new ArrayList<>();
        engagedCursor = take(first, engagedCursor, firstSlots, batch);
        restCursor = take(rest, restCursor, restSlots, batch);
        return batch;
    }

    /** Añade {@code slots} elementos desde {@code cursor}, dando la vuelta, y devuelve el cursor siguiente. */
    private static int take(List<UUID> from, int cursor, int slots, List<UUID> into) {

        if (from.isEmpty()) {
            return 0;
        }
        for (int i = 0; i < slots; i++) {
            into.add(from.get((cursor + i) % from.size()));
        }
        return (cursor + slots) % from.size();
    }

}
