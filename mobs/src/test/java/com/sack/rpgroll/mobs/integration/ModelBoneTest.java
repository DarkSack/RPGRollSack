package com.sack.rpgroll.mobs.integration;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El YAML nombra los huesos como Blockbench; FMM, {@code freeminecraftmodels:modelo/hueso}. */
class ModelBoneTest {

    private static final Set<String> WOOL = Set.of("wool", "wool_neck");

    @Test
    void theFmmNameMatchesTheOneInTheYaml() {
        assertTrue(ModelsIntegration.isBone("freeminecraftmodels:rpgroll_mountain_ram/wool", WOOL));
        assertFalse(ModelsIntegration.isBone("freeminecraftmodels:rpgroll_mountain_ram/body", WOOL));
        assertFalse(ModelsIntegration.isBone("freeminecraftmodels:wool/body", WOOL));
    }
}
