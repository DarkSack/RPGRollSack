package com.sack.rpgroll.mobs.engine;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PhaseEffectsTest {

    @Test
    void healthAndSpeedMapToAttributes() {
        Map<String, Double> result = PhaseEffects.attributeMultipliers(
                Map.of("health", 1.5, "speed", 1.2, "armor", 2.0));
        assertEquals(Map.of("MAX_HEALTH", 1.5, "MOVEMENT_SPEED", 1.2, "ARMOR", 2.0), result);
    }

    @Test
    void damageIsNotAnAttribute() {
        Map<String, Double> stats = Map.of("damage", 1.3);
        assertTrue(PhaseEffects.attributeMultipliers(stats).isEmpty());
        assertEquals(1.3, PhaseEffects.damageMultiplier(stats), 1e-9);
    }

    @Test
    void unknownKeysIgnored() {
        Map<String, Double> stats = Map.of("foo", 3.0);
        assertTrue(PhaseEffects.attributeMultipliers(stats).isEmpty());
        assertEquals(1.0, PhaseEffects.damageMultiplier(stats), 1e-9);
    }

    @Test
    void phaseNeverGoesBack() {
        assertEquals(2, PhaseEffects.nextPhase(2, 1));
        assertEquals(0, PhaseEffects.nextPhase(-1, 0));
        assertEquals(2, PhaseEffects.nextPhase(0, 2));
    }
}
