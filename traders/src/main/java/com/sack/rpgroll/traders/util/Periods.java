package com.sack.rpgroll.traders.util;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

/** En qué tramo de tiempo estamos, con la hora del servidor. */
public final class Periods {

    private final Clock clock;
    private final ZoneId zone;

    public Periods(Clock clock, ZoneId zone) {
        this.clock = clock;
        this.zone = zone;
    }

    private long offset() {
        return zone.getRules().getOffset(clock.instant()).getTotalSeconds() * 1000L;
    }

    /** Número de tramo, contando desde la medianoche del servidor: así uno de un día cambia a las 00:00. */
    public long index(Duration every) {
        return Math.floorDiv(clock.millis() + offset(), every.toMillis());
    }

    public Instant end(Duration every) {
        return Instant.ofEpochMilli((index(every) + 1) * every.toMillis() - offset());
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), zone);
    }

    private LocalDate monday() {
        return today().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private Instant at(LocalDate day) {
        return day.atStartOfDay(zone).toInstant();
    }

    /** {@link LocalDate#toEpochDay()}. */
    public long day() {
        return today().toEpochDay();
    }

    public Instant dayStart() {
        return at(today());
    }

    public Instant dayEnd() {
        return at(today().plusDays(1));
    }

    /** Número de semana, de lunes a lunes. */
    public long week() {
        return Math.floorDiv(monday().toEpochDay(), 7);
    }

    public Instant weekStart() {
        return at(monday());
    }

    public Instant weekEnd() {
        return at(monday().plusWeeks(1));
    }
}
