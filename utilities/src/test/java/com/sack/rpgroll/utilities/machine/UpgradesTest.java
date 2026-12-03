package com.sack.rpgroll.utilities.machine;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** Los números de BALANCE §2: 2000 RE y 100 ticks por operación. */
class UpgradesTest {
    private static List<Long> table(IntFunction<Upgrades> up, java.util.function.ToLongFunction<Upgrades> value) {
        return IntStream.rangeClosed(0, 4).mapToObj(n -> value.applyAsLong(up.apply(n))).toList();
    }

    @Test void speedTable() {
        assertEquals(List.of(100L, 75L, 60L, 51L, 44L), table(n -> new Upgrades(n, 0, 0), u -> u.duration(100)));
        assertEquals(List.of(20L, 28L, 37L, 47L, 56L), table(n -> new Upgrades(n, 0, 0), u -> u.perTick(2000, 100)));
    }

    @Test void speedNeverMakesAnOperationCheaper() {
        assertEquals(List.of(2000L, 2100L, 2220L, 2397L, 2464L),
                table(n -> new Upgrades(n, 0, 0), u -> u.duration(100) * u.perTick(2000, 100)));
    }

    @Test void efficiencyTable() {
        assertEquals(List.of(20L, 17L, 15L, 14L, 13L), table(n -> new Upgrades(0, n, 0), u -> u.perTick(2000, 100)));
        assertEquals(100, new Upgrades(0, 4, 0).duration(100));
    }

    @Test void durationHasAFloor() {
        assertEquals(5, new Upgrades(4, 0, 0).duration(5));
        assertEquals(5, new Upgrades(4, 0, 0).duration(8));
    }

    @Test void freeRecipesStayFreeAndCheapOnesCostAtLeastOne() {
        assertEquals(0, new Upgrades(4, 0, 0).perTick(0, 100));
        assertEquals(1, new Upgrades(0, 4, 0).perTick(1, 100));
    }

    @Test void parallelIsCappedAtFour() {
        assertEquals(List.of(1L, 2L, 3L, 4L, 4L), table(n -> new Upgrades(0, 0, n), Upgrades::operations));
    }

    @Test void countsOnlyTheKnownIds() {
        assertEquals(new Upgrades(2, 1, 1), Upgrades.of(Arrays.asList(Upgrades.SPEED, null, Upgrades.PARALLEL, "gear",
                Upgrades.SPEED, Upgrades.EFFICIENCY)));
        assertEquals(new Upgrades(0, 0, 0), Upgrades.of(List.of()));
        assertEquals(Set.of("upgrade_speed", "upgrade_efficiency", "upgrade_parallel"), Upgrades.IDS);
    }
}
