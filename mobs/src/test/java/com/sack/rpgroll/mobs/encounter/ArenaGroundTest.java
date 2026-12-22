package com.sack.rpgroll.mobs.encounter;

import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ArenaGroundTest {

    /** Un mundo igual en todas las columnas; el altar está en y = 0, que ahí cuenta como sólido. */
    private static Block at(int y, IntPredicate solid) {
        Block block = mock(Block.class);
        when(block.isSolid()).thenAnswer(call -> solid.test(y));
        when(block.isPassable()).thenAnswer(call -> !solid.test(y));
        when(block.getRelative(anyInt(), anyInt(), anyInt())).thenAnswer(call -> at(y + call.<Integer>getArgument(1),
                solid));
        return block;
    }

    private static double share(IntPredicate solid) {
        return new ArenaGround(null, null).openShare(at(0, solid), 20, 5);
    }

    @Test
    void openSkyIsRoom() {
        assertEquals(1, share(y -> y <= 0));
    }

    /** Bajo un techo bajo no hay sitio, aunque encima del techo sí. */
    @Test
    void theTopOfALowRoofIsNotRoom() {
        assertEquals(0, share(y -> y <= 0 || y == 3));
    }

}
