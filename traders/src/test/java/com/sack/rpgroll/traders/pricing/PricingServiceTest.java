package com.sack.rpgroll.traders.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.model.Requirement;
import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.PriceDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.registry.EconomySettings;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.trade.OfferSchedule;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Random;
import java.util.UUID;
import java.util.logging.Logger;

class PricingServiceTest {

    static final double MAX = Double.MAX_VALUE;

    final StockService stock = mock(StockService.class);
    final OfferSchedule schedule = mock(OfferSchedule.class);
    final List<TradeDef> trades = new ArrayList<>();
    final Map<String, Double> current = new HashMap<>();
    EconomySettings settings = Settings.economy("");
    TraderVisit visit;
    PricingService pricing;

    PricingServiceTest() {
        when(stock.ratio(any(), any(), any())).thenReturn(1.0);
        when(schedule.special(any(), any())).thenReturn(Optional.empty());
    }

    static TradeDef trade(Direction direction, int amount, double base, double min, double max) {
        List<ItemStackDef> item = List.of(new ItemStackDef(ItemRef.parse("bread"), amount));
        boolean buys = direction == Direction.SELL_TO_PLAYER;
        return new TradeDef(buys ? "compra" : "venta", direction, buys ? List.of() : item, buys ? item : List.of(), 0,
                "common", TradeKind.REPEATABLE, new PriceDef(buys ? null : "gold", base, min, max, null, 0), null, null,
                Requirement.NONE, Map.of());
    }

    static TradeDef buy(double base) {
        return trade(Direction.SELL_TO_PLAYER, 1, base, 0, MAX);
    }

    static TradeDef sell(double base) {
        return trade(Direction.BUY_FROM_PLAYER, 1, base, 0, MAX);
    }

    double price(TradeDef trade, double discount) {
        return optional(trade, discount).orElseThrow();
    }

    OptionalDouble optional(TradeDef trade, double discount) {
        List<TradeDef> all = trades.isEmpty() ? List.of(trade) : trades;
        TraderDef t = Fixtures.trader("farmer");
        TraderDef trader = new TraderDef("x", "x", "oficio", null, 1, t.stock(),
                all.stream().map(TradeDef::id).toList(), null, Map.of(), t.body(), t.fallbackBody(), null, null);
        TraderRegistry registry = new TraderRegistry(() -> List.of(trader), () -> all, List::of, Logger.getAnonymousLogger());
        registry.reload();
        visit = new TraderVisit(trader, null);
        pricing = new PricingService(() -> settings, registry, stock, schedule,
                new PricingService.References() {
                    @Override
                    public Reference of(TraderDef who, TradeDef what, Location at) {
                        return new Reference(what.price().base(),
                                current.getOrDefault(what.id(), what.price().base()));
                    }

                    @Override
                    public void record(TraderDef who, TradeDef what, int times) {
                    }
                }, c -> c == null ? "gold" : c);
        return pricing.price(visit, trade, new Customer(UUID.randomUUID(), discount, null));
    }

    @Test
    void theBasePriceWhenNothingHappens() {
        assertEquals(40.0, price(buy(40), 0));
        assertEquals(40.0, price(sell(40), 0));
        assertEquals(0.0, price(buy(0), 0));
        assertTrue(optional(Fixtures.trade("cave_goblin_iron"), 0).isEmpty());
        assertTrue(optional(buy(Double.NaN), 0).isEmpty());
    }

    @Test
    void scarcity() {
        when(stock.ratio(any(), any(), any())).thenReturn(0.5);
        assertEquals(45.0, price(buy(40), 0));
        assertEquals(35.0, price(sell(40), 0));
    }

    @ParameterizedTest
    @CsvSource({"60, 60, 40", "20, 40, 20", "NaN, 40, 40", "Infinity, 40, 40"})
    void demandNeverHelpsThePlayer(double now, double buys, double sells) {
        current.put("compra", now);
        current.put("venta", now);
        assertEquals(buys, price(buy(40), 0));
        assertEquals(sells, price(sell(40), 0));
    }

    @Test
    void discounts() {
        assertEquals(24.0, price(buy(40), 0.9));
        assertEquals(56.0, price(sell(40), 0.9));
        assertEquals(56.0, price(buy(40), -3));
        when(schedule.special(any(), any()))
                .thenReturn(Optional.of(new OfferSchedule.Special(0.2, Instant.EPOCH)));
        assertEquals(28.0, price(buy(40), 0.1));
    }

    @Test
    void multipliersAndLimits() {
        settings = Settings.economy("rarities: {common: 1.5}\nlevels: {1: 2}\nmax-price: 100");
        assertEquals(30.0, price(buy(10), 0));
        assertEquals(100.0, price(buy(1e308), 0));
        assertEquals(80.0, price(trade(Direction.SELL_TO_PLAYER, 1, 500, 20, 80), 0));
        assertEquals(20.0, price(trade(Direction.SELL_TO_PLAYER, 1, 1, 20, 80), 0));
        assertEquals(100.0, price(trade(Direction.SELL_TO_PLAYER, 1, 500, 300, 400), 0));
    }

    @Test
    void roundingIsAgainstThePlayer() {
        assertEquals(10.01, price(buy(10.001), 0));
        assertEquals(10.0, price(sell(10.009), 0));
        assertEquals(0.01, price(buy(0.0001), 0));
        assertEquals(0.3, price(buy(0.1 + 0.2), 0));
    }

    @Test
    void theSameTraderPaysLessThanItCharges() {
        TradeDef buy = buy(10);
        TradeDef sell = trade(Direction.BUY_FROM_PLAYER, 1, 12, 11, MAX);
        trades.addAll(List.of(buy, sell));
        settings = Settings.economy("max-discount: 0");
        assertEquals(9.0, price(sell, 0));
        // Con descuentos posibles, aunque este jugador no tenga: otro pudo comprarlo con el suyo.
        settings = Settings.economy("");
        assertEquals(5.4, price(sell, 0));
        assertEquals(6.0, pricing.lowestBuy(visit.trader(), buy, null).orElseThrow());
        assertEquals(5.4, pricing.highestSell(visit.trader(), sell, null).orElseThrow());
    }

    @Test
    void buyingAndSellingBackNeverLeavesAProfit() {
        Random r = new Random(7);
        for (int i = 0; i < 2000; i++) {
            trades.clear();
            int bought = 1 + r.nextInt(64);
            int sold = 1 + r.nextInt(64);
            double min = r.nextBoolean() ? 0 : r.nextDouble() * 50;
            trades.add(trade(Direction.SELL_TO_PLAYER, bought, r.nextDouble() * 100, min, min + r.nextDouble() * 100));
            trades.add(trade(Direction.BUY_FROM_PLAYER, sold, r.nextDouble() * 300, min, min + r.nextDouble() * 300));
            double pays = someday(trades.get(0), r);
            double gets = someday(trades.get(1), r);
            int laps = bought * sold; // las mismas unidades en las dos direcciones
            assertTrue(gets * (laps / sold) <= pays * (laps / bought) + 1e-9, trades + " " + pays + " " + gets);
        }
    }

    /** El precio en un momento cualquiera: otra demanda, otro stock, otro descuento, con oferta o sin ella. */
    private double someday(TradeDef trade, Random r) {
        current.put(trade.id(), r.nextDouble() * 400);
        when(stock.ratio(any(), any(), any())).thenReturn(r.nextDouble());
        when(schedule.special(any(), any())).thenReturn(r.nextBoolean() ? Optional.empty()
                : Optional.of(new OfferSchedule.Special(r.nextDouble(), Instant.EPOCH)));
        return price(trade, r.nextDouble() * 2 - 1);
    }
}
