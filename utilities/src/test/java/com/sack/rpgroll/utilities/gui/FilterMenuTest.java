package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.world.ItemCollector;
import com.sack.rpgroll.utilities.world.ZoneType;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class FilterMenuTest extends MachineMenuFixture {
    @BeforeEach void collector() {
        var def = TestBlocks.def("item_collector", "{type: collector, collects: items, tier: 1, radius: 4, energy: 20}");
        put(new ZoneType(def, EnergyConfig.DEFAULTS, new ItemCollector(def, null, () -> items, stacks), null, () -> items, d -> { },
                () -> BlockLook.of("item_collector")));
    }

    private FilterMenu filterMenu() {
        MachineMenu machine = machineMenu();
        assertEquals("menu.filter.title", names.get(top[31]));
        assertEquals("menu.machine.redstone mode redstone.always", names.get(top[50]));
        assertNull(top[48]);
        click(machine, 31, ClickType.LEFT, stacks.air());
        return (FilterMenu) GUIListener.getActiveGUI(player);
    }

    @Test void marksWithoutSpending() {
        FilterMenu menu = filterMenu();
        verify(click(menu, 9, ClickType.LEFT, stacks.of("STONE", 9)), never()).setCursor(any());
        click(menu, 17, ClickType.RIGHT, stacks.of("IRON_SWORD#Excalibur", 1));
        assertEquals("k:STONE", ItemCollector.marks(device).get(0));
        assertTrue(ItemCollector.marks(device).get(8).startsWith("b:"));
        assertEquals("STONE", stacks.kind(top[9]));
        click(menu, 9, ClickType.LEFT, stacks.air());
        assertNull(ItemCollector.marks(device).get(0));
        ownInventoryKeepsSimpleClicks(menu);
    }

    @Test void theModeAndTheWayBack() {
        FilterMenu menu = filterMenu();
        assertEquals("menu.filter.only", names.get(top[22]));
        click(menu, 22, ClickType.LEFT, stacks.air());
        assertEquals("menu.filter.except", names.get(top[22]));
        assertTrue(ItemCollector.except(device));
        click(menu, 18, ClickType.LEFT, stacks.air());
        assertInstanceOf(MachineMenu.class, GUIListener.getActiveGUI(player));
    }

    @Test void nothingWithoutAccessNorWithOddClicks() {
        FilterMenu menu = filterMenu();
        click(menu, 9, ClickType.NUMBER_KEY, stacks.of("STONE", 9));
        click(menu, -999, ClickType.LEFT, stacks.of("STONE", 9));
        allowed = false;
        click(menu, 9, ClickType.LEFT, stacks.of("STONE", 9));
        assertNull(device.data("filter"));
        verify(player).closeInventory();
    }

    @Test void tooMuchDataIsSaid() {
        click(filterMenu(), 9, ClickType.LEFT, stacks.of("STONE#" + "x".repeat(40_000), 1));
        verify(lang).send(player, "menu.filter.full");
        assertNull(device.data("filter"));
    }
}
