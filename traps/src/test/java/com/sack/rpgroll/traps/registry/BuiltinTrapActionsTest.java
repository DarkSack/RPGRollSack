package com.sack.rpgroll.traps.registry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuiltinTrapActionsTest {

    @Test
    void onTopIsTheTopFaceOfTheBlock() {
        assertTrue(BuiltinTrapActions.onTop(10, 64, -5, 10.5, 65.0, -4.5));
        assertTrue(BuiltinTrapActions.onTop(10, 64, -5, 10.0, 65.5, -5.0));
        assertFalse(BuiltinTrapActions.onTop(10, 64, -5, 10.5, 65.6, -4.5));
        assertFalse(BuiltinTrapActions.onTop(10, 64, -5, 10.5, 64.9, -4.5));
        assertFalse(BuiltinTrapActions.onTop(10, 64, -5, 9.9, 65.0, -4.5));
        assertFalse(BuiltinTrapActions.onTop(10, 64, -5, 10.5, 65.0, -3.9));
    }
}
