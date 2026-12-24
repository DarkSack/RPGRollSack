package com.sack.rpgroll.enchantments.effect;

import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LootMathTest {

    @Test
    void theDecimalPartIsAChanceOfOneMore() {
        assertEquals(4, LootEffects.scaled(2, 2, 0.99));
        assertEquals(3, LootEffects.scaled(2, 1.25, 0.4));
        assertEquals(2, LootEffects.scaled(2, 1.25, 0.6));
        assertEquals(0, LootEffects.scaled(5, -1, 0));
    }

    /** Lo que se puede volver a colocar no se duplica: sería una fuente infinita. */
    @Test
    void placeableBlocksAreNeverMultiplied() {
        assertTrue(LootEffects.canMultiply(state(Material.DIAMOND_ORE)));
        assertFalse(LootEffects.canMultiply(state(Material.REDSTONE_WIRE)));
        assertFalse(LootEffects.canMultiply(state(Material.GLOWSTONE)));
        assertFalse(LootEffects.canMultiply(state(Material.CHEST)));
    }

    private static BlockState state(Material type) {
        BlockState state = mock(BlockState.class);
        BlockData data = mock(BlockData.class);
        when(state.getType()).thenReturn(type);
        when(state.getBlockData()).thenReturn(data);
        return state;
    }

}
