package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.fluid.Experience;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnchantWorkTest extends ItemMachineFixture {
    private static final String SHARP3 = "ENCHANTED_BOOK#e=minecraft/sharpness,3";

    @BeforeEach void setUp() { place(""); }

    private void place(String more) {
        BlockDef def = TestBlocks.def("auto_enchanter", "{type: enchanter, tier: 3, slots: {inputs: 6}, ticks: 200, energy: 20000,"
                + " fluids: [{role: input, capacity: 64000}]" + more + "}");
        place(def, new EnchantWork(def, gear, stacks));
        xp(3_000);
    }

    private void xp(long points) {
        d.fluids.drainInputs(Experience.FLUID, 64_000);
        d.fluids.fill(Experience.FLUID, points * 20, false);
    }

    private long xp() { return d.fluids.inInputs(Experience.FLUID) / 20; }

    @Test void spendsTheBookTheExperienceAndTheEnergyAtTheEnd() {
        put("IRON_SWORD#Excalibur", 1);
        put(SHARP3, 1);
        type.tick(d, 199);
        assertEquals("IRON_SWORD#Excalibur", at(0));
        assertEquals(SHARP3, at(1));
        assertEquals(3_000, xp());
        type.tick(d, 1);
        assertEquals("IRON_SWORD#Excalibur#e=minecraft/sharpness,3", out(0));
        assertEquals("", at(0));
        assertEquals("", at(1));
        assertEquals(2_880, xp());
        assertEquals(980_000, EnergySpec.stored(d));
    }

    @Test void appliesEveryUsefulBookBeforeLeaving() {
        put("IRON_SWORD", 1);
        put(SHARP3, 1);
        put(SHARP3, 1);
        put("ENCHANTED_BOOK#e=minecraft/smite,5", 1); // choca con el primero
        type.tick(d, 200);
        assertEquals("IRON_SWORD#e=minecraft/sharpness,3", at(0));
        assertEquals("", out(0));
        type.tick(d, 200);
        assertEquals("IRON_SWORD#e=minecraft/sharpness,4", out(0));
        assertEquals("ENCHANTED_BOOK#e=minecraft/smite,5", at(3)); // no se gasta
        assertEquals(3_000 - 120 - 160, xp());
    }

    @Test void withoutUsefulBooksItWaits() {
        put("IRON_SWORD", 1);
        type.tick(d, 500);
        assertEquals("IRON_SWORD", at(0));
        put("ENCHANTED_BOOK#e=minecraft/protection,4", 1);
        type.tick(d, 500);
        assertEquals(DeviceState.NO_INPUT, d.state);
        assertEquals("IRON_SWORD", at(0));
        assertEquals("ENCHANTED_BOOK#e=minecraft/protection,4", at(1));
    }

    @Test void withoutExperienceNothingIsSpent() {
        xp(119);
        put("IRON_SWORD", 1);
        put(SHARP3, 1);
        type.tick(d, 500);
        assertEquals(DeviceState.NO_INPUT, d.state);
        assertEquals(119, xp());
        assertEquals(SHARP3, at(1));
        assertEquals(1_000_000, EnergySpec.stored(d));
    }

    /** Cambiar a mitad el ítem o el libro por otro: ni se encanta gratis ni se gasta el que no era. */
    @Test void swappingStartsAgain() {
        put("IRON_SWORD", 1);
        put(SHARP3, 1);
        type.tick(d, 190);
        d.inventory.extract(0, 1, false);
        put("DIAMOND_SWORD", 1);
        type.tick(d, 190);
        assertEquals("", out(0));
        d.inventory.extract(1, 1, false);
        put("ENCHANTED_BOOK#e=minecraft/unbreaking,3", 1);
        type.tick(d, 190);
        assertEquals("", out(0));
        type.tick(d, 10);
        assertEquals("DIAMOND_SWORD#e=minecraft/unbreaking,3", out(0));
    }

    @Test void aFullOutputSpendsNothing() {
        fillOutput();
        put("IRON_SWORD", 1);
        put(SHARP3, 1);
        type.tick(d, 500);
        assertEquals(DeviceState.OUTPUT_FULL, d.state);
        assertEquals(3_000, xp());
        assertEquals(SHARP3, at(1));
    }

    @Test void whatGoesInEachSlot() {
        assertEquals(0, put("STONE", 1));
        assertEquals(0, put("ENCHANTED_BOOK#e=minecraft/vanishing_curse,1", 1));
        assertEquals(0, put("ENCHANTED_BOOK#e=rpgroll/vampirismo,1", 1));
        assertEquals(0, put(SHARP3 + "#pdc", 1)); // un libro de RPGRoll-Enchantments
        assertEquals(1, put(SHARP3, 1));
        assertEquals("", at(0));
        assertEquals(1, put("IRON_SWORD#pdc", 1));
        assertEquals(0, put("IRON_SWORD", 1));
        assertTrue(type.acceptsFluid(d, 0, "experience"));
        assertFalse(type.acceptsFluid(d, 0, "water"));
    }

    @Test void theFileForbidsEnchantmentsAndForeignItems() {
        place(", enchantments: {deny: [sharpness]}, foreign-items: false");
        assertEquals(0, put(SHARP3, 1));
        assertEquals(0, put("IRON_SWORD#pdc", 1));
        put("IRON_SWORD", 1);
        put("ENCHANTED_BOOK#e=minecraft/sharpness,3;minecraft/unbreaking,1", 1);
        type.tick(d, 200);
        assertEquals("IRON_SWORD#e=minecraft/unbreaking,1", out(0));
        assertEquals(2_960, xp());
    }
}
