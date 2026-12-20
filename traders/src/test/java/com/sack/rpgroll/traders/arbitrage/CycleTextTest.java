package com.sack.rpgroll.traders.arbitrage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class CycleTextTest {

    /** El paso interno no se enseña, pero dice cuál de las opciones se usa. */
    @Test
    void stepsAreReadable() {
        String any = "minecraft:birch_planks|minecraft:oak_planks";
        Edge buy = new Edge("a/oak", "a/oak", 0, Map.of("money:gold", 1.0), "minecraft:oak_planks", 4);
        Edge option = new Edge(null, null, 0, Map.of("minecraft:oak_planks", 1.0), any, 1);
        Edge craft = new Edge("minecraft:chest", null, 0, Map.of(any, 8.0), "minecraft:chest", 1);
        Edge sell = new Edge("b/chest", "b/chest", 0, Map.of("minecraft:chest", 1.0, "item:gem", 2.0), "money:gold",
                12.34567);
        Cycle c = new Cycle("money:gold", 1.5, List.of(new Cycle.Step(buy, 2), new Cycle.Step(option, 8),
                new Cycle.Step(craft, 1), new Cycle.Step(sell, 1)));
        assertEquals(List.of("2 × a/oak: 1 gold → 4 oak_planks", "minecraft:chest: 8 oak_planks → 1 chest",
                "b/chest: 2 item:gem + 1 chest → 12.3457 gold"), CycleText.steps(c));
        assertEquals("50", CycleText.percent(c));
    }
}
