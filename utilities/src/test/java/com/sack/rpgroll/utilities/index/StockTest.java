package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.index.Stock.Line;
import com.sack.rpgroll.utilities.index.Stock.Order;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StockTest {
    static final FakeStacks STACKS = new FakeStacks();
    static final Map<String, String> NAMES = Map.of("IRON_INGOT", "Lingote de hierro Iron Ingot iron_ingot", "STONE", "Piedra Stone stone",
            "IRON_SWORD#name", "Excálibur Espada de hierro Iron Sword iron_sword", "IRON_SWORD", "Espada de hierro Iron Sword iron_sword");
    final Stock stock = new Stock(STACKS, STACKS::kind, s -> NAMES.getOrDefault(STACKS.kind(s), STACKS.kind(s)));

    static BlockPos at(int x) { return new BlockPos("w", x, 0, 0); }

    static ItemStack of(String kind, int n) { return STACKS.of(kind, n); }

    private void put(int x, boolean far, ItemStack... has) { stock.put(at(x), Arrays.asList(has), far); }

    private List<String> kinds(String query, Order order) { return stock.lines(query, order).stream().map(l -> STACKS.kind(l.item())).toList(); }

    @Test void itAddsUpBetweenChests() {
        put(1, false, of("IRON_INGOT", 64), null, of("IRON_INGOT", 64));
        put(2, false, of("IRON_INGOT", 12), of("STONE", 1));
        put(3, true, of("IRON_INGOT", 1_100));
        Line iron = stock.lines("", Order.AMOUNT).getFirst();
        assertEquals(List.of(1_240L, 3L, 1_100L), List.of(iron.total(), (long) iron.chests(), iron.far()));
        assertEquals(1, iron.item().getAmount());
        put(1, false, of("STONE", 5));                         // se volvió a leer
        assertEquals(List.of(1_112L, 6L), stock.lines("", Order.AMOUNT).stream().map(Line::total).toList());
        stock.forget(at(3));
        assertEquals(List.of(12L, 6L), stock.lines("", Order.AMOUNT).stream().map(Line::total).toList());
        stock.forget(at(1));
        stock.forget(at(2));
        stock.forget(at(2));
        assertEquals(List.of(), stock.lines("", Order.AMOUNT));
    }

    @Test void aDrawerWithAHundredThousand() {
        put(1, false, of("STONE", 100_000));
        put(2, false, of("STONE", Integer.MAX_VALUE));
        assertEquals(100_000L + Integer.MAX_VALUE, stock.lines("", Order.AMOUNT).getFirst().total());
    }

    @Test void whatIsNotTheSameIsAnotherLine() {
        put(1, false, of("IRON_SWORD", 1), of("IRON_SWORD#name", 1), of("IRON_SWORD", 1));
        assertEquals(2, stock.lines("", Order.AMOUNT).size());
    }

    @Test void byAmountOrByName() {
        put(1, false, of("STONE", 3), of("IRON_INGOT", 9), of("IRON_SWORD", 3), of("IRON_SWORD#name", 1));
        assertEquals(List.of("IRON_INGOT", "IRON_SWORD", "STONE", "IRON_SWORD#name"), kinds("", Order.AMOUNT));
        assertEquals(List.of("IRON_SWORD", "IRON_SWORD#name", "IRON_INGOT", "STONE"), kinds("", Order.NAME));
    }

    @Test void searching() {
        put(1, false, of("STONE", 3), of("IRON_INGOT", 9), of("IRON_SWORD#name", 1));
        for (String q : List.of("lingote", "LINGÓTE", "lingote hie", "ingot", "iron_ingot")) assertEquals(List.of("IRON_INGOT"), kinds(q, Order.AMOUNT), q);
        for (String q : List.of("hierro", " HIÉRRO ", "iron")) assertEquals(List.of("IRON_INGOT", "IRON_SWORD#name"), kinds(q, Order.AMOUNT), q);
        assertEquals(List.of("IRON_SWORD#name"), kinds("excalibur", Order.AMOUNT));
        assertEquals(3, kinds("  ", Order.AMOUNT).size());
        assertEquals(List.of(), kinds("oro", Order.AMOUNT));
    }

    /** Primero de los cargados y, entre ellos, del que menos tenga. */
    @Test void whereToTakeItFrom() {
        put(1, false, of("STONE", 64), of("STONE", 64));
        put(2, true, of("STONE", 1));
        put(3, false, of("STONE", 7));
        put(4, false, of("IRON_INGOT", 7));
        assertEquals(List.of(at(3), at(1), at(2)), stock.holding(of("STONE", 5)));
        assertEquals(List.of(), stock.holding(of("DIRT", 1)));
    }

    /** Lo que un pedido puede gastar: solo lo que da clave, junto entre todos. */
    @Test void byKey() {
        put(1, false, of("IRON_INGOT", 64), of("IRON_INGOT#name", 5), of("IRON_SWORD", 1));
        put(2, true, of("IRON_INGOT", 6));
        assertEquals(java.util.Map.of("IRON_INGOT", 70L, "IRON_SWORD", 1L), stock.keys(s -> STACKS.kind(s).contains("#") ? null : STACKS.kind(s)));
    }
}
