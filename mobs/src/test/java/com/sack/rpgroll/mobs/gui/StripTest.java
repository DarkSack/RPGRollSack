package com.sack.rpgroll.mobs.gui;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StripTest {

    @Test
    void whatFitsIsShownWhole() {
        Strip strip = new Strip(18, 4);
        assertEquals(0, strip.index(18, 4));
        assertEquals(3, strip.index(21, 4));
        assertEquals(-1, strip.index(20, 2));
        assertEquals(-1, strip.index(17, 4));
        assertEquals(-1, strip.index(22, 4));
        assertFalse(strip.isMore(21, 4));
    }

    @Test
    void everythingIsReachableAndItStartsAgain() {
        Strip strip = new Strip(18, 4);
        Set<Integer> seen = new LinkedHashSet<>();
        for (int turn = 0; turn < 3; turn++) {
            for (int slot = 18; slot < 21; slot++) {
                seen.add(strip.index(slot, 8));
            }
            assertTrue(strip.isMore(21, 8));
            assertEquals(-1, strip.index(21, 8));
            strip.more(8);
        }
        seen.remove(-1);
        assertEquals(8, seen.size());
        assertEquals(0, strip.index(18, 8));
    }

    /** Al quitar los últimos no se queda mirando a una parte vacía. */
    @Test
    void removingTheLastOnesGoesBackToTheStart() {
        Strip strip = new Strip(0, 3);
        strip.more(5);
        strip.more(5);
        assertEquals(4, strip.index(0, 5));
        assertEquals(0, strip.index(0, 4));
        strip.more(4);
        assertEquals(0, strip.index(0, 3), "ya caben todos");
    }
}
