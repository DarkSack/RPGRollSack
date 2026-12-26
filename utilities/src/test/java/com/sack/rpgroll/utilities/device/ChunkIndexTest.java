package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.LimitGroup;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ChunkIndexTest {
    static Device dev(UUID owner, int x, int z) {
        return dev(owner, x, z, false);
    }

    static Device dev(UUID owner, int x, int z, boolean cable) {
        com.sack.rpgroll.utilities.api.DeviceType t = org.mockito.Mockito.mock(com.sack.rpgroll.utilities.api.DeviceType.class);
        org.mockito.Mockito.when(t.limitGroup()).thenReturn(cable ? LimitGroup.CABLE : LimitGroup.MACHINE);
        return new Device(UUID.randomUUID(), t, new BlockPos("w", x, 64, z), owner, "PRIVATE",
                DeviceState.OFF, new java.util.HashMap<>(), null);
    }

    @Test void putThenAtAndByIdAndIn() {
        ChunkIndex ix = new ChunkIndex();
        Device d = dev(UUID.randomUUID(), 17, -1);
        ix.put(d);
        assertSame(d, ix.at(new BlockPos("w", 17, 64, -1)).orElseThrow());
        assertSame(d, ix.byId(d.id).orElseThrow());
        assertEquals(new ChunkKey("w", 1, -1), d.pos.chunk());
        assertTrue(ix.in(new ChunkKey("w", 1, -1)).contains(d));
        assertEquals(1, ix.all().size());
    }

    @Test void removeClearsAllThreeViews() {
        ChunkIndex ix = new ChunkIndex();
        Device d = dev(UUID.randomUUID(), 1, 1);
        ix.put(d);
        ix.remove(d.id);
        assertTrue(ix.at(d.pos).isEmpty());
        assertTrue(ix.byId(d.id).isEmpty());
        assertTrue(ix.in(d.pos.chunk()).isEmpty());
    }

    @Test void countsByOwnerAndChunk() {
        ChunkIndex ix = new ChunkIndex();
        UUID a = UUID.randomUUID();
        ix.put(dev(a, 1, 1));
        ix.put(dev(a, 2, 2));
        ix.put(dev(UUID.randomUUID(), 3, 3));
        ix.put(dev(a, 40, 40));
        ix.put(dev(a, 4, 4, true)); // un cable cuenta aparte
        assertEquals(3, ix.countByOwner(a, LimitGroup.MACHINE));
        assertEquals(3, ix.countIn(new ChunkKey("w", 0, 0), LimitGroup.MACHINE));
        assertEquals(1, ix.countByOwner(a, LimitGroup.CABLE));
        assertEquals(1, ix.countIn(new ChunkKey("w", 0, 0), LimitGroup.CABLE));
    }

    @Test void inReturnsACopySafeToIterateWhileRemoving() {
        ChunkIndex ix = new ChunkIndex();
        ix.put(dev(UUID.randomUUID(), 1, 1));
        ix.put(dev(UUID.randomUUID(), 2, 2));
        for (Device d : ix.in(new ChunkKey("w", 0, 0))) {
            ix.remove(d.id);
        }
        assertEquals(0, ix.countIn(new ChunkKey("w", 0, 0), LimitGroup.MACHINE));
    }

    // ---- conjuntos (4E) ----

    private static final java.util.List<java.util.List<BlockPos>> NOWHERE = java.util.Collections.nCopies(6, java.util.List.of());

    private static BlockPos at(int x, int z) {
        return new BlockPos("w", x, 64, z);
    }

    @Test void aClaimedPieceAnswersWithItsController() {
        ChunkIndex ix = new ChunkIndex();
        Device big = dev(UUID.randomUUID(), 0, 0);
        Device piece = dev(UUID.randomUUID(), 1, 0);
        Device loose = dev(UUID.randomUUID(), 5, 0);
        ix.put(big);
        ix.put(piece);
        ix.put(loose);
        assertSame(piece, ix.whole(at(1, 0)).orElseThrow());
        ix.claim(big, java.util.Set.of(at(1, 0)), NOWHERE);
        assertSame(big, ix.whole(at(1, 0)).orElseThrow());
        assertSame(piece, ix.at(at(1, 0)).orElseThrow());
        assertSame(big, ix.whole(at(0, 0)).orElseThrow());
        assertSame(loose, ix.whole(at(5, 0)).orElseThrow());
        assertTrue(ix.whole(at(9, 9)).isEmpty());
        ix.claim(big, java.util.Set.of(at(5, 0)), NOWHERE); // sustituye a la anterior
        assertSame(piece, ix.whole(at(1, 0)).orElseThrow());
        assertSame(big, ix.whole(at(5, 0)).orElseThrow());
        ix.release(big);
        assertSame(loose, ix.whole(at(5, 0)).orElseThrow());
    }

    @Test void removingTheControllerFreesItsPieces() {
        ChunkIndex ix = new ChunkIndex();
        Device big = dev(UUID.randomUUID(), 0, 0);
        Device piece = dev(UUID.randomUUID(), 1, 0);
        ix.put(big);
        ix.put(piece);
        ix.claim(big, java.util.Set.of(at(1, 0)), NOWHERE);
        ix.remove(big.id);
        assertSame(piece, ix.whole(at(1, 0)).orElseThrow());
    }

    @Test void aNeighbourOfSeveralPiecesCountsOnce() {
        ChunkIndex ix = new ChunkIndex();
        Device big = dev(UUID.randomUUID(), 0, 0);
        Device other = dev(UUID.randomUUID(), 0, -1);
        Device small = dev(UUID.randomUUID(), 2, -1);
        ix.put(big);
        ix.put(other);
        ix.put(small);
        java.util.List<java.util.List<BlockPos>> sides = new java.util.ArrayList<>(NOWHERE);
        sides.set(0, java.util.List.of(at(0, -1), at(1, -1), at(2, -1), at(3, -1)));
        ix.claim(big, java.util.Set.of(at(1, 0), at(2, 0), at(3, 0)), sides);
        ix.claim(other, java.util.Set.of(at(1, -1)), NOWHERE);
        assertEquals(java.util.List.of(other, small), ix.around(big, 0));
        assertEquals(java.util.List.of(), ix.around(big, 1));
        assertEquals(java.util.List.of(at(2, -2)), ix.outside(small, 0)); // sin montar, el vecino de siempre
        assertEquals(java.util.List.of(big), ix.around(small, 1));
    }
}
