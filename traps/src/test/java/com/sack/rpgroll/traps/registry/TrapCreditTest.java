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
    void ownerOfflineFallsBackToXpOnlyWhenExplicit() {
        assertEquals(TrapCredit.XP, TrapCredit.effective(TrapCredit.OWNER, true, false));
        assertEquals(TrapCredit.OWNER, TrapCredit.effective(TrapCredit.OWNER, true, true));
        assertEquals(TrapCredit.XP, TrapCredit.effective(TrapCredit.XP, true, false));
        assertEquals(TrapCredit.NONE, TrapCredit.effective(TrapCredit.NONE, false, true));
    }

    @Test
    void implicitOwnerOfflineGivesNoCredit() {
        assertEquals(TrapCredit.NONE, TrapCredit.effective(TrapCredit.OWNER, false, false));
        assertEquals(TrapCredit.OWNER, TrapCredit.effective(TrapCredit.OWNER, false, true));
    }
}
