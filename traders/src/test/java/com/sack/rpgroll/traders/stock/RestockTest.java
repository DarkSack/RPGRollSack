package com.sack.rpgroll.traders.stock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.model.RestockRule;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.OptionalLong;

class RestockTest {

    static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");
    static final long START = Instant.parse("2026-12-13T12:00:00Z").toEpochMilli();

    static long min(long minutes) {
        return Duration.ofMinutes(minutes).toMillis();
    }

    static RestockRule every(int minutes, int amount) {
        return new RestockRule(Duration.ofMinutes(minutes), null, null, null, amount);
    }

    static Restock.State at(RestockRule rule, int used, long now) {
        return Restock.at(rule, used, START, now, MEXICO, "clave|x");
    }

    @Test
    void everythingComesBackAtOnce() {
        assertEquals(new Restock.State(5, START, OptionalLong.of(START + min(120))),
                at(every(120, 0), 5, START + min(119)));
        assertEquals(new Restock.State(0, START + min(120), OptionalLong.empty()),
                at(every(120, 0), 5, START + min(120)));
    }

    @Test
    void someUnitsEachTime() {
        RestockRule two = every(120, 2);
        assertEquals(3, at(two, 5, START + min(120)).used());
        assertEquals(OptionalLong.of(START + min(240)), at(two, 5, START + min(120)).next());
        assertEquals(1, at(two, 5, START + min(240)).used());
        assertEquals(0, at(two, 5, START + min(360)).used());
        assertEquals(0, at(two, 5, START + min(1_000_000)).used());
    }

    @Test
    void atAnHourOfTheServer() {
        RestockRule six = new RestockRule(null, LocalTime.of(6, 0), null, null, 0);
        long before = Instant.parse("2026-12-13T11:59:00Z").toEpochMilli(); // 05:59 en México
        long after = Instant.parse("2026-12-13T12:01:00Z").toEpochMilli();
        assertEquals(OptionalLong.of(START), Restock.at(six, 1, before, before, MEXICO, "s").next());
        assertEquals(0, Restock.at(six, 1, before, START, MEXICO, "s").used());
        assertEquals(OptionalLong.of(START + Duration.ofDays(1).toMillis()),
                Restock.at(six, 1, after, after, MEXICO, "s").next());
    }

    @Test
    void randomButAlwaysTheSameForTheSameWindow() {
        RestockRule random = new RestockRule(null, null, Duration.ofHours(2), Duration.ofHours(4), 0);
        long next = at(random, 1, START).next().orElseThrow();
        assertEquals(next, at(random, 1, START + min(60)).next().orElseThrow());
        assertTrue(next >= START + min(120) && next <= START + min(240), "" + (next - START));
        assertNotEquals(next, Restock.at(random, 1, START, START, MEXICO, "otra|x").next().orElseThrow());
    }

    @Test
    void withoutARuleItNeverComesBack() {
        assertEquals(new Restock.State(5, START, OptionalLong.empty()), at(null, 5, START + min(1_000_000)));
    }

    @Test
    void clockSetBackNeitherRestocksNorBlocks() {
        long now = START - min(60);
        assertEquals(new Restock.State(5, now, OptionalLong.of(now + min(120))), at(every(120, 0), 5, now));
    }
}
