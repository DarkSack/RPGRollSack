package com.sack.rpgroll.traps.access;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Colocar una trampa de jugador: trampa conocida, bloque libre y límite por jugador. */
class PlacementRulesTest {

    @Test
    void allowsAKnownTrapInAFreeBlockUnderTheLimit() {
        assertEquals(Optional.empty(), PlacementRules.check(true, false, 7, 8, false));
    }

    @Test
    void rejectsUnknownTrapFirst() {
        assertEquals(Optional.of("trap.place.unknown"), PlacementRules.check(false, true, 8, 8, false));
    }

    @Test
    void rejectsOccupiedBlock() {
        assertEquals(Optional.of("trap.place.occupied"), PlacementRules.check(true, true, 0, 8, false));
        // Ni con el permiso de límite se apilan dos trampas en un bloque.
        assertEquals(Optional.of("trap.place.occupied"), PlacementRules.check(true, true, 8, 8, true));
    }

    @Test
    void enforcesLimitUnlessBypass() {
        assertEquals(Optional.of("trap.place.limit"), PlacementRules.check(true, false, 8, 8, false));
        assertEquals(Optional.empty(), PlacementRules.check(true, false, 8, 8, true));
    }
}
