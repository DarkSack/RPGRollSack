package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.model.RestockRule;
import com.sack.rpgroll.traders.model.RotationDef;
import com.sack.rpgroll.traders.model.SpecialDef;
import com.sack.rpgroll.traders.model.StockRule;
import com.sack.rpgroll.traders.model.StockScope;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.LocalTime;
import java.util.List;

class StockParserTest {

    static TraderDef trader(String extra) throws Exception {
        return new TraderParser().parse(TraderParserTest.yaml("id: x\ntrades: []\n" + extra + "\n"));
    }

    static TradeDef trade(String extra) throws Exception {
        return new TradeParser().parse(TraderParserTest.yaml(
                "id: x\nresult: [{item: bread, amount: 4}]\n" + extra + "\n"));
    }

    static RestockRule every(Duration d) {
        return new RestockRule(d, null, null, null, 0);
    }

    @Test
    void contentFromTheOldVersionReadsTheSame() {
        assertEquals(new StockRule(StockScope.PLAYER, every(Duration.ofMinutes(120)), 0),
                Fixtures.trader("cave_goblin").stock());
        assertEquals(new StockRule(StockScope.TRADER, every(Duration.ofMinutes(60)), 0),
                Fixtures.trader("blacksmith").stock());
        assertNull(Fixtures.trader("cave_goblin").rotation());
        assertNull(Fixtures.trade("cave_goblin_iron").stock());
        assertNull(Fixtures.trade("cave_goblin_iron").special());
    }

    @Test
    void withoutStockItIsPerPlayerAndNeverRestocks() throws Exception {
        assertEquals(new StockRule(StockScope.PLAYER, null, 0), trader("").stock());
    }

    @Test
    void everyWayOfRestocking() throws Exception {
        assertEquals(new StockRule(StockScope.GLOBAL, new RestockRule(null, LocalTime.of(6, 0), null, null, 0), 3),
                trader("stock: {scope: GLOBAL, restock: {at: '06:00'}, per-day: 3}").stock());
        // Sin comillas, YAML lee 12:30 como un número en base 60.
        assertEquals(LocalTime.of(12, 30), trader("stock: {restock: {at: 12:30}}").stock().restock().at());
        assertEquals(new RestockRule(null, null, Duration.ofHours(2), Duration.ofHours(4), 5),
                trader("stock: {restock: {min: 2h, max: 4h, amount: 5}}").stock().restock());
    }

    @Test
    void rotationAndSpecial() throws Exception {
        assertEquals(new RotationDef(List.of("a", "b"), 1, Duration.ofDays(1)),
                trader("rotation: {pool: [A, b], show: 1, every: 1d}").rotation());
        TradeDef t = trade("""
                price: {base: 10, market: WHEAT}
                special: {chance: 0.15, discount: 0.2, duration: 6h}
                stock: {scope: GLOBAL, restock: {every: 1d}}""");
        assertEquals(new SpecialDef(0.15, 0.2, Duration.ofHours(6)), t.special());
        assertEquals(new StockRule(StockScope.GLOBAL, every(Duration.ofDays(1)), 0), t.stock());
        assertEquals("WHEAT", t.price().market());
        assertEquals(4, t.price().marketUnits());
        assertNull(trade("price: {base: 10}").price().market());
        assertEquals(9, trade("price: {base: 1, market: A, market-units: 9}").price().marketUnits());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "stock: {restock: {every: 1h, at: '06:00'}}        | stock.restock",
            "stock: {restock: {min: 1h}}                       | stock.restock",
            "stock: {restock: {amount: 2}}                     | stock.restock",
            "stock: {restock: {min: 4h, max: 2h}}              | stock.restock.min",
            "stock: {restock: {every: 1h, amount: -1}}         | stock.restock.amount",
            "stock: {restock: {at: '25:00'}}                   | stock.restock.at",
            "stock: {restock: {at: 25:00}}                     | stock.restock.at",
            "stock: {restock: {every: nunca}}                  | stock.restock.every",
            "stock: {per-day: -1}                              | stock.per-day",
            "stock: {scope: NAVE}                              | stock.scope",
            "rotation: {pool: [a], show: 0, every: 1d}         | rotation.show",
            "rotation: {pool: [], show: 1, every: 1d}          | rotation.pool",
            "rotation: {pool: [a], show: 1}                    | rotation.every"})
    void rejectsInTraders(String yaml, String field) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> trader(yaml));
        assertTrue(e.getMessage().startsWith("x: " + field), e.getMessage());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "special: {chance: 0.1, discount: 1, duration: 1h}                         | special.discount",
            "special: {chance: 0.1, discount: 0, duration: 1h}                         | special.discount",
            "special: {chance: 1.1, discount: 0.1, duration: 1h}                       | special.chance",
            "special: {chance: .nan, discount: 0.1, duration: 1h}                      | special.chance",
            "special: {chance: 1, discount: 0.1}                                       | special.duration",
            "stock: {per-day: 2}                                                       | stock.scope",
            "result: [{item: bread}, {item: cake}]\\nprice: {base: 1, market: A}       | price.market-units",
            "price: {base: 1, market: A, market-units: 0}                              | price.market-units"})
    void rejectsInTrades(String yaml, String field) {
        String text = yaml.replace("\\n", "\n");
        String body = text.startsWith("result") ? "id: x\n" + text
                : "id: x\nresult: [{item: bread, amount: 4}]\n" + (text.contains("price") ? "" : "price: {base: 1}\n")
                        + text;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new TradeParser().parse(TraderParserTest.yaml(body + "\n")));
        assertTrue(e.getMessage().startsWith("x: " + field), e.getMessage());
    }
}
