package com.sack.rpgroll.traders.arbitrage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

class ArbitrageDetectorTest {

    static Edge trade(String key, Map<String, Double> inputs, String output, double amount) {
        return new Edge(key, key, 0, inputs, output, amount);
    }

    static Edge recipe(String label, Map<String, Double> inputs, String output, double amount) {
        return new Edge(label, null, 0, inputs, output, amount);
    }

    static List<String> labels(Cycle c) {
        return c.steps().stream().map(s -> s.edge().label()).toList();
    }

    final Edge compress = trade("g/compress", Map.of("iron", 8.0), "block", 1);

    @Test
    void compressingForLessThanTheRecipeGivesBackIsACycle() {
        List<Cycle> found = ArbitrageDetector.find(List.of(compress, recipe("r", Map.of("block", 1.0), "iron", 9)));
        assertEquals(1, found.size(), found.toString()); // visto desde el hierro y desde el bloque es el mismo
        assertEquals(1.125, found.get(0).gain(), 1e-9);
        assertEquals(2, found.get(0).steps().size());
    }

    @Test
    void evenExchangeIsNotACycle() {
        assertEquals(List.of(), ArbitrageDetector.find(List.of(compress,
                recipe("r", Map.of("block", 1.0), "iron", 8))));
    }

    @Test
    void moneyThroughAnItem() {
        Edge buy = trade("a/buy", Map.of("money:gold", 10.0), "bread", 16);
        assertEquals(List.of(), ArbitrageDetector.find(List.of(buy,
                trade("b/sell", Map.of("bread", 16.0), "money:gold", 9))));
        List<Cycle> found = ArbitrageDetector.find(List.of(buy,
                trade("b/sell", Map.of("bread", 16.0), "money:gold", 12)));
        assertEquals(1, found.size());
        assertEquals("money:gold", found.get(0).node());
        assertEquals(1.2, found.get(0).gain(), 1e-9);
        assertEquals(List.of("a/buy", "b/sell"), labels(found.get(0))); // en el orden en que se hacen
    }

    @Test
    void somethingElseThatCannotBeObtainedBreaksTheCycle() {
        assertEquals(List.of(), ArbitrageDetector.find(List.of(
                trade("a/x", Map.of("iron", 1.0, "dragon_egg", 1.0), "sword", 1),
                recipe("r", Map.of("sword", 1.0), "iron", 9))));
    }

    @Test
    void onlyRecipesOrShopsIsNotOurs() {
        assertEquals(List.of(), ArbitrageDetector.find(List.of(
                recipe("r1", Map.of("iron", 8.0), "block", 1), recipe("r2", Map.of("block", 1.0), "iron", 9),
                trade("a/iron", Map.of("iron", 1.0), "stone", 1))));
    }

    /** Una vuelta ajena con el mismo dinero no tapa la nuestra. */
    @Test
    void aForeignCycleDoesNotHideOurs() {
        List<Cycle> found = ArbitrageDetector.find(List.of(
                recipe("shop1", Map.of("money:gold", 1.0), "apple", 1),
                recipe("shop2", Map.of("apple", 1.0), "money:gold", 5),
                trade("a/buy", Map.of("money:gold", 10.0), "bread", 1),
                trade("b/sell", Map.of("bread", 1.0), "money:gold", 12)));
        assertEquals(List.of(List.of("a/buy", "b/sell")), found.stream().map(ArbitrageDetectorTest::labels).toList());
    }

    @Test
    void eachWayOfEarningIsReportedOnce() {
        List<Cycle> found = ArbitrageDetector.find(List.of(
                trade("a/bread", Map.of("money:gold", 10.0), "bread", 1),
                trade("b/bread", Map.of("bread", 1.0), "money:gold", 11),
                trade("a/wheat", Map.of("money:gold", 10.0), "wheat", 1),
                trade("b/wheat", Map.of("wheat", 1.0), "money:gold", 30)));
        assertEquals(List.of(List.of("a/wheat", "b/wheat"), List.of("a/bread", "b/bread")),
                found.stream().map(ArbitrageDetectorTest::labels).toList()); // la de más ganancia, primero
    }

    @Test
    void severalIngredientsAddUp() {
        Edge iron = recipe("shop", Map.of("money:gold", 2.0), "iron", 1);
        Edge stick = recipe("shop", Map.of("money:gold", 1.0), "stick", 1);
        Edge craft = recipe("craft", Map.of("iron", 3.0, "stick", 2.0), "pickaxe", 1); // cuesta 8
        assertEquals(List.of(), ArbitrageDetector.find(List.of(iron, stick, craft,
                trade("a/p", Map.of("pickaxe", 1.0), "money:gold", 8))));
        Cycle c = ArbitrageDetector.find(List.of(iron, stick, craft,
                trade("a/p", Map.of("pickaxe", 1.0), "money:gold", 10))).getFirst();
        assertEquals(1.25, c.gain(), 1e-9);
        assertEquals(4, c.steps().size());
        assertEquals(3.0, c.steps().stream().filter(s -> s.edge().equals(iron)).findFirst().orElseThrow().times());
    }

    /** Un intercambio que da más de lo mismo que pide, y la plantilla de herrería, que se copia con diamantes. */
    @Test
    void theSameItemOnBothSides() {
        assertEquals(2.0, ArbitrageDetector.find(List.of(trade("a/x", Map.of("iron", 1.0), "iron", 2)))
                .getFirst().gain(), 1e-9);
        Edge copy = recipe("copy", Map.of("template", 1.0, "diamond", 7.0), "template", 2);
        Edge diamond = recipe("shop", Map.of("money:gold", 1.0), "diamond", 1);
        assertEquals(List.of(), ArbitrageDetector.find(List.of(copy, diamond,
                trade("a/t", Map.of("template", 1.0), "money:gold", 6))));
        assertEquals(10.0 / 7, ArbitrageDetector.find(List.of(copy, diamond,
                trade("a/t", Map.of("template", 1.0), "money:gold", 10))).getFirst().gain(), 1e-9);
    }

    @Test
    void aGiftIsNotACycle() {
        assertEquals(List.of(), ArbitrageDetector.find(List.of(trade("a/gift", Map.of(), "bread", 1),
                trade("b/sell", Map.of("bread", 1.0), "money:gold", 5))));
    }

    /** Cuántas veces se puede dar la vuelta antes de que se agote el intercambio más corto. */
    @Test
    void lapsAreLimitedByTheScarcestTrade() {
        Edge buy = new Edge("a/buy", "a/buy", 10, Map.of("money:gold", 10.0), "bread", 16);
        Edge sell = new Edge("b/sell", "b/sell", 0, Map.of("bread", 32.0), "money:gold", 30);
        assertEquals(5, ArbitrageDetector.find(List.of(buy, sell)).getFirst().laps().orElseThrow());
        assertTrue(ArbitrageDetector.find(List.of(trade("a/buy", Map.of("money:gold", 10.0), "bread", 16), sell))
                .getFirst().laps().isEmpty());
    }

    @Test
    void aBigRandomGraphEnds() {
        Random r = new Random(7);
        List<Edge> edges = new ArrayList<>();
        for (int i = 0; i < 3000; i++) {
            Map<String, Double> in = new java.util.HashMap<>();
            for (int k = r.nextInt(3); k >= 0; k--) {
                in.put("n" + r.nextInt(800), 1.0 + r.nextInt(9));
            }
            String out = "n" + r.nextInt(800);
            edges.add(new Edge("e" + i, i % 30 == 0 ? "t/" + i : null, 0, in, out, 1 + r.nextInt(4)));
        }
        List<Cycle> found = assertTimeoutPreemptively(Duration.ofSeconds(5), () -> ArbitrageDetector.find(edges));
        for (Cycle c : found) {
            assertTrue(c.gain() > 1, c.toString());
            assertTrue(c.steps().stream().anyMatch(s -> s.edge().tradeKey() != null), c.toString());
        }
    }
}
