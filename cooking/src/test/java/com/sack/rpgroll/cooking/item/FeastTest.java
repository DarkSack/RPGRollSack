package com.sack.rpgroll.cooking.item;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeastTest {

    @Test
    void portionByPortion() {
        UUID guest = UUID.randomUUID();
        Feast whole = new Feast(8, 8, Set.of());
        assertFalse(whole.started());
        assertEquals(new Feast(8, 7, Set.of(guest)), whole.serve(guest));
        assertTrue(whole.serve(guest).started());
    }

    /** Lleno, medio y restos, un tercio cada uno. */
    @Test
    void stages() {
        assertEquals(List.of("", "", "", "", "_half", "_half", "_half", "_half", "_crumbs", "_crumbs", "_crumbs", "_crumbs"),
                IntStream.iterate(12, n -> n - 1).limit(12).mapToObj(n -> new Feast(12, n, Set.of()).stage().suffix).toList());
        assertEquals(List.of("", "", "_half", "_half", "_crumbs", "_crumbs"),
                IntStream.iterate(6, n -> n - 1).limit(6).mapToObj(n -> new Feast(6, n, Set.of()).stage().suffix).toList());
    }
}
