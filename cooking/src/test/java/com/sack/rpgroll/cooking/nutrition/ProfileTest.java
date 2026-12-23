package com.sack.rpgroll.cooking.nutrition;

import com.sack.rpgroll.cooking.plan.Bundled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileTest {

    private final NutritionRules rules = Bundled.get().nutrition();
    private final Profile profile = new Profile(rules.start());

    private void eat(String... dishes) {
        for (String dish : dishes) {
            profile.eat(dish, Nutrients.ZERO);
        }
    }

    private void eatDistinct(int from, int to) {
        for (int i = from; i < to; i++) {
            eat("plato_" + i);
        }
    }

    @Test
    void streakCountsDistinct() {
        for (int i = 0; i < 20; i++) {
            eat("taco");
        }
        assertEquals(1, profile.streak());
        assertEquals(1, profile.durationFactor(rules), 1e-9);
        eatDistinct(0, 7);
        assertEquals(8, profile.streak());
        assertEquals(1.1, profile.durationFactor(rules), 1e-9);
        eatDistinct(7, 15);
        assertEquals(1.3, profile.durationFactor(rules), 1e-9);
        eatDistinct(15, 40);
        assertEquals(20, profile.streak());
        assertEquals(Profile.RECENT, profile.recent.size());
        assertEquals("plato_39", profile.recent.getLast());
        assertFalse(profile.recent.contains("taco"));
    }

    @Test
    void repeatingNeverSubtracts() {
        eatDistinct(0, 10);
        Nutrients before = profile.bars;
        assertFalse(profile.eat("plato_3", Nutrients.ZERO.with(Nutrient.FAT, 5)));
        assertEquals(10, profile.streak());
        assertEquals(10, profile.tried.size());
        assertEquals(before.get(Nutrient.FAT) + 5, profile.bars.get(Nutrient.FAT), 1e-9);
        assertTrue(profile.eat("nuevo", Nutrients.ZERO));
    }

    @Test
    void barsStayInRange() {
        profile.eat("taco", Nutrients.ZERO.with(Nutrient.FAT, 500));
        assertEquals(100, profile.bars.get(Nutrient.FAT));
        profile.spend(1e6, rules, true);
        for (Nutrient n : Nutrient.values()) {
            assertEquals(0, profile.bars.get(n));
        }
    }

    @Test
    void spendIsProportional() {
        Profile other = new Profile(rules.start());
        profile.spend(4, rules, false);
        for (int i = 0; i < 40; i++) {
            other.spend(0.1, rules, false);
        }
        assertEquals(rules.start() - rules.loss(), profile.bars.get(Nutrient.PROTEIN), 1e-9);
        assertEquals(profile.bars.get(Nutrient.PROTEIN), other.bars.get(Nutrient.PROTEIN), 1e-6);
        assertEquals(rules.start(), profile.bars.get(Nutrient.HYDRATION), "con Extras, la sed es suya");
        profile.spend(4, rules, true);
        assertEquals(rules.start() - rules.loss(), profile.bars.get(Nutrient.HYDRATION), 1e-9);
    }

    @Test
    void heartsAtMilestones() {
        eatDistinct(0, 9);
        assertEquals(0, profile.hearts(rules, id -> true));
        eatDistinct(9, 10);
        assertEquals(1, profile.hearts(rules, id -> true));
        assertEquals(0, profile.hearts(rules, id -> !id.equals("plato_3")), "un plato borrado no cuenta");
        assertEquals(10, profile.tried.size(), "pero se recuerda");
        eatDistinct(10, 25);
        assertEquals(2, profile.hearts(rules, id -> true));
    }
}
