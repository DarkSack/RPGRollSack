package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.world.DetectorType;
import com.sack.rpgroll.utilities.world.ZoneWorld.Counted;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;

class DetectorMenuTest extends MachineMenuFixture {
    @BeforeEach void detector() {
        put(new DetectorType(TestBlocks.def("industrial_detector", "{type: detector, tier: 2, radius: 8, energy: 20}"),
                EnergyConfig.DEFAULTS, null, () -> BlockLook.of("industrial_detector")));
    }

    private DetectorMenu menu() {
        DetectorMenu m = new DetectorMenu(player, device, lang, index, trust, Runnable::run, (p, d) -> allowed);
        m.open();
        return m;
    }

    @Test void itSaysWhatItDoes() {
        menu();
        assertEquals("menu.detector.counts what menu.detector.players", names.get(top[10]));
        assertEquals("menu.detector.at_least number 1", names.get(top[12]));
        assertEquals("menu.detector.number number 1", names.get(top[14]));
        assertEquals("menu.detector.unseen", names.get(top[16])); // aún no ha mirado
        assertEquals("menu.device.state state state.NO_INPUT", names.get(top[18]));
        assertEquals("menu.device.owner owner Sack", names.get(top[20]));
        assertEquals("menu.device.info", names.get(top[22]));
        assertNotNull(top[26]);
    }

    @Test void everythingIsAClickAway() {
        DetectorMenu m = menu();
        click(m, 10, ClickType.RIGHT, stacks.air());
        assertEquals(Counted.ITEMS, DetectorType.counted(device));
        click(m, 12, ClickType.LEFT, stacks.air());
        assertEquals("menu.detector.fewer_than number 1", names.get(top[12]));
        click(m, 14, ClickType.LEFT, stacks.air());
        click(m, 14, ClickType.SHIFT_LEFT, stacks.air());
        assertEquals(10, DetectorType.number(device));
        click(m, 14, ClickType.RIGHT, stacks.air());
        click(m, 14, ClickType.SHIFT_RIGHT, stacks.air());
        assertEquals("menu.detector.number number 1", names.get(top[14]));
        click(m, 14, ClickType.DOUBLE_CLICK, stacks.air());
        click(m, 14, ClickType.NUMBER_KEY, stacks.air());
        assertEquals(1, DetectorType.number(device));
    }

    @Test void nothingWithoutAccess() {
        DetectorMenu m = menu();
        allowed = false;
        click(m, 12, ClickType.LEFT, stacks.air());
        assertFalse(DetectorType.fewer(device));
        verify(player).closeInventory();
    }
}
