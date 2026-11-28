package com.sack.rpgroll.traps.access;

import com.sack.rpgroll.traps.access.TrapTargetRules.TargetFacts;
import org.junit.jupiter.api.Test;

import static com.sack.rpgroll.traps.access.TrapTargetRules.affects;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrapTargetRulesTest {

    private static TargetFacts player(boolean ally, boolean creative, boolean pvp) {
        return new TargetFacts(true, false, creative, ally, pvp);
    }

    private static TargetFacts mob(boolean hostile) {
        return new TargetFacts(false, hostile, false, false, false);
    }

    @Test
    void unownedAffectsEveryone() {
        assertTrue(affects(false, player(true, true, false), true, false));
        assertTrue(affects(false, mob(false), true, false));
        assertTrue(affects(false, mob(true), false, false));
    }

    @Test
    void ownerAndAlliesAreSafe() {
        assertFalse(affects(true, player(true, false, true), true, true));
        assertFalse(affects(true, player(true, false, true), false, true));
    }

    @Test
    void creativeIsSafe() {
        assertFalse(affects(true, player(false, true, true), true, true));
        assertFalse(affects(true, player(false, true, true), false, true));
    }

    @Test
    void strangerHurtOnlyWithPvp() {
        assertFalse(affects(true, player(false, false, false), true, true));
        assertTrue(affects(true, player(false, false, false), false, true));
        assertTrue(affects(true, player(false, false, true), true, true));
    }

    @Test
    void hostileMobsFollowConfig() {
        assertTrue(affects(true, mob(true), true, true));
        assertFalse(affects(true, mob(true), true, false));
    }

    @Test
    void passiveMobsNeverTriggerOwnedTraps() {
        assertFalse(affects(true, mob(false), true, true));
        assertFalse(affects(true, mob(false), false, true));
    }
}
