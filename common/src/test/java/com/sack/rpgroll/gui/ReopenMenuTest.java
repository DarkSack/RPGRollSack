package com.sack.rpgroll.gui;

import com.sack.rpgroll.gui.listener.GUIListener;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Un menú que llama a su propio {@code open()} estando abierto. El servidor cierra lo que el jugador tiene delante antes
 * de abrir lo siguiente, aunque sea el mismo inventario; si ese cierre da de baja el menú, sus clics ni se atienden ni se
 * cancelan y los iconos se pueden sacar.
 */
class ReopenMenuTest {

    private final Player player = mock(Player.class);
    private final Plugin plugin = mock(Plugin.class);
    private final BukkitScheduler scheduler = mock(BukkitScheduler.class);
    private final GUIListener listener = new GUIListener(plugin);

    @BeforeEach
    void aServer() {
        Server server = mock(Server.class);
        when(plugin.getServer()).thenReturn(server);
        when(server.getScheduler()).thenReturn(scheduler);
        when(player.getUniqueId()).thenReturn(new UUID(0, 1));
        when(player.openInventory(any(Inventory.class))).thenAnswer(call -> {
            closed();
            InventoryView view = mock(InventoryView.class);
            when(view.getTopInventory()).thenReturn(call.getArgument(0));
            when(player.getOpenInventory()).thenReturn(view);
            return view;
        });
    }

    @AfterEach
    void forget() {
        GUIListener.unregisterGUI(player);
    }

    @Test
    void aMenuOpenedAgainStillGetsItsClicks() {
        Menu menu = menu(false);
        menu.open();
        menu.open();

        InventoryClickEvent click = mock(InventoryClickEvent.class);
        when(click.getWhoClicked()).thenReturn(player);
        when(click.getClickedInventory()).thenReturn(menu.getInventory());
        listener.onInventoryClick(click);

        assertEquals(1, menu.clicks);
        assertEquals(2, menu.builds);
    }

    /** Si no, el menú se reabriría solo en cada tick, sin fin. */
    @Test
    void openingARequiredMenuAgainIsNotLeavingIt() {
        Menu menu = menu(true);
        menu.open();
        menu.open();

        verify(scheduler, never()).runTask(any(Plugin.class), any(Runnable.class));
    }

    @Test
    void leavingARequiredMenuBringsItBack() {
        Menu menu = menu(true);
        menu.open();
        closed();

        verify(scheduler).runTask(any(Plugin.class), any(Runnable.class));
    }

    @Test
    void goingFromARequiredMenuToAnotherLeavesTheSecondOne() {
        Menu second = menu(false);
        menu(true).open();
        second.open();

        assertSame(second, GUIListener.getActiveGUI(player));
        verify(scheduler, never()).runTask(any(Plugin.class), any(Runnable.class));
    }

    @Test
    void comingBackFromAnotherMenuShowsItAgain() {
        Menu menu = menu(false);
        menu.open();
        menu(false).open();
        menu.open();

        verify(player, times(2)).openInventory(menu.getInventory());
        assertSame(menu, GUIListener.getActiveGUI(player));
    }

    private Menu menu(boolean required) {
        Inventory own = mock(Inventory.class);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.createInventory(any(), anyInt(), any(Component.class))).thenReturn(own);
            return new Menu(required);
        }
    }

    /** El servidor cierra lo que el jugador tenga abierto. */
    private void closed() {
        InventoryView open = player.getOpenInventory();
        if (open == null) {
            return;
        }
        Inventory top = open.getTopInventory();
        InventoryCloseEvent event = mock(InventoryCloseEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getInventory()).thenReturn(top);
        listener.onInventoryClose(event);
    }

    private final class Menu extends InventoryGUI {
        private final boolean required;
        private int clicks;
        private int builds;

        Menu(boolean required) {
            super(ReopenMenuTest.this.player, Component.text("Menú"), 27);
            this.required = required;
        }

        @Override
        public void build() {
            builds++;
        }

        @Override
        public void handleClick(InventoryClickEvent event) {
            clicks++;
        }

        @Override
        public boolean isSelectionRequired() {
            return required;
        }
    }
}
