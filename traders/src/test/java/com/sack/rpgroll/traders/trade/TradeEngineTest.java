package com.sack.rpgroll.traders.trade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.reputation.Target;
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
                Map.of(), BodyDef.PLAIN, BodyDef.PLAIN, null, null);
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

    static TradeDef asking(Requirement requires, TradeKind kind) {
        TradeDef t = Fixtures.trade("cave_goblin_iron");
        return new TradeDef(t.id(), t.direction(), t.costs(), t.result(), t.maxUses(), t.rarity(), kind, null, null,
                null, requires, Map.of());
    }

    static final Target GOBLIN = Target.trader("cave_goblin");
    static final Target GUILD = Target.faction("gremio_subterraneo");

    static TraderDef icon(TraderDef t, String icon) {
        return new TraderDef(t.id(), t.displayName(), t.category(), t.faction(), t.level(), t.stock(), t.tradeIds(),
                t.rotation(), t.dialogue(), t.body(), t.fallbackBody(), t.spawn(), t.board(), t.talk(), t.biomeBodies(),
                t.enabled(), icon == null ? null : ItemRef.parse(icon));
    }

    @Test
    void anIconThatDoesNotExistIsWarnedOnce() {
        List<String> warnings = new java.util.ArrayList<>();
        shop.log.setUseParentHandlers(false);
        shop.log.setFilter(r -> !warnings.add(r.getMessage()));
        TradeEngine engine = shop.engine(new FakeCurrency());
        assertEquals(org.bukkit.Material.ANVIL, engine.icon(icon(Fixtures.trader("farmer"), "anvil")).orElseThrow().getType());
        assertTrue(engine.icon(icon(Fixtures.trader("farmer"), null)).isEmpty());
        assertEquals(List.of(), warnings);
        TraderDef bad = icon(Fixtures.trader("farmer"), "mueble:no_existe");
        assertTrue(engine.icon(bad).isEmpty());
        assertTrue(engine.icon(bad).isEmpty());
        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.get(0).contains("farmer") && warnings.get(0).contains("mueble:no_existe"), warnings.get(0));
    }

    static Requirement in(String... seasons) {
        return new Requirement(null, null, null, null, java.util.Set.of(seasons));
    }

    @Test
    void aTradeWaitsForItsSeason() {
        shop.put(asking(in("winter", "autumn"), TradeKind.REPEATABLE));
        List<TradeNeed> need = List.of(new TradeNeed(TradeNeed.Kind.SEASON, "autumn,winter"));
        assertEquals(need, offers(new FakeCurrency(), "cave_goblin").get(0).missing()); // sin Seasons
        shop.season = java.util.Optional.of("summer");
        OfferView summer = offers(new FakeCurrency(), "cave_goblin").get(0);
        assertEquals(OfferState.LOCKED, summer.state());
        assertEquals(need, summer.missing());
        shop.season = java.util.Optional.of("winter");
        assertEquals(OfferState.AVAILABLE, offers(new FakeCurrency(), "cave_goblin").get(0).state());
    }

    @Test
    void aHiddenOneIsNotSeenOutOfSeason() {
        shop.put(asking(in("winter"), TradeKind.UNLOCKABLE));
        int summer = offers(new FakeCurrency(), "cave_goblin").size();
        shop.season = java.util.Optional.of("winter");
        assertEquals(summer + 1, offers(new FakeCurrency(), "cave_goblin").size());
    }

    @Test
    void aLevelOpensATrade() {
        shop.put(asking(new Requirement("neutral", null, null, null), TradeKind.REPEATABLE));
        OfferView offer = offers(new FakeCurrency(), "cave_goblin").get(0);
        assertEquals(OfferState.LOCKED, offer.state());
        assertEquals(List.of(new TradeNeed(TradeNeed.Kind.REPUTATION, "neutral")), offer.missing());
        shop.reputation.set(player, GOBLIN, 50);
        offer = offers(new FakeCurrency(), "cave_goblin").get(0);
        assertEquals(OfferState.AVAILABLE, offer.state());
        assertEquals(List.of(), offer.missing());
    }

    @Test
    void theFactionAndThePermissionCountToo() {
        TradeDef t = asking(new Requirement(null, "known", "vip", null), TradeKind.REPEATABLE);
        shop.put(t);
        assertEquals(List.of(new TradeNeed(TradeNeed.Kind.FACTION_REPUTATION, "known"),
                        new TradeNeed(TradeNeed.Kind.PERMISSION, "vip")),
                shop.engine(new FakeCurrency()).missing(visit("cave_goblin"), t, customer));
        shop.permissions.add("vip");
        shop.reputation.set(player, GUILD, 200);
        assertEquals(List.of(), shop.engine(new FakeCurrency()).missing(visit("cave_goblin"), t, customer));
        // La herrera no tiene facción: nadie puede cumplirlo con ella.
        assertEquals(1, shop.engine(new FakeCurrency()).missing(visit("blacksmith"), t, customer).size());
    }

    @Test
    void anItemThatMustBeCarried() {
        ItemRef seal = ItemRef.parse("traders:sello_gremio");
        shop.put(asking(new Requirement(null, null, null, seal), TradeKind.REPEATABLE));
        OfferView offer = offers(new FakeCurrency(), "cave_goblin").get(0);
        assertEquals(OfferState.LOCKED, offer.state());
        assertEquals(List.of(new TradeNeed(TradeNeed.Kind.ITEM, "traders:sello_gremio")), offer.missing());
        shop.carried.add("traders:sello_gremio");
        assertEquals(OfferState.AVAILABLE, offers(new FakeCurrency(), "cave_goblin").get(0).state());
        // Quitado de items.yml: uno que quede por ahí ya no abre nada.
        shop.carried.add("traders:no_existe");
        shop.put(asking(new Requirement(null, null, null, ItemRef.parse("traders:no_existe")), TradeKind.REPEATABLE));
        assertEquals(OfferState.LOCKED, offers(new FakeCurrency(), "cave_goblin").get(0).state());
    }

    /** Borrar un nivel de reputation.yml no abre a todos lo que lo pedía. */
    @Test
    void aLevelThatDoesNotExistLocksForEveryone() {
        shop.put(asking(new Requirement("borrado", null, null, null), TradeKind.REPEATABLE));
        shop.reputation.set(player, GOBLIN, 10_000);
        assertEquals(OfferState.LOCKED, offers(new FakeCurrency(), "cave_goblin").get(0).state());
    }

    boolean offersIron() {
        return offers(new FakeCurrency(), "cave_goblin").stream().anyMatch(o -> o.trade().id().equals("cave_goblin_iron"));
    }

    @Test
    void unlockableIsHiddenUntilItIsMet() {
        shop.put(asking(new Requirement("neutral", null, null, null), TradeKind.UNLOCKABLE));
        assertFalse(offersIron());
        shop.reputation.set(player, GOBLIN, 50);
        assertTrue(offersIron());
        shop.put(asking(Requirement.NONE, TradeKind.UNLOCKABLE));
        shop.reputation.set(player, GOBLIN, 0);
        assertTrue(offersIron());
    }

    @Test
    void lockedBeatsSoldOut() {
        shop.put(asking(new Requirement("neutral", null, null, null), TradeKind.REPEATABLE));
        shop.stock.consume(visit("cave_goblin"), shop.registry.trade("cave_goblin_iron").orElseThrow(), player, 5);
        assertEquals(OfferState.LOCKED, offers(new FakeCurrency(), "cave_goblin").get(0).state());
    }

    @Test
    void brokenBeatsLocked() {
        TradeDef broken = new TradeDef("broken", Direction.SELL_TO_PLAYER,
                List.of(new ItemStackDef(ItemRef.parse("dirt"), 1)),
                List.of(new ItemStackDef(ItemRef.parse("mueble:no_existe"), 1)), 0, "common", TradeKind.REPEATABLE,
                null, null, null, new Requirement("neutral", null, null, null), Map.of());
        shop.put(broken).put(rotating(broken));
        assertEquals(OfferState.BROKEN, offers(new FakeCurrency(), "x").get(0).state());
    }

    @Test
    void hostileLocksEverything() {
        shop.reputation.set(player, GUILD, -200);
        assertEquals(List.of(new TradeNeed(TradeNeed.Kind.CLOSED, "")),
                offers(new FakeCurrency(), "cave_goblin").get(0).missing());
        assertEquals(OfferState.AVAILABLE, offers(new FakeCurrency(), "blacksmith").get(0).state());
    }
}
