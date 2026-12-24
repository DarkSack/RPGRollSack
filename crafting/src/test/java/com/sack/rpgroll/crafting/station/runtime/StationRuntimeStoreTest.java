package com.sack.rpgroll.crafting.station.runtime;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StationRuntimeStoreTest {

    /** A una estación de 54 con algo en la casilla 40 se le dejan 27: la ventana sigue llegando hasta la 40. */
    @Test
    void aSmallerStationKeepsWhatItHeld() {
        assertEquals(27, StationRuntimeStore.sizeFor(27, -1));
        assertEquals(27, StationRuntimeStore.sizeFor(27, 26));
        assertEquals(45, StationRuntimeStore.sizeFor(27, 40));
        assertEquals(54, StationRuntimeStore.sizeFor(9, 53));
    }
}
