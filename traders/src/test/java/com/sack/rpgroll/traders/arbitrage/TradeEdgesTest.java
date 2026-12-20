package com.sack.rpgroll.traders.arbitrage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.model.Requirement;
import com.sack.rpgroll.traders.currency.NoCurrency;
import com.sack.rpgroll.traders.fakes.FakeCurrency;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.model.BodyDef;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.PriceDef;
import com.sack.rpgroll.traders.model.RotationDef;
import com.sack.rpgroll.traders.model.StockRule;
import com.sack.rpgroll.traders.model.StockScope;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderDef;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

class TradeEdgesTest {

    static TraderDef trader(String id, List<String> trades, List<String> pool) {
        return new TraderDef(id, id, "oficio", null, 1, new StockRule(StockScope.PLAYER, null, 0), trades,
                pool.isEmpty() ? null : new RotationDef(pool, 1, Duration.ofHours(1)), Map.of(), BodyDef.PLAIN,
                BodyDef.PLAIN, null, null);
    }

    static TradeDef money(String id, Direction direction, String item, int amount, double price, TradeKind kind) {
        List<ItemStackDef> items = List.of(new ItemStackDef(ItemRef.parse(item), amount));
        boolean buying = direction == Direction.SELL_TO_PLAYER;
        return new TradeDef(id, direction, buying ? List.of() : items, buying ? items : List.of(), 7, "common", kind,
                new PriceDef(null, price, 0, 1000, null, 1), null, null, Requirement.NONE, Map.of());
    }

    static TradeDef sells(String id, String item, int amount, double price) {
        return money(id, Direction.SELL_TO_PLAYER, item, amount, price, TradeKind.REPEATABLE);
    }

    static TradeDef buys(String id, String item, int amount, double price) {
        return money(id, Direction.BUY_FROM_PLAYER, item, amount, price, TradeKind.REPEATABLE);
    }

    static Edge edge(List<Edge> edges, String key) {
        List<Edge> found = edges.stream().filter(e -> e.tradeKey().equals(key)).toList();
        assertEquals(1, found.size(), key + " " + edges);
        return found.getFirst();
    }

    final Shop shop = new Shop();

    /** Con el mejor precio posible para el jugador: descuento del 40 %. */
    @Test
    void pricesAreTheBestForThePlayer() {
        shop.put(sells("bread", "bread", 16, 10)).put(buys("wheat", "wheat", 8, 10))
                .put(trader("x", List.of("bread"), List.of("wheat")));
        List<Edge> edges = TradeEdges.of(shop.registry, shop.pricing, new FakeCurrency());
        assertEquals(new Edge("x/bread", "x/bread", 7, Map.of("money:", 6.0), "minecraft:bread", 16),
                edge(edges, "x/bread"));
        assertEquals(new Edge("x/wheat", "x/wheat", 7, Map.of("minecraft:wheat", 8.0), "money:", 14),
                edge(edges, "x/wheat")); // solo sale en la rotación
    }

    @Test
    void barterAndRepeatedCosts() {
        ItemStackDef iron = new ItemStackDef(ItemRef.parse("iron_ingot"), 2);
        shop.put(new TradeDef("b", Direction.SELL_TO_PLAYER, List.of(iron, iron),
                List.of(new ItemStackDef(ItemRef.parse("item:gem"), 1), new ItemStackDef(ItemRef.parse("dirt"), 3)), 0,
                "common", TradeKind.REPEATABLE, null, null, null, Requirement.NONE, Map.of())).put(trader("x", List.of("b"), List.of()));
        List<Edge> edges = TradeEdges.of(shop.registry, shop.pricing, new NoCurrency()).stream()
                .filter(e -> e.tradeKey().equals("x/b")).toList();
        assertEquals(List.of(new Edge("x/b", "x/b", 0, Map.of("minecraft:iron_ingot", 4.0), "item:gem", 1),
                new Edge("x/b", "x/b", 0, Map.of("minecraft:iron_ingot", 4.0), "minecraft:dirt", 3)), edges);
    }

    /** Lo que solo se hace una vez no es una ganancia sin fin; lo que no se puede cobrar, tampoco. */
    @Test
    void uniqueAndUnpayableTradesAreLeftOut() {
        shop.put(money("once", Direction.SELL_TO_PLAYER, "bread", 1, 10, TradeKind.UNIQUE))
                .put(sells("bread", "bread", 16, 10)).put(trader("x", List.of("once", "bread"), List.of()));
        assertTrue(TradeEdges.of(shop.registry, shop.pricing, new FakeCurrency()).stream()
                .noneMatch(e -> e.tradeKey().equals("x/once")));
        assertTrue(TradeEdges.of(shop.registry, shop.pricing, new NoCurrency()).stream()
                .noneMatch(e -> e.tradeKey().equals("x/bread")));
    }
}
