package com.sack.rpgroll.tab.options;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TabOptionsLayoutTest {

    @Test
    void allFourPackHeightsKeepChoicesBetweenTheMargins() {
        for (int blocks = 1; blocks <= 28; blocks++) {
            int size = TabOptionsMenu.size(blocks);
            assertEquals(((blocks + 6) / 7 + 2) * 9, size);
            for (int i = 0; i < blocks; i++) {
                int slot = TabOptionsMenu.slot(i);
                assertTrue(slot >= 10 && slot < size - 9);
                assertTrue(slot % 9 >= 1 && slot % 9 <= 7);
            }
        }
    }
}
