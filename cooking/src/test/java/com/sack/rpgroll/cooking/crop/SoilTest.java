package com.sack.rpgroll.cooking.crop;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SoilTest {

    @Test
    void harvestsWearItOutAndRotatingCostsLess() {
        assertEquals(new Soil(42, "tomato"), Soil.FRESH.harvested("tomato"));
        assertEquals(new Soil(34, "tomato"), Soil.FRESH.harvested("tomato").harvested("tomato"));
        assertEquals(new Soil(47, "onion"), new Soil(50, "tomato").harvested("onion"));
    }

    @Test
    void staysBetweenZeroAndAHundred() {
        assertEquals(0, new Soil(5, "tomato").harvested("tomato").fertility());
        assertEquals(75, Soil.FRESH.composted().fertility());
        assertEquals(new Soil(100, "tomato"), new Soil(90, "tomato").composted());
    }

    @ParameterizedTest
    @CsvSource({"0,POOR", "24,POOR", "25,NORMAL", "59,NORMAL", "60,RICH", "84,RICH", "85,EXCELLENT", "100,EXCELLENT"})
    void levels(int fertility, Soil.Level level) {
        assertEquals(level, new Soil(fertility, null).level());
    }
}
