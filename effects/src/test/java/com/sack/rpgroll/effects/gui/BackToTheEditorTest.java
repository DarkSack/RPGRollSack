package com.sack.rpgroll.effects.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.effects.core.EffectDefinition;
import com.sack.rpgroll.effects.core.EffectManager;
import com.sack.rpgroll.effects.core.EffectStackingMode;
import com.sack.rpgroll.effects.runtime.EffectTracker;
import com.sack.rpgroll.gui.ChatPromptManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.Optional;

/** «Volver» en condiciones, componentes y acumulación abre el editor del efecto; antes solo lo repintaba, sin enseñarlo. */
class BackToTheEditorTest {

    /** El título, además, es dorado aunque el nombre del efecto traiga su color: la placa del fondo es oscura. */
    @Test
    void goingBackOpensTheEditorAgain() {
        EffectDefinition effect = new EffectDefinition("poison", "Veneno", null, null, null, null, null, 0, 0, true, null,
                null, null, EffectStackingMode.NONE, 1, null, null);
        EffectManager manager = mock(EffectManager.class);
        when(manager.get("poison")).thenReturn(Optional.of(effect));
        LangManager lang = mock(LangManager.class);
        when(lang.raw(any(), any(Object[].class))).thenReturn("Efecto: &2Veneno");
        ChatPromptManager prompts = mock(ChatPromptManager.class);
        when(prompts.lang()).thenReturn(lang);

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            EffectEditorHubGUI editor = mock(EffectEditorHubGUI.class, withSettings()
                    .useConstructor(mock(Player.class), effect, manager, mock(EffectTracker.class), prompts,
                            (Runnable) () -> { })
                    .defaultAnswer(CALLS_REAL_METHODS));
            ArgumentCaptor<Component> title = ArgumentCaptor.forClass(Component.class);
            bukkit.verify(() -> Bukkit.createInventory(any(), anyInt(), title.capture()));
            assertEquals(NamedTextColor.GOLD, title.getValue().color());

            doNothing().when(editor).open();
            doNothing().when(editor).build();

            editor.reopenFromSub();

            verify(editor).open();
        }
    }
}
