package com.sack.rpgroll.structures.workbench;

import com.sack.rpgroll.structures.storage.WorkbenchRecord;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BenchPilotsTest {
    private static WorkbenchRecord bench() {
        return new WorkbenchRecord(UUID.randomUUID(), UUID.randomUUID(), "world", 0, 64, 0,
                WorkbenchTier.CONSTRUCTOR, 1, false, 0);
    }

    @Test void keyIsTheLowercaseStateName() {
        assertEquals(List.of("idle", "waiting_materials", "ready", "building", "paused", "completed", "error"),
                java.util.Arrays.stream(WorkbenchState.values()).map(BenchPilots::key).toList());
    }

    @Test void showsOnlyWhenTheStateChanges() {
        WorkbenchRecord a = bench();
        Map<UUID, WorkbenchState> states = new HashMap<>(Map.of(a.id(), WorkbenchState.READY));
        List<String> shown = new ArrayList<>();
        BenchPilots pilots = new BenchPilots(() -> List.of(a), states::get, (r, s) -> shown.add(r.id() + "=" + s));

        pilots.tick();
        pilots.tick();
        assertEquals(List.of(a.id() + "=READY"), shown);

        states.put(a.id(), WorkbenchState.BUILDING);
        pilots.tick();
        assertEquals(List.of(a.id() + "=READY", a.id() + "=BUILDING"), shown);
    }

    @Test void forgetsBenchesThatAreNoLongerLoaded() {
        WorkbenchRecord a = bench();
        List<WorkbenchRecord> loaded = new ArrayList<>(List.of(a));
        List<WorkbenchState> shown = new ArrayList<>();
        BenchPilots pilots = new BenchPilots(() -> loaded, id -> WorkbenchState.IDLE, (r, s) -> shown.add(s));

        pilots.tick();
        loaded.clear();
        pilots.tick();
        loaded.add(a);
        pilots.tick(); // vuelve a cargarse: se repinta aunque el estado sea el mismo
        assertEquals(List.of(WorkbenchState.IDLE, WorkbenchState.IDLE), shown);
    }
}
