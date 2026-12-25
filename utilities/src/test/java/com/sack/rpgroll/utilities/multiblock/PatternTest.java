package com.sack.rpgroll.utilities.multiblock;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatternTest {
    private static final int NORTH = 0;
    private static final int SOUTH = 1;
    private static final int EAST = 2;
    private static final int WEST = 3;
    private static final int UP = 4;
    private static final int DOWN = 5;
    private static final BlockPos C = new BlockPos("w", 0, 64, 0);
    private static final Map<Character, String> FRAME = Map.of('#', "frame");
    private static final List<String> FULL = List.of("###", "###", "###");
    private static final Pattern CUBE = Pattern.parse(List.of(List.of("#C#", "###", "###"), FULL, FULL), FRAME);

    private static void spans(Set<BlockPos> cells, ToIntFunction<BlockPos> axis, int min, int max) {
        IntSummaryStatistics s = cells.stream().mapToInt(axis).summaryStatistics();
        assertEquals(min, s.getMin());
        assertEquals(max, s.getMax());
    }

    @Test void aCubeHasTwentySixPieces() {
        assertEquals(26, CUBE.pieces().size());
        assertEquals(3, CUBE.width());
        assertEquals(3, CUBE.height());
        assertEquals(3, CUBE.depth());
        assertEquals(Set.of("frame"), new HashSet<>(CUBE.pieces().values()));
    }

    @Test void theBodyGrowsBehindTheFront() {
        int[][] want = {{-1, 1, 0, 2}, {-1, 1, -2, 0}, {-2, 0, -1, 1}, {0, 2, -1, 1}};
        for (int front = NORTH; front <= WEST; front++) {
            Set<BlockPos> cells = CUBE.at(C, front).keySet();
            assertEquals(26, cells.size());
            assertFalse(cells.contains(C));
            spans(cells, BlockPos::x, want[front][0], want[front][1]);
            spans(cells, BlockPos::z, want[front][2], want[front][3]);
            spans(cells, BlockPos::y, 64, 66);
        }
    }

    /** La fila se escribe como la ve quien mira el frente: su derecha es el oeste si la máquina mira al norte. */
    @Test void aTurnIsNotAMirror() {
        Pattern p = Pattern.parse(List.of(List.of("C#a", "##b")), Map.of('#', "frame", 'a', "right", 'b', "far"));
        BlockPos[] right = {new BlockPos("w", -2, 64, 0), new BlockPos("w", 2, 64, 0), new BlockPos("w", 0, 64, -2), new BlockPos("w", 0, 64, 2)};
        BlockPos[] far = {new BlockPos("w", -2, 64, 1), new BlockPos("w", 2, 64, -1), new BlockPos("w", -1, 64, -2), new BlockPos("w", 1, 64, 2)};
        for (int front = NORTH; front <= WEST; front++) {
            assertEquals("right", p.at(C, front).get(right[front]), "frente " + front);
            assertEquals("far", p.at(C, front).get(far[front]), "frente " + front);
        }
    }

    @Test void everySideListsItsNeighboursOnce() {
        for (int front = NORTH; front <= WEST; front++) {
            for (int face = NORTH; face <= DOWN; face++) {
                List<BlockPos> out = CUBE.outside(C, front, face);
                assertEquals(9, out.size());
                assertEquals(9, new HashSet<>(out).size());
                assertTrue(java.util.Collections.disjoint(out, CUBE.at(C, front).keySet()));
            }
        }
        Pattern table = Pattern.parse(List.of(List.of("##C##", "#####", "#####"), List.of("#####", "#####", "#####")), FRAME);
        assertEquals(29, table.pieces().size());
        int[] want = {10, 10, 6, 6, 15, 15};
        for (int face = NORTH; face <= DOWN; face++) assertEquals(want[face], table.outside(C, SOUTH, face).size(), "cara " + face);
        assertEquals(new BlockPos("w", 0, 64, 1), table.outside(C, SOUTH, SOUTH).getFirst()); // primero, el del controlador
    }

    @Test void aSpaceIsAHoleThatNobodyChecks() {
        Pattern p = Pattern.parse(List.of(List.of("#C#", "# #", "###")), FRAME);
        assertEquals(7, p.pieces().size());
        BlockPos hole = new BlockPos("w", 0, 64, 1);
        assertFalse(p.at(C, NORTH).containsKey(hole));
        assertTrue(p.outside(C, NORTH, SOUTH).contains(hole)); // lo que haya dentro toca al controlador por el sur
        assertTrue(p.outside(C, NORTH, EAST).contains(hole));
    }

    @Test void badPatternsAreRejected() {
        assertNotNull(Pattern.parse(List.of(List.of("C#")), FRAME));
        assertNull(Pattern.parse(List.of(), FRAME));
        assertNull(Pattern.parse(List.of(List.of()), FRAME));
        assertNull(Pattern.parse(List.of(List.of("")), FRAME));
        assertNull(Pattern.parse(List.of(List.of("C")), FRAME), "sin piezas");
        assertNull(Pattern.parse(List.of(List.of("C#", "#")), FRAME), "filas desiguales");
        assertNull(Pattern.parse(List.of(List.of("C#", "##"), List.of("##")), FRAME), "capas desiguales");
        assertNull(Pattern.parse(List.of(List.of("C########")), FRAME), "ancho");
        assertNull(Pattern.parse(List.of(List.of("C#", "##", "##", "##", "##", "##", "##", "##")), FRAME), "fondo");
        assertNull(Pattern.parse(List.of(List.of("C"), List.of("#"), List.of("#"), List.of("#"), List.of("#"), List.of("#"),
                List.of("#"), List.of("#")), FRAME), "alto");
        assertNull(Pattern.parse(List.of(List.of("Cx")), FRAME), "letra sin pieza");
        assertNull(Pattern.parse(List.of(List.of("##")), FRAME), "sin controlador");
        assertNull(Pattern.parse(List.of(List.of("CC")), FRAME), "dos controladores");
        assertNull(Pattern.parse(List.of(List.of("##", "C#")), FRAME), "controlador detrás");
        assertNull(Pattern.parse(List.of(List.of("##"), List.of("C#")), FRAME), "controlador arriba");
    }
}
