package com.sack.rpgroll.mobs.overhaul.behavior;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TraitsTest {

    @Test
    void unknownIgnored() {
        assertEquals(EnumSet.of(Trait.BURROW), Traits.parse(List.of("burrow", "flying_cheese")));
    }

    @Test
    void effectsMapped() {
        assertEquals(List.of("FIRE_RESISTANCE", "WATER_BREATHING"),
                Traits.permanentEffects(EnumSet.of(Trait.FIRE_IMMUNE, Trait.WATER_BREATHING)));
        assertTrue(Traits.permanentEffects(EnumSet.of(Trait.BURROW)).isEmpty());
    }

    @Test
    void periodicDetected() {
        assertTrue(Traits.periodic(EnumSet.of(Trait.SPORE_TRAIL)));
        assertTrue(Traits.periodic(EnumSet.of(Trait.SILENT_FUSE)));
        assertFalse(Traits.periodic(EnumSet.of(Trait.FIRE_IMMUNE, Trait.ARROW_BLINK)));
    }

    /** El ticker pasa cada 10 ticks: cura una vez por segundo, no en cada pasada. */
    @Test
    void regenOncePerSecond() {
        int heals = 0;
        for (int tick = 7; tick < 207; tick += 10) {
            heals += Traits.regenDue(tick) ? 1 : 0;
        }
        assertEquals(10, heals);
    }
}
