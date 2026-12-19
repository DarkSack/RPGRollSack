package com.sack.rpgroll.mobs.integration;

import org.bukkit.entity.Cow;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hoglin;
import org.bukkit.entity.MagmaCube;
import org.bukkit.entity.Piglin;
import org.bukkit.entity.Slime;
import org.bukkit.entity.Zombie;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** El slime se divide en otros más pequeños y su modelo tiene que encoger con él. */
class ModelSizeTest {

    private static double factor(Class<? extends Slime> type, int size) {
        Slime slime = mock(type);
        when(slime.getSize()).thenReturn(size);
        return ModelsIntegration.sizeFactor(slime, 0.5);
    }

    @Test
    void aSlimeModelFollowsTheSlimeSize() {
        assertEquals(1, factor(Slime.class, 2));
        assertEquals(2, factor(Slime.class, 4));
        assertEquals(0.5, factor(MagmaCube.class, 1));
    }

    /** Se mira en cada fotograma: al hacerse adulta, el modelo crece con ella. */
    @Test
    void babiesAreHalfSize() {
        Cow cow = mock(Cow.class);
        assertEquals(0.5, ModelsIntegration.sizeFactor(cow, 0.5));
        when(cow.isAdult()).thenReturn(true);
        assertEquals(1, ModelsIntegration.sizeFactor(cow, 0.5));
    }

    /** También las de un hostil; y cada variante elige cuánto ({@code model.baby-scale}). */
    @Test
    void hostileBabiesShrinkToo() {
        assertEquals(0.5, ModelsIntegration.sizeFactor(mock(Piglin.class), 0.5));
        assertEquals(0.5, ModelsIntegration.sizeFactor(mock(Hoglin.class), 0.5));
        assertEquals(0.7, ModelsIntegration.sizeFactor(mock(Zombie.class), 0.7));
        assertEquals(1, ModelsIntegration.sizeFactor(mock(Zombie.class), 1));
    }

    @Test
    void theRestKeepTheirs() {
        assertEquals(1, ModelsIntegration.sizeFactor(mock(Creeper.class), 0.5));
        assertEquals(1, ModelsIntegration.sizeFactor((Entity) null, 0.5));
    }
}
