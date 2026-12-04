package com.sack.rpgroll.common.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import org.bukkit.entity.Entity;
import org.junit.jupiter.api.Test;

class MeleeHitTest {

    private final Entity attacker = mock(Entity.class);
    private final Entity target = mock(Entity.class);

    @Test
    void theScaleOnlyCountsDuringTheHitAndForItsTarget() {
        assertEquals(1, MeleeHit.scale(attacker, target));
        MeleeHit.during(attacker, target, 0.6, false, () -> {
            assertEquals(0.6, MeleeHit.scale(attacker, target));
            assertEquals(1, MeleeHit.scale(attacker, mock(Entity.class)));
            assertEquals(1, MeleeHit.scale(target, attacker));
        });
        assertEquals(1, MeleeHit.scale(attacker, target));
    }

    @Test
    void aFailingHitDoesNotLeaveTheScaleBehind() {
        assertThrows(IllegalStateException.class, () -> MeleeHit.during(attacker, target, 2, true, () -> {
            throw new IllegalStateException();
        }));
        assertEquals(1, MeleeHit.scale(attacker, target));
        assertFalse(MeleeHit.isExtraTarget(attacker, target));
    }

    @Test
    void tellsTheMainTargetFromTheExtraOnes() {
        MeleeHit.during(attacker, target, 1, false, () -> assertFalse(MeleeHit.isExtraTarget(attacker, target)));
        MeleeHit.during(attacker, target, 1, true, () -> {
            assertTrue(MeleeHit.isExtraTarget(attacker, target));
            assertFalse(MeleeHit.isExtraTarget(attacker, attacker));
        });
    }
}
