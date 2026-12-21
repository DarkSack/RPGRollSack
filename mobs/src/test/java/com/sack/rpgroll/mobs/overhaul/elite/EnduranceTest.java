package com.sack.rpgroll.mobs.overhaul.elite;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EnduranceTest {

    private static double seconds(double health, double armor, double heal) {
        return Endurance.seconds(health, armor, 0, 0, heal, EliteRules.Limits.DEFAULTS);
    }

    @Test
    void aGalacticZombie() {
        assertEquals(7.3, seconds(80, 2, 0), 0.1);
    }

    @Test
    void armorCounts() {
        assertEquals(8.7, seconds(80, 8, 0), 0.1);
    }

    @Test
    void healingCounts() {
        assertEquals(39.2, seconds(400, 0, 1), 0.1);
    }

    @Test
    void moreHealingThanDamageNeverDies() {
        assertEquals(Double.POSITIVE_INFINITY, seconds(20, 0, 12));
    }

    @Test
    void resistanceCounts() {
        assertEquals(2 * seconds(80, 0, 0),
                Endurance.seconds(80, 0, 0, 50, 0, EliteRules.Limits.DEFAULTS), 1e-9);
    }

}
