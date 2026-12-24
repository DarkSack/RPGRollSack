package com.sack.rpgroll.crafting.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.listener.GUIListener;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Tras escribir en el chat, o cancelar, se vuelve al menú que lo pidió. */
class MenuPromptsTest {

    private final Plugin plugin = mock(Plugin.class);
    private final LangManager lang = mock(LangManager.class);
    private final Player player = mock(Player.class);
    private final InventoryGUI menu = mock(InventoryGUI.class);
    private final List<Runnable> tasks = new ArrayList<>();
    private MockedStatic<Bukkit> bukkit;
    private MenuPrompts prompts;

    @BeforeEach
    void menuOpen() {
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        when(scheduler.runTask(any(Plugin.class), any(Runnable.class))).thenAnswer(call -> {
            tasks.add(call.getArgument(1));
            return null;
        });
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        when(lang.raw(anyString())).thenReturn("cancelar");
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.isOnline()).thenReturn(true);
        prompts = new MenuPrompts(plugin, lang);
        GUIListener.registerGUI(player, menu);
    }

    @AfterEach
    void close() {
        GUIListener.unregisterGUI(player);
        bukkit.close();
    }

    @Test
    @SuppressWarnings("unchecked")
    void theMenuClosesToWriteAndComesBackWithTheAnswer() {
        Consumer<String> answer = mock(Consumer.class);

        prompts.prompt(player, "pregunta", answer);
        verify(menu).close();
        say("Cacería");

        var order = inOrder(answer, menu);
        order.verify(answer).accept("Cacería");
        order.verify(menu).open();
    }

    /** Dos preguntas seguidas: abrir el menú entre las dos preguntas no dejaba escribir la segunda. */
    @Test
    void theMenuWaitsForAQuestionThatFollowsAnother() {
        List<String> answers = new ArrayList<>();

        prompts.promptKey(player, "id", id -> prompts.promptKey(player, "base", base -> answers.add(id + "/" + base)));
        GUIListener.unregisterGUI(player);
        say("primavera");
        verify(menu, never()).open();
        say("verano");

        assertEquals(List.of("primavera/verano"), answers);
        verify(menu).open();
    }

    @Test
    void rightClickingClearsTheFieldWithoutAsking() {
        List<String> answers = new ArrayList<>();
        InventoryClickEvent click = mock(InventoryClickEvent.class);
        when(click.getWhoClicked()).thenReturn(player);

        when(click.isRightClick()).thenReturn(true);
        MenuPrompts.askOrClear(click, prompts, "pregunta", String::trim, answers::add);
        assertEquals(List.of(""), answers);
        verify(menu, never()).close();

        when(click.isRightClick()).thenReturn(false);
        MenuPrompts.askOrClear(click, prompts, "pregunta", String::trim, answers::add);
        say("fuego");
        assertEquals(List.of("", "fuego"), answers);
    }

    @Test
    void cancellingAlsoBringsTheMenuBack() {
        List<String> answers = new ArrayList<>();

        prompts.promptKey(player, "pregunta", answers::add);
        say("cancelar");

        assertEquals(List.of(), answers);
        verify(menu).open();
    }

    /** Si la respuesta abre otro menú, el de antes no puede volver encima. */
    @Test
    void theMenuStaysClosedIfTheAnswerOpensAnother() {
        InventoryGUI other = mock(InventoryGUI.class);

        prompts.promptKey(player, "id", id -> GUIListener.registerGUI(player, other));
        say("espada");

        verify(menu, never()).open();
    }

    @Test
    void theNextMessageIsOrdinaryChat() {
        prompts.promptKey(player, "pregunta", value -> { });
        say("Cacería");
        say("hola a todos");

        verify(menu).open();
    }

    @Test
    void nothingOpensForSomeoneWhoLeft() {
        prompts.promptKey(player, "pregunta", value -> { });
        PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
        when(quit.getPlayer()).thenReturn(player);
        prompts.onQuit(quit);
        say("Cacería");

        prompts.promptKey(player, "pregunta", value -> { });
        when(player.isOnline()).thenReturn(false);
        say("Cacería");

        verify(menu, never()).open();
    }

    private void say(String text) {
        AsyncChatEvent event = mock(AsyncChatEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.message()).thenReturn(Component.text(text));
        prompts.onChat(event);
        tasks.forEach(Runnable::run);
        tasks.clear();
    }
}
