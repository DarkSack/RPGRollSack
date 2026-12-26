package com.sack.rpgroll.utilities.device;

import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class BlockPosTest {
    @Test void oneNeighbourIsTheSameAsTheListSays() {
        BlockPos p = new BlockPos("w", 3, -7, 11);
        assertEquals(p.neighbours(), IntStream.range(0, 6).mapToObj(p::neighbour).toList());
        assertThrows(IndexOutOfBoundsException.class, () -> p.neighbour(6));
    }
}
