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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;

class InstanceManagerTest {

    @TempDir
    Path dir;

    private final EngineFixture fx = new EngineFixture();
    private final Map<Integer, Runnable> pending = new HashMap<>();
    private final Map<Integer, IntConsumer> progress = new HashMap<>();
    private boolean instant = true;
    private PlotRegistry plots;

    @BeforeEach
    void setUp() {
        fx.engine.useTemplates(name -> Optional.of(new int[] { 21, 21, 21 }), 1024);
        InstancesConfig config = InstancesConfig.from(null);
        plots = new PlotRegistry(dir.resolve("plots.yml"), config);
        PlotBuilder builder = (plot, def, percent, done) -> {
            progress.put(plot.index(), percent);
            if (instant) {
                done.run();
            } else {
                pending.put(plot.index(), done);
            }
        };
        new InstanceManager(fx.plugin, fx.engine, plots, builder, config, fx.instanceWorld, fx.lang);
    }

    @AfterEach
    void tearDown() {
        fx.close();
    }

    private DungeonDefinition crypt(int maxInstances) {
        EngineFixture.Dungeon dungeon = fx.dungeon(room(DungeonRoomType.PUZZLE, null, List.of(new DungeonObjective(
                DungeonObjectiveType.ACTIVATE_MECHANISM, "", 1, Map.of("x", "1", "y", "2", "z", "3")))));
        dungeon.bounds = new DungeonBounds("world", -10, 60, -10, 10, 80, 10);
        dungeon.instance = new DungeonInstanceSpec("instanced", "crypt.nbt", 0, maxInstances);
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
        assertEquals(List.of(other.getUniqueId()), session.partyMemberIds());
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
}
