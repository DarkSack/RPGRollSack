package com.sack.rpgroll.combat.weapon;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SwingComponentTest {

    @Test
    void prefersTheName26Point3Uses() {
        // 26.3 renombró swing_animation a attack_animation; si los dos existieran, manda el nuevo.
        assertEquals("new", SwingComponent.pick(Map.of("attack_animation", "new", "swing_animation", "old")::get));
    }

    @Test
    void fallsBackToTheName26Point1Uses() {
        assertEquals("old", SwingComponent.pick(Map.of("swing_animation", "old")::get));
    }

    @Test
    void noneWhenTheServerHasNeither() {
        assertNull(SwingComponent.pick(Map.<String, String>of()::get));
    }
}
