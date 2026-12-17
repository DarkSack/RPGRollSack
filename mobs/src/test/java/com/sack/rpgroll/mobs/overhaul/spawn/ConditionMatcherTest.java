package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.overhaul.variant.VariantConditions;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class ConditionMatcherTest {

    private static SpawnContext ctx(String biome, Set<String> biomeTags, int hour, Set<String> tags) {
        return new SpawnContext("CREEPER", "NATURAL", "world", "NORMAL", biome, biomeTags, 64, 0.8, hour, 0,
                "clear", "NORMAL", Set.of(), tags, true, 1, () -> Set.of(), blocks -> true);
    }

    private static VariantConditions conditions(List<String> biomes, int hourMin, int hourMax,
            List<String> notTags, List<String> structures, List<String> nearby) {
        return new VariantConditions(null, null, biomes, -64, 320, Double.NEGATIVE_INFINITY,
                Double.POSITIVE_INFINITY, hourMin, hourMax, null, null, null, null, structures, null, notTags, null,
                nearby, -1, -1);
    }

    @Test
    void emptyConditionsMatchAnything() {
        assertTrue(ConditionMatcher.matches(VariantConditions.none(), ctx("minecraft:plains", Set.of(), 12, Set.of())));
    }

    @Test
    void biomeTagMatches() {
        VariantConditions c = conditions(List.of("#minecraft:is_jungle"), -1, -1, null, null, null);
        assertTrue(ConditionMatcher.matches(c, ctx("minecraft:bamboo_jungle", Set.of("minecraft:is_jungle"), 12,
                Set.of())));
        assertFalse(ConditionMatcher.matches(c, ctx("minecraft:plains", Set.of(), 12, Set.of())));
    }

    @Test
    void midnightWrap() {
        VariantConditions c = conditions(null, 19, 6, null, null, null);
        assertTrue(ConditionMatcher.matches(c, ctx("minecraft:plains", Set.of(), 23, Set.of())));
        assertFalse(ConditionMatcher.matches(c, ctx("minecraft:plains", Set.of(), 12, Set.of())));
    }

    @Test
    void forbiddenTagBlocks() {
        VariantConditions c = conditions(null, -1, -1, List.of("corrupted"), null, null);
        assertFalse(ConditionMatcher.matches(c, ctx("minecraft:plains", Set.of(), 12, Set.of("corrupted"))));
        assertTrue(ConditionMatcher.matches(c, ctx("minecraft:plains", Set.of(), 12, Set.of())));
    }

    @Test
    void expensiveChecksNotCalledWhenCheapFails() {
        VariantConditions c = conditions(List.of("minecraft:swamp"), -1, -1, null, List.of("minecraft:mineshaft"),
                List.of("AMETHYST_BLOCK"));
        SpawnContext context = new SpawnContext("CREEPER", "NATURAL", "world", "NORMAL", "minecraft:plains",
                Set.of(), 64, 0.8, 12, 0, "clear", "NORMAL", Set.of(), Set.of(), true, 1,
                () -> fail("no debe mirar estructuras"), blocks -> fail("no debe mirar bloques"));

        assertFalse(ConditionMatcher.matches(c, context));
    }

    @Test
    void firstFailureNamesCondition() {
        VariantConditions c = conditions(List.of("minecraft:swamp"), -1, -1, null, null, null);
        assertEquals(Optional.of("biome"),
                ConditionMatcher.firstFailure(c, ctx("minecraft:plains", Set.of(), 12, Set.of())));
        assertEquals(Optional.empty(),
                ConditionMatcher.firstFailure(c, ctx("minecraft:swamp", Set.of(), 12, Set.of())));
    }
}
