package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.machine.ItemMachineFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UserWorkTest extends ItemMachineFixture {
    private static final BlockPos AT = new BlockPos("w", 0, 64, -1);
    private final FakeFront world = new FakeFront();
    private final Set<BlockPos> devices = new HashSet<>();
    private double luck;

    @BeforeEach void place() { place(""); }

    private void place(String more) {
        var def = TestBlocks.def("u", "{type: user, tier: 2, ticks: 20, energy: 400" + more + "}");
        place(def, new UserWork(def, world, devices::contains, () -> items, gear, stacks, () -> luck));
        world.blocks.put(AT, "DIRT");
    }

    private void pass(int ticks) {
        world.now += ticks;
        type.tick(d, ticks);
    }

    @Test void aToolWearsAsInTheHand() {
        assertEquals(1, put("IRON_HOE#d=10", 1));
        pass(20);
        assertEquals("FARMLAND", world.material(AT));
        assertEquals("IRON_HOE#d=11", at(0));
        pass(10);
        assertEquals(DeviceState.NO_INPUT, d.state); // ya está labrada
        world.blocks.put(AT, "DIRT");
        d.inventory.extract(0, 1, false);
        put("IRON_HOE#d=10#e=minecraft/unbreaking,3", 1);
        luck = 0.25; // gasta uno de cada cuatro usos
        pass(20);
        assertEquals("IRON_HOE#d=10#e=minecraft/unbreaking,3", at(0));
        world.blocks.put(AT, "DIRT");
        luck = 0.24;
        pass(20);
        assertEquals("IRON_HOE#e=minecraft/unbreaking,3#d=11", at(0));
    }

    @Test void itNeverBreaksTheTool() {
        put("IRON_HOE#d=398", 1); // de 400: queda un uso antes del último
        pass(20);
        assertEquals("IRON_HOE#d=399", at(0));
        world.blocks.put(AT, "DIRT");
        pass(20);
        assertEquals(DeviceState.NO_INPUT, d.state);
        assertEquals("DIRT", world.material(AT));
        assertEquals(1, world.events);
    }

    @Test void itemsAreSpentAndTheRestComesOut() {
        put("GLASS_BOTTLE", 2);
        world.blocks.put(AT, "BEEHIVE");
        world.honey = 5;
        pass(20);
        assertEquals("GLASS_BOTTLE", at(0));
        assertEquals("HONEY_BOTTLE", out(0));
        assertEquals(0, world.honey);
        world.honey = 5;
        d.inventory.extract(6, 1, false);
        fillOutput();
        pass(20);
        assertEquals(DeviceState.OUTPUT_FULL, d.state); // antes de tocar la colmena
        assertEquals(5, world.honey);
        assertEquals(1, world.events);
    }

    @Test void boneMealThatDoesNothingIsKept() {
        put("BONE_MEAL", 3);
        world.fertile = false;
        world.blocks.put(AT, "WHEAT");
        pass(20);
        for (int i = 0; i < 15; i++) pass(10);
        assertEquals("BONE_MEAL x3", at(0));
        assertEquals(1, world.events);
        assertEquals(DeviceState.NO_INPUT, d.state);
        world.fertile = true;
        world.blocks.put(AT, "OAK_SAPLING"); // otro bloque: no espera
        pass(20);
        assertEquals("BONE_MEAL x2", at(0));
    }

    @Test void aCancelledChangeSpendsNothing() {
        put("IRON_HOE#d=10", 1);
        world.cancelled = true;
        pass(20);
        pass(10);
        assertEquals("IRON_HOE#d=10", at(0));
        assertEquals("DIRT", world.material(AT));
        assertEquals(DeviceState.LOCKED, d.state);
    }

    @Test void itsOwnDevicesAreNotCopper() {
        put("IRON_AXE#d=10", 1);
        world.blocks.put(AT, "WAXED_COPPER_GRATE");
        devices.add(AT);
        pass(20);
        assertEquals(DeviceState.NO_INPUT, d.state);
        assertEquals(0, world.events);
    }

    @Test void whatItAccepts() {
        assertEquals(0, put("STONE", 1));
        assertEquals(0, put("BONE_MEAL#renombrado", 1));
        assertEquals(0, put("IRON_PICKAXE#d=10", 1));
        assertEquals(1, put("IRON_AXE#d=10#pdc", 1));
        place(", foreign-items: false, actions: [strip]");
        assertEquals(0, put("IRON_AXE#d=10#pdc", 1));
        assertEquals(1, put("IRON_AXE#d=10", 1));
        assertEquals(0, put("HONEYCOMB", 1));
    }
}
