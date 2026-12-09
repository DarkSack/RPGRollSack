package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonBounds;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonInstanceSpec;
import com.sack.rpgroll.dungeons.core.DungeonObjective;
import com.sack.rpgroll.dungeons.core.DungeonObjectiveType;
import com.sack.rpgroll.dungeons.core.DungeonRoomType;
import com.sack.rpgroll.dungeons.engine.DungeonEngine.EnterResult;
import com.sack.rpgroll.dungeons.instance.InstanceManager;
import com.sack.rpgroll.dungeons.instance.InstancesConfig;
import com.sack.rpgroll.dungeons.instance.PlotBuilder;
import com.sack.rpgroll.dungeons.instance.PlotRegistry;
import com.sack.rpgroll.dungeons.instance.PlotState;
import com.sack.rpgroll.dungeons.instance.SessionRecordStore;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntConsumer;

import static com.sack.rpgroll.dungeons.engine.EngineFixture.room;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

class InstanceManagerTest {

    @TempDir
    Path dir;

    private final EngineFixture fx = new EngineFixture();
    private final Map<Integer, Runnable> pending = new HashMap<>();
    private final Map<Integer, IntConsumer> progress = new HashMap<>();
    private boolean instant = true;
    private int builds;
    private PlotRegistry plots;
    private InstanceManager manager;

    @BeforeEach
    void setUp() {
        fx.engine.useTemplates(name -> Optional.of(new int[] { 21, 21, 21 }), 1024);
        InstancesConfig config = InstancesConfig.from(null);
        plots = new PlotRegistry(dir.resolve("plots.yml"), config);
        PlotBuilder builder = (plot, def, percent, done) -> {
            builds++;
            progress.put(plot.index(), percent);
            if (instant) {
                done.run();
            } else {
                pending.put(plot.index(), done);
            }
        };
        manager = new InstanceManager(fx.plugin, fx.engine, plots, builder, config, fx.instanceWorld, fx.lang,
                new SessionRecordStore(dir.resolve("sessions")), () -> fx.now);
    }

    @AfterEach
    void tearDown() {
        fx.close();
    }

    private DungeonDefinition crypt(int maxInstances) {
        return crypt(maxInstances, 0);
    }

    private DungeonDefinition crypt(int maxInstances, long timeLimitMillis) {
        EngineFixture.Dungeon dungeon = fx.dungeon(room(DungeonRoomType.PUZZLE, null, List.of(new DungeonObjective(
                DungeonObjectiveType.ACTIVATE_MECHANISM, "", 1, Map.of("x", "1", "y", "2", "z", "3")))));
        dungeon.bounds = new DungeonBounds("world", -10, 60, -10, 10, 80, 10);
        dungeon.instance = new DungeonInstanceSpec("instanced", "crypt.nbt", timeLimitMillis, maxInstances);
        return dungeon.build();
    }

    @Test
    void twoTeamsGetTwoPlots() {
        DungeonDefinition def = crypt(0);
        Player a = fx.player();
        Player b = fx.player();

        assertEquals(EnterResult.OK_BUILDING, fx.enter(def, a));
        assertEquals(EnterResult.OK_BUILDING, fx.enter(def, b));

        assertEquals(2, fx.engine.sessionsOf("crypt").size());
        assertNotEquals(a.getLocation().getX(), b.getLocation().getX());
        assertSame(fx.instanceWorld, b.getLocation().getWorld());
    }

    @Test
    void queuesWhenNoPlotFree() {
        DungeonDefinition def = crypt(1);
        fx.enter(def, fx.player());

        assertEquals(EnterResult.OK_QUEUED, fx.enter(def, fx.player()));
        assertEquals(1, fx.engine.sessionsOf("crypt").size());
    }

    @Test
    void releasePromotesQueue() {
        DungeonDefinition def = crypt(1);
        Player a = fx.player();
        Player b = fx.player();
        fx.enter(def, a);
        double plotX = a.getLocation().getX();
        fx.enter(def, b);

        fx.engine.abandon(fx.engine.findSessionByPlayer(a.getUniqueId()).orElseThrow(), def);

        assertEquals(1, fx.engine.sessionsOf("crypt").size());
        assertEquals(plotX, b.getLocation().getX());
        assertEquals(PlotState.IN_USE, plots.get(0).orElseThrow().state());
    }

    @Test
    void enteringTwiceWhileBuildingIsRefused() {
        instant = false;
        DungeonDefinition def = crypt(0);
        Player a = fx.player();
        fx.enter(def, a);

        assertEquals(EnterResult.ALREADY_RUNNING, fx.enter(def, a));
        assertEquals(1, plots.all().size());
    }

    @Test
    void progressShownWhileBuilding() {
        instant = false;
        DungeonDefinition def = crypt(0);
        Player a = fx.player();
        fx.enter(def, a);

        progress.get(0).accept(40);

        ArgumentCaptor<BossBar> bar = ArgumentCaptor.forClass(BossBar.class);
        verify(a).showBossBar(bar.capture());
        assertEquals(0.4f, bar.getValue().progress(), 0.001f);
        assertEquals(PlotState.BUILDING, plots.get(0).orElseThrow().state());

        pending.get(0).run();

        verify(a).hideBossBar(bar.getValue());
        assertEquals(PlotState.IN_USE, plots.get(0).orElseThrow().state());
    }

    @Test
    void leaderQuitsWhileBuilding() {
        instant = false;
        DungeonDefinition def = crypt(0);
        Player leader = fx.player();
        Player other = fx.player();
        fx.engine.tryEnter(fx.team(leader, other), def, def.difficulties().get(0).id());

        fx.quit(leader);
        pending.get(0).run();

        DungeonSession session = fx.session(def);
        assertEquals(java.util.Set.of(leader.getUniqueId(), other.getUniqueId()),
                java.util.Set.copyOf(session.partyMemberIds()));
        assertTrue(session.isAway(leader.getUniqueId()));
        assertEquals(List.of(other.getUniqueId()), session.presentMembers());
        assertEquals(PlotState.IN_USE, plots.get(0).orElseThrow().state());
        assertEquals(session.id(), plots.get(0).orElseThrow().sessionId());
    }

    @Test
    void nobodyLeftWhenBuiltFreesThePlot() {
        instant = false;
        DungeonDefinition def = crypt(0);
        Player a = fx.player();
        fx.enter(def, a);

        fx.quit(a);
        pending.get(0).run();

        assertNull(fx.session(def));
        assertEquals(PlotState.FREE, plots.get(0).orElseThrow().state());
    }

    // ============ Suspender y retomar ============

    private void disconnect(Player player) {
        fx.engine.onQuit(player);
        fx.quit(player);
    }

    private DungeonDefinition twoRooms() {
        EngineFixture.Dungeon dungeon = fx.dungeon(
                room(DungeonRoomType.PUZZLE, null, List.of(new DungeonObjective(DungeonObjectiveType.ACTIVATE_MECHANISM,
                        "", 1, Map.of()))),
                room(DungeonRoomType.PUZZLE, null, List.of(new DungeonObjective(DungeonObjectiveType.ACTIVATE_MECHANISM,
                        "", 2, Map.of()))));
        dungeon.bounds = new DungeonBounds("world", -10, 60, -10, 10, 80, 10);
        dungeon.instance = new DungeonInstanceSpec("instanced", "crypt.nbt", 0, 0);
        return dungeon.build();
    }

    @Test
    void shutdownSuspendsInstancedAndAbandonsFixed() throws Exception {
        DungeonDefinition instanced = crypt(0);
        EngineFixture.Dungeon fixedDungeon = fx.dungeon(room(DungeonRoomType.PUZZLE, null, List.of(
                new DungeonObjective(DungeonObjectiveType.ACTIVATE_MECHANISM, "", 1, Map.of()))));
        fixedDungeon.id = "keep";
        DungeonDefinition fixed = fixedDungeon.build();
        Player a = fx.player();
        Player b = fx.player();
        fx.enter(instanced, a);
        fx.enter(fixed, b);
        DungeonSession fixedSession = fx.engine.findSessionByPlayer(b.getUniqueId()).orElseThrow();

        fx.engine.shutdown();

        assertEquals(PlotState.RESERVED, plots.get(0).orElseThrow().state());
        assertEquals(1, new SessionRecordStore(dir.resolve("sessions")).loadAll().size());
        assertEquals(DungeonSessionState.ABANDONED, fixedSession.state());
        assertEquals(500, a.getLocation().getX());
        assertTrue(fx.engine.getActiveSessions().isEmpty());
    }

    @Test
    void resumeStartsAtCheckpointWithRetriesAndLives() {
        DungeonDefinition def = twoRooms();
        Player a = fx.player();
        fx.enter(def, a);
        DungeonSession first = fx.session(def);
        fx.engine.progressObjective(first, def, DungeonObjectiveType.ACTIVATE_MECHANISM, Map.of(), 1);
        assertEquals(1, first.checkpointRoomIndex());
        first.incrementRetries();
        first.incrementRetries();
        first.setSharedLivesRemaining(3);

        disconnect(a);
        assertNull(fx.session(def));
        assertEquals(PlotState.RESERVED, plots.get(0).orElseThrow().state());

        fx.join(a);
        assertTrue(manager.tryResume(a));

        DungeonSession resumed = fx.session(def);
        assertEquals(1, resumed.currentRoomIndex());
        assertEquals(2, resumed.retriesUsed());
        assertEquals(3, resumed.sharedLivesRemaining());
        assertEquals(PlotState.IN_USE, plots.get(0).orElseThrow().state());
        assertEquals(resumed.id(), plots.get(0).orElseThrow().sessionId());
        assertTrue(new SessionRecordStore(dir.resolve("sessions")).loadAll().stream()
                .noneMatch(r -> r.sessionId().equals(first.id())));
    }

    @Test
    void secondMemberJoinsResumedRun() {
        DungeonDefinition def = crypt(0);
        Player a = fx.player();
        Player b = fx.player();
        fx.engine.tryEnter(fx.team(a, b), def, def.difficulties().get(0).id());
        disconnect(a);
        disconnect(b);

        fx.join(a);
        manager.tryResume(a);
        DungeonSession resumed = fx.session(def);
        assertTrue(resumed.isAway(b.getUniqueId()));

        fx.join(b);
        assertFalse(manager.tryResume(b));
        fx.engine.onRejoin(b);

        assertFalse(resumed.isAway(b.getUniqueId()));
        assertSame(fx.instanceWorld, b.getLocation().getWorld());
    }

    @Test
    void timeLimitPausedWhileSuspended() {
        DungeonDefinition def = crypt(0);
        Player a = fx.player();
        fx.enter(def, a);
        fx.now += 10_000;
        disconnect(a);

        fx.now += 100_000;
        fx.join(a);
        manager.tryResume(a);

        assertEquals(10_000, fx.session(def).elapsedMillis());
    }

    @Test
    void anExpiredRunFreesItsPlot() {
        DungeonDefinition def = crypt(0);
        Player a = fx.player();
        fx.enter(def, a);
        disconnect(a);

        fx.now += 30 * 60_000;
        manager.tick();

        assertEquals(PlotState.FREE, plots.get(0).orElseThrow().state());
        assertTrue(new SessionRecordStore(dir.resolve("sessions")).loadAll().isEmpty());
        fx.join(a);
        assertFalse(manager.tryResume(a));
    }

    // ============ Temporizador, reinicio y reset ============

    @Test
    void timeLimitFailsRun() {
        DungeonDefinition def = crypt(0, 60_000);
        Player a = fx.player();
        fx.enter(def, a);
        DungeonSession session = fx.session(def);

        fx.seconds(59);
        assertSame(session, fx.session(def));
        fx.seconds(1);

        assertNull(fx.session(def));
        assertEquals(DungeonSessionState.FAILED, session.state());
        assertEquals(PlotState.FREE, plots.get(0).orElseThrow().state());
        // Banco: sin aviso, el jugador salía de la mazmorra sin saber por qué.
        verify(fx.lang).send(a, "engine.instance.time_up");
    }

    @Test
    void barShowsRemaining() {
        DungeonDefinition def = crypt(0, 60_000);
        Player a = fx.player();
        fx.enter(def, a);

        fx.seconds(15);

        ArgumentCaptor<BossBar> bar = ArgumentCaptor.forClass(BossBar.class);
        verify(a, atLeastOnce()).showBossBar(bar.capture());
        assertEquals(0.75f, bar.getValue().progress(), 0.001f);
    }

    @Test
    void restartByLeaderRebuildsAndGoesToRoomZero() {
        DungeonDefinition def = twoRooms();
        Player a = fx.player();
        fx.enter(def, a);
        DungeonSession session = fx.session(def);
        fx.engine.progressObjective(session, def, DungeonObjectiveType.ACTIVATE_MECHANISM, Map.of(), 1);
        assertEquals(1, session.currentRoomIndex());

        assertEquals(InstanceManager.RestartResult.OK, manager.restart(a));

        assertSame(session, fx.session(def));
        assertEquals(0, session.currentRoomIndex());
        assertEquals(0, session.retriesUsed());
        assertEquals(2, builds);
        assertEquals(PlotState.IN_USE, plots.get(0).orElseThrow().state());
    }

    @Test
    void restartWaitsForTheRebuild() {
        DungeonDefinition def = twoRooms();
        Player a = fx.player();
        fx.enter(def, a);
        DungeonSession session = fx.session(def);
        fx.engine.progressObjective(session, def, DungeonObjectiveType.ACTIVATE_MECHANISM, Map.of(), 1);
        instant = false;

        manager.restart(a);
        assertEquals(PlotState.BUILDING, plots.get(0).orElseThrow().state());
        assertEquals(InstanceManager.RestartResult.BUSY, manager.restart(a));
        pending.get(0).run();

        assertEquals(0, session.currentRoomIndex());
    }

    @Test
    void restartByMemberRejected() {
        DungeonDefinition def = crypt(0);
        Player leader = fx.player();
        Player member = fx.player();
        fx.engine.tryEnter(fx.team(leader, member), def, def.difficulties().get(0).id());

        assertEquals(InstanceManager.RestartResult.NOT_LEADER, manager.restart(member));
        assertEquals(InstanceManager.RestartResult.NOT_IN_RUN, manager.restart(fx.player()));
    }

    @Test
    void restartOfAFixedDungeonIsRejected() {
        EngineFixture.Dungeon fixed = fx.dungeon(room(DungeonRoomType.PUZZLE, null, List.of(
                new DungeonObjective(DungeonObjectiveType.ACTIVATE_MECHANISM, "", 1, Map.of()))));
        fixed.id = "keep";
        Player a = fx.player();
        fx.enter(fixed.build(), a);

        assertEquals(InstanceManager.RestartResult.NOT_INSTANCED, manager.restart(a));
    }

    @Test
    void resetAllFreesPlotsAndReturnsPlayers() {
        DungeonDefinition def = crypt(0);
        Player a = fx.player();
        Player b = fx.player();
        fx.enter(def, a);
        fx.enter(def, b);

        assertEquals(2, manager.reset("all"));

        assertTrue(fx.engine.sessionsOf("crypt").isEmpty());
        assertTrue(plots.all().stream().allMatch(p -> p.state() == PlotState.FREE));
        assertEquals(500, a.getLocation().getX());
        assertEquals(500, b.getLocation().getX());
    }

    @Test
    void resetAlsoDropsSuspendedRuns() {
        DungeonDefinition def = crypt(0);
        Player a = fx.player();
        fx.enter(def, a);
        disconnect(a);

        assertEquals(1, manager.reset("crypt"));
        assertEquals(0, manager.reset("crypt"));

        assertEquals(PlotState.FREE, plots.get(0).orElseThrow().state());
        fx.join(a);
        assertFalse(manager.tryResume(a));
    }

    @Test
    void resetBySessionId() {
        DungeonDefinition def = crypt(0);
        Player a = fx.player();
        Player b = fx.player();
        fx.enter(def, a);
        fx.enter(def, b);
        DungeonSession first = fx.engine.findSessionByPlayer(a.getUniqueId()).orElseThrow();

        assertEquals(1, manager.reset(first.id().toString()));

        assertEquals(1, fx.engine.sessionsOf("crypt").size());
        assertTrue(fx.engine.findSessionByPlayer(b.getUniqueId()).isPresent());
    }
}
