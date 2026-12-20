package com.sack.rpgroll.mobs.integration;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Zombie;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * La invisibilidad infinita que esconde al mob bajo su modelo se quita cuando ya no hay modelo.
 * Aquí se mira la marca: los tipos de poción necesitan un servidor vivo (se ve en el banco).
 */
class ModelInvisibilityTest {

    private final Zombie mob = mock(Zombie.class);
    private final PersistentDataContainer data = mock(PersistentDataContainer.class);

    @BeforeEach
    void setUp() {
        when(mob.getPersistentDataContainer()).thenReturn(data);
    }

    private void marked(boolean marked) {
        when(mob.getActivePotionEffects()).thenReturn(List.of());
        when(data.has(any(NamespacedKey.class))).thenReturn(marked);
    }

    private boolean ensureWithoutFmm() {
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
            return ModelsIntegration.ensureAttached(mob, "mi_zombi", null);
        }
    }

    @Test
    void comesBackWhenFmmIsGone() {
        marked(true);
        assertFalse(ensureWithoutFmm());
        verify(mob).getActivePotionEffects();
        verify(data).remove(any(NamespacedKey.class));
    }

    /** Un mob invisible por otra causa (poción, su propia definición) sigue invisible. */
    @Test
    void otherInvisibilityIsNotOurs() {
        marked(false);
        assertFalse(ensureWithoutFmm());
        verify(mob, never()).getActivePotionEffects();
    }

    /** Minecraft copia los efectos al convertir, pero no la marca: la vaca de una champivaca esquilada no se veía. */
    @Test
    void whatItTurnsIntoIsVisible() {
        marked(true);
        Zombie result = mock(Zombie.class);
        when(result.getActivePotionEffects()).thenReturn(List.of());
        ModelsIntegration.revealConverted(mob, List.of(result, mob));
        verify(result).getActivePotionEffects();
        verify(mob, never()).getActivePotionEffects();
    }

    @Test
    void whatWasAlreadyInvisibleStaysSo() {
        marked(false);
        Zombie result = mock(Zombie.class);
        ModelsIntegration.revealConverted(mob, List.of(result));
        verify(result, never()).getActivePotionEffects();
    }
}
