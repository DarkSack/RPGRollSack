package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.store.Compacting.Pair;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CompactingTest extends StoreFixture {
    private final List<Pair> pairs = new ArrayList<>(List.of(pair("NUGGET", "INGOT", 9), pair("INGOT", "BLOCK", 9),
            pair("C0", "C1", 9), pair("C1", "C2", 9), pair("C2", "C3", 9), pair("C3", "C4", 9), pair("QUARTZ_SMALL", "QUARTZ_BIG", 4)));
    private final Compacting compacting = new Compacting(() -> pairs, stacks);
    private final DrawerType type = type("{type: drawer, tier: 3, compacting: true, capacity: 1024}", compacting);
    private final Device d = drawer(type);

    private Pair pair(String small, String big, int ratio) { return new Pair(of(small, 1), of(big, 1), ratio); }

    private List<String> forms(String s) {
        return compacting.of(of(s, 5)).stream().map(f -> stacks.kind(f.item()) + " " + f.units()).toList();
    }

    private int put(String kind, int n) { return type.insert(d, of(kind, n), 0, false); }

    /** De la mayor a la menor, como en su frente. */
    private List<String> has() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < 3; i++) out.add(type.amount(d, i) + " " + stacks.kind(type.item(d, i)));
        return out;
    }

    @Test void nuggetIngotAndBlock() {
        for (String s : List.of("NUGGET", "INGOT", "BLOCK")) assertEquals(List.of("NUGGET 1", "INGOT 9", "BLOCK 81"), forms(s));
        assertEquals(List.of("QUARTZ_SMALL 1", "QUARTZ_BIG 4"), forms("QUARTZ_BIG"));
        assertEquals(List.of(), forms("INGOT#name"));
        assertEquals(List.of(), forms("STONE"));
    }

    @Test void aLongChainKeepsTheThreeAroundWhatWasPut() {
        assertEquals(List.of("C0 1", "C1 9", "C2 81"), forms("C0"));
        assertEquals(List.of("C1 1", "C2 9", "C3 81"), forms("C2"));
        assertEquals(List.of("C2 1", "C3 9", "C4 81"), forms("C4"));
        assertEquals(1, put("C4", 1));
        assertEquals(List.of("1 C4", "9 C3", "81 C2"), has());
        assertEquals(0, put("C1", 5), "esa ya queda fuera");
    }

    @Test void aLoopInTheRecipesEnds() {
        pairs.add(pair("BLOCK", "NUGGET", 2));
        compacting.reload();
        assertTrue(forms("INGOT").size() <= 3);
    }

    @Test void whatGoesInComesOutInAnyForm() {
        assertEquals(10, put("NUGGET", 10));
        assertEquals(List.of("0 BLOCK", "1 INGOT", "10 NUGGET"), has());
        assertEquals(1, type.take(d, 1, 5));
        assertEquals(List.of("0 BLOCK", "0 INGOT", "1 NUGGET"), has());
        for (int i = 0; i < 9; i++) put("INGOT", 1);
        put("NUGGET", 18);
        assertEquals(100, type.amount(d, 2));
        assertEquals(1, type.take(d, 0, 2));
        assertEquals(19, type.amount(d, 2));
        assertEquals(19, type.count(d, of("NUGGET", 1)));
    }

    @Test void itsRoomIsInTheBiggestForm() {
        for (int i = 0; i < 16; i++) assertEquals(64, put("BLOCK", 64));
        assertEquals(1024, type.amount(d, 0));
        assertEquals(1024, type.capacity(d, 0));
        assertEquals(1024 * 81, type.capacity(d, 2));
        assertEquals(0, put("NUGGET", 1));
        type.take(d, 2, 5);
        assertEquals(0, put("INGOT", 1), "solo caben cinco pepitas");
        assertEquals(5, put("NUGGET", 64));
    }

    @Test void whatHasNoOtherFormDoesNotGoIn() {
        assertEquals(0, put("STONE", 5));
        assertFalse(type.suits(of("STONE", 1)));
        assertTrue(d.bins.free(0));
        assertEquals(0, type.insert(d, of("INGOT", 5), false), "por tubería no se estrena");
    }

    @Test void withoutItsRecipeWhatItHoldsComesOutInItsSmallestForm() {
        put("BLOCK", 1);
        pairs.clear();
        compacting.reload();
        assertEquals(81, type.amount(d, 0));
        assertEquals("NUGGET", stacks.kind(type.item(d, 0)));
        assertEquals(0, type.amount(d, 1));
        assertEquals(64, type.take(d, 0, 64));
        assertEquals(17, type.amount(d, 0));
    }

    /** Recetas nuevas por debajo de lo que guarda: su cuenta no cambia. */
    @Test void aNewSmallerFormDoesNotChangeWhatItHolds() {
        pairs.removeFirst();
        compacting.reload();
        put("INGOT", 20);
        pairs.addFirst(pair("NUGGET", "INGOT", 9));
        compacting.reload();
        assertEquals(List.of("2 BLOCK", "20 INGOT"), has().subList(0, 2));
        assertEquals(0, type.amount(d, 2));
    }

    @Test void aLockedOneAtZeroIsStillOfThat() {
        DrawerType.toggleLocked(d);
        put("INGOT", 1);
        type.take(d, 1, 1);
        assertEquals("INGOT", stacks.kind(type.item(d, 1)));
        assertEquals(4, type.insert(d, of("NUGGET", 4), false));
    }
}
