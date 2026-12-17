package com.sack.rpgroll.mobs.integration;

import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.MagmaCube;
import org.bukkit.entity.Slime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** El slime se divide en otros más pequeños y su modelo tiene que encoger con él. */
class ModelSizeTest {

    private static double factor(Class<? extends Slime> type, int size) {
        Slime slime = mock(type);
        when(slime.getSize()).thenReturn(size);
        return ModelsIntegration.sizeFactor(slime);
    }

    @Test
    void aSlimeModelFollowsTheSlimeSize() {
        assertEquals(1, factor(Slime.class, 2));
        assertEquals(2, factor(Slime.class, 4));
        assertEquals(0.5, factor(MagmaCube.class, 1));
    }

    @Test
    void theRestKeepTheirs() {
        assertEquals(1, ModelsIntegration.sizeFactor(mock(Creeper.class)));
        assertEquals(1, ModelsIntegration.sizeFactor((Entity) null));
    }
}
