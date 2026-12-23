package com.sack.rpgroll.seasons.gui;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.seasons.core.CalendarManager;
import com.sack.rpgroll.seasons.core.SeasonManager;
import com.sack.rpgroll.seasons.core.SeasonParser;
import com.sack.rpgroll.seasons.core.WorldEvent;
import com.sack.rpgroll.seasons.core.WorldEventManager;
import com.sack.rpgroll.seasons.event.WorldEventEngine;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.io.File;
import java.util.List;

/** «Volver» abre el menú anterior; antes solo lo repintaba, sin enseñarlo, o cerraba el Season Studio. */
class BackToTheEditorTest {

    private final Player player = mock(Player.class);
    private final ChatPromptManager prompts = mock(ChatPromptManager.class);
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void lang() {
        LangManager lang = mock(LangManager.class);
        when(lang.component(any(), any(Object[].class))).thenReturn(Component.text("Título"));
        when(prompts.lang()).thenReturn(lang);
        bukkit = mockStatic(Bukkit.class);
    }

    @AfterEach
    void close() {
        bukkit.close();
    }

    @Test
    void theSeasonEditorOpensAgain() throws Exception {
        SeasonEditorHubGUI editor = mock(SeasonEditorHubGUI.class, withSettings()
                .useConstructor(player, new SeasonParser().parse(YamlConfiguration.loadConfiguration(
                        new File("src/main/resources/seasons/winter.yml"))), mock(SeasonManager.class),
                        mock(WorldEventManager.class), prompts, (Runnable) () -> { })
                .defaultAnswer(CALLS_REAL_METHODS));
        doNothing().when(editor).open();

        editor.onSubBack();

        verify(editor).open();
    }

    @Test
    void theEventEditorOpensAgain() {
        WorldEventEditorGUI editor = mock(WorldEventEditorGUI.class, withSettings()
                .useConstructor(player, new WorldEvent("aurora", "Aurora", null, null, 200, List.of()),
                        mock(WorldEventManager.class), mock(WorldEventEngine.class), prompts, (Runnable) () -> { })
                .defaultAnswer(CALLS_REAL_METHODS));
        doNothing().when(editor).open();

        editor.onComponentsBack();

        verify(editor).open();
    }

    @Test
    void aListGoesBackToTheStudio() {
        Runnable studio = mock(Runnable.class);
        InventoryClickEvent click = mock(InventoryClickEvent.class);
        when(click.getSlot()).thenReturn(CalendarBrowserGUI.BACK_SLOT);

        new CalendarBrowserGUI(player, mock(CalendarManager.class), mock(SeasonManager.class), prompts, studio)
                .handleClick(click);

        verify(studio).run();
        verify(player, never()).closeInventory();
    }
}
