package com.sack.rpgroll.effects.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.effects.core.EffectDefinition;
import com.sack.rpgroll.effects.core.EffectManager;
import com.sack.rpgroll.effects.core.EffectStackingMode;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.Set;

/** El chat no manda mensajes vacíos: lo que se escribe por él se vacía con clic derecho. */
class ClearingFieldsTest {

    private final EffectManager manager = mock(EffectManager.class);
    private final ChatPromptManager prompts = mock(ChatPromptManager.class);

    @Test
    void rightClickClearsOnlyTheFieldClicked() {
        EffectDefinition noUpgrade = click(EffectStackingEditorGUI.UPGRADE_TO_SLOT);
        assertNull(noUpgrade.upgradeToEffectId());
        assertEquals(Set.of("poison"), noUpgrade.tags());

        EffectDefinition noTags = click(EffectStackingEditorGUI.TAGS_SLOT);
        assertEquals(Set.of(), noTags.tags());
        assertEquals(Set.of("blessing"), noTags.conflicts());

        EffectDefinition noConflicts = click(EffectStackingEditorGUI.CONFLICTS_SLOT);
        assertEquals(Set.of(), noConflicts.conflicts());
        assertEquals("hemorrhage", noConflicts.upgradeToEffectId());

        verify(prompts, never()).promptKey(any(), any(), any(), any(Object[].class));
    }

    /** Lo que se guarda al hacer clic derecho en {@code slot} de un efecto con los tres campos puestos. */
    private EffectDefinition click(int slot) {
        EffectDefinition effect = new EffectDefinition("poison", "Veneno", null, null, null, null, null, 0, 0, true, null,
                Set.of("poison"), Set.of("blessing"), EffectStackingMode.UPGRADE, 4, "hemorrhage", null);
        LangManager lang = mock(LangManager.class);
        when(lang.raw(any(), any(Object[].class))).thenReturn("Acumulación");
        when(prompts.lang()).thenReturn(lang);
        InventoryClickEvent event = mock(InventoryClickEvent.class);
        when(event.getSlot()).thenReturn(slot);
        when(event.getClick()).thenReturn(ClickType.RIGHT);
        when(event.isRightClick()).thenReturn(true);

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            EffectStackingEditorGUI menu = mock(EffectStackingEditorGUI.class, withSettings()
                    .useConstructor(mock(Player.class), effect, manager, prompts, (Runnable) () -> { })
                    .defaultAnswer(CALLS_REAL_METHODS));
            doNothing().when(menu).build();
            menu.handleClick(event);
        }

        ArgumentCaptor<EffectDefinition> saved = ArgumentCaptor.forClass(EffectDefinition.class);
        verify(manager, atLeastOnce()).save(saved.capture());
        return saved.getValue();
    }
}
