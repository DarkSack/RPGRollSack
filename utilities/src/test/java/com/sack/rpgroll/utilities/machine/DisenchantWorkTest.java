package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.fluid.Experience;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DisenchantWorkTest extends ItemMachineFixture {
    private static final String SWORD = "IRON_SWORD#Excalibur#e=minecraft/mending,1;minecraft/sharpness,4;minecraft/vanishing_curse,1;rpgroll/fuego,2";

    @BeforeEach void setUp() {
        BlockDef def = TestBlocks.def("disenchanter", "{type: disenchanter, tier: 3, slots: {inputs: 6}, ticks: 200, energy: 20000,"
                + " fluids: [{role: input, capacity: 64000}]}");
        place(def, new DisenchantWork(def, gear, stacks, () -> items));
        d.fluids.fill(Experience.FLUID, 60_000, false);
    }

    private long xp() { return d.fluids.inInputs(Experience.FLUID) / 20; }

    @Test void automaticTakesThemAllOneBookEach() {
        put(SWORD, 1);
        put("BOOK", 5);
        type.tick(d, 200);
        assertEquals("ENCHANTED_BOOK#e=minecraft/mending,1", out(0));
        assertEquals("BOOK x4", at(1));
        assertEquals(3_000 - 40, xp());
        type.tick(d, 200);
        assertEquals("ENCHANTED_BOOK#e=minecraft/sharpness,4", out(1));
        assertEquals("IRON_SWORD#Excalibur#e=minecraft/vanishing_curse,1;rpgroll/fuego,2", out(2)); // esos se quedan
        assertEquals("", at(0));
        assertEquals("BOOK x3", at(1));
        assertEquals(3_000 - 40 - 80, xp());
    }

    @Test void onePickedLeavesTheRest() {
        put(SWORD, 1);
        put("BOOK", 5);
        assertTrue(type.canPick(d));
        assertNull(type.picked(d, r -> null));
        type.pick(d, 1);
        type.pick(d, 1);
        assertEquals(Component.text("minecraft:sharpness"), type.picked(d, r -> null));
        type.tick(d, 200);
        assertEquals("ENCHANTED_BOOK#e=minecraft/sharpness,4", out(0));
        assertEquals("IRON_SWORD#Excalibur#e=minecraft/mending,1;minecraft/vanishing_curse,1;rpgroll/fuego,2", out(1));
        assertEquals(0, put("IRON_SWORD#e=minecraft/mending,1", 1)); // sin el elegido no entra
        assertEquals(1, put("IRON_SWORD#e=minecraft/sharpness,1", 1));
    }

    @Test void theClockGoesRoundAndForgetsWhatIsGone() {
        put(SWORD, 1);
        type.pick(d, -1);
        assertEquals("minecraft:sharpness", d.data("pick"));
        type.pick(d, 1);
        assertNull(d.data("pick"));
        type.pick(d, 1);
        assertEquals("minecraft:mending", d.data("pick"));
        d.inventory.extract(0, 1, false);
        assertTrue(type.canPick(d));
        type.pick(d, 1);
        assertNull(d.data("pick"));
        type.pick(d, 1);
        assertNull(d.data("pick"));
        assertFalse(type.canPick(d));
    }

    @Test void changingThePickStartsAgain() {
        put(SWORD, 1);
        put("BOOK", 1);
        type.tick(d, 190);
        type.pick(d, -1);
        type.tick(d, 190);
        assertEquals("", out(0));
        type.tick(d, 10);
        assertEquals("ENCHANTED_BOOK#e=minecraft/sharpness,4", out(0));
    }

    @Test void needsBooksExperienceAndRoom() {
        put(SWORD, 1);
        type.tick(d, 500);
        assertEquals(DeviceState.NO_INPUT, d.state);
        put("BOOK", 1);
        d.fluids.drainInputs(Experience.FLUID, 60_000);
        type.tick(d, 500);
        assertEquals(DeviceState.NO_INPUT, d.state);
        d.fluids.fill(Experience.FLUID, 60_000, false);
        fillOutput();
        type.tick(d, 500);
        assertEquals(DeviceState.OUTPUT_FULL, d.state);
        assertEquals(SWORD, at(0));
        assertEquals("BOOK", at(1));
        assertEquals(3_000, xp());
        // Un hueco, y para acabar hacen falta dos: el libro y el ítem
        d.inventory.extract(0, 1, false);
        put("IRON_SWORD#e=minecraft/mending,1", 1);
        d.inventory.extract(MachineType.OUTPUT, 64, false);
        type.tick(d, 500);
        assertEquals("", out(0));
        d.inventory.extract(MachineType.OUTPUT + 1, 64, false);
        type.tick(d, 200);
        assertEquals("IRON_SWORD", out(1));
    }

    @Test void onlyWhatHasSomethingToTake() {
        for (String no : List.of("IRON_SWORD", "IRON_SWORD#e=minecraft/vanishing_curse,1", "IRON_SWORD#e=rpgroll/fuego,2", "STONE", "BOOK#firmado")) {
            assertEquals(0, put(no, 1), no);
        }
    }
}
