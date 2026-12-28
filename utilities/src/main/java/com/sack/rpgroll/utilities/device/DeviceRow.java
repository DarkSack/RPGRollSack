package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Fila de u_device con su inventario (ranura -> bytes de la pila), sus fluidos (depósito -> fluido y mB) y sus
 * cantidades ({@link Bins}); null en cualquiera de los tres = no se toca su guardado. {@code absorbed}: las entidades del mundo que ahora son parte de su
 * contenido (ver {@link Absorbed}).
 */
public record DeviceRow(UUID id, String type, BlockPos pos, UUID owner, String access, DeviceState state,
        String dataJson, boolean broken, Map<Integer, byte[]> inventory, Map<Integer, FluidAmount> fluids,
        Map<Integer, BinAmount> bins, List<UUID> absorbed) {

    /** Sin cantidades: no se tocan. */
    public DeviceRow(UUID id, String type, BlockPos pos, UUID owner, String access, DeviceState state,
            String dataJson, boolean broken, Map<Integer, byte[]> inventory, Map<Integer, FluidAmount> fluids) {
        this(id, type, pos, owner, access, state, dataJson, broken, inventory, fluids, null, List.of());
    }

    /** Sin fluidos: no se tocan. */
    public DeviceRow(UUID id, String type, BlockPos pos, UUID owner, String access, DeviceState state,
            String dataJson, boolean broken, Map<Integer, byte[]> inventory) {
        this(id, type, pos, owner, access, state, dataJson, broken, inventory, null);
    }

    /** Lo que hay en un depósito. */
    public record FluidAmount(String fluid, long amount) { }

    /** Lo que hay en un compartimento: los bytes de una unidad y cuántas; a cero, está reservado para eso. */
    public record BinAmount(byte[] item, long amount) { }
}
