package com.sack.rpgroll.traps.command;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrapGiveArgsTest {

    @Test
    void amountDefaultsToOne() {
        assertEquals(1, TrapGiveArgs.parseAmount(null).getAsInt());
    }

    @Test
    void amountAcceptsRange() {
        assertEquals(64, TrapGiveArgs.parseAmount("64").getAsInt());
        assertEquals(1, TrapGiveArgs.parseAmount("1").getAsInt());
    }

    @Test
    void amountRejectsOutOfRange() {
        assertTrue(TrapGiveArgs.parseAmount("0").isEmpty());
        assertTrue(TrapGiveArgs.parseAmount("65").isEmpty());
        assertTrue(TrapGiveArgs.parseAmount("abc").isEmpty());
    }
}
