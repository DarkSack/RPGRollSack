package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantSpawn;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransformRuleTest {

    private static VariantDefinition variant(String id, String type, String family) {
        return new VariantDefinition(id, type, family, null, null, new VariantSpawn(0.1, null, 1, null), null, null,
                null, null, null, null, false, null, null, null, null, true, null, null);
    }

    private final Map<String, List<VariantDefinition>> byType = Map.of(
            "SLIME", List.of(variant("swamp_slime", "SLIME", "slime")),
            "DROWNED", List.of(variant("swamp_drowned", "DROWNED", "zombie"), variant("ice_drowned", "DROWNED",
                    "zombie")));

    @Test
    void sameVariantOnSlimeSplit() {
        assertEquals(Optional.of("swamp_slime"),
                TransformRule.resultVariant("swamp_slime", "slime", "SLIME", byType, true));
    }

    @Test
    void inheritsMatchingFamilyPrefix() {
        assertEquals(Optional.of("swamp_drowned"),
                TransformRule.resultVariant("swamp_zombie", "zombie", "DROWNED", byType, true));
    }

    @Test
    void noEquivalentGivesEmpty() {
        assertTrue(TransformRule.resultVariant("desert_zombie", "zombie", "DROWNED", byType, true).isEmpty());
        assertTrue(TransformRule.resultVariant("swamp_zombie", "zombie", "STRAY", byType, true).isEmpty());
    }

    @Test
    void inheritOffGivesEmpty() {
        assertTrue(TransformRule.resultVariant("swamp_zombie", "zombie", "DROWNED", byType, false).isEmpty());
    }
}
