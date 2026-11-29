package com.sack.rpgroll.traps.access;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Camuflaje: solo cubos sólidos y opacos, sin gravedad, sin tile entity y que no sean el bloque de otra trampa. */
class CamouflageRulesTest {

    @Test
    void rejectsTileEntitiesGravityAndNonCubes() {
        assertTrue(CamouflageRules.allowed(true, true, false, false, false));

        assertFalse(CamouflageRules.allowed(false, true, false, false, false));
        assertFalse(CamouflageRules.allowed(true, false, false, false, false));
        assertFalse(CamouflageRules.allowed(true, true, true, false, false));
        assertFalse(CamouflageRules.allowed(true, true, false, true, false));
        assertFalse(CamouflageRules.allowed(true, true, false, false, true));
    }
}
