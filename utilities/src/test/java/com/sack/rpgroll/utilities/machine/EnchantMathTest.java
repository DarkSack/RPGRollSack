package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.device.FakeStacks;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EnchantMathTest {
    private static final String SHARP = "minecraft:sharpness";
    private static final String SMITE = "minecraft:smite";
    private static final String MENDING = "minecraft:mending";
    private static final String UNBREAKING = "minecraft:unbreaking";
    private final FakeStacks stacks = new FakeStacks();
    private final FakeGear gear = new FakeGear(stacks);

    private EnchantMath.Result sword(Map<String, Integer> item, Map<String, Integer> book) {
        return EnchantMath.apply(item, book, k -> true, gear, stacks.of("IRON_SWORD", 1), 40);
    }

    @Test void followsTheAnvil() {
        assertEquals(new EnchantMath.Result(Map.of(SHARP, 3), 120), sword(Map.of(), Map.of(SHARP, 3)));
        assertEquals(new EnchantMath.Result(Map.of(SHARP, 4), 160), sword(Map.of(SHARP, 3), Map.of(SHARP, 3)));
        assertEquals(new EnchantMath.Result(Map.of(SHARP, 5), 200), sword(Map.of(SHARP, 2), Map.of(SHARP, 5)));
        assertNull(sword(Map.of(SHARP, 5), Map.of(SHARP, 5))); // ya al máximo
        assertNull(sword(Map.of(SHARP, 4), Map.of(SHARP, 3)));
        assertEquals(80, sword(Map.of(), Map.of(MENDING, 1)).points()); // de tesoro, el doble
    }

    @Test void neverLowersWhatAnotherPluginRaised() {
        assertNull(sword(Map.of(SHARP, 7), Map.of(SHARP, 5)));
        assertNull(sword(Map.of(SHARP, 7), Map.of(SHARP, 7)));
        EnchantMath.Result r = sword(Map.of(SHARP, 7), Map.of(SHARP, 5, MENDING, 1));
        assertEquals(Map.of(SHARP, 7, MENDING, 1), r.enchants());
        assertEquals(80, r.points());
    }

    @Test void skipsWhatConflictsOrDoesNotFit() {
        assertNull(sword(Map.of(SHARP, 1), Map.of(SMITE, 5)));
        assertNull(sword(Map.of(), Map.of("minecraft:protection", 4)));
        assertNull(sword(Map.of(), Map.of("minecraft:vanishing_curse", 1)));
        assertNull(EnchantMath.apply(Map.of(), Map.of(SHARP, 1), k -> !k.equals(SHARP), gear, stacks.of("IRON_SWORD", 1), 40));
        EnchantMath.Result mixed = sword(Map.of(SHARP, 1), Map.of(SMITE, 5, UNBREAKING, 3));
        assertEquals(Map.of(SHARP, 1, UNBREAKING, 3), mixed.enchants());
        assertEquals(120, mixed.points());
    }

    @Test void aFreeEnchanterStillApplies() {
        assertEquals(0, EnchantMath.apply(Map.of(), Map.of(SHARP, 1), k -> true, gear, stacks.of("IRON_SWORD", 1), 0).points());
        assertNull(EnchantMath.apply(Map.of(SHARP, 5), Map.of(SHARP, 1), k -> true, gear, stacks.of("IRON_SWORD", 1), 0));
    }

    /** Poner y quitar en vuelta siempre gasta, y quitar nunca cuesta más que poner. */
    @Test void removingCostsHalf() {
        for (String k : List.of(SHARP, MENDING, UNBREAKING)) {
            for (int level = 1; level <= gear.max(k); level++) {
                long put = sword(Map.of(), Map.of(k, level)).points();
                long out = EnchantMath.removal(k, level, gear, 40);
                assertTrue(out > 0 && out < put, k + " " + level);
                assertEquals(put, out * 2);
            }
        }
        assertEquals(1, EnchantMath.removal(SHARP, 1, gear, 1)); // hacia arriba
    }
}
