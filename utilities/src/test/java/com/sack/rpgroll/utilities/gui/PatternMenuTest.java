package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.machine.CraftWork;
import com.sack.rpgroll.utilities.machine.Crafting;
import com.sack.rpgroll.utilities.machine.ItemMachineType;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PatternMenuTest extends MachineMenuFixture {
    private CraftWork work;

    @BeforeEach void crafter() {
        BlockDef def = TestBlocks.def("auto_crafter", "{type: crafter, tier: 3, slots: {inputs: 6}, ticks: 40, energy: 800}");
        work = new CraftWork(def, stacks, () -> items, new Crafting.Cached(grid -> stacks.empty(grid.get(4)) ? Optional.empty()
                : Optional.of(new Crafting.Result("minecraft", stacks.of("FURNACE", 1), List.of()))));
        put(new ItemMachineType(def, EnergyConfig.DEFAULTS, work, () -> items, d -> { }, () -> BlockLook.of("auto_crafter")));
    }

    /** Desde el menú de la máquina, como el jugador. */
    private PatternMenu patternMenu() {
        click(machineMenu(), 31, ClickType.LEFT, stacks.air());
        return (PatternMenu) GUIListener.getActiveGUI(player);
    }

    @Test void marksWithoutSpendingAndUnmarks() {
        PatternMenu menu = patternMenu();
        assertEquals("menu.pattern.nothing", names.get(top[24]));
        ItemStack cursor = stacks.of("COBBLESTONE", 12);
        var e = click(menu, 20, ClickType.LEFT, cursor); // el centro
        verify(e, never()).setCursor(any());
        assertEquals(12, cursor.getAmount());
        assertEquals("k:COBBLESTONE", work.pattern(device).get(4));
        assertEquals("COBBLESTONE", stacks.kind(top[20]));
        assertEquals(1, top[20].getAmount());
        assertEquals("FURNACE", stacks.kind(top[24]));
        assertTrue(device.dirty);
        click(menu, 20, ClickType.LEFT, stacks.air());
        assertNull(device.data(CraftWork.PATTERN));
        assertEquals(Material.BARRIER, buttons.get(top[24]));
    }

    @Test void rejectsModifiedItems() {
        click(patternMenu(), 10, ClickType.LEFT, stacks.of("STONE#pintada", 1));
        assertNull(device.data(CraftWork.PATTERN));
        verify(lang).send(player, "menu.pattern.rejected");
    }

    @Test void clearAndBack() {
        PatternMenu menu = patternMenu();
        click(menu, 10, ClickType.LEFT, stacks.of("STONE", 1));
        click(menu, 44, ClickType.LEFT, stacks.air());
        assertNull(device.data(CraftWork.PATTERN));
        click(menu, 20, ClickType.LEFT, stacks.of("STONE", 1));
        click(menu, 36, ClickType.LEFT, stacks.air());
        assertInstanceOf(MachineMenu.class, GUIListener.getActiveGUI(player));
        assertEquals(List.of("menu.pattern.makes item item.FURNACE", "menu.pattern.open"),
                lores.get(top[31]).stream().map(s -> s.replace("  ", " ")).toList());
    }

    @Test void theResultAndTheRestAreNotTaken() {
        PatternMenu menu = patternMenu();
        click(menu, 20, ClickType.LEFT, stacks.of("STONE", 1));
        for (int slot : new int[] {24, 0, 22, -999}) {
            var e = click(menu, slot, ClickType.LEFT, stacks.air());
            verify(e, never()).setCursor(any());
        }
        click(menu, 10, ClickType.NUMBER_KEY, stacks.of("STONE", 1));
        click(menu, 10, ClickType.SHIFT_LEFT, stacks.of("STONE", 1));
        assertNull(work.pattern(device).getFirst());
        ownInventoryKeepsSimpleClicks(menu);
    }

    @Test void closesIfTheMachineIsGone() {
        PatternMenu menu = patternMenu();
        allowed = false;
        click(menu, 10, ClickType.LEFT, stacks.of("STONE", 1));
        assertNull(device.data(CraftWork.PATTERN));
        verify(player).closeInventory();
    }
}
