package com.sack.rpgroll.traders.stock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.model.StockRule;
import com.sack.rpgroll.traders.model.StockScope;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

class StockServiceTest {

    final MutableClock clock = new MutableClock();
    final MemoryTradeStore store = new MemoryTradeStore();
    final StockService stock = new StockService(store, clock, Duration.ofSeconds(15), ZoneOffset.UTC);
    final TraderDef goblin = Fixtures.trader("cave_goblin");
    final TradeDef iron = Fixtures.trade("cave_goblin_iron");
    final TraderDef smith = Fixtures.trader("blacksmith");
    final TradeDef pickaxe = Fixtures.trade("blacksmith_pickaxe");
    final UUID alice = UUID.randomUUID();
    final UUID bob = UUID.randomUUID();

    final TraderVisit atGoblin = new TraderVisit(goblin, null);
    final TraderVisit atSmith = new TraderVisit(smith, null);

    static TradeDef with(TradeDef t, TradeKind kind, int maxUses, StockRule rule) {
        return new TradeDef(t.id(), t.direction(), t.costs(), t.result(), maxUses, t.rarity(), kind, t.price(), rule,
                null, t.requires(), t.reputation());
    }

    @Test
    void keys() {
        UUID here = UUID.randomUUID();
        assertEquals("player:" + alice + ":cave_goblin", StockKey.of(atGoblin, iron, alice).value());
        assertEquals("trader:blacksmith", StockKey.of(atSmith, pickaxe, alice).value());
        assertEquals("trader:blacksmith:" + here,
                StockKey.of(new TraderVisit(smith, here), pickaxe, alice).value());
        StockRule global = new StockRule(StockScope.GLOBAL, null, 0);
        assertEquals("global", StockKey.of(atSmith, with(pickaxe, TradeKind.REPEATABLE, 1, global), alice).value());
        assertEquals("unique:" + alice,
                StockKey.of(atSmith, with(pickaxe, TradeKind.UNIQUE, 0, global), alice).value());
    }

    @Test
    void fiveUsesThenEmpty() {
        stock.load();
        assertEquals(5, stock.remaining(atGoblin, iron, alice));
        for (int i = 0; i < 5; i++) {
            stock.consume(atGoblin, iron, alice, 1);
        }
        assertEquals(0, stock.remaining(atGoblin, iron, alice));
        assertEquals(5, stock.remaining(atGoblin, iron, bob));
    }

    @Test
    void restocksAfter120Minutes() {
        stock.consume(atGoblin, iron, alice, 5);
        assertEquals(clock.now.plus(Duration.ofMinutes(120)), stock.restockAt(atGoblin, iron, alice).orElseThrow());
        clock.advance(Duration.ofMinutes(119));
        assertEquals(0, stock.remaining(atGoblin, iron, alice));
        clock.advance(Duration.ofMinutes(1));
        assertEquals(5, stock.remaining(atGoblin, iron, alice));
        assertTrue(stock.restockAt(atGoblin, iron, alice).isEmpty());
    }

    @Test
    void windowStartsAtFirstUse() {
        stock.consume(atGoblin, iron, alice, 1);
        clock.advance(Duration.ofMinutes(100));
        stock.consume(atGoblin, iron, alice, 1);
        clock.advance(Duration.ofMinutes(20));
        assertEquals(5, stock.remaining(atGoblin, iron, alice));
    }

    @Test
    void restartKeepsUsage() {
        stock.consume(atGoblin, iron, alice, 5);
        StockService again = new StockService(store, clock, Duration.ofSeconds(15), ZoneOffset.UTC);
        again.load();
        assertEquals(0, again.remaining(atGoblin, iron, alice));
    }

    @Test
    void reservationHidesUnitsFromOthersNotFromOwner() {
        assertTrue(stock.reserve(atSmith, pickaxe, alice, 2).isPresent());
        assertEquals(3, stock.remaining(atSmith, pickaxe, alice));
        assertEquals(1, stock.remaining(atSmith, pickaxe, bob));
        assertTrue(stock.reserve(atSmith, pickaxe, bob, 2).isEmpty());
        assertTrue(stock.reserve(atSmith, pickaxe, bob, 1).isPresent());
    }

    @Test
    void reservationExpiresAfter15Seconds() {
        stock.reserve(atSmith, pickaxe, alice, 3);
        clock.advance(Duration.ofSeconds(14));
        assertEquals(0, stock.remaining(atSmith, pickaxe, bob));
        clock.advance(Duration.ofSeconds(1));
        assertEquals(3, stock.remaining(atSmith, pickaxe, bob));
    }

    @Test
    void releaseOnQuit() {
        stock.reserve(atSmith, pickaxe, alice, 3);
        stock.release(alice);
        assertEquals(3, stock.remaining(atSmith, pickaxe, bob));
    }

    @Test
    void traderScopeIsSharedBetweenPlayers() {
        stock.consume(atSmith, pickaxe, alice, 2);
        assertEquals(1, stock.remaining(atSmith, pickaxe, bob));
    }

    @Test
    void restockClearsEveryScopeOfThatTraderOnly() {
        stock.consume(atGoblin, iron, alice, 5);
        stock.consume(atGoblin, iron, bob, 5);
        stock.consume(atSmith, pickaxe, alice, 3);
        stock.restock("cave_goblin", List.of(iron));
        assertEquals(5, stock.remaining(atGoblin, iron, alice));
        assertEquals(5, stock.remaining(atGoblin, iron, bob));
        assertEquals(0, stock.remaining(atSmith, pickaxe, alice));
        StockService again = new StockService(store, clock, Duration.ofSeconds(15), ZoneOffset.UTC);
        again.load();
        assertEquals(5, again.remaining(atGoblin, iron, alice));
    }

    @Test
    void eachPlacedTraderHasItsOwnStock() {
        TraderVisit one = new TraderVisit(smith, UUID.randomUUID());
        TraderVisit two = new TraderVisit(smith, UUID.randomUUID());
        stock.consume(one, pickaxe, alice, 3);
        assertEquals(0, stock.remaining(one, pickaxe, bob));
        assertEquals(3, stock.remaining(two, pickaxe, bob));
        assertEquals(3, stock.remaining(atSmith, pickaxe, bob));
        stock.consume(two, pickaxe, alice, 1);
        stock.forget(one.instance());
        assertEquals(3, stock.remaining(one, pickaxe, bob));
        assertEquals(2, stock.remaining(two, pickaxe, bob));
        stock.keepOnly(Set.of());
        assertEquals(0, store.allUsage().size());
        stock.consume(one, pickaxe, alice, 3);
        stock.restock("blacksmith", List.of(pickaxe));
        assertEquals(3, stock.remaining(one, pickaxe, bob));
    }

    @Test
    void theLastGlobalUnitIsForOnePlayerOnly() {
        TradeDef last = with(pickaxe, TradeKind.REPEATABLE, 1, new StockRule(StockScope.GLOBAL, null, 0));
        assertTrue(stock.reserve(atSmith, last, alice, 1).isPresent());
        assertTrue(stock.reserve(atGoblin, last, bob, 1).isEmpty());
        stock.release(alice);
        assertEquals(1, stock.remaining(atGoblin, last, bob));
        stock.consume(atGoblin, last, bob, 1);
        assertEquals(0, stock.remaining(atSmith, last, alice));
        stock.restock("cave_goblin", List.of(last));
        assertEquals(1, stock.remaining(atSmith, last, alice));
    }

    @Test
    void uniqueIsOncePerPlayerForever() {
        TradeDef once = with(pickaxe, TradeKind.UNIQUE, 0, null);
        assertEquals(1, stock.remaining(atSmith, once, alice));
        stock.consume(atSmith, once, alice, 1);
        stock.restock("blacksmith", List.of(once));
        clock.advance(Duration.ofDays(400));
        assertEquals(0, stock.remaining(atSmith, once, alice));
        assertEquals(0, stock.remaining(atGoblin, once, alice));
        assertTrue(stock.restockAt(atSmith, once, alice).isEmpty());
        assertEquals(1, stock.remaining(atSmith, once, bob));
    }

    @Test
    void dailyLimits() {
        TradeDef two = with(iron, TradeKind.REPEATABLE, 0, new StockRule(StockScope.PLAYER, null, 2));
        stock.consume(atGoblin, two, alice, 2);
        assertEquals(0, stock.remaining(atGoblin, two, alice));
        assertEquals(2, stock.remaining(atGoblin, two, bob));
        assertEquals(Instant.parse("2026-12-14T00:00:00Z"), stock.restockAt(atGoblin, two, alice).orElseThrow());
        // El admin repone el stock, no los límites del día.
        stock.restock("cave_goblin", List.of(two));
        assertEquals(0, stock.remaining(atGoblin, two, alice));
        clock.advance(Duration.ofHours(12));
        assertEquals(2, stock.remaining(atGoblin, two, alice));
        stock.load();
        assertEquals(0, store.allUsage().size());
    }

    @Test
    void dailyLimitOfTheWholeTrader() {
        TraderDef strict = new TraderDef("strict", "x", "oficio", null, 1, new StockRule(StockScope.PLAYER, null, 3),
                List.of(), null, java.util.Map.of(), goblin.body(), goblin.fallbackBody(), null, null);
        TraderVisit visit = new TraderVisit(strict, null);
        stock.consume(visit, iron, alice, 1);
        stock.consume(visit, pickaxe, alice, 1);
        assertEquals(1, stock.remaining(visit, iron, alice));
        assertEquals(3, stock.remaining(visit, iron, bob));
    }

    @Test
    void ratioCountsUsesButNotReservations() {
        stock.consume(atSmith, pickaxe, alice, 1);
        stock.reserve(atSmith, pickaxe, alice, 2);
        assertEquals(2 / 3.0, stock.ratio(atSmith, pickaxe, bob), 1e-9);
        assertEquals(1, stock.ratio(atSmith, with(pickaxe, TradeKind.REPEATABLE, 0, null), bob));
    }

    @Test
    void clockSetBackRestartsTheWindowOnce() {
        stock.consume(atGoblin, iron, alice, 5);
        clock.advance(Duration.ofDays(-300));
        assertEquals(0, stock.remaining(atGoblin, iron, alice));
        clock.advance(Duration.ofMinutes(119));
        assertEquals(0, stock.remaining(atGoblin, iron, alice));
        clock.advance(Duration.ofMinutes(1));
        assertEquals(5, stock.remaining(atGoblin, iron, alice));
    }
}
