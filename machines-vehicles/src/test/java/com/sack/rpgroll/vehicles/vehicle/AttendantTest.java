package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.vehicles.store.VehicleRow;
import com.sack.rpgroll.vehicles.vehicle.Attendant.Chore;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AttendantTest {
    /** on, power, busy, waiting, made, canLoad, canUnload */
    @Test void choosesWhatThePlantNeedsFirst() {
        assertEquals(Chore.LOAD, Attendant.pick(false, true, false, 0, 0, true, false), "vacía y apagada: primero material");
        assertEquals(Chore.START, Attendant.pick(false, true, false, 5, 0, true, false), "con material y apagada");
        assertEquals(Chore.LOAD, Attendant.pick(false, false, false, 5, 0, true, false), "sin energía no se enciende");
        assertEquals(Chore.UNLOAD, Attendant.pick(true, true, true, 64, 32, true, true), "medio lote hecho");
        assertEquals(Chore.UNLOAD, Attendant.pick(true, true, false, 0, 1, true, true), "parada, se lleva hasta lo último");
        assertEquals(Chore.LOAD, Attendant.pick(true, true, true, 31, 5, true, true), "trabajando y con poco");
        assertEquals(Chore.LOAD, Attendant.pick(true, true, false, 64, 0, true, false), "parada con algo: le falta el otro ingrediente");
    }

    @Test void waitsWhenNothingIsWorthATrip() {
        assertNull(Attendant.pick(true, true, true, 32, 5, true, true), "trabajando y surtida");
        assertNull(Attendant.pick(true, true, false, 0, 0, false, false), "sin material en el cofre");
        assertNull(Attendant.pick(false, false, false, 64, 0, false, false), "sin energía ni nada que llevar");
    }

    @Test void chestsSurviveBeingSaved() {
        BlockPos in = new BlockPos("w", -3, 64, 7), out = new BlockPos("w", 5, -60, -9);
        String both = VehicleRow.chests(in, out), one = VehicleRow.chests(null, out);
        assertEquals(in, VehicleRow.chest(both, 0, "w"));
        assertEquals(out, VehicleRow.chest(both, 1, "w"));
        assertNull(VehicleRow.chest(one, 0, "w"));
        assertEquals(out, VehicleRow.chest(one, 1, "w"));
        assertNull(VehicleRow.chests(null, null));
        assertNull(VehicleRow.chest(null, 0, "w"));
        assertNull(VehicleRow.chest(both, 0, null), "guardado como ítem");
    }
}
