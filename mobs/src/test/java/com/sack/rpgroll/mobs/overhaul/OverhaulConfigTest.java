package com.sack.rpgroll.mobs.overhaul;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverhaulConfigTest {

    @Test
    void updateDisablesReplacement() {
        assertFalse(OverhaulConfig.firstInstall(true, null));
    }

    @Test
    void freshInstallEnables() {
        assertTrue(OverhaulConfig.firstInstall(false, null));
    }

    @Test
    void explicitValueKept() {
        assertTrue(OverhaulConfig.firstInstall(true, true));
        assertFalse(OverhaulConfig.firstInstall(false, false));
    }
}
