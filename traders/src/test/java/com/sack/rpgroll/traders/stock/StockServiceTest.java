package com.sack.rpgroll.traders.stock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

class StockServiceTest {

    final MutableClock clock = new MutableClock();
    final MemoryTradeStore store = new MemoryTradeStore();
    final StockService stock = new StockService(store, clock, Duration.ofSeconds(15));
    final TraderDef goblin = Fixtures.trader("cave_goblin");
    final TradeDef iron = Fixtures.trade("cave_goblin_iron");
    final TraderDef smith = Fixtures.trader("blacksmith");
    final TradeDef pickaxe = Fixtures.trade("blacksmith_pickaxe");
    final UUID alice = UUID.randomUUID();
    final UUID bob = UUID.randomUUID();

    StockKey goblinKey(UUID p) {
        return StockKey.of(goblin.stock().scope(), goblin.id(), p);
    }

    @Test
    void keys() {
        assertEquals("player:" + alice + ":cave_goblin", goblinKey(alice).value());
        assertEquals("trader:blacksmith", StockKey.of(smith.stock().scope(), "blacksmith", alice).value());
    }

    @Test
    void fiveUsesThenEmpty() {
        stock.load();
        assertEquals(5, stock.remaining(goblinKey(alice), goblin, iron, alice));
        for (int i = 0; i < 5; i++) {
            stock.consume(goblinKey(alice), goblin, iron, 1);
        }
        assertEquals(0, stock.remaining(goblinKey(alice), goblin, iron, alice));
        assertEquals(5, stock.remaining(goblinKey(bob), goblin, iron, bob));
    }

    @Test
    void restocksAfter120Minutes() {
        stock.consume(goblinKey(alice), goblin, iron, 5);
        assertEquals(clock.now.plus(Duration.ofMinutes(120)), stock.restockAt(goblinKey(alice), goblin, iron).orElseThrow());
        clock.advance(Duration.ofMinutes(119));
        assertEquals(0, stock.remaining(goblinKey(alice), goblin, iron, alice));
        clock.advance(Duration.ofMinutes(1));
        assertEquals(5, stock.remaining(goblinKey(alice), goblin, iron, alice));
        assertTrue(stock.restockAt(goblinKey(alice), goblin, iron).isEmpty());
    }

    @Test
    void windowStartsAtFirstUse() {
        stock.consume(goblinKey(alice), goblin, iron, 1);
        clock.advance(Duration.ofMinutes(100));
        stock.consume(goblinKey(alice), goblin, iron, 1);
        clock.advance(Duration.ofMinutes(20));
        assertEquals(5, stock.remaining(goblinKey(alice), goblin, iron, alice));
    }

    @Test
    void restartKeepsUsage() {
        stock.consume(goblinKey(alice), goblin, iron, 5);
        StockService again = new StockService(store, clock, Duration.ofSeconds(15));
        again.load();
        assertEquals(0, again.remaining(goblinKey(alice), goblin, iron, alice));
    }

    @Test
    void reservationHidesUnitsFromOthersNotFromOwner() {
        StockKey key = StockKey.of(smith.stock().scope(), smith.id(), alice);
        assertTrue(stock.reserve(key, smith, pickaxe, alice, 2).isPresent());
        assertEquals(3, stock.remaining(key, smith, pickaxe, alice));
        assertEquals(1, stock.remaining(key, smith, pickaxe, bob));
        assertTrue(stock.reserve(key, smith, pickaxe, bob, 2).isEmpty());
        assertTrue(stock.reserve(key, smith, pickaxe, bob, 1).isPresent());
    }

    @Test
    void reservationExpiresAfter15Seconds() {
        StockKey key = StockKey.of(smith.stock().scope(), smith.id(), alice);
        stock.reserve(key, smith, pickaxe, alice, 3);
        clock.advance(Duration.ofSeconds(14));
        assertEquals(0, stock.remaining(key, smith, pickaxe, bob));
        clock.advance(Duration.ofSeconds(1));
        assertEquals(3, stock.remaining(key, smith, pickaxe, bob));
    }

    @Test
    void releaseOnQuit() {
        StockKey key = StockKey.of(smith.stock().scope(), smith.id(), alice);
        stock.reserve(key, smith, pickaxe, alice, 3);
        stock.release(alice);
        assertEquals(3, stock.remaining(key, smith, pickaxe, bob));
    }

    @Test
    void traderScopeIsSharedBetweenPlayers() {
        StockKey a = StockKey.of(smith.stock().scope(), smith.id(), alice);
        StockKey b = StockKey.of(smith.stock().scope(), smith.id(), bob);
        stock.consume(a, smith, pickaxe, 2);
        assertEquals(1, stock.remaining(b, smith, pickaxe, bob));
    }

    @Test
    void restockClearsEveryScopeOfThatTraderOnly() {
        stock.consume(goblinKey(alice), goblin, iron, 5);
        stock.consume(goblinKey(bob), goblin, iron, 5);
        StockKey s = StockKey.of(smith.stock().scope(), smith.id(), alice);
        stock.consume(s, smith, pickaxe, 3);
        stock.restock("cave_goblin");
        assertEquals(5, stock.remaining(goblinKey(alice), goblin, iron, alice));
        assertEquals(5, stock.remaining(goblinKey(bob), goblin, iron, bob));
        assertEquals(0, stock.remaining(s, smith, pickaxe, alice));
        StockService again = new StockService(store, clock, Duration.ofSeconds(15));
        again.load();
        assertEquals(5, again.remaining(goblinKey(alice), goblin, iron, alice));
    }
}
