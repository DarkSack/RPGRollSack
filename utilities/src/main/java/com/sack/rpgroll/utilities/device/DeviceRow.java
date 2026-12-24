package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Fila de u_device con su inventario (ranura -> bytes de la pila) y sus fluidos (depósito -> fluido y mB); null en
 * cualquiera de los dos = no se toca su guardado. {@code absorbed}: las entidades del mundo que ahora son parte de su
 * contenido (ver {@link Absorbed}).
 */
public record DeviceRow(UUID id, String type, BlockPos pos, UUID owner, String access, DeviceState state,
        String dataJson, boolean broken, Map<Integer, byte[]> inventory, Map<Integer, FluidAmount> fluids,
        List<UUID> absorbed) {

    public DeviceRow(UUID id, String type, BlockPos pos, UUID owner, String access, DeviceState state,
            String dataJson, boolean broken, Map<Integer, byte[]> inventory, Map<Integer, FluidAmount> fluids) {
        this(id, type, pos, owner, access, state, dataJson, broken, inventory, fluids, List.of());
    }

    /** Sin fluidos: no se tocan. */
    public DeviceRow(UUID id, String type, BlockPos pos, UUID owner, String access, DeviceState state,
            String dataJson, boolean broken, Map<Integer, byte[]> inventory) {
        this(id, type, pos, owner, access, state, dataJson, broken, inventory, null);
    }

    /** Lo que hay en un depósito. */
    public record FluidAmount(String fluid, long amount) { }
}
