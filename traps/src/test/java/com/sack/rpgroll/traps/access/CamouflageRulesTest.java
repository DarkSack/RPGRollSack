package com.sack.rpgroll.traps.access;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Camuflaje: solo cubos sólidos y opacos, sin gravedad, sin tile entity y que no sean el bloque de otra trampa. */
class CamouflageRulesTest {

    @Test
    void rejectsTileEntitiesGravityAndNonCubes() {
        assertTrue(CamouflageRules.allowed(true, true, false, false, false, false, false));

        assertFalse(CamouflageRules.allowed(false, true, false, false, false, false, false));
        assertFalse(CamouflageRules.allowed(true, false, false, false, false, false, false));
        assertFalse(CamouflageRules.allowed(true, true, true, false, false, false, false));
        assertFalse(CamouflageRules.allowed(true, true, false, true, false, false, false));
        assertFalse(CamouflageRules.allowed(true, true, false, false, true, false, false));
    }

    @Test
    void rejectsBurnableBlocksAndTnt() {
        // Se queman o se encienden: la trampa quedaría registrada sobre aire.
        assertFalse(CamouflageRules.allowed(true, true, false, false, false, true, false));
        assertFalse(CamouflageRules.allowed(true, true, false, false, false, false, true));
    }

    @Test
    void camouflagesOnlyWhenSneaking() {
        assertEquals(CamouflageRules.Outcome.VANILLA, CamouflageRules.decide(false, false, true));
        assertEquals(CamouflageRules.Outcome.VANILLA, CamouflageRules.decide(false, true, false));
        assertEquals(CamouflageRules.Outcome.APPLY, CamouflageRules.decide(true, false, true));
    }

    @Test
    void sneakingWithAnItemWithDataOrABadBlockIsInvalid() {
        // Un ítem con datos (torreta, otra trampa) nunca se gasta como camuflaje.
        assertEquals(CamouflageRules.Outcome.INVALID, CamouflageRules.decide(true, true, true));
        assertEquals(CamouflageRules.Outcome.INVALID, CamouflageRules.decide(true, false, false));
    }
}
