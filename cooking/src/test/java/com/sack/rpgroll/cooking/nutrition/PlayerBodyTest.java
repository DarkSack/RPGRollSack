package com.sack.rpgroll.cooking.nutrition;

import org.bukkit.potion.PotionEffect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PlayerBodyTest {

    private static PotionEffect effect(int duration) {
        PotionEffect effect = mock(PotionEffect.class);
        when(effect.isAmbient()).thenReturn(true);
        when(effect.getDuration()).thenReturn(duration);
        when(effect.isInfinite()).thenReturn(duration == PotionEffect.INFINITE_DURATION);
        return effect;
    }

    /** El efecto permanente que da otro plugin dura −1: no es más corto que el nuestro. */
    @Test
    void onlyOursIsRemoved() {
        assertTrue(PlayerBody.ours(effect(400), 1, 400));
        assertFalse(PlayerBody.ours(effect(400), 2, 400));
        assertFalse(PlayerBody.ours(effect(4000), 1, 400));
        assertFalse(PlayerBody.ours(effect(PotionEffect.INFINITE_DURATION), 1, 400));
    }
}
