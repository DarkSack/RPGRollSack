package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.device.DeviceRow.BinAmount;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BinsTest {
    private final FakeStacks stacks = new FakeStacks();
    private final ItemStack iron = stacks.of("IRON_INGOT", 1);

    private Bins bins(long... capacities) {
        return new Bins(java.util.Arrays.stream(capacities).boxed().toList(), stacks);
    }

    @Test void fillsUpToItsCapacityAndNoMore() {
        Bins b = bins(2048);
        assertEquals(2000, b.add(0, iron, 2000, false));
        assertEquals(48, b.add(0, iron, 64, true));
        assertEquals(2000, b.amount(0), "simular no mueve nada");
        assertEquals(48, b.add(0, iron, 64, false));
        assertEquals(0, b.add(0, iron, 1, false));
        assertEquals(2048, b.amount(0));
        assertEquals(1, b.item(0).getAmount());
    }

    @Test void simulatingOnAnEmptyBinDoesNotClaimIt() {
        Bins b = bins(10);
        assertEquals(10, b.add(0, iron, 64, true));
        assertTrue(stacks.empty(b.item(0)));
        assertFalse(b.changed());
    }

    @Test void onlyTheVerySameItemEnters() {
        Bins b = bins(2048);
        b.add(0, iron, 5, false);
        assertEquals(0, b.add(0, stacks.of("IRON_INGOT#name", 1), 5, false));
        assertEquals(0, b.add(0, stacks.of("GOLD_INGOT", 1), 5, false));
        assertEquals(5, b.amount(0));
    }

    @Test void givesWhatItHasAndFreesTheBinUnlessKept() {
        Bins b = bins(2048);
        b.add(0, iron, 5, false);
        assertEquals(5, b.remove(0, 64, true));
        assertEquals(0, b.amount(0));
        assertEquals(0, b.add(0, stacks.of("GOLD_INGOT", 1), 1, false), "sigue siendo de hierro");
        b.release(0);
        assertEquals(1, b.add(0, stacks.of("GOLD_INGOT", 1), 1, false));
        b.release(0);
        assertEquals(1, b.amount(0), "con algo dentro no se suelta");
        b.remove(0, 1, false);
        assertTrue(stacks.empty(b.item(0)));
        assertEquals(0, b.remove(0, 1, false));
    }

    @Test void hugeAmountsDoNotOverflow() {
        Bins b = bins(Long.MAX_VALUE);
        assertEquals(Long.MAX_VALUE - 1, b.add(0, iron, Long.MAX_VALUE - 1, false));
        assertEquals(1, b.add(0, iron, Long.MAX_VALUE, false));
        assertEquals(Long.MAX_VALUE, b.remove(0, Long.MAX_VALUE, false));
    }

    @Test void nonPositiveAmountsMoveNothing() {
        Bins b = bins(10);
        b.add(0, iron, 5, false);
        assertEquals(0, b.add(0, iron, -3, false));
        assertEquals(0, b.remove(0, -3, false));
        assertEquals(5, b.amount(0));
    }

    @Test void aLoweredCapacityOnlyEmpties() {
        Bins big = bins(2048);
        big.add(0, iron, 2048, false);
        Bins small = bins(1000);
        small.load(big.snapshot());
        assertEquals(0, small.add(0, iron, 1, false));
        assertEquals(2048, small.snapshot().get(0).amount());
        assertEquals(2048, small.remove(0, 5000, false));
    }

    @Test void aBinTheTypeNoLongerHasIsKept() {
        Bins four = bins(10, 10, 10, 10);
        four.add(3, iron, 7, false);
        Bins one = bins(10);
        one.load(four.snapshot());
        assertEquals(1, one.size());
        assertEquals(0, one.remove(3, 7, false), "escondido: ni entra ni sale");
        one.add(0, iron, 1, false);
        Bins again = bins(10, 10, 10, 10);
        again.load(one.snapshot());
        assertEquals(7, again.amount(3));
        assertEquals(1, again.amount(0));
    }

    @Test void theSnapshotKeepsALockedEmptyBin() {
        Bins b = bins(10);
        b.add(0, iron, 1, false);
        b.remove(0, 1, true);
        Map<Integer, BinAmount> saved = b.snapshot();
        assertEquals(0, saved.get(0).amount());
        Bins back = bins(10);
        back.load(saved);
        assertFalse(back.changed());
        assertTrue(stacks.similar(iron, back.item(0)));
    }

    @Test void changedFollowsRealChanges() {
        Bins b = bins(10);
        assertFalse(b.changed());
        b.remove(0, 1, false);
        assertFalse(b.changed());
        b.add(0, iron, 1, false);
        assertTrue(b.changed());
        b.setChanged(false);
        b.add(0, stacks.of("GOLD_INGOT", 1), 1, false);
        assertFalse(b.changed());
    }

    @Test void anUnreadableItemHidesItsBinWithoutLosingIt() {
        Bins b = new Bins(List.of(10L), stacks);
        Map<Integer, BinAmount> saved = Map.of(0, new BinAmount("roto".getBytes(), 9));
        b.load(saved);
        assertTrue(stacks.empty(b.item(0)));
        assertEquals(0, b.add(0, iron, 1, false), "no se pisa lo que no se pudo leer");
        assertArrayEquals("roto".getBytes(), b.snapshot().get(0).item());
        assertEquals(9, b.snapshot().get(0).amount());
    }
}
