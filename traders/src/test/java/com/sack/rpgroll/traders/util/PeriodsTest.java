package com.sack.rpgroll.traders.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.sack.rpgroll.traders.fakes.MutableClock;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

class PeriodsTest {

    final MutableClock clock = new MutableClock();
    final Periods bogota = new Periods(clock, ZoneId.of("America/Bogota")); // UTC-5

    void at(String instant) {
        clock.now = Instant.parse(instant);
    }

    @Test
    void theDayChangesAtLocalMidnight() {
        at("2026-12-14T04:59:59Z");
        long before = bogota.index(Duration.ofDays(1));
        assertEquals(before, bogota.day());
        assertEquals(Instant.parse("2026-12-13T05:00:00Z"), bogota.dayStart());
        assertEquals(Instant.parse("2026-12-14T05:00:00Z"), bogota.dayEnd());
        assertEquals(bogota.dayEnd(), bogota.end(Duration.ofDays(1)));
        at("2026-12-14T05:00:00Z");
        assertEquals(before + 1, bogota.index(Duration.ofDays(1)));
        assertEquals(before + 1, bogota.day());
    }

    @Test
    void theWeekChangesOnMonday() {
        at("2026-12-14T04:59:59Z"); // domingo 13 a las 23:59 en Bogotá
        long before = bogota.week();
        assertEquals(Instant.parse("2026-12-07T05:00:00Z"), bogota.weekStart());
        assertEquals(Instant.parse("2026-12-14T05:00:00Z"), bogota.weekEnd());
        at("2026-12-14T05:00:00Z");
        long monday = bogota.week();
        assertEquals(before + 1, monday);
        at("2026-12-17T12:00:00Z"); // jueves, el día en que empezó 1970
        assertEquals(monday, bogota.week());
        at("2026-12-21T05:00:00Z");
        assertNotEquals(monday, bogota.week());
    }

    /** En Nueva York el 8 de marzo de 2026 tiene 23 horas. */
    @Test
    void theDayOfTheClockChange() {
        Periods ny = new Periods(clock, ZoneId.of("America/New_York"));
        at("2026-03-08T20:00:00Z");
        assertEquals(Instant.parse("2026-03-08T05:00:00Z"), ny.dayStart());
        assertEquals(Instant.parse("2026-03-09T04:00:00Z"), ny.dayEnd());
    }
}
