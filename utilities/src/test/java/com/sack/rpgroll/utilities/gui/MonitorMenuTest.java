package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.store.MonitorType;
import com.sack.rpgroll.utilities.store.MonitorType.Signal;
import com.sack.rpgroll.utilities.world.ZoneWorld;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.OptionalLong;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MonitorMenuTest extends MachineMenuFixture {
    private OptionalLong count = OptionalLong.empty();
    private final MonitorType type = new MonitorType(TestBlocks.def("storage_monitor", "{type: monitor, tier: 2}"), () -> BlockLook.of("storage_monitor"),
            (d, s) -> count, mock(ZoneWorld.class), () -> items, stacks, d -> { });
    private Consumer<String> then;
    private String written;

    @BeforeEach void monitor() { put(type); }

    private MonitorMenu show() {
        MonitorMenu m = new MonitorMenu(player, device, lang, index, trust, Runnable::run, (p, d) -> allowed, stacks, (p, title, icon, current, t) -> {
            written = current;
            then = t;
        });
        m.open();
        return m;
    }

    private void click(MonitorMenu m, int slot, ClickType c) { click(m, slot, c, stacks.air()); }

    private void own(MonitorMenu m, ItemStack s, ClickType c) {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(c);
        when(e.getCurrentItem()).thenReturn(s);
        m.handlePlayerInventoryClick(e);
        verify(e).setCancelled(true);
    }

    @Test void theItemIsPickedWithoutSpendingIt() {
        MonitorMenu m = show();
        assertEquals("menu.monitor.none", names.get(top[MonitorMenu.WHAT]));
        ItemStack stone = stacks.of("STONE", 12);
        own(m, stone, ClickType.SHIFT_LEFT);
        assertTrue(stacks.empty(type.what(device)));
        count = OptionalLong.of(40);
        own(m, stone, ClickType.LEFT);
        assertEquals("STONE", stacks.kind(top[MonitorMenu.WHAT]));
        assertEquals(12, stone.getAmount());
        assertEquals("menu.monitor.seen count 40", names.get(top[MonitorMenu.SEEN]));
        click(m, MonitorMenu.WHAT, ClickType.LEFT);
        assertFalse(stacks.empty(type.what(device)));
        click(m, MonitorMenu.WHAT, ClickType.RIGHT);
        assertTrue(stacks.empty(type.what(device)));
        assertEquals("menu.monitor.unseen", names.get(top[MonitorMenu.SEEN]));
    }

    @Test void theAmountIsWritten() {
        MonitorMenu m = show();
        click(m, MonitorMenu.AT, ClickType.LEFT);
        assertEquals("1", written);
        then.accept("10.000");
        assertEquals(10_000, MonitorType.at(device));
        for (String bad : new String[]{"", "muchas", "-5", "9999999999999999999"}) then.accept(bad);
        verify(lang, times(4)).send(player, "menu.monitor.not_a_number");
        assertEquals(10_000, MonitorType.at(device));
        allowed = false;
        then.accept("7");
        assertEquals(10_000, MonitorType.at(device));
    }

    @Test void theSignalGoesRound() {
        MonitorMenu m = show();
        assertEquals("menu.monitor.signal_none count 1", names.get(top[MonitorMenu.SIGNAL]));
        click(m, MonitorMenu.SIGNAL, ClickType.LEFT);
        assertEquals(Signal.ABOVE, MonitorType.signal(device));
        click(m, MonitorMenu.SIGNAL, ClickType.LEFT);
        click(m, MonitorMenu.SIGNAL, ClickType.LEFT);
        assertEquals(Signal.OFF, MonitorType.signal(device));
        click(m, MonitorMenu.SIGNAL, ClickType.RIGHT);
        assertEquals(Signal.BELOW, MonitorType.signal(device));
        for (String s : new String[]{"none", "above", "below"}) for (String l : new String[]{"es", "en", "pt_BR"}) {
            assertTrue(org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File("src/main/resources/lang/" + l + ".yml")).isString("menu.monitor.signal_" + s));
        }
    }
}
