package com.sack.rpgroll.mobs.overhaul.variant;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VariantEligibilityTest {

    @Test
    void tamedNeverEligible() {
        assertFalse(VariantEligibility.eligible(true, false, false, false, EntitySupport.VARIANTS));
    }

    @Test
    void playerNamedNeverEligible() {
        assertFalse(VariantEligibility.eligible(false, true, false, false, EntitySupport.VARIANTS));
    }

    @Test
    void rpgrollMobNeverEligible() {
        assertFalse(VariantEligibility.eligible(false, false, true, false, EntitySupport.VARIANTS));
    }

    @Test
    void alreadyVariantNotTwice() {
        assertFalse(VariantEligibility.eligible(false, false, false, true, EntitySupport.VARIANTS));
    }

    @Test
    void cosmeticOrExcludedNotEligible() {
        assertFalse(VariantEligibility.eligible(false, false, false, false, EntitySupport.COSMETIC));
        assertFalse(VariantEligibility.eligible(false, false, false, false, EntitySupport.EXCLUDED));
    }

    @Test
    void plainHostileEligible() {
        assertTrue(VariantEligibility.eligible(false, false, false, false, EntitySupport.VARIANTS));
    }

    @Test
    void playerNamedDetection() {
        assertTrue(VariantEligibility.playerNamed(true, false, false));
        assertFalse(VariantEligibility.playerNamed(true, true, false));
        assertFalse(VariantEligibility.playerNamed(true, false, true));
        assertFalse(VariantEligibility.playerNamed(false, false, false));
    }
}
