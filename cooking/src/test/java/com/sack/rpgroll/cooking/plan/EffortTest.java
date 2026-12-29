package com.sack.rpgroll.cooking.plan;

import com.sack.rpgroll.cooking.model.CookItem;
import org.junit.jupiter.api.Test;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EffortTest {

    private final Effort effort = new Effort(Catalog.get());

    @Test
    void countsDistinctSteps() {
        assertEquals(6, effort.steps(own("loaf")));
        assertEquals(17, effort.steps(own("beef_taco")));
        assertEquals(1, effort.steps(own("juice")));
        assertEquals(0, effort.steps(own("tomato")));
    }

    @Test
    void rawIgnoresWaterAndByproducts() {
        assertEquals(1.0, effort.raw(own("flour")), 1e-9);
        assertEquals(0.0, effort.raw(own("salt")), 1e-9);
        assertEquals(0.0, effort.raw(own("corn_husk")), 1e-9);
        assertEquals(1.5, effort.raw(own("cream")), 1e-9); // 3 de leche para 2
    }

    /** Más pasos, más valor: hasta el triple de lo crudo. */
    @Test
    void valueGrowsWithWork() {
        assertEquals(1.0 * 1.12, effort.value(own("flour")), 1e-9);
        assertEquals(3 * effort.raw(own("legendary_feast")), effort.value(own("legendary_feast")), 1e-9);
    }

    /** Una porción sale del valor del banquete entero entre las que tiene. */
    @Test
    void feastIsShared() {
        Effort bundled = new Effort(Bundled.get());
        double value = bundled.value(own("meat_feast"));
        assertEquals(Math.min(14, Math.round(2 + 2.2 * Math.sqrt(value / 8))), bundled.hunger(own("meat_feast")));
        assertTrue(bundled.hunger(own("meat_feast")) >= 6, "alimenta como un plato");
    }

    @Test
    void hungerStaysInRange() {
        for (CookItem item : Catalog.get().items()) {
            if (item.kind().edible()) {
                int hunger = effort.hunger(item.ref());
                assertTrue(hunger >= 1 && hunger <= 14, () -> item.id() + ": " + hunger);
            }
        }
        assertEquals(9, effort.hunger(own("beef_taco")));
        assertEquals(4, effort.hunger(own("toast")));
        assertTrue(effort.hunger(own("coffee")) < effort.hunger(own("toast")));
    }
}
