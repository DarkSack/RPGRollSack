package com.sack.rpgroll.items.core;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ItemSkullTextureTest {

    private final ItemFactory factory = new ItemFactory(null, null, null, null);
    private final ItemStack item = mock(ItemStack.class);
    private final ItemDefinition definition = mock(ItemDefinition.class);

    @Test
    void updatesOnlyTheProfileOnTheExistingMetadata() {
        SkullMeta meta = mock(SkullMeta.class);
        PlayerProfile oldProfile = mock(PlayerProfile.class);
        PlayerProfile replacement = mock(PlayerProfile.class);
        when(item.getItemMeta()).thenReturn(meta);
        when(definition.skullTexture()).thenReturn("new-texture");
        when(meta.getPlayerProfile()).thenReturn(oldProfile);
        when(oldProfile.getProperties()).thenReturn(Set.of(new ProfileProperty("textures", "old-texture")));

        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.createProfile(any(UUID.class))).thenReturn(replacement);
            assertTrue(factory.refreshSkullTexture(item, definition));
        }

        verify(replacement).setProperty(new ProfileProperty("textures", "new-texture"));
        verify(meta).setPlayerProfile(replacement);
        verify(item).setItemMeta(meta);
        verify(meta).getPlayerProfile();
        verify(item).getItemMeta();
        // No se reconstruye el ítem ni se escriben sus mejoras, nombre, encantamientos o PDC.
        verifyNoMoreInteractions(meta, item);
    }

    @Test
    void keepsTheProfileWhenTheTextureAlreadyMatches() {
        SkullMeta meta = mock(SkullMeta.class);
        PlayerProfile profile = mock(PlayerProfile.class);
        when(item.getItemMeta()).thenReturn(meta);
        when(definition.skullTexture()).thenReturn("same-texture");
        when(meta.getPlayerProfile()).thenReturn(profile);
        when(profile.getProperties()).thenReturn(Set.of(new ProfileProperty("textures", "same-texture")));

        assertFalse(factory.refreshSkullTexture(item, definition));
        verify(item, never()).setItemMeta(any());
        verify(meta, never()).setPlayerProfile(any());
    }

    @Test
    void ignoresItemsWithoutAHeadTexture() {
        when(definition.skullTexture()).thenReturn(null);
        assertFalse(factory.refreshSkullTexture(item, definition));
        verifyNoInteractions(item);

        when(definition.skullTexture()).thenReturn("texture");
        when(item.getItemMeta()).thenReturn(mock(ItemMeta.class));
        assertFalse(factory.refreshSkullTexture(item, definition));
        verify(item, never()).setItemMeta(any());
    }
}
