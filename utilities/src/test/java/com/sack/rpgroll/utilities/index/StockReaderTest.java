package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class StockReaderTest {
    private long nanos;
    private final Set<Integer> gone = new HashSet<>();
    private final List<Integer> read = new ArrayList<>();
    private final StockReader reader = new StockReader(IntStream.range(0, 10).mapToObj(StockTest::at).toList(), p -> {
        nanos += 400;
        return gone.contains(p.x()) ? null : List.<ItemStack>of();
    }, (BlockPos p, List<ItemStack> has) -> read.add(p.x()), () -> nanos);

    @Test void itStopsWhenItsTimeIsUpAndGoesOn() {
        assertFalse(reader.step(1_000));
        assertEquals(List.of(0, 1, 2), read);
        assertFalse(reader.step(1_000));
        assertEquals(6, read.size());
        assertFalse(reader.done());
        assertFalse(reader.step(1));                   // siempre uno, aunque no dé tiempo
        assertTrue(reader.step(1_000_000));
        assertEquals(IntStream.range(0, 10).boxed().toList(), read);
        assertTrue(reader.done());
        assertTrue(reader.step(1_000));
        assertEquals(10, read.size());
    }

    @Test void oneThatGoesAwayIsSkipped() {
        reader.step(1);
        gone.add(1);
        gone.add(9);
        assertTrue(reader.step(1_000_000));
        assertEquals(List.of(0, 2, 3, 4, 5, 6, 7, 8), read);
    }
}
