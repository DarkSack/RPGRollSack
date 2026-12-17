package com.sack.rpgroll.mobs.listener;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeleePolicyTest {

    @Test
    void nativeAttackerDoesNotMelee() {
        assertFalse(MeleePolicy.shouldMelee(true, null));
    }

    @Test
    void passiveBaseMelees() {
        assertTrue(MeleePolicy.shouldMelee(false, null));
    }

    @Test
    void overrideWins() {
        assertTrue(MeleePolicy.shouldMelee(true, Boolean.TRUE));
        assertFalse(MeleePolicy.shouldMelee(false, Boolean.FALSE));
    }

    @Test
    void cooldownRespected() {
        assertFalse(MeleePolicy.ready(1000, 1500, 1000));
        assertTrue(MeleePolicy.ready(1000, 2000, 1000));
    }
}
