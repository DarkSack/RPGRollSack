package com.sack.rpgroll.traders.trade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.model.Requirement;
import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.currency.NoCurrency;
import com.sack.rpgroll.traders.fakes.FakeCurrency;
import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.model.BodyDef;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.PriceDef;
import com.sack.rpgroll.traders.model.RotationDef;
import com.sack.rpgroll.traders.model.SpecialDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.pricing.Customer;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

class TradeEngineTest {

    final Shop shop = new Shop();
    final UUID player = UUID.randomUUID();
    final Customer customer = new Customer(player, 0, null);

    List<OfferView> offers(CurrencyAdapter currency, String trader) {
        return shop.engine(currency).offers(customer, visit(trader));
    }

    TraderVisit visit(String trader) {
        return new TraderVisit(shop.registry.trader(trader).orElseThrow(), null);
    }

    static TradeDef with(TradeDef t, PriceDef price, SpecialDef special) {
        return new TradeDef(t.id(), t.direction(), t.costs(), t.result(), t.maxUses(), t.rarity(), t.kind(), price,
                null, special, t.requires(), t.reputation());
    }

    static TraderDef rotating(TradeDef... pool) {
        TraderDef t = Fixtures.trader("farmer");
        return new TraderDef("x", "x", "oficio", null, 1, t.stock(), List.of(),
                new RotationDef(java.util.Arrays.stream(pool).map(TradeDef::id).toList(), 1, Duration.ofHours(1)),
                Map.of(), BodyDef.PLAIN, BodyDef.PLAIN, null);
    }

    @Test
    void soldOutShowsRestockTime() {
        shop.stock.consume(visit("cave_goblin"), Fixtures.trade("cave_goblin_iron"), player, 5);
        OfferView offer = offers(new FakeCurrency(), "cave_goblin").get(0);
        assertEquals(OfferState.SOLD_OUT, offer.state());
        assertEquals(0, offer.remaining());
        assertEquals(shop.clock.now.plus(Duration.ofMinutes(120)), offer.restockAt().orElseThrow());
    }

    @Test
    void availableOffer() {
        OfferView offer = offers(new FakeCurrency(), "blacksmith").get(0);
        assertEquals(OfferState.AVAILABLE, offer.state());
        assertEquals(120.0, offer.unitPrice().getAsDouble());
        assertEquals(3, offer.remaining());
        assertTrue(offer.special().isEmpty());
    }

    @Test
    void priceWithoutCurrencyIsNoCurrency() {
        assertEquals(OfferState.NO_CURRENCY, offers(new NoCurrency(), "blacksmith").get(0).state());
    }

    @Test
    void unknownItemRefIsBroken() {
        TradeDef broken = new TradeDef("broken", Direction.SELL_TO_PLAYER,
                List.of(new ItemStackDef(ItemRef.parse("dirt"), 1)),
                List.of(new ItemStackDef(ItemRef.parse("mueble:no_existe"), 1)), 0, "common", TradeKind.REPEATABLE,
                null, null, null, Requirement.NONE, Map.of());
        shop.put(broken).put(rotating(broken));
        assertEquals(OfferState.BROKEN, offers(new FakeCurrency(), "x").get(0).state());
    }

    @Test
    void zeroPriceWithoutCurrencyIsAvailable() {
        shop.put(with(Fixtures.trade("blacksmith_pickaxe"), new PriceDef(null, 0, 0, 10, null, 0), null));
        assertEquals(OfferState.AVAILABLE, offers(new NoCurrency(), "blacksmith").get(0).state());
    }

    @Test
    void theOfferAndItsPriceAreTheOnesOfPricing() {
        TradeDef t = Fixtures.trade("blacksmith_pickaxe");
        shop.put(with(t, new PriceDef(null, 100, 0, 1000, null, 0), new SpecialDef(1, 0.9, Duration.ofHours(6))));
        OfferView offer = offers(new FakeCurrency(), "blacksmith").get(0);
        assertEquals(60.0, offer.unitPrice().getAsDouble());
        assertEquals(0.4, offer.special().orElseThrow().discount()); // se enseña lo que de verdad descuenta
    }

    @Test
    void onlyWhatTheRotationShows() {
        TradeDef wheat = Fixtures.trade("farmer_wheat");
        TradeDef pickaxe = Fixtures.trade("blacksmith_pickaxe");
        shop.put(rotating(wheat, pickaxe));
        TradeEngine engine = shop.engine(new FakeCurrency());
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < 30; i++) {
            List<OfferView> offers = engine.offers(customer, visit("x"));
            assertEquals(1, offers.size());
            seen.add(offers.get(0).trade().id());
            assertEquals(offers.get(0).trade().equals(wheat), engine.offered(visit("x"), wheat));
            shop.clock.advance(Duration.ofHours(1));
        }
        assertEquals(2, seen.size());
    }
}
