package com.sack.rpgroll.traders.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.registry.EconomySettings;
import org.junit.jupiter.api.Test;

import java.time.Duration;

class DemandServiceTest {

    final MutableClock clock = new MutableClock();
    final MemoryTradeStore store = new MemoryTradeStore();
    EconomySettings settings = Settings.economy("");
    DemandService demand = new DemandService(store, clock, () -> settings);

    void assertPressure(double expected) {
        assertEquals(expected, demand.pressure("farmer", "wheat"), 1e-9);
    }

    @Test
    void growsWithUseAndHalvesWithTime() {
        assertPressure(0);
        demand.record("farmer", "wheat", 5);
        assertPressure(0.05);
        assertEquals(0, demand.pressure("farmer", "carrots"));
        assertEquals(0, demand.pressure("goblin", "wheat"));
        clock.advance(Duration.ofHours(6));
        assertPressure(0.025);
    }

    @Test
    void cannotJumpInAnHour() {
        for (int i = 0; i < 30; i++) {
            demand.record("farmer", "wheat", 1);
        }
        assertPressure(0.10);
        clock.advance(Duration.ofHours(1));
        double left = 0.10 * Math.pow(0.5, 1 / 6.0);
        demand.record("farmer", "wheat", 1);
        assertPressure(left + 0.01);
    }

    @Test
    void neverPassesTheMaximum() {
        settings = Settings.economy("demand: {max-change-per-hour: 0.9}");
        demand.record("farmer", "wheat", Integer.MAX_VALUE);
        assertPressure(0.50);
    }

    @Test
    void clockSetBackDoesNotGrowIt() {
        demand.record("farmer", "wheat", 5);
        clock.advance(Duration.ofHours(-12));
        assertPressure(0.05);
        demand.record("farmer", "wheat", 1);
        assertPressure(0.06);
        clock.advance(Duration.ofHours(6));
        assertPressure(0.03);
    }

    @Test
    void offMeansNothingMoves() {
        demand.record("farmer", "wheat", 5);
        settings = Settings.economy("demand: {enabled: false}");
        assertPressure(0);
        demand.record("farmer", "carrots", 5);
        assertEquals(1, store.demand.size());
    }

    @Test
    void survivesARestart() {
        demand.record("farmer", "wheat", 10);
        demand = new DemandService(store, clock, () -> settings);
        demand.load();
        assertPressure(0.10);
        demand.record("farmer", "wheat", 1); // el tope de la hora también se recuerda
        assertPressure(0.10);
    }
}
