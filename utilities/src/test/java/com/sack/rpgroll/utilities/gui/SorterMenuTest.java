package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import com.sack.rpgroll.utilities.machine.SorterType;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SorterMenuTest extends MachineMenuFixture {
    @BeforeEach void sorter() {
        put(new SorterType(TestBlocks.def("auto_sorter", "{type: sorter, tier: 2, slots: {inputs: 6}, energy: 10}"),
                EnergyConfig.DEFAULTS, () -> items, stacks, new ItemPusher(index, (a, b) -> true, (a, b) -> { }, (a, b) -> false),
                () -> BlockLook.of("auto_sorter")));
    }

    /** Desde el menú de la máquina, como el jugador. */
    private SorterMenu sorterMenu() {
        click(machineMenu(), 31, ClickType.LEFT, stacks.air());
        return (SorterMenu) GUIListener.getActiveGUI(player);
    }

    @Test void eachRowIsAFace() {
        SorterMenu menu = sorterMenu();
        assertEquals("menu.faces.face face face.north mode face_mode.in", names.get(top[0]));
        assertEquals(List.of("menu.faces.nobody", "menu.sorter.closed", "menu.faces.hint"), lores.get(top[0]));
        click(menu, 18, ClickType.LEFT, stacks.air()); // el este
        assertEquals(Faces.Mode.OUT, Faces.mode(device, 2));
        assertEquals("menu.sorter.rest", lores.get(top[18]).get(1));
        assertEquals(Material.ORANGE_STAINED_GLASS, buttons.get(top[18]));
        click(menu, 26, ClickType.LEFT, stacks.of("STONE", 9));
        assertEquals("k:STONE", SorterType.marks(device, 2).get(7));
        assertEquals("STONE", stacks.kind(top[26]));
        assertEquals("menu.sorter.marked", lores.get(top[18]).get(1));
        click(menu, 53, ClickType.RIGHT, stacks.of("IRON_SWORD#Excalibur", 1));
        assertTrue(SorterType.marks(device, 5).get(7).startsWith("b:"));
        assertEquals("IRON_SWORD#Excalibur", stacks.kind(top[53]));
        click(menu, 26, ClickType.LEFT, stacks.air());
        assertNull(SorterType.marks(device, 2).get(7));
    }

    @Test void nothingIsSpentNorTaken() {
        SorterMenu menu = sorterMenu();
        verify(click(menu, 1, ClickType.LEFT, stacks.of("STONE", 9)), never()).setCursor(any());
        verify(click(menu, 1, ClickType.LEFT, stacks.air()), never()).setCursor(any());
        click(menu, 1, ClickType.NUMBER_KEY, stacks.of("STONE", 9));
        click(menu, -999, ClickType.LEFT, stacks.of("STONE", 9));
        click(menu, 60, ClickType.LEFT, stacks.of("STONE", 9));
        assertNull(device.data(SorterType.SORT));
        ownInventoryKeepsSimpleClicks(menu);
    }

    @Test void closesIfTheMachineIsGone() {
        SorterMenu menu = sorterMenu();
        allowed = false;
        click(menu, 1, ClickType.LEFT, stacks.of("STONE", 1));
        assertNull(device.data(SorterType.SORT));
        verify(player).closeInventory();
    }

    @Test void tooMuchDataIsSaid() {
        click(sorterMenu(), 1, ClickType.LEFT, stacks.of("STONE#" + "x".repeat(40_000), 1));
        verify(lang).send(player, "menu.sorter.full");
        assertNull(device.data(SorterType.SORT));
    }
}
