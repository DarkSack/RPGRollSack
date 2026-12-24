package com.sack.rpgroll.crates.gui;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PagesTest {

    private final Pages<Integer> pages = new Pages<>(18);

    @Test
    void everyItemIsOnSomePage() {
        pages.show(numbers(37));

        assertEquals(numbers(18), pages.visible());
        assertFalse(pages.hasPrevious());
        pages.next();
        pages.next();
        assertEquals(List.of(36), pages.visible());
        assertEquals(36, pages.first());
        assertFalse(pages.hasNext());
        pages.next();
        assertEquals(36, pages.first());
        pages.previous();
        assertTrue(pages.hasPrevious() && pages.hasNext());
    }

    /** Quitar el último paso de una página no puede dejar el menú vacío. */
    @Test
    void anEmptiedPageFallsBackToTheLastOne() {
        pages.show(numbers(19));
        pages.next();
        pages.show(numbers(18));

        assertEquals(numbers(18), pages.visible());
        assertFalse(pages.hasNext());
    }

    @Test
    void anEmptyListIsOneEmptyPage() {
        pages.show(List.of());

        assertEquals(List.of(), pages.visible());
        assertFalse(pages.hasNext() || pages.hasPrevious());
    }

    private static List<Integer> numbers(int count) {
        return IntStream.range(0, count).boxed().toList();
    }
}
