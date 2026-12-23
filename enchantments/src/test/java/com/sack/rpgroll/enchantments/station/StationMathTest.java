package com.sack.rpgroll.enchantments.station;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StationMathTest {

    @Test
    void superEnchanterCostGrowsPerExtraLevel() {
        assertEquals(15, SuperEnchanter.xpFor(6, 5, 15, 10));
        assertEquals(25, SuperEnchanter.xpFor(7, 5, 15, 10));
        assertEquals(35, SuperEnchanter.xpFor(8, 5, 15, 10));
    }

    @Test
    void infusionsRoundTrip() {
        Map<String, Integer> parsed = Infuser.parse("night_vision:0;speed:1;roto");
        assertEquals(Map.of("night_vision", 0, "speed", 1), parsed);
        assertEquals("night_vision:0;speed:1", Infuser.write(parsed));
        assertEquals(Map.of(), Infuser.parse(null));
    }

    @Test
    void capsGoFiveAboveVanillaButNotForYesOrNoEnchantments() {
        assertEquals(10, SuperEnchanter.cap(5, null, 5, 20));
        assertEquals(1, SuperEnchanter.cap(1, null, 5, 20));
        assertEquals(15, SuperEnchanter.cap(5, 15, 5, 20));
        assertEquals(20, SuperEnchanter.cap(5, 40, 5, 20));
        assertEquals(5, SuperEnchanter.cap(5, 2, 5, 3), "nunca por debajo del máximo vanilla");
    }

    @Test
    void levelRowSlidesSoTheNextLevelIsAlwaysVisible() {
        assertEquals(0, SuperEnchanterGUI.offset(8, 8));
        assertEquals(0, SuperEnchanterGUI.offset(0, 20));
        for (int target = 0; target < 20; target++) {
            int offset = SuperEnchanterGUI.offset(target, 20);
            assertTrue(target + 1 > offset && target + 1 <= offset + 8, "nivel " + (target + 1));
        }
    }
}
