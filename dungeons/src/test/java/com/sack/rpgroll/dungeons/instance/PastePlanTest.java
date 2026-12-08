package com.sack.rpgroll.dungeons.instance;

import com.sack.rpgroll.common.structure.BlockSource;
import com.sack.rpgroll.common.structure.SourceBlock;

import org.bukkit.block.data.BlockData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class PastePlanTest {

    private final BlockData stone = mock(BlockData.class);

    private BlockSource source(int w, int h, int l, SourceBlock... blocks) {
        return new BlockSource() {
            public int width() { return w; }
            public int height() { return h; }
            public int length() { return l; }
            public List<SourceBlock> blocks() { return List.of(blocks); }
        };
    }

    private static List<PastePlan.Write> drain(PastePlan plan, int budget) {
        List<PastePlan.Write> all = new ArrayList<>();
        while (!plan.done()) {
            all.addAll(plan.next(budget));
        }
        return all;
    }

    private static Set<String> cells(List<PastePlan.Write> writes) {
        Set<String> out = new HashSet<>();
        writes.forEach(w -> out.add(w.x() + "," + w.y() + "," + w.z()));
        return out;
    }

    @Test
    void coversEveryCellExactlyOnce() {
        PastePlan plan = new PastePlan(source(3, 2, 3, new SourceBlock(0, 0, 0, stone, null),
                new SourceBlock(2, 1, 2, stone, null)), new int[] { 3, 2, 3, 0 });

        List<PastePlan.Write> writes = drain(plan, 4);

        assertEquals(18, writes.size());
        assertEquals(18, cells(writes).size());
        assertEquals(16, writes.stream().filter(w -> w.data() == null).count());
        assertEquals(18, plan.total());
        assertEquals(18, plan.written());
    }

    @Test
    void respectsBudget() {
        PastePlan plan = new PastePlan(source(3, 2, 3), new int[] { 3, 2, 3, 0 });

        assertEquals(5, plan.next(5).size());
        assertEquals(5, plan.written());
        assertFalse(plan.done());
    }

    @Test
    void clearBoxExtendsWithAir() {
        PastePlan plan = new PastePlan(source(2, 2, 2, new SourceBlock(1, 1, 1, stone, null)),
                new int[] { 4, 2, 4, 0 });

        List<PastePlan.Write> writes = drain(plan, 100);

        assertEquals(32, writes.size());
        assertEquals(1, writes.stream().filter(w -> w.data() == stone).count());
        assertTrue(writes.stream().filter(w -> w.x() >= 2 || w.z() >= 2).allMatch(w -> w.data() == null));
    }

    @Test
    void clearBoxBelowTheTemplateIsCleared() {
        PastePlan plan = new PastePlan(source(1, 1, 1, new SourceBlock(0, 0, 0, stone, null)),
                new int[] { 1, 3, 1, -2 });

        assertEquals(Set.of("0,-2,0", "0,-1,0", "0,0,0"), cells(drain(plan, 100)));
    }

    @Test
    void withoutClearBoxOnlyTheSourceIsWritten() {
        BlockData air = mock(BlockData.class);
        PastePlan plan = new PastePlan(source(5, 5, 5, new SourceBlock(1, 0, 0, stone, null),
                new SourceBlock(3, 4, 2, air, null)), null);

        List<PastePlan.Write> writes = drain(plan, 100);

        assertEquals(Set.of("1,0,0", "3,4,2"), cells(writes));
        assertSame(air, writes.stream().filter(w -> w.x() == 3).findFirst().orElseThrow().data());
    }

    @Test
    void bottomLayersGoFirst() {
        PastePlan plan = new PastePlan(source(2, 3, 2), new int[] { 2, 3, 2, 0 });

        List<PastePlan.Write> writes = drain(plan, 3);

        for (int i = 1; i < writes.size(); i++) {
            assertTrue(writes.get(i - 1).y() <= writes.get(i).y());
        }
    }
}
