package com.sack.rpgroll.enchantments.condition;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormulaTest {

    private static double eval(String raw) {
        return Formula.eval(raw, Map.of("level", 3.0, "target.maxhealth", 200.0, "duration-ticks", 40.0)::get);
    }

    @Test
    void respectsPrecedenceParenthesesAndSigns() {
        assertEquals(14, eval("2 + {level} * 4"));
        assertEquals(20, eval("(2 + level) * 4"));
        assertEquals(-1, eval("2 - level"));
        assertEquals(-6, eval("2 * -level"));
        assertEquals(18, eval("2 * level ^ 2"));
        assertEquals(1.5, eval(" 1.5 "));
        assertEquals(40, eval("{duration-ticks}"));
    }

    @Test
    void functionsAndPathsWork() {
        assertEquals(6, eval("min(level * 2, target.maxhealth * 0.05)"));
        assertEquals(10, eval("max(1, target.maxhealth * 0.05)"));
        assertEquals(2, eval("floor(2.9)"));
        for (int i = 0; i < 50; i++) {
            double value = eval("rand(1, 4)");
            assertTrue(value >= 1 && value <= 4);
        }
    }

    @Test
    void badInputIsNaNAndDividingByZeroIsZero() {
        for (String bad : new String[] {"", "2 +", "(2", "{level", "nada", "2 2", "foo(1)", "min(1)", "1 $ 2"}) {
            assertTrue(Double.isNaN(eval(bad)), bad);
        }
        assertEquals(0, eval("5 / 0"));
    }

}
