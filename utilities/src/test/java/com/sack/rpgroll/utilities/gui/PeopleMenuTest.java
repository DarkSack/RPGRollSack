package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.index.TerminalAccess.Right;
import com.sack.rpgroll.utilities.pipe.IndexerType;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PeopleMenuTest extends MachineMenuFixture {
    private static final IndexerType TERMINAL = new IndexerType(TestBlocks.def("terminal_storage", "{type: terminal, tier: 3}"), () -> BlockLook.of("terminal_storage"));
    private final Map<String, UUID> known = new HashMap<>();
    private Consumer<String> then;
    private final TextDialog.Ask ask = (Player p, String title, ItemStack icon, String current, Consumer<String> t) -> then = t;
    private final PeopleMenu.Tools tools = new PeopleMenu.Tools(ask, known::get);
    private int backs;

    @BeforeEach void terminal() {
        when(trust.trusted(any())).thenReturn(new CompletableFuture<>());
        put(TERMINAL);
    }

    private PeopleMenu show() {
        PeopleMenu m = new PeopleMenu(player, device, lang, index, trust, tools, () -> backs++);
        m.open();
        return m;
    }

    private void click(PeopleMenu m, int slot) { click(m, slot, ClickType.LEFT, stacks.air()); }

    private void add(PeopleMenu m, String name) {
        click(m, PeopleMenu.ADD);
        then.accept(name);
    }

    @Test void someoneIsAddedByName() {
        UUID ana = UUID.randomUUID();
        known.put("Ana", ana);
        known.put("Sack", player.getUniqueId());
        PeopleMenu m = show();
        assertEquals(List.of("menu.people.empty"), lores.get(top[PeopleMenu.ADD]));
        add(m, "Ana");
        assertEquals(Map.of(ana, EnumSet.allOf(Right.class)), TerminalAccess.people(device));
        assertEquals("menu.people.who name Sack", names.get(top[PeopleMenu.HEAD])); // el servidor de mentira llama Sack a todos
        assertTrue(device.dirty);
        TerminalAccess.set(device, ana, EnumSet.of(Right.SEE));
        add(m, "Ana");
        assertEquals(Map.of(ana, EnumSet.of(Right.SEE)), TerminalAccess.people(device), "la que ya está no cambia");
        add(m, "Nadie");
        verify(lang).send(player, "menu.people.unknown", "name", "Nadie");
        add(m, "Sack");
        verify(lang).send(player, "menu.people.owner");
        add(m, "");
        assertEquals(1, TerminalAccess.people(device).size());
    }

    @Test void fourButtonsAndOneToRemove() {
        UUID ana = UUID.randomUUID(), leo = UUID.randomUUID();
        TerminalAccess.set(device, ana, EnumSet.allOf(Right.class));
        TerminalAccess.set(device, leo, EnumSet.of(Right.SEE));
        when(trust.isTrusted(player.getUniqueId(), leo)).thenReturn(true);
        PeopleMenu m = show();
        assertEquals(List.of(), lores.get(top[PeopleMenu.HEAD]));
        assertEquals(List.of("menu.people.trusted", "menu.people.trusted_more"), lores.get(top[9 + PeopleMenu.HEAD]));
        assertEquals("menu.people.allowed", lores.get(top[PeopleMenu.RIGHTS + 2]).getFirst());
        assertEquals("menu.people.order", names.get(top[PeopleMenu.RIGHTS + 3]));
        assertEquals("menu.people.denied", lores.get(top[9 + PeopleMenu.RIGHTS + 3]).getFirst());
        click(m, PeopleMenu.RIGHTS + 3);
        click(m, PeopleMenu.RIGHTS + 2);
        assertEquals("menu.people.denied", lores.get(top[PeopleMenu.RIGHTS + 2]).getFirst());
        click(m, 9 + PeopleMenu.RIGHTS + 1);
        assertEquals(Map.of(ana, EnumSet.of(Right.SEE, Right.PUT), leo, EnumSet.of(Right.SEE, Right.PUT)), TerminalAccess.people(device));
        click(m, PeopleMenu.REMOVE);
        assertEquals(Set.of(leo), TerminalAccess.people(device).keySet());
        click(m, 9 + PeopleMenu.REMOVE); // esa fila ya está vacía
        assertEquals(1, TerminalAccess.people(device).size());
        click(m, 46);
        assertEquals(1, backs);
    }

    @Test void pagesOfFive() {
        for (int i = 0; i < 7; i++) TerminalAccess.set(device, new UUID(0, i), EnumSet.of(Right.SEE));
        PeopleMenu m = show();
        click(m, 53);
        assertNull(names.get(top[18 + PeopleMenu.HEAD]));
        click(m, 9 + PeopleMenu.REMOVE);
        assertFalse(TerminalAccess.people(device).containsKey(new UUID(0, 6)));
        click(m, 45);
        click(m, PeopleMenu.REMOVE);
        assertFalse(TerminalAccess.people(device).containsKey(new UUID(0, 0)));
    }

    /** Solo su dueño o un administrador, también con el menú ya abierto. */
    @Test void onlyItsOwnerChangesIt() {
        PeopleMenu m = show();
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        click(m, PeopleMenu.ADD);
        assertNull(then);
        verify(lang).send(player, "menu.device.gone");
        when(player.hasPermission("rpgutilities.admin")).thenReturn(true);
        show();
        click(m, PeopleMenu.ADD);
        assertNotNull(then);
    }

    /** El botón de la lista solo sale en el menú de acceso de una terminal. */
    @Test void itIsReachedFromTheAccessMenu() {
        AccessMenu without = new AccessMenu(player, device, lang, index, trust, Runnable::run, () -> { });
        without.open();
        assertNull(names.get(top[AccessMenu.PEOPLE]));
        AccessMenu m = new AccessMenu(player, device, lang, index, trust, Runnable::run, () -> { }, tools);
        m.open();
        assertEquals("menu.people.open count 0", names.get(top[AccessMenu.PEOPLE]));
        click(m, AccessMenu.PEOPLE, ClickType.LEFT, stacks.air());
        assertInstanceOf(PeopleMenu.class, GUIListener.getActiveGUI(player));
    }
}
