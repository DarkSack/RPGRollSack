package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;

import java.util.Map;
import java.util.UUID;

/** Fila de u_device con su inventario (ranura -> bytes de la pila); inventario null = no se toca el guardado. */
public record DeviceRow(UUID id, String type, BlockPos pos, UUID owner, String access, DeviceState state,
        String dataJson, boolean broken, Map<Integer, byte[]> inventory) {
}
