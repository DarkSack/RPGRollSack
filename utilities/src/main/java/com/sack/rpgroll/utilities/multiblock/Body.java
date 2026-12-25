package com.sack.rpgroll.utilities.multiblock;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.machine.MachineType;

/**
 * Lo que una máquina de varios bloques tiene de más.
 *
 * @param batch      operaciones por tanda sin mejoras
 * @param hidePieces si, montada, un modelo grande sustituye a las piezas
 */
public record Body(Pattern pattern, int batch, boolean hidePieces) {
    /** El de ese tipo; null si es de un solo bloque. */
    public static Body of(DeviceType type) {
        return type instanceof MachineType m ? m.body() : null;
    }
}
