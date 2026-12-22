package com.sack.rpgroll.traders.arbitrage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;

class ServerShopEdgesTest {

    @TempDir
    Path folder;

    List<Edge> read(String yaml) throws Exception {
        Files.writeString(folder.resolve("a.yml"), yaml);
        Files.writeString(folder.resolve("_reference.yml"), "id: ref\nitems: [{material: DIRT, buy: 1}]");
        return ServerShopEdges.read(folder, p -> p.equals("WHEAT") ? OptionalDouble.of(4) : OptionalDouble.empty(),
                0.4, 0.25, c -> c == null ? "gold" : c);
    }

    static Edge shop(Map<String, Double> in, String out, double amount) {
        return new Edge("/tienda a", null, 0, in, out, amount);
    }

    @Test
    void bothSidesWithTheBestDeal() throws Exception {
        assertEquals(Set.of(shop(Map.of("money:gold", 36.0), "minecraft:carrot", 32),
                shop(Map.of("minecraft:carrot", 32.0), "money:gold", 15)),
                Set.copyOf(read("id: a\nitems: [{material: CARROT, amount: 32, buy: 48, sell: 12}]")));
    }

    /** Economy nunca paga más de lo que a ese mismo jugador le cuesta. */
    @Test
    void sellIsCappedByTheDiscountedBuy() throws Exception {
        assertEquals(Set.of(shop(Map.of("money:gems", 7.5), "item:gem", 1), shop(Map.of("item:gem", 1.0), "money:gems", 7.5)),
                Set.copyOf(read("id: a\ncurrency: gems\nitems: [{item: gem, buy: 10, sell: 9}]")));
    }

    @Test
    void marketLinesUseTheBasePrice() throws Exception {
        assertEquals(Set.of(shop(Map.of("money:gold", 48.0), "minecraft:wheat", 16),
                shop(Map.of("minecraft:wheat", 16.0), "money:gold", 32)),
                Set.copyOf(read("id: a\nitems: [{material: WHEAT, amount: 16, market: WHEAT}]")));
        // El producto no existe: Economy usa buy y sell de la línea.
        assertEquals(Set.of(shop(Map.of("money:gold", 3.0), "minecraft:dirt", 1)),
                Set.copyOf(read("id: a\nitems: [{material: DIRT, market: NOPE, buy: 4}]")));
    }

    @Test
    void whatCannotBeIdentifiedIsSkipped() throws Exception {
        assertEquals(List.of(), read("id: a\nitems: [{enchant: x, buy: 4}]"));
        assertEquals(List.of(shop(Map.of("money:gold", 3.0), "splash_potion:healing", 1),
                shop(Map.of("money:gold", 6.0), "book:sharpness/3", 1)),
                read("id: a\nitems: [{potion: HEALING, form: SPLASH_POTION, buy: 4}, {book: SHARPNESS, level: 3, buy: 8}]"));
        assertEquals(List.of(shop(Map.of("money:gold", 3.0), "mueble:silla", 1)),
                read("id: a\nitems: [{furniture: silla, buy: 4}]"));
    }

    @Test
    void brokenFileOrNoFolder() throws Exception {
        assertEquals(List.of(), read("items: ["));
        assertEquals(List.of(), read("items: [{material: DIRT, buy: 4}]")); // sin id
        assertEquals(List.of(), ServerShopEdges.read(folder.resolve("nope"), p -> OptionalDouble.empty(), 0.4, 0.25,
                c -> c));
    }
}
