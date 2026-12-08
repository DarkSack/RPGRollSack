package com.sack.rpgroll.dungeons.instance;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlotRegistryTest {

    @TempDir
    Path dir;

    private static final int[] SMALL = { 100, 60, 100 };
    private static final int[] BIG = { 200, 80, 200 };

    private PlotRegistry registry(int maxInstances) {
        return new PlotRegistry(dir.resolve("plots.yml"),
                new InstancesConfig("rpgroll_instances", 1024, maxInstances, 20000, 300, 30, true));
    }

    @Test
    void newPlotsAreBuildingAndSpacedOut() {
        PlotRegistry plots = registry(8);

        Plot first = plots.allocate("ash", 0, SMALL, 20).orElseThrow();
        Plot second = plots.allocate("ash", 0, SMALL, 20).orElseThrow();

        assertEquals(PlotState.BUILDING, first.state());
        assertEquals(0, first.originX(1024));
        assertEquals(1024, second.originX(1024));
        assertEquals(0, second.originZ());
    }

    @Test
    void reusesFreePlotOfSameDungeonFirst() {
        PlotRegistry plots = registry(8);
        Plot ash = plots.allocate("ash", 0, SMALL, 20).orElseThrow();
        Plot den = plots.allocate("den", 0, SMALL, 20).orElseThrow();
        plots.release(ash.index());
        plots.release(den.index());

        assertEquals(den.index(), plots.allocate("den", 0, SMALL, 20).orElseThrow().index());
        assertEquals(ash.index(), plots.allocate("crypt", 0, SMALL, 20).orElseThrow().index());
    }

    @Test
    void respectsGlobalAndPerDungeonCaps() {
        PlotRegistry plots = registry(2);

        assertTrue(plots.allocate("ash", 1, SMALL, 20).isPresent());
        assertTrue(plots.allocate("ash", 1, SMALL, 20).isEmpty());
        assertTrue(plots.allocate("den", 0, SMALL, 20).isPresent());
        assertTrue(plots.allocate("crypt", 0, SMALL, 20).isEmpty());
    }

    @Test
    void previousBoxRemembersLargerDungeon() {
        PlotRegistry plots = registry(1);
        Plot big = plots.allocate("castle", 0, BIG, 10).orElseThrow();
        plots.release(big.index());

        Plot small = plots.allocate("ash", 0, SMALL, 20).orElseThrow();

        assertEquals(big.index(), small.index());
        assertArrayEquals(new int[] { 200, 80, 200, 10 }, plots.previousBox(small.index()));
        assertArrayEquals(new int[] { 100, 60, 100, 20 }, plots.get(small.index()).orElseThrow().box());
    }

    @Test
    void previousBoxCoversBothHeights() {
        PlotRegistry plots = registry(1);
        plots.release(plots.allocate("low", 0, new int[] { 10, 10, 10 }, 0).orElseThrow().index());

        Plot high = plots.allocate("high", 0, new int[] { 10, 10, 10 }, 100).orElseThrow();

        assertArrayEquals(new int[] { 10, 110, 10, 0 }, plots.previousBox(high.index()));
    }

    @Test
    void roundTripsPlotsFile() {
        PlotRegistry plots = registry(8);
        UUID session = UUID.randomUUID();
        Plot plot = plots.allocate("ash", 0, SMALL, 20).orElseThrow();
        plots.setState(plot.index(), PlotState.IN_USE, session);
        plots.save();

        List<Plot> loaded = registry(8).all();

        assertEquals(plots.all(), loaded);
        assertEquals(session, loaded.get(0).sessionId());
    }

    @Test
    void buildingPlotsRecoverOnStart() {
        PlotRegistry plots = registry(8);
        UUID suspended = UUID.randomUUID();
        Plot building = plots.allocate("ash", 0, SMALL, 20).orElseThrow();
        Plot inUse = plots.allocate("ash", 0, SMALL, 20).orElseThrow();
        Plot waiting = plots.allocate("ash", 0, SMALL, 20).orElseThrow();
        plots.setState(inUse.index(), PlotState.IN_USE, UUID.randomUUID());
        plots.setState(waiting.index(), PlotState.IN_USE, suspended);
        plots.save();

        PlotRegistry restarted = registry(8);
        restarted.recoverAfterStart(Set.of(suspended));

        assertEquals(PlotState.FREE, restarted.get(building.index()).orElseThrow().state());
        assertEquals(PlotState.FREE, restarted.get(inUse.index()).orElseThrow().state());
        assertNull(restarted.get(inUse.index()).orElseThrow().sessionId());
        assertEquals(PlotState.RESERVED, restarted.get(waiting.index()).orElseThrow().state());
        assertEquals(suspended, restarted.get(waiting.index()).orElseThrow().sessionId());
    }
}
