package com.sack.rpgroll.traders.trade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.model.RotationDef;
import com.sack.rpgroll.traders.model.SpecialDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Stream;

class OfferScheduleTest {

    static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");
    final MutableClock clock = new MutableClock();

    static TradeDef trade(String id, SpecialDef special) {
        TradeDef t = Fixtures.trade("blacksmith_pickaxe");
        return new TradeDef(id, t.direction(), t.costs(), t.result(), 0, "common", t.kind(), t.price(), null, special,
                t.requires(), t.reputation());
    }

    static TraderDef trader(int show, Duration every) {
        TraderDef t = Fixtures.trader("blacksmith");
        return new TraderDef("x", "x", "oficio", null, 1, t.stock(), List.of("fijo", "a"),
                new RotationDef(List.of("a", "b", "c", "d", "e", "f"), show, every), t.dialogue(), t.body(),
                t.fallbackBody(), null, null);
    }

    OfferSchedule schedule(TraderDef trader) {
        TraderRegistry registry = new TraderRegistry(() -> List.of(trader),
                () -> Stream.of("fijo", "a", "b", "c", "d", "e", "f").map(id -> trade(id, null)).toList(), List::of,
                Logger.getAnonymousLogger());
        registry.reload();
        return new OfferSchedule(registry, clock, MEXICO);
    }

    static List<String> ids(List<TradeDef> trades) {
        return trades.stream().map(TradeDef::id).toList();
    }

    @Test
    void fixedOnesPlusTheOnesOfThisPeriod() {
        TraderDef x = trader(2, Duration.ofDays(1));
        List<String> now = ids(schedule(x).trades(x));
        assertEquals(List.of("fijo", "a"), now.subList(0, 2));
        assertEquals(4, now.size());
        assertEquals(4, new HashSet<>(now).size());
        assertEquals(now, ids(schedule(x).trades(x)));
    }

    @Test
    void everyTradeOfThePoolGetsItsTurn() {
        TraderDef x = trader(2, Duration.ofHours(1));
        OfferSchedule s = schedule(x);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            seen.addAll(ids(s.trades(x)));
            clock.advance(Duration.ofHours(1));
        }
        assertEquals(7, seen.size());
    }

    @Test
    void showingMoreThanThereAreShowsAll() {
        TraderDef x = trader(99, Duration.ofDays(1));
        assertEquals(List.of("fijo", "a", "b", "c", "d", "e", "f"), ids(schedule(x).trades(x)));
    }

    @Test
    void dailyRotationChangesAtMidnightOfTheServer() {
        TraderDef x = trader(2, Duration.ofDays(1));
        // 12:00 UTC son las 06:00 en México: la medianoche siguiente son las 06:00 UTC.
        assertEquals(Instant.parse("2026-12-14T06:00:00Z"), schedule(x).rotatesAt(x).orElseThrow());
        TraderDef still = Fixtures.trader("blacksmith");
        assertTrue(schedule(x).rotatesAt(still).isEmpty());
    }

    @Test
    void specials() {
        TraderDef x = trader(2, Duration.ofDays(1));
        OfferSchedule s = schedule(x);
        Duration six = Duration.ofHours(6);
        assertTrue(s.special(x, trade("a", null)).isEmpty());
        assertTrue(s.special(x, trade("a", new SpecialDef(0, 0.2, six))).isEmpty());
        assertEquals(new OfferSchedule.Special(0.2, Instant.parse("2026-12-13T18:00:00Z")),
                s.special(x, trade("a", new SpecialDef(1, 0.2, six))).orElseThrow());
        TradeDef sometimes = trade("a", new SpecialDef(0.25, 0.2, six));
        int on = 0;
        for (int i = 0; i < 10_000; i++) {
            on += s.special(x, sometimes).isPresent() ? 1 : 0;
            clock.advance(six);
        }
        assertTrue(on > 2300 && on < 2700, "" + on);
    }
}
