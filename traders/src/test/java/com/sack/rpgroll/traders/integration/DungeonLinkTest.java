package com.sack.rpgroll.traders.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.dungeons.core.DungeonAction;
import com.sack.rpgroll.dungeons.core.DungeonPoint;
import com.sack.rpgroll.dungeons.engine.DungeonSession;
import com.sack.rpgroll.dungeons.registry.ActionRegistry;
import com.sack.rpgroll.dungeons.registry.DungeonActionContext;
import com.sack.rpgroll.traders.fakes.Spawns;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.spawn.TraderInstance;
import com.sack.rpgroll.traders.spawn.TraderSpawnService;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

class DungeonLinkTest {

    static final UUID RUN = new UUID(1, 1);
    static final UUID OTHER = new UUID(1, 2);

    final TraderDef hermit = Spawns.trader("ermitano", "type: DUNGEON");
    final TraderDef brief = Spawns.trader("breve", "type: DUNGEON, lifetime: 5m");
    final TraderRegistry registry = new TraderRegistry(() -> List.of(hermit, brief), List::of, List::of,
            Logger.getAnonymousLogger());
    final TraderSpawnService spawns = mock(TraderSpawnService.class);
    final ActionRegistry actions = new ActionRegistry(mock(Plugin.class));
    final Map<UUID, DungeonSession> sessions = new HashMap<>(Map.of(RUN, mock(DungeonSession.class), OTHER,
            mock(DungeonSession.class)));
    final Logger log = Logger.getAnonymousLogger();
    int warnings;
    final World world = mock(World.class);
    final Location entry = new Location(world, 10, 64, 10);
    final DungeonLink link = new DungeonLink(actions, id -> Optional.ofNullable(sessions.get(id)),
            (session, p) -> new Location(world, p.x() + 1000, p.y(), p.z(), p.yaw(), 0), spawns, registry, log);

    DungeonLinkTest() {
        registry.reload();
        when(world.getName()).thenReturn("instancias");
        when(spawns.summon(any(), any(), any())).thenAnswer(i -> Optional.of(new TraderInstance(UUID.randomUUID(),
                i.<TraderDef>getArgument(0).id(), "instancias", 0, 0, 0, 0, 0, 1)));
        log.setUseParentHandlers(false);
        log.addHandler(new Handler() {
            @Override
            public void publish(LogRecord r) {
                warnings++;
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
    }

    void trader(UUID session, Map<String, String> params) {
        actions.execute(new DungeonAction("TRADER", params),
                new DungeonActionContext(null, session, List.of(), null, null, entry));
    }

    @Test
    void theRoomBringsItsTrader() {
        trader(RUN, Map.of("trader", "Ermitano"));
        verify(spawns).summon(hermit, entry, Duration.ofDays(1)); // se va con la partida
        trader(RUN, Map.of("trader", "breve"));
        verify(spawns).summon(brief, entry, Duration.ofMinutes(5));
    }

    @Test
    void enteringTheRoomAgainBringsNobodyElse() {
        trader(RUN, Map.of("trader", "ermitano"));
        trader(RUN, Map.of("trader", "ermitano"));
        verify(spawns, times(1)).summon(any(), any(), any());
        trader(OTHER, Map.of("trader", "ermitano"));
        verify(spawns, times(2)).summon(any(), any(), any());
    }

    @Test
    void atAPointOfTheDungeonFile() {
        trader(RUN, Map.of("trader", "ermitano", "x", "5", "y", "70", "z", "-3.5", "yaw", "90"));
        verify(spawns).summon(hermit, new Location(world, 1005, 70, -3.5, 90, 0), Duration.ofDays(1));
        trader(OTHER, Map.of("trader", "ermitano", "x", "cinco", "y", "70", "z", "1"));
        assertEquals(1, warnings);
        verify(spawns).summon(hermit, entry, Duration.ofDays(1)); // mal escrito: en la entrada de la sala
    }

    @Test
    void itLeavesWithItsRun() {
        trader(RUN, Map.of("trader", "ermitano"));
        trader(OTHER, Map.of("trader", "ermitano"));
        link.tick();
        verify(spawns, never()).despawn(any());
        sessions.remove(RUN);
        link.tick();
        link.tick();
        verify(spawns, times(1)).despawn(any());
        sessions.put(RUN, mock(DungeonSession.class)); // una partida nueva empieza de cero
        trader(RUN, Map.of("trader", "ermitano"));
        verify(spawns, times(3)).summon(any(), any(), any());
    }

    @Test
    void anUnknownTraderWarnsOnce() {
        trader(RUN, Map.of("trader", "nadie"));
        trader(RUN, Map.of("trader", "nadie"));
        trader(RUN, Map.of());
        assertEquals(2, warnings);
        verify(spawns, never()).summon(any(), any(), any());
    }

    @Test
    void withoutARunOrAPlaceNothingHappens() {
        trader(null, Map.of("trader", "ermitano"));
        actions.execute(new DungeonAction("TRADER", Map.of("trader", "ermitano")),
                new DungeonActionContext(null, RUN, List.of(), null, null, null));
        verify(spawns, never()).summon(any(), any(), any());
    }
}
