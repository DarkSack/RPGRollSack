package com.sack.rpgroll.traders.trade;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.currency.NoCurrency;
import com.sack.rpgroll.traders.fakes.FakeCurrency;
import com.sack.rpgroll.traders.fakes.FakeItems;
import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.PriceDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.stock.StockKey;
import com.sack.rpgroll.traders.stock.StockService;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

class TradeEngineTest {

    final MutableClock clock = new MutableClock();
    final StockService stock = new StockService(new MemoryTradeStore(), clock, Duration.ofSeconds(15));
    final UUID player = UUID.randomUUID();
    final TradeDef broken = new TradeDef("broken", Direction.SELL_TO_PLAYER,
            List.of(new ItemStackDef(ItemRef.parse("dirt"), 1)),
            List.of(new ItemStackDef(ItemRef.parse("mueble:no_existe"), 1)), 0, "common", TradeKind.REPEATABLE, null,
            null, null);
    final List<TraderDef> traders = new ArrayList<>(List.of(Fixtures.trader("cave_goblin"), Fixtures.trader("blacksmith")));
    final TraderRegistry registry = new TraderRegistry(() -> traders,
            () -> List.of(Fixtures.trade("cave_goblin_iron"), Fixtures.trade("blacksmith_pickaxe"), broken),
            Logger.getAnonymousLogger());

    TradeEngine engine(CurrencyAdapter currency) {
        registry.reload();
        return new TradeEngine(registry, stock, () -> currency, FakeItems.factory(), Logger.getAnonymousLogger());
    }

    @Test
    void soldOutShowsRestockTime() {
        TraderDef goblin = Fixtures.trader("cave_goblin");
        TradeEngine engine = engine(new FakeCurrency());
        stock.consume(StockKey.of(goblin.stock().scope(), goblin.id(), player), goblin,
                Fixtures.trade("cave_goblin_iron"), 5);
        OfferView offer = engine.offers(player, registry.trader("cave_goblin").orElseThrow()).get(0);
        assertEquals(OfferState.SOLD_OUT, offer.state());
        assertEquals(0, offer.remaining());
        assertEquals(clock.now.plus(Duration.ofMinutes(120)), offer.restockAt().orElseThrow());
    }

    @Test
    void availableOffer() {
        OfferView offer = engine(new FakeCurrency()).offers(player, registry.trader("blacksmith").orElseThrow()).get(0);
        assertEquals(OfferState.AVAILABLE, offer.state());
        assertEquals(120.0, offer.unitPrice().getAsDouble());
        assertEquals(3, offer.remaining());
    }

    @Test
    void priceWithoutCurrencyIsNoCurrency() {
        OfferView offer = engine(new NoCurrency()).offers(player, registry.trader("blacksmith").orElseThrow()).get(0);
        assertEquals(OfferState.NO_CURRENCY, offer.state());
    }

    @Test
    void unknownItemRefIsBroken() {
        traders.add(new TraderDef("x", "x", "oficio", null, 1, Fixtures.trader("farmer").stock(), List.of("broken"), null,
                java.util.Map.of(), com.sack.rpgroll.traders.model.BodyDef.PLAIN,
                com.sack.rpgroll.traders.model.BodyDef.PLAIN, null));
        TradeEngine engine = engine(new FakeCurrency());
        assertEquals(OfferState.BROKEN, engine.offers(player, registry.trader("x").orElseThrow()).get(0).state());
    }

    @Test
    void zeroPriceWithoutCurrencyIsAvailable() {
        TradeDef t = Fixtures.trade("blacksmith_pickaxe");
        TradeDef free = new TradeDef(t.id(), t.direction(), t.costs(), t.result(), t.maxUses(), t.rarity(), t.kind(),
                new PriceDef(null, 0, 0, 10, null, 0), null, null);
        TraderRegistry one = new TraderRegistry(() -> traders, () -> List.of(free), Logger.getAnonymousLogger());
        one.reload();
        TradeEngine engine = new TradeEngine(one, stock, NoCurrency::new, FakeItems.factory(),
                Logger.getAnonymousLogger());
        assertEquals(OfferState.AVAILABLE, engine.offers(player, one.trader("blacksmith").orElseThrow()).get(0).state());
    }
}
