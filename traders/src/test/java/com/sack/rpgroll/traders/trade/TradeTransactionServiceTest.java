package com.sack.rpgroll.traders.trade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.reputation.Target;
import java.util.Map;
import com.sack.rpgroll.traders.model.Requirement;
import com.sack.rpgroll.traders.currency.CurrencyResult;
import com.sack.rpgroll.traders.fakes.FakeCurrency;
import com.sack.rpgroll.traders.fakes.FakeInventory;
import com.sack.rpgroll.traders.fakes.FakeItems;
import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.PriceDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.pricing.Customer;
import com.sack.rpgroll.traders.pricing.MarketAdapter;
import com.sack.rpgroll.traders.pricing.QuoteBook;
import com.sack.rpgroll.traders.pricing.Reference;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.traders.storage.JournalState;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

class TradeTransactionServiceTest {

    final Shop shop = new Shop();
    final MutableClock clock = shop.clock;
    final MemoryTradeStore store = shop.store;
    final StockService stock = shop.stock;
    final QuoteBook quotes = shop.quotes;
    final FakeCurrency money = new FakeCurrency();
    TradeTransactionService service = shop.transactions(money, 0.0);
    final Mailbox mailbox = new Mailbox(store, money, FakeItems.codec(), clock);
    final UUID player = UUID.randomUUID();
    final FakeInventory inv = new FakeInventory();

    final TraderDef goblin = Fixtures.trader("cave_goblin");
    final TradeDef iron = Fixtures.trade("cave_goblin_iron");
    final TraderDef smith = Fixtures.trader("blacksmith");
    final TradeDef pickaxe = Fixtures.trade("blacksmith_pickaxe");
    final TraderDef farmer = Fixtures.trader("farmer");
    final TradeDef wheat = Fixtures.trade("farmer_wheat");

    TradeRequest request(TraderDef trader, TradeDef trade, UUID quote) {
        return new TradeRequest(new TraderVisit(trader, null), trade, new Customer(player, 0, null), quote, inv, null);
    }

    TradeOutcome trade(TraderDef trader, TradeDef trade, int times, double price) {
        UUID q = quotes.issue(player, trader.id(), trade.id(), times, price).id();
        return service.execute(request(trader, trade, q));
    }

    int remaining(TraderDef trader, TradeDef trade) {
        return stock.remaining(new TraderVisit(trader, null), trade, player);
    }

    JournalRow onlyRow() {
        assertEquals(1, store.journal.size(), store.journal.toString());
        return store.journal.values().iterator().next();
    }

    @Test
    void caveGoblinIronSucceeds() {
        inv.with("raw_iron", 8);
        assertEquals(5, remaining(goblin, iron));
        assertEquals(TradeOutcome.SUCCESS, trade(goblin, iron, 1, 0));
        assertEquals(0, inv.get("raw_iron"));
        assertEquals(2, inv.get("emerald"));
        assertEquals(4, remaining(goblin, iron));
        assertEquals(JournalState.COMMITTED, onlyRow().state());
        assertEquals("RAW_IRONx8", FakeItems.describe(FakeItems.codec().decode(onlyRow().taken())));
        assertEquals("EMERALDx2", FakeItems.describe(FakeItems.codec().decode(onlyRow().results())));
    }

    @Test
    void fullInventoryTakesNothing() {
        inv.with("raw_iron", 8).full = true;
        assertEquals(TradeOutcome.NO_SPACE, trade(goblin, iron, 1, 0));
        assertEquals(8, inv.get("raw_iron"));
        assertEquals(5, remaining(goblin, iron));
        assertTrue(store.journal.isEmpty());
    }

    @Test
    void missingItems() {
        inv.with("raw_iron", 7);
        assertEquals(TradeOutcome.MISSING_ITEMS, trade(goblin, iron, 1, 0));
        assertEquals(7, inv.get("raw_iron"));
    }

    @Test
    void economyUnavailableRestoresItems() {
        inv.with("iron_ingot", 3);
        money.balance.put(player, 500.0);
        money.forced = CurrencyResult.UNAVAILABLE;
        assertEquals(TradeOutcome.ECONOMY_UNAVAILABLE, trade(smith, pickaxe, 1, 120));
        assertEquals(3, inv.get("iron_ingot"));
        assertEquals(0, inv.get("iron_pickaxe"));
        assertEquals(JournalState.ROLLED_BACK, onlyRow().state());
        assertEquals(3, remaining(smith, pickaxe));
    }

    @Test
    void insufficientFunds() {
        inv.with("iron_ingot", 3);
        money.balance.put(player, 119.0);
        assertEquals(TradeOutcome.INSUFFICIENT_FUNDS, trade(smith, pickaxe, 1, 120));
        assertEquals(3, inv.get("iron_ingot"));
        assertEquals(119.0, money.of(player));
        assertTrue(store.journal.isEmpty());
    }

    @Test
    void blacksmithChargesMoneyAndItems() {
        inv.with("iron_ingot", 3);
        money.balance.put(player, 200.0);
        assertEquals(TradeOutcome.SUCCESS, trade(smith, pickaxe, 1, 120));
        assertEquals(80.0, money.of(player));
        assertEquals(1, inv.get("iron_pickaxe"));
        JournalRow row = onlyRow();
        assertEquals(List.of("withdraw 120.0 buying=true traders:blacksmith:blacksmith_pickaxe:" + row.tx()),
                money.calls);
        assertEquals(120.0, row.money());
    }

    @Test
    void noStock() {
        inv.with("raw_iron", 64);
        for (int i = 0; i < 5; i++) {
            assertEquals(TradeOutcome.SUCCESS, trade(goblin, iron, 1, 0));
        }
        assertEquals(TradeOutcome.NO_STOCK, trade(goblin, iron, 1, 0));
        assertEquals(64 - 40, inv.get("raw_iron"));
    }

    @Test
    void sameQuoteTwiceTradesOnce() {
        inv.with("raw_iron", 64);
        UUID q = quotes.issue(player, goblin.id(), iron.id(), 1, 0).id();
        assertEquals(TradeOutcome.SUCCESS, service.execute(request(goblin, iron, q)));
        assertEquals(TradeOutcome.QUOTE_INVALID, service.execute(request(goblin, iron, q)));
        assertEquals(2, inv.get("emerald"));
    }

    @Test
    void quoteForAnotherTradeIsInvalid() {
        inv.with("raw_iron", 64);
        UUID q = quotes.issue(player, smith.id(), pickaxe.id(), 1, 120).id();
        assertEquals(TradeOutcome.QUOTE_INVALID, service.execute(request(goblin, iron, q)));
    }

    @Test
    void priceChangedIsRejected() {
        inv.with("iron_ingot", 3);
        money.balance.put(player, 500.0);
        assertEquals(TradeOutcome.PRICE_CHANGED, trade(smith, pickaxe, 1, 100));
        assertEquals(500.0, money.of(player));
        assertEquals(3, inv.get("iron_ingot"));
    }

    @Test
    void failureWhileGivingGoesToMailbox() {
        inv.with("raw_iron", 8).failOnGive = new IllegalStateException("boom");
        assertEquals(TradeOutcome.MAILED, trade(goblin, iron, 1, 0));
        assertEquals(JournalState.MAILED, onlyRow().state());
        assertEquals(1, store.mail(player).join().size());
        assertEquals("EMERALDx2", FakeItems.describe(FakeItems.codec().decode(store.mail(player).join().get(0).items())));
        assertEquals(4, remaining(goblin, iron));
        inv.failOnGive = null;
        assertEquals(new Mailbox.Delivery(1, 0), mailbox.deliver(player, inv, Runnable::run).join());
        assertEquals(2, inv.get("emerald"));
        assertTrue(store.mail(player).join().isEmpty());
    }

    @Test
    void mailboxKeepsTheRowWhenGivingFails() {
        inv.with("raw_iron", 8).failOnGive = new IllegalStateException("boom");
        assertEquals(TradeOutcome.MAILED, trade(goblin, iron, 1, 0));
        assertEquals(new Mailbox.Delivery(0, 1), mailbox.deliver(player, inv, Runnable::run).join());
        assertEquals(1, store.mail(player).join().size());
        assertEquals("EMERALDx2", FakeItems.describe(FakeItems.codec().decode(store.mail(player).join().get(0).items())));
    }

    @Test
    void buyFromPlayerDepositsMoney() {
        inv.with("wheat", 20);
        assertEquals(TradeOutcome.SUCCESS, trade(farmer, wheat, 1, 24));
        assertEquals(24.0, money.of(player));
        assertEquals(4, inv.get("wheat"));
        JournalRow row = onlyRow();
        assertEquals(List.of("deposit 24.0 buying=false traders:farmer:farmer_wheat:" + row.tx()), money.calls);
        assertEquals(-24.0, row.money());
    }

    @Test
    void buyFromPlayerWithEconomyDownKeepsWheat() {
        inv.with("wheat", 16);
        money.forced = CurrencyResult.UNAVAILABLE;
        assertEquals(TradeOutcome.ECONOMY_UNAVAILABLE, trade(farmer, wheat, 1, 24));
        assertEquals(16, inv.get("wheat"));
        assertEquals(JournalState.ROLLED_BACK, onlyRow().state());
    }

    @Test
    void timesStopsAtFirstFailure() {
        inv.with("raw_iron", 64);
        assertEquals(TradeOutcome.NO_STOCK, trade(goblin, iron, 8, 0));
        assertEquals(10, inv.get("emerald"));
        assertEquals(64 - 40, inv.get("raw_iron"));
        assertEquals(0, remaining(goblin, iron));
        assertEquals(5, onlyRow().times());
    }

    /** 64 cobros seguidos paraban el servidor hasta 3 s: Economy guarda la cartera en cada uno. */
    @Test
    void aBigPurchaseIsOneOperation() {
        money.balance.put(player, 200.0);
        assertEquals(TradeOutcome.SUCCESS, trade(smith, pickaxeAt(2.5), 64, 2.5));
        assertEquals(40.0, money.of(player));
        assertEquals(64, inv.get("iron_pickaxe"));
        JournalRow row = onlyRow();
        assertEquals(List.of("withdraw 160.0 buying=true traders:blacksmith:blacksmith_pickaxe:" + row.tx()), money.calls);
        assertEquals(64, row.times());
        assertEquals(160.0, row.money());
    }

    @Test
    void buysAsManyAsFit() {
        money.balance.put(player, 200.0);
        inv.room = 40;
        assertEquals(TradeOutcome.NO_SPACE, trade(smith, pickaxeAt(2.5), 64, 2.5));
        assertEquals(40, inv.get("iron_pickaxe"));
        assertEquals(100.0, money.of(player));
        assertEquals(40, onlyRow().times());
    }

    @Test
    void sellsAsManyAsItHas() {
        inv.with("wheat", 16 * 3 + 5);
        assertEquals(TradeOutcome.MISSING_ITEMS, trade(farmer, wheat, 8, 24));
        assertEquals(5, inv.get("wheat"));
        assertEquals(72.0, money.of(player));
        assertEquals(3, onlyRow().times());
        assertEquals(1, money.calls.size());
    }

    /** 3 veces 0,1 son 0,3 justos: el redondeo no puede pedir un poco más de lo que tiene. */
    @Test
    void theTotalHasNoRoundingNoise() {
        money.balance.put(player, 0.3);
        assertEquals(TradeOutcome.SUCCESS, trade(smith, pickaxeAt(0.1), 3, 0.1));
        assertEquals(0.0, money.of(player));
    }

    @Test
    void aRefusedBigPaymentGivesEverythingBack() {
        inv.with("iron_ingot", 9);
        money.balance.put(player, 500.0);
        money.forced = CurrencyResult.UNAVAILABLE;
        assertEquals(TradeOutcome.ECONOMY_UNAVAILABLE, trade(smith, pickaxe, 3, 120));
        assertEquals(9, inv.get("iron_ingot"));
        assertEquals(0, inv.get("iron_pickaxe"));
        assertEquals(3, remaining(smith, pickaxe));
        assertEquals(1, money.calls.size());
    }

    @Test
    void reentrantCallIsBusy() {
        inv.with("raw_iron", 64);
        UUID second = quotes.issue(player, goblin.id(), iron.id(), 1, 0).id();
        AtomicReference<TradeOutcome> inner = new AtomicReference<>();
        inv.onGive = () -> {
            inv.onGive = null;
            inner.set(service.execute(request(goblin, iron, second)));
        };
        assertEquals(TradeOutcome.SUCCESS, trade(goblin, iron, 1, 0));
        assertEquals(TradeOutcome.BUSY, inner.get());
    }

    @Test
    void ownReservationIsReleasedAfterExecute() {
        stock.reserve(new TraderVisit(smith, null), pickaxe, player, 3);
        inv.with("iron_ingot", 3);
        money.balance.put(player, 200.0);
        assertEquals(TradeOutcome.SUCCESS, trade(smith, pickaxe, 1, 120));
        assertEquals(2, stock.remaining(new TraderVisit(smith, null), pickaxe, UUID.randomUUID()));
    }

    @Test
    void tradeWithoutCurrencyIsDisabled() {
        TradeTransactionService noMoney = shop.transactions(
                new com.sack.rpgroll.traders.currency.NoCurrency(), 0.0);
        inv.with("iron_ingot", 3);
        UUID q = quotes.issue(player, smith.id(), pickaxe.id(), 1, 120).id();
        assertEquals(TradeOutcome.DISABLED, noMoney.execute(request(smith, pickaxe, q)));
        assertEquals(3, inv.get("iron_ingot"));
    }

    TradeDef free(TradeDef t) {
        TradeDef free = new TradeDef(t.id(), t.direction(), t.costs(), t.result(), t.maxUses(), t.rarity(), t.kind(),
                new PriceDef(null, 0, 0, 10, null, 0), null, null, t.requires(), t.reputation());
        shop.put(free);
        return free;
    }

    @Test
    void zeroPriceNeverTouchesTheCurrency() {
        inv.with("iron_ingot", 3).with("wheat", 16);
        assertEquals(TradeOutcome.SUCCESS, trade(smith, free(pickaxe), 1, 0));
        assertEquals(1, inv.get("iron_pickaxe"));
        assertEquals(TradeOutcome.SUCCESS, trade(farmer, free(wheat), 1, 0));
        assertEquals(0, inv.get("wheat"));
        assertEquals(List.of(), money.calls);
        assertEquals(List.of(0.0, 0.0), store.journal.values().stream().map(JournalRow::money).toList());
    }

    @Test
    void zeroPriceWorksWithoutCurrency() {
        service.currency(new com.sack.rpgroll.traders.currency.NoCurrency());
        inv.with("iron_ingot", 3);
        assertEquals(TradeOutcome.SUCCESS, trade(smith, free(pickaxe), 1, 0));
        assertEquals(1, inv.get("iron_pickaxe"));
    }

    @Test
    void noTradingWhileTheDatabaseIsDown() {
        inv.with("raw_iron", 8);
        store.down = true;
        assertEquals(TradeOutcome.STORAGE_UNAVAILABLE, trade(goblin, iron, 1, 0));
        assertEquals(8, inv.get("raw_iron"));
        assertTrue(store.journal.isEmpty());
    }

    /** Apagado desde el editor con su tienda abierta: el menú guarda el comerciante de antes. */
    @Test
    void aTraderTurnedOffStopsSelling() {
        inv.with("iron_ingot", 3);
        money.balance.put(player, 500.0);
        shop.put(new TraderDef(smith.id(), smith.displayName(), smith.category(), smith.faction(), smith.level(), smith.stock(),
                smith.tradeIds(), smith.rotation(), smith.dialogue(), smith.body(), smith.fallbackBody(), smith.spawn(),
                smith.board(), smith.talk(), smith.biomeBodies(), false));
        assertEquals(TradeOutcome.NOT_OFFERED, trade(smith, pickaxe, 1, 120));
        assertEquals(500.0, money.of(player));
    }

    @Test
    void whatRotatedAwayIsNotSold() {
        TraderDef only = new TraderDef("x", "x", "oficio", null, 1, smith.stock(), List.of(),
                new com.sack.rpgroll.traders.model.RotationDef(List.of(pickaxe.id(), wheat.id()), 1,
                        Duration.ofSeconds(10)), java.util.Map.of(), smith.body(), smith.fallbackBody(), null, null);
        shop.put(only);
        inv.with("iron_ingot", 3);
        money.balance.put(player, 500.0);
        while (!shop.schedule.trades(only).contains(pickaxe)) {
            clock.advance(Duration.ofSeconds(10));
        }
        while (shop.schedule.trades(only).contains(pickaxe)) {
            clock.advance(Duration.ofSeconds(10));
        }
        stock.reserve(new TraderVisit(only, null), pickaxe, player, 3);
        assertEquals(TradeOutcome.NOT_OFFERED, trade(only, pickaxe, 1, 120));
        assertEquals(500.0, money.of(player));
        assertEquals(3, inv.get("iron_ingot"));
        assertEquals(3, stock.remaining(new TraderVisit(only, null), pickaxe, UUID.randomUUID()));
    }

    /** El mismo pico, a ese precio y sin límite de usos. */
    TradeDef pickaxeAt(double base) {
        TradeDef t = new TradeDef(pickaxe.id(), pickaxe.direction(), List.of(), pickaxe.result(), 0, pickaxe.rarity(),
                pickaxe.kind(), new PriceDef(null, base, 0, 1000, null, 0), null, null, Requirement.NONE, Map.of());
        shop.put(t);
        return t;
    }

    @Test
    void chargesWhatThePlayerSaw() {
        service = shop.transactions(money, 0.02);
        money.balance.put(player, 100.0);
        assertEquals(TradeOutcome.SUCCESS, trade(smith, pickaxeAt(40.5), 1, 40));
        assertEquals(60.0, money.of(player));
        shop.demand.load();
        shop.store.demand.clear();
        shop.demand.load();
        assertEquals(TradeOutcome.PRICE_CHANGED, trade(smith, pickaxeAt(42), 1, 40));
        assertEquals(60.0, money.of(player));
    }

    @Test
    void fiveTimesCostTheSameAndMoveDemandOnce() {
        money.balance.put(player, 100.0);
        assertEquals(TradeOutcome.INSUFFICIENT_FUNDS, trade(smith, pickaxeAt(30), 5, 30));
        assertEquals(10.0, money.of(player));
        assertEquals(0.03, shop.demand.pressure("blacksmith", pickaxe.id()), 1e-9); // solo las tres que se hicieron
        money.balance.put(player, 1000.0);
        store.demand.clear();
        shop.demand.load();
        assertEquals(TradeOutcome.SUCCESS, trade(smith, pickaxeAt(30), 5, 30));
        assertEquals(850.0, money.of(player));
        assertEquals(0.05, shop.demand.pressure("blacksmith", pickaxe.id()), 1e-9);
        assertEquals(31.5, shop.pricing.price(new TraderVisit(smith, null), pickaxeAt(30),
                new Customer(player, 0, null)).orElseThrow());
    }

    @Test
    void whatWasNotPaidDoesNotMoveDemand() {
        money.balance.put(player, 1000.0);
        money.forced = CurrencyResult.UNAVAILABLE;
        assertEquals(TradeOutcome.ECONOMY_UNAVAILABLE, trade(smith, pickaxeAt(30), 5, 30));
        assertTrue(store.demand.isEmpty());
    }

    @Test
    void failingToRecordDemandDoesNotBreakTheSale() {
        money.balance.put(player, 1000.0);
        MarketAdapter broken = org.mockito.Mockito.mock(MarketAdapter.class);
        org.mockito.Mockito.when(broken.reference(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any())).thenReturn(java.util.Optional.of(new Reference(30, 30)));
        org.mockito.Mockito.doThrow(new IllegalStateException("disco lleno")).when(broken)
                .record(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                        org.mockito.ArgumentMatchers.anyInt());
        shop.prices.market(broken);
        assertEquals(TradeOutcome.SUCCESS, trade(smith, pickaxeAt(30), 2, 30));
        assertEquals(940.0, money.of(player));
        assertEquals(2, inv.get("iron_pickaxe"));
        org.mockito.Mockito.verify(broken).record(pickaxeAt(30).price(), pickaxe.direction(), 2);
    }

    static final ItemRef COUPON = ItemRef.parse("traders:cupon");

    TradeOutcome withCoupon(UUID quote, TradeDef trade) {
        return service.execute(new TradeRequest(new TraderVisit(smith, null), trade, new Customer(player, 0.20, null), quote, inv,
                COUPON));
    }

    UUID quote(TradeDef trade, int times, double price) {
        return quotes.issue(player, smith.id(), trade.id(), times, price).id();
    }

    @Test
    void oneCouponForTheWholePurchase() {
        money.balance.put(player, 1000.0);
        inv.with("traders:cupon", 2);
        TradeDef at100 = pickaxeAt(100);
        assertEquals(TradeOutcome.SUCCESS, withCoupon(quote(at100, 2, 80), at100));
        assertEquals(840.0, money.of(player));
        assertEquals(1, inv.get("traders:cupon"));
        assertEquals("traders:cuponx1", FakeItems.describe(FakeItems.codec().decode(onlyRow().taken())));
    }

    /** Ni el pago que falla, ni el precio que cambia, ni el segundo clic se quedan con el cupón. */
    @Test
    void theCouponIsNotLost() {
        TradeDef at100 = pickaxeAt(100);
        money.balance.put(player, 1000.0);
        inv.with("traders:cupon", 1);
        money.forced = CurrencyResult.UNAVAILABLE;
        assertEquals(TradeOutcome.ECONOMY_UNAVAILABLE, withCoupon(quote(at100, 1, 80), at100));
        assertEquals(1, inv.get("traders:cupon"));
        money.forced = null;
        assertEquals(TradeOutcome.PRICE_CHANGED, withCoupon(quote(at100, 1, 100), at100));
        assertEquals(1, inv.get("traders:cupon"));
        UUID q = quote(at100, 1, 80);
        assertEquals(TradeOutcome.SUCCESS, withCoupon(q, at100));
        assertEquals(TradeOutcome.QUOTE_INVALID, withCoupon(q, at100));
        assertEquals(920.0, money.of(player));
        assertEquals(0, inv.get("traders:cupon"));
        double now = shop.pricing.price(new TraderVisit(smith, null), at100, new Customer(player, 0.20, null)).orElseThrow();
        assertEquals(TradeOutcome.MISSING_ITEMS, withCoupon(quote(at100, 1, now), at100));
        assertEquals(920.0, money.of(player));
    }

    /** El cupón se suma al trato, pero no pasa de max-discount. */
    @Test
    void theCouponDoesNotGoOverTheLimit() {
        assertEquals(60.0, shop.pricing.price(new TraderVisit(smith, null), pickaxeAt(100),
                new Customer(player, 0.30 + 0.20, null)).orElseThrow());
    }

    static final Target GOBLIN = Target.trader("cave_goblin");
    static final Target SMITH = Target.trader("blacksmith");

    /** El menú estaba abierto cuando dejó de cumplirlo: no se cobra nada y la reserva se suelta. */
    @Test
    void losingTheLevelBeforeConfirmingChargesNothing() {
        TradeDef asking = new TradeDef(iron.id(), iron.direction(), iron.costs(), iron.result(), 5, iron.rarity(),
                iron.kind(), null, null, null, new Requirement("neutral", null, null, null), Map.of());
        shop.put(asking);
        inv.with("raw_iron", 8);
        shop.reputation.set(player, GOBLIN, 50);
        stock.reserve(new TraderVisit(goblin, null), asking, player, 1);
        UUID q = quotes.issue(player, goblin.id(), asking.id(), 1, 0).id();
        shop.reputation.set(player, GOBLIN, 49);
        assertEquals(TradeOutcome.LOCKED, service.execute(request(goblin, asking, q)));
        assertEquals(8, inv.get("raw_iron"));
        assertTrue(store.journal.isEmpty());
        shop.reputation.set(player, GOBLIN, 50);
        assertEquals(TradeOutcome.SUCCESS, trade(goblin, asking, 1, 0));
    }

    @Test
    void theHostileDoNotTrade() {
        inv.with("raw_iron", 16);
        shop.reputation.set(player, GOBLIN, -101);
        assertEquals(TradeOutcome.LOCKED, trade(goblin, iron, 1, 0));
        shop.reputation.set(player, GOBLIN, 0);
        shop.reputation.set(player, Target.faction("gremio_subterraneo"), -101);
        assertEquals(TradeOutcome.LOCKED, trade(goblin, iron, 1, 0));
        assertEquals(16, inv.get("raw_iron"));
    }

    @Test
    void whatWasDoneGivesReputation() {
        money.balance.put(player, 100.0);
        assertEquals(TradeOutcome.INSUFFICIENT_FUNDS, trade(smith, pickaxeAt(30), 5, 30));
        assertEquals(3 * 1.6, shop.reputation.points(player, SMITH), 1e-9); // las tres que se hicieron
        assertEquals(1, store.reputation.size());
        store.demand.clear(); // si no, el precio ya sería otro
        shop.demand.load();
        money.balance.put(player, 100.0);
        money.forced = CurrencyResult.UNAVAILABLE;
        assertEquals(TradeOutcome.ECONOMY_UNAVAILABLE, trade(smith, pickaxeAt(30), 1, 30));
        assertEquals(3 * 1.6, shop.reputation.points(player, SMITH), 1e-9);
    }

    @Test
    void failingToRecordReputationDoesNotBreakTheSale() {
        inv.with("raw_iron", 8);
        shop.reputation.set(player, GOBLIN, 49.5);
        shop.levelChanges = List.of(); // avisar del cambio de nivel lanzará una excepción
        assertEquals(TradeOutcome.SUCCESS, trade(goblin, iron, 1, 0));
        assertEquals(JournalState.COMMITTED, onlyRow().state());
        assertEquals(2, inv.get("emerald"));
    }

    @Test
    void tellsHowManyTimesItWasDone() {
        List<String> told = new java.util.ArrayList<>();
        service.onTraded((who, trader, times) -> told.add(trader + " " + times));
        inv.with("raw_iron", 40);
        trade(goblin, iron, 2, 0);
        inv.full = true;
        trade(goblin, iron, 1, 0);
        assertEquals(List.of("cave_goblin 2"), told);
    }
}
