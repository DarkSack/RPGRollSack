package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.TestBlocks;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RepairWorkTest extends ItemMachineFixture {
    @BeforeEach void setUp() { place(""); }

    private void place(String more) {
        BlockDef def = TestBlocks.def("repairer", "{type: repairer, tier: 2, slots: {inputs: 4}, ticks: 100, energy: 4000" + more + "}");
        place(def, new RepairWork(def, gear, stacks));
    }

    @Test void oneUnitRepairsAQuarter() {
        put("IRON_SWORD#d=100", 1);
        put("IRON_INGOT", 5);
        type.tick(d, 1000);
        assertEquals("IRON_SWORD", out(0));
        assertEquals("", at(0));
        assertEquals("IRON_INGOT x4", at(1));
        assertEquals(DeviceState.PROCESSING, d.state);
        type.tick(d, 10);
        assertEquals(DeviceState.NO_INPUT, d.state);
    }

    @Test void neverSpendsMoreThanItNeeds() {
        put("IRON_SWORD#d=101", 1);
        put("IRON_INGOT", 5);
        type.tick(d, 1000);
        assertEquals("IRON_SWORD", out(0));
        assertEquals("IRON_INGOT x3", at(1));
    }

    @Test void withoutMoreMaterialItWaitsInside() {
        put("IRON_SWORD#d=350", 1);
        put("IRON_INGOT", 1);
        type.tick(d, 1000);
        assertEquals("IRON_SWORD#d=250", at(0));
        assertEquals("", out(0));
        put("IRON_INGOT", 3);
        type.tick(d, 1000);
        assertEquals("IRON_SWORD", out(0));
        assertEquals("", at(1));
    }

    @Test void keepsNameAndEnchantments() {
        put("IRON_SWORD#Excalibur#d=90#e=minecraft/mending,1", 1);
        put("IRON_INGOT", 1);
        type.tick(d, 100);
        assertEquals("IRON_SWORD#Excalibur#e=minecraft/mending,1", out(0));
    }

    /** Cambiar el ítem por otro igual pero más roto: ni se repara gratis ni hereda lo hecho. */
    @Test void swappingTheItemStartsAgain() {
        put("IRON_SWORD#d=10", 1);
        put("IRON_INGOT", 1);
        type.tick(d, 90);
        d.inventory.extract(0, 1, false);
        put("IRON_SWORD#d=99", 1);
        type.tick(d, 90);
        assertEquals("", out(0));
        assertEquals("IRON_INGOT", at(1));
        type.tick(d, 10);
        assertEquals("IRON_SWORD", out(0));
    }

    @Test void aFullOutputSpendsNothing() {
        fillOutput();
        put("IRON_SWORD#d=10", 1);
        put("IRON_INGOT", 1);
        type.tick(d, 500);
        assertEquals(DeviceState.OUTPUT_FULL, d.state);
        assertEquals("IRON_SWORD#d=10", at(0));
        assertEquals("IRON_INGOT", at(1));
    }

    @Test void whatGoesInEachSlot() {
        assertEquals(0, put("IRON_SWORD", 1)); // sin desgaste
        assertEquals(0, put("DIRT", 1));
        assertEquals(64, put("DIAMOND", 64)); // sin ítem todavía, cualquier material de reparar
        assertEquals("DIAMOND x64", at(1));
        assertEquals(1, put("IRON_SWORD#d=5", 1));
        assertEquals(0, put("DIAMOND", 64));
        assertEquals(64, put("IRON_INGOT", 64));
        assertEquals("IRON_INGOT x64", at(2));
        type.tick(d, 100);
        assertEquals("IRON_SWORD", out(0));
        assertEquals("DIAMOND x64", at(1));
    }

    @Test void theFileCanRejectMendingAndForeignItems() {
        assertEquals(1, put("IRON_SWORD#d=5#pdc", 1));
        place(", mending: false, foreign-items: false");
        assertEquals(0, put("IRON_SWORD#d=5#pdc", 1));
        assertEquals(0, put("IRON_SWORD#d=5#e=minecraft/mending,1", 1));
        assertEquals(1, put("IRON_SWORD#d=5#e=minecraft/sharpness,1", 1));
    }

    /** Como en el yunque: un ítem de Utilities o de otro plugin no se gasta como el material del que está hecho. */
    @Test void aMaterialWithSomeonesDataIsNotSpent() {
        assertEquals(0, put("IRON_INGOT#pdc", 1));
        put("IRON_SWORD#d=100", 1);
        assertEquals(0, put("IRON_INGOT#pdc", 1));
        assertEquals("", at(1));
    }
}
