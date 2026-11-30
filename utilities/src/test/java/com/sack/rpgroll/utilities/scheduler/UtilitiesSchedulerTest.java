package com.sack.rpgroll.utilities.scheduler;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class UtilitiesSchedulerTest {
    long[] nano = {0};
    long[] game = {0};
    double[] mspt = {10};
    final AuditLog audit = mock(AuditLog.class);
    final List<Device> ticked = new ArrayList<>();
    UtilitiesScheduler sched;

    @BeforeEach void setUp() {
        sched = scheduler(1_000_000, 500);
    }

    private UtilitiesScheduler scheduler(long budget, int ops) {
        return new UtilitiesScheduler(() -> nano[0], () -> game[0], () -> mspt[0], budget, ops, audit,
                DegradeLevel.Thresholds.DEFAULTS);
    }

    /** Dispositivo cuyo tick anota quién fue y gasta {@code cost} ns. */
    private Device device(int interval, boolean essential, long cost) {
        DeviceType t = mock(DeviceType.class);
        when(t.tickInterval()).thenReturn(interval);
        when(t.essential()).thenReturn(essential);
        Device d = new Device(UUID.randomUUID(), t, new BlockPos("w", 0, 0, 0), UUID.randomUUID(), "PRIVATE",
                DeviceState.ON, new HashMap<>(), new DeviceInventory(0, null));
        doAnswer(i -> {
            ticked.add(d);
            nano[0] += cost;
            return null;
        }).when(t).tick(any(), anyLong());
        return d;
    }

    private Device device(int interval) {
        return device(interval, true, 0);
    }

    private void runAt(long gameTime) {
        game[0] = gameTime;
        sched.run();
    }

    @Test void ticksOnlyWhenIntervalElapsed() {
        Device d = device(10);
        sched.register(d);
        runAt(5);
        assertTrue(ticked.isEmpty());
        runAt(10);
        assertEquals(List.of(d), ticked);
        runAt(15);
        assertEquals(1, ticked.size());
    }

    @Test void passesElapsedTicksNotOne() {
        Device d = device(10);
        sched.register(d);
        runAt(25);
        verify(d.type).tick(d, 25L);
        assertEquals(25, d.lastTick);
    }

    @Test void stopsAtTimeBudgetAndResumesNextTickWhereItStopped() {
        sched = scheduler(10, 500);
        Device a = device(1, true, 6), b = device(1, true, 6), c = device(1, true, 6);
        sched.register(a);
        sched.register(b);
        sched.register(c);
        runAt(1);
        assertEquals(List.of(a, b), ticked); // c ya no cabe: 12 ns >= 10
        runAt(2);
        assertEquals(List.of(a, b, c, a), ticked); // sigue en c, luego a; b se queda sin turno
        assertEquals(2, sched.stats().ticksOverBudget());
    }

    @Test void stopsAtOpsBudget() {
        sched = scheduler(1_000_000, 2);
        Device a = device(1), b = device(1), c = device(1);
        sched.register(a);
        sched.register(b);
        sched.register(c);
        runAt(1);
        assertEquals(List.of(a, b), ticked);
        runAt(2);
        assertEquals(List.of(a, b, c, a), ticked);
    }

    @Test void sleepingDevicesAreSkippedUntilWoken() {
        Device d = device(1);
        sched.register(d);
        sched.sleep(d.id);
        runAt(5);
        assertTrue(ticked.isEmpty());
        assertEquals(new UtilitiesScheduler.Stats(0, 1, 0, 0), sched.stats());
        sched.wake(d.id);
        runAt(6);
        assertEquals(List.of(d), ticked);
    }

    @Test void exceptionInTickMarksErrorAndContinues() {
        Device bad = device(1), ok = device(1);
        doThrow(new IllegalStateException("boom")).when(bad.type).tick(any(), anyLong());
        sched.register(bad);
        sched.register(ok);
        runAt(1);
        assertEquals(DeviceState.ERROR, bad.state);
        assertTrue(bad.dirty);
        assertEquals(List.of(ok), ticked);
        verify(audit, times(1)).record(eq("-"), eq("device.tick.error"), eq(bad.id.toString()), anyString());
        runAt(2);
        verify(bad.type, times(1)).tick(any(), anyLong()); // fuera de la cola
        verify(audit, times(1)).record(anyString(), anyString(), anyString(), anyString());
        assertEquals(1, sched.stats().active());
    }

    @Test void slowDoublesIntervalAndPauseSkipsNonEssential() {
        Device d = device(10);
        sched.register(d);
        mspt[0] = 46; // SLOW
        runAt(10);
        assertEquals(DegradeLevel.SLOW, sched.level());
        assertTrue(ticked.isEmpty());
        runAt(20);
        assertEquals(List.of(d), ticked);

        Device optional = device(1, false, 0), essential = device(1, true, 0);
        sched.register(optional);
        sched.register(essential);
        ticked.clear();
        mspt[0] = 50; // PAUSE
        runAt(30);
        assertEquals(DegradeLevel.PAUSE, sched.level());
        assertFalse(ticked.contains(optional));
        assertTrue(ticked.contains(essential));
    }

    @Test void degradeNeedsHundredCalmTicksToRecover() {
        mspt[0] = 50;
        runAt(1);
        assertEquals(DegradeLevel.PAUSE, sched.level());
        mspt[0] = 10;
        for (int i = 0; i < 99; i++) {
            runAt(2 + i);
        }
        assertEquals(DegradeLevel.PAUSE, sched.level());
        runAt(200);
        assertEquals(DegradeLevel.NORMAL, sched.level());
    }

    @Test void calmCounterRestartsIfMsptSpikesAgain() {
        mspt[0] = 50;
        runAt(1);
        mspt[0] = 10;
        for (int i = 0; i < 60; i++) runAt(2 + i);
        mspt[0] = 50;
        runAt(100);
        mspt[0] = 10;
        for (int i = 0; i < 99; i++) runAt(101 + i);
        assertEquals(DegradeLevel.PAUSE, sched.level());
    }

    @Test void registerIsIdempotentById() {
        Device d = device(1);
        sched.register(d);
        sched.register(d);
        assertEquals(1, sched.stats().active());
        runAt(1);
        assertEquals(List.of(d), ticked);
    }

    @Test void unregisterRemovesFromQueue() {
        Device a = device(1), b = device(1);
        sched.register(a);
        sched.register(b);
        sched.unregister(a.id);
        runAt(1);
        assertEquals(List.of(b), ticked);
        assertEquals(1, sched.stats().active());
    }

    @Test void unregisterInsideTickIsSafe() {
        Device a = device(1), b = device(1);
        doAnswer(i -> {
            ticked.add(a);
            sched.unregister(b.id); // p. ej. una rotura desde dentro del tick
            return null;
        }).when(a.type).tick(any(), anyLong());
        sched.register(a);
        sched.register(b);
        runAt(1);
        assertEquals(List.of(a), ticked);
        assertEquals(1, sched.stats().active());
    }

    @Test void pausedOrErrorDevicesNeverEnter() {
        Device paused = device(1);
        paused.state = DeviceState.PAUSED;
        Device error = device(1);
        error.state = DeviceState.ERROR;
        sched.register(paused);
        sched.register(error);
        runAt(5);
        assertTrue(ticked.isEmpty());
        assertEquals(0, sched.stats().active());
    }

    @Test void readsGameTimeOncePerRun() {
        int[] reads = {0};
        sched = new UtilitiesScheduler(() -> nano[0], () -> { reads[0]++; return game[0]; }, () -> mspt[0],
                1_000_000, 500, audit, DegradeLevel.Thresholds.DEFAULTS);
        for (int i = 0; i < 3; i++) {
            sched.register(device(1));
        }
        reads[0] = 0;
        runAt(5);
        assertEquals(3, ticked.size());
        assertEquals(1, reads[0]);
    }
    // --- Fase 2: tareas de sistema ---

    @Test void systemTaskGetsElapsedSlowsInSlowAndRunsInPause() {
        List<Long> runs = new ArrayList<>();
        sched.addSystemTask("energy", 10, runs::add);
        runAt(5);
        assertTrue(runs.isEmpty());
        runAt(12);
        assertEquals(List.of(12L), runs);
        mspt[0] = 46; // SLOW: cada 20
        runAt(25);
        assertEquals(1, runs.size());
        runAt(32);
        assertEquals(List.of(12L, 20L), runs);
        mspt[0] = 50; // PAUSE: es esencial, sigue
        runAt(52);
        assertEquals(DegradeLevel.PAUSE, sched.level());
        assertEquals(List.of(12L, 20L, 20L), runs);
        assertEquals(0, sched.stats().active()); // no cuenta como dispositivo
    }

    @Test void systemTaskSharesTheOpsBudgetAndRoundRobin() {
        sched = scheduler(1_000_000, 1);
        List<Long> runs = new ArrayList<>();
        Device d = device(1);
        sched.register(d);
        sched.addSystemTask("energy", 1, runs::add);
        runAt(1);
        assertEquals(List.of(d), ticked); // una operación por tick: primero el dispositivo
        assertTrue(runs.isEmpty());
        runAt(2);
        assertEquals(List.of(2L), runs); // el siguiente tick sigue por la tarea
        assertEquals(1, ticked.size());
    }

    @Test void sameNameReplacesAndAFailureDoesNotStopIt() {
        List<Long> old = new ArrayList<>();
        sched.addSystemTask("energy", 5, old::add);
        int[] calls = {0};
        sched.addSystemTask("energy", 2, e -> {
            calls[0]++;
            throw new IllegalStateException("boom");
        });
        runAt(2);
        runAt(4);
        runAt(6);
        assertTrue(old.isEmpty());
        assertEquals(3, calls[0]);
        verify(audit, times(1)).record(eq("-"), eq("scheduler.task.error"), eq("energy"), anyString());
        assertThrows(IllegalArgumentException.class, () -> sched.addSystemTask("x", 0, e -> { }));
    }

    @Test void systemTaskSurvivesAnError() {
        int[] calls = {0};
        sched.addSystemTask("energy", 1, e -> {
            calls[0]++;
            throw new StackOverflowError("boom");
        });
        runAt(1);
        runAt(2);
        assertEquals(2, calls[0]);
        assertEquals(0, sched.stats().active());
        verify(audit, times(1)).record(eq("-"), eq("scheduler.task.error"), eq("energy"), anyString());
    }
}
