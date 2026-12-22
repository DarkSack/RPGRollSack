package com.sack.rpgroll.cooking.registry;

import com.sack.rpgroll.cooking.registry.GainCheck.Edge;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GainCheckTest {

    @Test
    void evenLoopIsFine() {
        assertTrue(GainCheck.gains(List.of(new Edge("a", "b", 2), new Edge("b", "a", 0.5))).isEmpty());
        assertTrue(GainCheck.gains(List.of(new Edge("ingot", "block", 1 / 9.0), new Edge("block", "ingot", 9))).isEmpty());
    }

    @Test
    void findsTheLoop() {
        assertEquals(List.of(List.of("a", "b")),
                GainCheck.gains(List.of(new Edge("b", "a", 0.6), new Edge("a", "b", 2), new Edge("a", "c", 50))));
    }

    @Test
    void findsTwoSeparateLoops() {
        assertEquals(2, GainCheck.gains(List.of(new Edge("a", "b", 2), new Edge("b", "a", 1),
                new Edge("x", "y", 1), new Edge("y", "z", 1), new Edge("z", "x", 3))).size());
    }
}
