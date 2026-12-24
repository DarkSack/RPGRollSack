package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.machine.Faces.Mode;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FacesTest {
    private final Device d = new Device(UUID.randomUUID(), null, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE",
            DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));

    @Test void facesDefaultToInput() {
        for (int f = 0; f < 6; f++) assertEquals(Mode.IN, Faces.mode(d, f));
    }

    @Test void cycleGoesInOutOff() {
        Faces.cycle(d, 2);
        assertEquals(Mode.OUT, Faces.mode(d, 2));
        assertEquals("IIOIII", d.data("faces"));
        assertTrue(d.dirty);
        Faces.cycle(d, 2);
        assertEquals(Mode.OFF, Faces.mode(d, 2));
        assertEquals("IIXIII", d.data("faces"));
        Faces.cycle(d, 2);
        assertEquals(Mode.IN, Faces.mode(d, 2));
        Faces.cycle(d, 5);
        assertEquals("IIIIIO", d.data("faces"));
    }

    @Test void corruptFacesAreAllInput() {
        for (String bad : List.of("", "OOOOO", "OOOOOOO", "OOOOOZ", "oooooo")) {
            d.data("faces", bad);
            for (int f = 0; f < 6; f++) assertEquals(Mode.IN, Faces.mode(d, f), bad);
        }
        Faces.cycle(d, 0);
        assertEquals("OIIIII", d.data("faces"));
    }

    @Test void oppositeFollowsTheNeighbourOrder() {
        List<BlockPos> around = d.pos.neighbours();
        assertEquals(List.of(new BlockPos("w", 0, 64, -1), new BlockPos("w", 0, 64, 1), new BlockPos("w", 1, 64, 0),
                new BlockPos("w", -1, 64, 0), new BlockPos("w", 0, 65, 0), new BlockPos("w", 0, 63, 0)), around);
        for (int f = 0; f < 6; f++) assertEquals(d.pos, around.get(f).neighbours().get(Faces.opposite(f)));
    }

    @Test void anyWorkMachineHasFaces() {
        assertTrue(Faces.has(new BareMachine()));
        assertEquals(java.util.Set.of(2, 3, 4, 5, 6, 7, 8, 9, 10, 11), new BareMachine().hiddenSlots()); // dos entradas y nada más
        assertEquals(18, new BareMachine().inventorySize());
        assertFalse(new BareMachine().wet());
    }
}
