package com.sack.rpgroll.mobs.overhaul.behavior;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TickOrderTest {

    private static final List<UUID> LOADED = IntStream.range(0, 100).mapToObj(i -> new UUID(0, i)).toList();

    /** Quien persigue a un jugador va en todas las pasadas: si no, la mecha silenciosa no avisa. */
    @Test
    void engagedGoInEveryPass() {
        TickOrder order = new TickOrder();
        Set<UUID> engaged = Set.of(LOADED.get(97), LOADED.get(98));
        for (int pass = 0; pass < 5; pass++) {
            assertTrue(order.next(LOADED, engaged, 10).containsAll(engaged), "pasada " + pass);
        }
    }

    @Test
    void theRestRotatesWithinBudget() {
        TickOrder order = new TickOrder();
        Set<UUID> seen = new HashSet<>();
        for (int pass = 0; pass < 10; pass++) {
            List<UUID> batch = order.next(LOADED, Set.of(), 10);
            assertEquals(10, batch.size());
            seen.addAll(batch);
        }
        assertEquals(100, seen.size());
    }

    /** Aunque haya más persiguiendo que presupuesto, el resto no se queda sin turno y nadie se repite. */
    @Test
    void budgetIsNeverExceededNorRepeated() {
        TickOrder order = new TickOrder();
        Set<UUID> engaged = new HashSet<>(LOADED.subList(0, 30));
        Set<UUID> seen = new HashSet<>();
        for (int pass = 0; pass < 100; pass++) {
            List<UUID> batch = order.next(LOADED, engaged, 10);
            assertEquals(batch.size(), new HashSet<>(batch).size());
            assertTrue(batch.size() <= 10);
            seen.addAll(batch);
        }
        assertEquals(100, seen.size());
    }

    @Test
    void emptyIsFine() {
        assertEquals(List.of(), new TickOrder().next(List.of(), Set.of(), 10));
    }
}
