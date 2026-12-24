package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.machine.ItemMachineFixture;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FrontWorkTest extends ItemMachineFixture {
    private static final BlockPos NORTH = new BlockPos("w", 0, 64, -1);
    private static final BlockPos UP = new BlockPos("w", 0, 65, 0);
    private final FakeWorld world = new FakeWorld();
    private final List<BlockPos> done = new ArrayList<>();
    private DeviceState nothing;

    @BeforeEach void place() {
        place(TestBlocks.def("m", "{type: miner, tier: 2, ticks: 20, energy: 200}"), new FrontWork(world) {
            @Override protected Step work(DeviceView d, BlockPos at) {
                return nothing != null ? Step.wait(nothing) : Step.of(new Plan("x", 20, 200, () -> ask(d, at) && done.add(at)));
            }
            @Override protected boolean allowed(DeviceView d, BlockPos at) { return world.mayBreak(d.owner(), at); }
            @Override public boolean accepts(DeviceView d, int slot, ItemStack item) { return false; }
        });
    }

    private void pass(int ticks) {
        world.now += ticks;
        type.tick(d, ticks);
    }

    @Test void worksInFront() {
        pass(20);
        assertEquals(List.of(NORTH), done);
        assertEquals(DeviceState.PROCESSING, d.state);
        Front.set(d, 4);
        pass(20);
        assertEquals(List.of(NORTH, UP), done);
        assertEquals(4, world.asked); // una al empezar con cada bloque y otra justo antes de actuar
    }

    /** Girarla a medias no deja lo hecho para el bloque nuevo. */
    @Test void turningStartsAgain() {
        pass(10);
        Front.set(d, 4);
        pass(10);
        assertEquals(List.of(), done);
        pass(10);
        assertEquals(List.of(UP), done);
    }

    @Test void stopsWithoutItsOwner() {
        world.online = false;
        pass(20);
        assertEquals(DeviceState.LOCKED, d.state);
        assertEquals(0, world.asked);
    }

    @Test void redstoneStopsItAndItComesBack() {
        Redstone.cycle(d);
        assertEquals(Redstone.POWERED, Redstone.of(d));
        pass(20);
        assertEquals(DeviceState.OFF, d.state); // PAUSED es de un administrador y no vuelve sola
        world.powered = true;
        pass(20);
        assertEquals(1, done.size());
        Redstone.cycle(d);
        assertEquals(Redstone.UNPOWERED, Redstone.of(d));
        pass(20);
        assertEquals(DeviceState.OFF, d.state);
        world.powered = false;
        pass(20);
        assertEquals(2, done.size());
        Redstone.cycle(d);
        assertEquals(Redstone.ALWAYS, Redstone.of(d));
        assertNull(d.data("redstone"));
    }

    @Test void waitsForTheNeighbourChunk() {
        world.unloaded.add(NORTH);
        nothing = DeviceState.ERROR; // si llegara a mirar el bloque, se vería
        pass(20);
        assertEquals(DeviceState.NO_INPUT, d.state);
    }

    @Test void permissionIsRememberedForAWhile() {
        pass(10);
        pass(5);
        assertEquals(1, world.asked);
        nothing = DeviceState.NO_INPUT;
        pass(100);
        assertEquals(1, world.asked); // sin nada que hacer no se pregunta
        nothing = null;
        pass(5);
        assertEquals(2, world.asked);
    }

    @Test void aDeniedBlockIsLockedAndAskedLater() {
        world.locked.add(NORTH);
        long before = EnergySpec.stored(d);
        for (int i = 0; i < 20; i++) pass(10);
        assertEquals(DeviceState.LOCKED, d.state);
        assertEquals(1, world.asked);
        assertEquals(before, EnergySpec.stored(d));
        world.locked.clear();
        pass(10);
        assertEquals(DeviceState.PROCESSING, d.state);
    }

    /** El permiso se pierde mientras trabaja: no actúa, se dice y no insiste cada pasada. */
    @Test void aLateDenialSpendsNothing() {
        pass(10);
        world.locked.add(NORTH);
        pass(10);
        pass(10);
        assertEquals(List.of(), done);
        assertEquals(DeviceState.LOCKED, d.state);
        assertEquals(2, world.asked);
        for (int i = 0; i < 18; i++) pass(10);
        assertEquals(2, world.asked);
        pass(10);
        assertEquals(3, world.asked);
    }
}
