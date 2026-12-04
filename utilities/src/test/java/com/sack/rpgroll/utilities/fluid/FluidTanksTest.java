package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.device.DeviceRow.FluidAmount;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.sack.rpgroll.utilities.api.FluidRole.*;
import static org.junit.jupiter.api.Assertions.*;

class FluidTanksTest {
    private static FluidTanks tanks(TankSpec... specs) {
        return new FluidTanks(List.of(specs), (i, f) -> !f.equals("tar"));
    }

    @Test void fillGoesToSameFluidThenEmpty() {
        FluidTanks t = tanks(new TankSpec(INPUT, 1000), new TankSpec(INPUT, 1000), new TankSpec(OUTPUT, 1000));
        assertEquals(300, t.fill("water", 300, false));
        assertEquals(400, t.fill("lava", 400, false));
        assertEquals(500, t.fill("water", 500, false));
        assertEquals("water", t.fluid(0));
        assertEquals(800, t.amount(0));
        assertEquals("lava", t.fluid(1));
        assertEquals(400, t.amount(1));
        assertNull(t.fluid(2)); // la salida no se llena con fill
        assertEquals(200, t.fill("water", 900, false)); // solo cabe hasta 1000; no hay otro depósito libre
        assertEquals(0, t.fill("fuel", 10, false));
        assertTrue(t.changed());
    }

    /** Si el agua llena un depósito y sigue en el otro, la lava ya no entra y la extrusora se queda parada. */
    @Test void fullTankDoesNotSpillIntoTheNextInput() {
        FluidTanks t = tanks(new TankSpec(INPUT, 1000), new TankSpec(INPUT, 1000));
        assertEquals(1000, t.fill("water", 5000, false));
        assertEquals(0, t.fill("water", 500, true));
        assertEquals(0, t.fill("water", 500, false));
        assertNull(t.fluid(1));
        assertEquals(1000, t.fill("lava", 1000, false));
    }

    @Test void clickedTankRefusesWhatAnotherInputAlreadyHas() {
        FluidTanks t = tanks(new TankSpec(INPUT, 2000), new TankSpec(INPUT, 2000));
        assertEquals(1000, t.fillTank(0, "water", 1000, false));
        assertEquals(0, t.fillTank(1, "water", 1000, false));
        assertEquals(1000, t.fillTank(1, "lava", 1000, false));
        assertEquals(1000, t.fillTank(0, "water", 1000, false));
    }

    /** Una salida sí se reparte: lo que hace la máquina no puede quedarse sin sitio habiendo un depósito vacío. */
    @Test void outputsStillSpreadOverSeveralTanks() {
        FluidTanks t = tanks(new TankSpec(OUTPUT, 1000), new TankSpec(OUTPUT, 1000));
        assertTrue(t.fillOutputs(Map.of("water", 1500L)));
        assertEquals(1000, t.amount(0));
        assertEquals(500, t.amount(1));
    }

    @Test void simulateChangesNothing() {
        FluidTanks t = tanks(new TankSpec(INPUT, 1000));
        assertEquals(1000, t.fill("water", 5000, true));
        assertNull(t.fluid(0));
        assertFalse(t.changed());
        t.fill("water", 600, false);
        t.setChanged(false);
        assertEquals(600, t.drain(0, 900, true));
        assertEquals(600, t.amount(0));
        assertFalse(t.changed());
    }

    @Test void refusedFluidDoesNotEnterAnEmptyTank() {
        FluidTanks t = tanks(new TankSpec(INPUT, 1000));
        assertEquals(0, t.fill("tar", 100, false));
        assertNull(t.fluid(0));
    }

    @Test void drainNeverGoesNegative() {
        FluidTanks t = tanks(new TankSpec(BUFFER, 1000));
        t.fill("water", 300, false);
        assertEquals(300, t.drain(0, 1000, false));
        assertEquals(0, t.amount(0));
        assertNull(t.fluid(0)); // vacío: sin fluido, ya admite otro
        assertEquals(0, t.drain(0, 10, false));
        assertEquals(0, t.drain(0, -5, false));
        assertEquals(0, t.fill("water", -5, false));
        assertEquals(100, t.fill("lava", 100, false));
    }

    @Test void overCapacityOnlyDrains() {
        FluidTanks t = tanks(new TankSpec(BUFFER, 1000));
        t.load(Map.of(0, new FluidAmount("water", 1500)));
        assertEquals(1500, t.amount(0));
        assertEquals(0, t.fill("water", 100, false));
        assertEquals(400, t.drain(0, 400, false));
        assertEquals(0, t.fill("water", 100, false)); // 1100: sigue por encima
        t.drain(0, 200, false);
        assertEquals(100, t.fill("water", 500, false));
    }

    @Test void hiddenTankRefusesEverything() {
        FluidTanks t = tanks(new TankSpec(INPUT, 0), new TankSpec(INPUT, 1000));
        t.load(Map.of(0, new FluidAmount("water", 700)));
        assertEquals(0, t.capacity(0));
        assertEquals(0, t.drain(0, 100, false));
        assertEquals(500, t.fill("water", 500, false));
        assertEquals(700, t.amount(0)); // fue al 1, no al escondido
        assertEquals(500, t.amount(1));
    }

    @Test void unknownFluidInTankIsKept() {
        FluidTanks t = tanks(new TankSpec(BUFFER, 1000));
        t.load(Map.of(0, new FluidAmount("tar", 250), 5, new FluidAmount("lava", 30)));
        assertEquals(Map.of(0, new FluidAmount("tar", 250), 5, new FluidAmount("lava", 30)), t.snapshot());
        assertEquals(1, t.size());
        assertEquals(0, t.capacity(5));
        assertEquals(0, t.drain(5, 10, false)); // fuera de los depósitos que tiene: escondido
        assertFalse(t.changed());
    }

    @Test void snapshotLeavesOutEmptyTanks() {
        FluidTanks t = tanks(new TankSpec(BUFFER, 1000), new TankSpec(BUFFER, 1000));
        t.fill("water", 10, false);
        assertEquals(Map.of(0, new FluidAmount("water", 10)), t.snapshot());
    }
}
