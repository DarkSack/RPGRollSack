package com.sack.rpgroll.utilities.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MachineSpecTest {

    @Test void tiersOneToFiveAreValid() {
        for (int tier = 1; tier <= 5; tier++) {
            assertEquals(tier, new MachineSpec("m", tier, 1, false).tier());
        }
    }

    @Test void tiersZeroAndSixAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new MachineSpec("m", 0, 1, false));
        assertThrows(IllegalArgumentException.class, () -> new MachineSpec("m", 6, 1, false));
    }
}
