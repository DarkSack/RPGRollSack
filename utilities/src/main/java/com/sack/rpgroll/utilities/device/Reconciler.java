package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.device.ChunkMarkers.Marker;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Qué hacer con un chunk recién cargado, a partir de sus filas en la base, sus marcadores y sus portadores. Función
 * pura: quien la llama mira el mundo y aplica el plan.
 */
public final class Reconciler {
    private Reconciler() {
    }

    /**
     * {@code recreateRows} son candidatos a reclamar (ver {@link DeviceRepository#claim}): la fila puede faltar del
     * todo, estar en forma de ítem o estar en otra posición (una copia).
     */
    public record ReconcilePlan(List<DeviceRow> activate, List<DeviceRow> markBroken,
            Map<BlockPos, Marker> recreateRows, List<BlockPos> dropMarkers) {
    }

    /**
     * Fila con portador: activar (si falta el marcador, quien aplica lo repone). Fila sin portador: rota. Marcador
     * con portador y sin fila en su posición: reclamar. Marcador sin portador ni fila: quitarlo. En una posición con
     * fila manda la fila: su marcador no cuenta. Un portador sin marcador ni fila es un bloque vanilla: no aparece.
     */
    public static ReconcilePlan plan(Map<BlockPos, Marker> markers, List<DeviceRow> rows,
            Predicate<BlockPos> carrierPresent) {
        List<DeviceRow> activate = new ArrayList<>();
        List<DeviceRow> markBroken = new ArrayList<>();
        Map<BlockPos, Marker> recreate = new HashMap<>();
        List<BlockPos> drop = new ArrayList<>();
        Set<BlockPos> withRow = new HashSet<>();
        for (DeviceRow r : rows) {
            withRow.add(r.pos());
            (carrierPresent.test(r.pos()) ? activate : markBroken).add(r);
        }
        markers.forEach((p, m) -> {
            if (withRow.contains(p)) {
                return;
            }
            if (carrierPresent.test(p)) {
                recreate.put(p, m);
            } else {
                drop.add(p);
            }
        });
        return new ReconcilePlan(activate, markBroken, recreate, drop);
    }
}
