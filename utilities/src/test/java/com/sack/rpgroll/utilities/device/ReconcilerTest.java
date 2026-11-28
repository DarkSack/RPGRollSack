package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.ChunkMarkers.Marker;
import com.sack.rpgroll.utilities.device.Reconciler.ReconcilePlan;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** La función pura: qué hacer con filas, marcadores y portadores de un chunk recién cargado. */
class ReconcilerTest {
    final BlockPos p = new BlockPos("w", 5, 64, 3);
    final UUID id = UUID.randomUUID();
    final UUID owner = UUID.randomUUID();
    final DeviceRow row = new DeviceRow(id, "furnace", p, owner, "TRUSTED", DeviceState.OFF, "{}", false, Map.of());
    final Marker marker = new Marker(id, "furnace", owner);

    private static boolean empty(ReconcilePlan plan) {
        return plan.activate().isEmpty() && plan.markBroken().isEmpty() && plan.recreateRows().isEmpty()
                && plan.dropMarkers().isEmpty();
    }

    @Test void rowCarrierAndMarkerActivates() {
        ReconcilePlan plan = Reconciler.plan(Map.of(p, marker), List.of(row), x -> true);
        assertEquals(List.of(row), plan.activate());
        assertTrue(plan.markBroken().isEmpty() && plan.recreateRows().isEmpty() && plan.dropMarkers().isEmpty());
    }

    @Test void rowWithoutCarrierIsMarkedBroken() { // WorldEdit lo borró
        ReconcilePlan plan = Reconciler.plan(Map.of(p, marker), List.of(row), x -> false);
        assertEquals(List.of(row), plan.markBroken());
        assertTrue(plan.activate().isEmpty() && plan.recreateRows().isEmpty() && plan.dropMarkers().isEmpty());
    }

    @Test void markerAndCarrierWithoutRowRecreatesRow() { // apagado tras poner y antes de que la base confirmara
        ReconcilePlan plan = Reconciler.plan(Map.of(p, marker), List.of(), x -> true);
        assertEquals(Map.of(p, marker), plan.recreateRows());
        assertTrue(plan.activate().isEmpty() && plan.markBroken().isEmpty() && plan.dropMarkers().isEmpty());
    }

    @Test void markerWithoutCarrierOrRowIsDropped() {
        ReconcilePlan plan = Reconciler.plan(Map.of(p, marker), List.of(), x -> false);
        assertEquals(List.of(p), plan.dropMarkers());
        assertTrue(plan.activate().isEmpty() && plan.markBroken().isEmpty() && plan.recreateRows().isEmpty());
    }

    @Test void copiedCarrierWithoutMarkerIsInert() { // portador en el mundo, sin marcador ni fila → nada en el plan
        assertTrue(empty(Reconciler.plan(Map.of(), List.of(), x -> true)));
    }

    @Test void markerOfAnotherIdWhereARowLivesIsLeftToTheRow() {
        Marker other = new Marker(UUID.randomUUID(), "furnace", owner);
        ReconcilePlan plan = Reconciler.plan(Map.of(p, other), List.of(row), x -> true);
        assertEquals(List.of(row), plan.activate());
        assertTrue(plan.recreateRows().isEmpty() && plan.dropMarkers().isEmpty());
    }

    @Test void mixedChunkSortsEachPosition() {
        BlockPos q = new BlockPos("w", 6, 64, 3);
        BlockPos gone = new BlockPos("w", 7, 64, 3);
        Marker mq = new Marker(UUID.randomUUID(), "furnace", owner);
        Marker mg = new Marker(UUID.randomUUID(), "furnace", owner);
        Set<BlockPos> carriers = Set.of(p, q);
        ReconcilePlan plan = Reconciler.plan(Map.of(p, marker, q, mq, gone, mg), List.of(row), carriers::contains);
        assertEquals(List.of(row), plan.activate());
        assertEquals(Map.of(q, mq), plan.recreateRows());
        assertEquals(List.of(gone), plan.dropMarkers());
    }
}
