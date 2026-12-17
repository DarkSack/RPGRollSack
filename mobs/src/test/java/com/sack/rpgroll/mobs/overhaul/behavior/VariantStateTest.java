package com.sack.rpgroll.mobs.overhaul.behavior;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VariantStateTest {

    /** Una habilidad de ATTACK que hace daño vuelve a disparar ATTACK: no puede entrar en sí misma. */
    @Test
    void skillCannotReenterItself() {
        VariantState state = new VariantState();
        assertTrue(state.begin("golpe"));
        assertFalse(state.begin("golpe"));
        assertTrue(state.begin("otra"));
        state.end("golpe");
        assertTrue(state.begin("golpe"));
    }
}
