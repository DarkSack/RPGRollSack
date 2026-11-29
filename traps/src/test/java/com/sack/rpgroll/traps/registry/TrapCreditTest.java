package com.sack.rpgroll.traps.registry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TrapCreditTest {

    @Test
    void creditDefaultsByOwnership() {
        assertEquals(TrapCredit.OWNER, TrapCredit.parse(null, true));
        assertEquals(TrapCredit.NONE, TrapCredit.parse(null, false));
        assertEquals(TrapCredit.XP, TrapCredit.parse("Xp", true));
        assertEquals(TrapCredit.NONE, TrapCredit.parse("none", true));
        // Inválido: el de por defecto según el dueño.
        assertEquals(TrapCredit.OWNER, TrapCredit.parse("bogus", true));
    }

    @Test
    void ownerOfflineFallsBackToXp() {
        assertEquals(TrapCredit.XP, TrapCredit.effective(TrapCredit.OWNER, false));
        assertEquals(TrapCredit.OWNER, TrapCredit.effective(TrapCredit.OWNER, true));
        assertEquals(TrapCredit.XP, TrapCredit.effective(TrapCredit.XP, false));
        assertEquals(TrapCredit.NONE, TrapCredit.effective(TrapCredit.NONE, true));
    }
}
