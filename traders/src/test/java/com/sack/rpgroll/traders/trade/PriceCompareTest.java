package com.sack.rpgroll.traders.trade;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.TradeParser;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

class PriceCompareTest {

    static final ItemRef BREAD = ItemRef.parse("bread");
    final Map<TraderDef, List<OfferView>> offers = new LinkedHashMap<>();

    static TradeDef trade(String yaml) {
        YamlConfiguration c = new YamlConfiguration();
        try {
            c.loadFromString("id: t\n" + yaml);
        } catch (InvalidConfigurationException e) {
            throw new IllegalArgumentException(e);
        }
        return new TradeParser().parse(c);
    }

    static TradeDef sells(String item, int amount, String currency) {
        return trade("direction: SELL_TO_PLAYER\ncosts: []\nresult: [{ item: '" + item + "', amount: " + amount
                + " }]\nprice: { base: 1, min: 1, max: 999" + (currency == null ? "" : ", currency: " + currency) + " }\n");
    }

    static TradeDef buys(int amount) {
        return trade("direction: BUY_FROM_PLAYER\ncosts: [{ item: bread, amount: " + amount
                + " }]\nresult: []\nprice: { base: 1, min: 1, max: 999 }\n");
    }

    void offer(String trader, TradeDef trade, OfferState state, double price) {
        TraderDef t = Fixtures.trader("farmer");
        TraderDef named = new TraderDef(trader, trader, t.category(), null, 1, t.stock(), List.of(), null, Map.of(), t.body(),
                t.fallbackBody(), null, null);
        offers.computeIfAbsent(named, k -> new ArrayList<>()).add(new OfferView(trade, state,
                price > 0 ? OptionalDouble.of(price) : OptionalDouble.empty(), 5, Optional.empty(), Optional.empty(), List.of()));
    }

    String compare(ItemRef product, Direction direction) {
        return String.join(" ", PriceCompare.rows(product, direction, offers.keySet(), offers::get, c -> c == null ? "oro" : c)
                .stream().map(r -> r.trader().id() + "=" + (r.perUnit().isPresent() ? r.perUnit().getAsDouble() : "-")).toList());
    }

    @Test
    void buyingTheCheapestUnitGoesFirst() {
        offer("caro", sells("bread", 8, null), OfferState.AVAILABLE, 24);
        offer("barato", sells("bread", 16, null), OfferState.AVAILABLE, 40);
        assertEquals("barato=2.5 caro=3.0", compare(BREAD, Direction.SELL_TO_PLAYER));
    }

    @Test
    void sellingTheOneWhoPaysMoreGoesFirst() {
        offer("poco", buys(16), OfferState.AVAILABLE, 16);
        offer("mucho", buys(8), OfferState.AVAILABLE, 16);
        offer("vende", sells("bread", 1, null), OfferState.AVAILABLE, 1);
        assertEquals("mucho=2.0 poco=1.0", compare(BREAD, Direction.BUY_FROM_PLAYER));
    }

    /** Con más cosas de por medio, el dinero no es todo el precio: compararlo engañaría. */
    @Test
    void barterGoesLast() {
        offer("trueque", trade("direction: SELL_TO_PLAYER\ncosts: [{ item: wheat, amount: 3 }]\n"
                + "result: [{ item: bread, amount: 1 }]\n"), OfferState.AVAILABLE, 0);
        offer("mixto", trade("direction: SELL_TO_PLAYER\ncosts: [{ item: wheat, amount: 3 }]\n"
                + "result: [{ item: bread, amount: 1 }]\nprice: { base: 1, min: 1, max: 9 }\n"), OfferState.AVAILABLE, 1);
        offer("dinero", sells("bread", 1, null), OfferState.AVAILABLE, 9);
        assertEquals("dinero=9.0 trueque=- mixto=-", compare(BREAD, Direction.SELL_TO_PLAYER));
    }

    @Test
    void currenciesAreNotMixedAndTheDefaultGoesFirst() {
        offer("gemas", sells("bread", 1, "gemas"), OfferState.AVAILABLE, 1);
        offer("oro", sells("bread", 1, "oro"), OfferState.AVAILABLE, 50);
        offer("defecto", sells("bread", 1, null), OfferState.AVAILABLE, 40);
        assertEquals("defecto=40.0 oro=50.0 gemas=1.0", compare(BREAD, Direction.SELL_TO_PLAYER));
    }

    @Test
    void whatCannotBeBoughtNowGoesAfter() {
        offer("agotado", sells("bread", 1, null), OfferState.SOLD_OUT, 1);
        offer("cerrado", sells("bread", 1, null), OfferState.LOCKED, 2);
        offer("roto", sells("bread", 1, null), OfferState.BROKEN, 1);
        offer("abierto", sells("bread", 1, null), OfferState.AVAILABLE, 30);
        assertEquals("abierto=30.0 agotado=1.0 cerrado=2.0", compare(BREAD, Direction.SELL_TO_PLAYER));
    }

    @Test
    void anItemOfAnotherModuleIsAnotherProduct() {
        offer("vanilla", sells("bread", 1, null), OfferState.AVAILABLE, 1);
        offer("propio", sells("item:bread", 1, null), OfferState.AVAILABLE, 1);
        assertEquals("propio=1.0", compare(ItemRef.parse("item:bread"), Direction.SELL_TO_PLAYER));
    }

    @Test
    void theProductIsWhatIsBoughtOrWhatIsSold() {
        assertEquals(Optional.of(BREAD), PriceCompare.product(sells("bread", 2, null)));
        assertEquals(Optional.of(BREAD), PriceCompare.product(buys(2)));
    }
}
