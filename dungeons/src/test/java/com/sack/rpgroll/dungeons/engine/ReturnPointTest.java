package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonRoomType;
import com.sack.rpgroll.dungeons.listener.DungeonPlayerSessionListener;
import com.sack.rpgroll.dungeons.player.DungeonPlayerStateManager;
import com.sack.rpgroll.guilds.team.TeamManager;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.sack.rpgroll.dungeons.engine.EngineFixture.room;
import static com.sack.rpgroll.dungeons.engine.EngineFixture.wave;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Volver a donde se estaba aunque el servidor se caiga o la corrida acabe en la pantalla de muerte. */
class ReturnPointTest {

    private final EngineFixture fx = new EngineFixture();
    private final Player ana = fx.player();
    private final DungeonPlayerSessionListener listener = new DungeonPlayerSessionListener(fx.engine,
            mock(TeamManager.class), mock(DungeonPlayerStateManager.class));
    private DungeonDefinition def;

    @BeforeEach
    void enter() {
        def = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(), wave("goblin", 1, 0, 0))).build();
        fx.enter(def, ana);
    }

    @AfterEach
    void close() {
        fx.close();
    }

    private void join(Player player) {
        PlayerJoinEvent event = mock(PlayerJoinEvent.class);
        when(event.getPlayer()).thenReturn(player);
        listener.onJoin(event);
    }

    /** Otro motor: el de después de la caída, que no sabe nada de la corrida. */
    private DungeonPlayerSessionListener afterACrash() {
        DungeonEngine fresh = mock(DungeonEngine.class);
        when(fresh.findSessionByPlayer(any())).thenReturn(java.util.Optional.empty());
        return new DungeonPlayerSessionListener(fresh, mock(TeamManager.class), mock(DungeonPlayerStateManager.class));
    }

    @Test
    void afterACrashThePlayerGoesBackOnJoin() {
        PlayerJoinEvent event = mock(PlayerJoinEvent.class);
        when(event.getPlayer()).thenReturn(ana);

        afterACrash().onJoin(event);

        assertEquals(500, ana.getLocation().getX());
        assertNull(ReturnPoint.pending(ana));
    }

    @Test
    void whoNeverEnteredIsNotMoved() {
        Player leo = fx.player();
        join(leo);
        verify(leo, never()).teleport(any(Location.class));
    }

    @Test
    void respawningAfterTheRunTakesThePlayerBack() {
        fx.onDeathScreen(ana);
        fx.engine.abandon(fx.session(def), def);
        PlayerRespawnEvent event = mock(PlayerRespawnEvent.class);
        when(event.getPlayer()).thenReturn(ana);

        listener.onRespawn(event);

        verify(event).setRespawnLocation(new Location(fx.world, 500, 70, 500));
        assertNull(ReturnPoint.pending(ana));
    }

    @Test
    void respawningDuringTheRunDoesNotSpendTheReturn() {
        PlayerRespawnEvent event = mock(PlayerRespawnEvent.class);
        when(event.getPlayer()).thenReturn(ana);

        listener.onRespawn(event);

        verify(event, never()).setRespawnLocation(any());
        assertEquals(500, ReturnPoint.pending(ana).getX());
    }
}
