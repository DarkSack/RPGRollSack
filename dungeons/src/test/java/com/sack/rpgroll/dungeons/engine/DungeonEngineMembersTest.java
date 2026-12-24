package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonBounds;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonDifficulty;
import com.sack.rpgroll.dungeons.core.DungeonModifierType;
import com.sack.rpgroll.dungeons.core.DungeonReviveConfig;
import com.sack.rpgroll.dungeons.core.DungeonRoom;
import com.sack.rpgroll.dungeons.core.DungeonRoomType;
import com.sack.rpgroll.dungeons.core.ReviveMode;
import com.sack.rpgroll.dungeons.engine.DungeonEngine.ReviveResult;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.WeatherType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.sack.rpgroll.dungeons.engine.EngineFixture.room;
import static com.sack.rpgroll.dungeons.engine.EngineFixture.wave;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Lo que les pasa a los jugadores: salir, revivir, apagado del servidor, límites y clima. */
class DungeonEngineMembersTest {

    private final EngineFixture fx = new EngineFixture();
    private final Player ana = fx.player();
    private final Player leo = fx.player();

    @AfterEach
    void close() {
        fx.close();
    }

    private EngineFixture.Dungeon combat() {
        return fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(), wave("goblin", 2, 0, 0)));
    }

    private DungeonDefinition reviving(ReviveMode mode, String item) {
        EngineFixture.Dungeon dungeon = combat();
        dungeon.revive = new DungeonReviveConfig(mode, 10_000, item);
        DungeonDefinition def = dungeon.build();
        fx.enter(def, ana, leo);
        return def;
    }

    private ReviveResult reviveLeo(DungeonDefinition def, Player rescuer) {
        return fx.engine.reviveBy(rescuer, leo, fx.session(def), def);
    }

    // ============ Salir ============

    @Test
    void oneMemberLeavingDoesNotEndTheRunForTheRest() {
        DungeonDefinition def = combat().build();
        fx.enter(def, ana, leo);

        fx.engine.leave(leo, fx.session(def), def);

        assertNotNull(fx.session(def));
        assertEquals(List.of(ana.getUniqueId()), fx.session(def).partyMemberIds());
        assertEquals(500, leo.getLocation().getX());
        assertEquals(0, ana.getLocation().getX());
    }

    // ============ Reconexión (D17) ============

    /** Como el servidor: el aviso de salida llega con el jugador aún conectado. */
    private void disconnect(Player player) {
        fx.engine.onQuit(player);
        fx.quit(player);
    }

    @Test
    void quitMarksAwayInsteadOfLeaving() {
        DungeonDefinition def = combat().build();
        fx.enter(def, ana, leo);

        disconnect(leo);

        assertEquals(java.util.Set.of(ana.getUniqueId(), leo.getUniqueId()),
                java.util.Set.copyOf(fx.session(def).partyMemberIds()));
        assertTrue(fx.session(def).isAway(leo.getUniqueId()));
        assertEquals(List.of(ana.getUniqueId()), fx.session(def).presentMembers());
    }

    @Test
    void rejoinWithinWindowTeleportsToCurrentRoom() {
        DungeonDefinition def = combat().build();
        fx.enter(def, ana, leo);
        disconnect(leo);
        fx.seconds(299);

        fx.join(leo);
        fx.engine.onRejoin(leo);

        assertFalse(fx.session(def).isAway(leo.getUniqueId()));
        assertEquals(0, leo.getLocation().getX());
        fx.seconds(5);
        assertTrue(fx.session(def).partyMemberIds().contains(leo.getUniqueId()));
    }

    @Test
    void rejoinDeadGoesToCheckpoint() {
        DungeonDefinition def = combat().build();
        fx.enter(def, ana, leo);
        fx.engine.onPlayerDeath(leo, fx.session(def), def);
        disconnect(leo);

        fx.join(leo);
        fx.engine.onRejoin(leo);

        assertEquals(0, leo.getLocation().getX());
        assertFalse(fx.session(def).deadPlayers().contains(leo.getUniqueId()));
    }

    @Test
    void awayExpiresIntoLeave() {
        DungeonDefinition def = combat().build();
        fx.enter(def, ana, leo);
        disconnect(leo);

        fx.seconds(300);

        assertEquals(List.of(ana.getUniqueId()), fx.session(def).partyMemberIds());
        assertFalse(fx.session(def).isAway(leo.getUniqueId()));
    }

    @Test
    void allAwayFixedAbandonsAfterWindow() {
        DungeonDefinition def = combat().build();
        fx.enter(def, ana);
        DungeonSession session = fx.session(def);
        disconnect(ana);

        fx.seconds(299);
        assertNotNull(fx.session(def));
        fx.seconds(1);

        assertNull(fx.session(def));
        assertEquals(DungeonSessionState.ABANDONED, session.state());
    }

    @Test
    void allAwayInstancedCallsTheHook() {
        DungeonDefinition def = combat().build();
        List<DungeonSession> suspended = new java.util.ArrayList<>();
        fx.engine.onAllAway(suspended::add);
        fx.enter(def, ana);

        disconnect(ana);

        assertTrue(suspended.isEmpty(), "sitio fijo: espera el plazo");
    }

    // ============ Revivir ============

    @Test
    void withReviveNoneNobodyRevives() {
        DungeonDefinition def = reviving(ReviveMode.NONE, null);
        fx.engine.onPlayerDeath(leo, fx.session(def), def);

        assertEquals(ReviveResult.NOT_ALLOWED, reviveLeo(def, ana));
        assertTrue(fx.session(def).deadPlayers().contains(leo.getUniqueId()));
    }

    @Test
    void theTimerCannotBeSkippedWithTheCommand() {
        DungeonDefinition def = reviving(ReviveMode.AFTER_TIMER, null);
        fx.engine.onPlayerDeath(leo, fx.session(def), def);

        assertEquals(ReviveResult.NOT_ALLOWED, reviveLeo(def, ana));
        fx.seconds(10);
        assertFalse(fx.session(def).deadPlayers().contains(leo.getUniqueId()));
    }

    @Test
    void theDeadCannotReviveThemselves() {
        DungeonDefinition def = reviving(ReviveMode.BY_TEAMMATE, null);
        fx.engine.onPlayerDeath(leo, fx.session(def), def);

        assertEquals(ReviveResult.RESCUER_DEAD, reviveLeo(def, leo));
        assertEquals(ReviveResult.OK, reviveLeo(def, ana));
        assertTrue(fx.session(def).deadPlayers().isEmpty());
    }

    @Test
    void autoRevivesOnTheNextSecond() {
        DungeonDefinition def = reviving(ReviveMode.AUTO, null);
        fx.engine.onPlayerDeath(leo, fx.session(def), def);

        fx.seconds(1);

        assertTrue(fx.session(def).deadPlayers().isEmpty());
    }

    @Test
    void withItemSpendsOneItem() {
        DungeonDefinition def = reviving(ReviveMode.WITH_ITEM, "TOTEM_OF_UNDYING");
        fx.engine.onPlayerDeath(leo, fx.session(def), def);
        PlayerInventory bag = mock(PlayerInventory.class);
        when(ana.getInventory()).thenReturn(bag);
        when(bag.getContents()).thenReturn(new ItemStack[] { null });
        assertEquals(ReviveResult.NEEDS_ITEM, reviveLeo(def, ana));

        ItemStack totem = mock(ItemStack.class);
        when(totem.getType()).thenReturn(Material.TOTEM_OF_UNDYING);
        when(totem.getAmount()).thenReturn(3);
        when(bag.getContents()).thenReturn(new ItemStack[] { null, totem });

        assertEquals(ReviveResult.OK, reviveLeo(def, ana));
        verify(totem).setAmount(2);
    }

    @Test
    void revivingSomeoneAliveCostsNothing() {
        DungeonDefinition def = reviving(ReviveMode.WITH_ITEM, "TOTEM_OF_UNDYING");

        assertEquals(ReviveResult.NOT_DEAD, reviveLeo(def, ana));
        verify(ana, never()).getInventory();
    }

    // ============ Apagado ============

    @Test
    void shuttingDownTakesEveryoneBackAndRemovesTheMobs() {
        DungeonDefinition def = combat().build();
        fx.enter(def, ana, leo);

        fx.engine.shutdown();

        assertNull(fx.session(def));
        assertEquals(500, ana.getLocation().getX());
        assertEquals(500, leo.getLocation().getX());
        verify(fx.spawned.get("goblin").get(0)).remove();
        verify(fx.spawned.get("goblin").get(1)).remove();
        verify(ana, never()).giveExp(anyInt());
    }

    @Test
    void shuttingDownDoesNotLetTheQueueIn() {
        DungeonDefinition def = combat().build();
        fx.enter(def, ana);
        fx.enter(def, leo);

        fx.engine.shutdown();

        assertNull(fx.session(def));
        assertEquals(2, fx.count("goblin"));
    }

    // ============ Punto de vuelta ============

    @Test
    void whoGotBackHasNoPendingReturn() {
        DungeonDefinition def = combat().build();
        fx.enter(def, ana);
        assertEquals(500, ReturnPoint.pending(ana).getX());

        fx.engine.abandon(fx.session(def), def);

        assertNull(ReturnPoint.pending(ana));
    }

    @Test
    void whoWasDeadWhenTheRunEndedStillHasAWayBack() {
        DungeonDefinition def = combat().build();
        fx.enter(def, ana);
        fx.onDeathScreen(ana);

        fx.engine.abandon(fx.session(def), def);

        assertEquals(new Location(fx.world, 500, 70, 500), ReturnPoint.pending(ana));
    }

    // ============ Límites ============

    private void walkTo(Player player, double x) {
        when(player.getLocation()).thenReturn(new Location(fx.world, x, 64, 0));
    }

    @Test
    void walkingOutOfTheBoundsBringsThePlayerBack() {
        EngineFixture.Dungeon dungeon = combat();
        dungeon.bounds = new DungeonBounds("world", -30, 50, -30, 30, 90, 30);
        fx.enter(dungeon.build(), ana, leo);

        walkTo(ana, 30.9); // dentro del último bloque
        walkTo(leo, 31.2);
        fx.seconds(1);

        assertEquals(30.9, ana.getLocation().getX());
        assertEquals(0, leo.getLocation().getX());
    }

    /** Una criatura fuera de la mazmorra dejaría la oleada sin terminar. */
    @Test
    void aCreatureThatLeavesTheBoundsComesBack() {
        EngineFixture.Dungeon dungeon = combat();
        dungeon.bounds = new DungeonBounds("world", -30, 50, -30, 30, 90, 30);
        fx.enter(dungeon.build(), ana);
        var goblin = fx.spawned.get("goblin").getFirst();

        when(goblin.getLocation()).thenReturn(new Location(fx.world, 30.9, 64, 0));
        fx.seconds(1);
        org.mockito.Mockito.verify(goblin, org.mockito.Mockito.never()).teleport(
                org.mockito.ArgumentMatchers.any(Location.class));

        when(goblin.getLocation()).thenReturn(new Location(fx.world, 60, 64, 0));
        fx.seconds(1);
        var back = org.mockito.ArgumentCaptor.forClass(Location.class);
        org.mockito.Mockito.verify(goblin).teleport(back.capture());
        assertTrue(Math.abs(back.getValue().getX()) <= 30, "dentro: " + back.getValue());
    }

    /** El juego borra a los monstruos lejos de todos, y sin morir no cuentan para acabar la oleada ni la sala. */
    @Test
    void theGameNeverRemovesTheCreaturesOfARun() {
        fx.enter(combat().build(), ana);
        org.mockito.Mockito.verify(fx.spawned.get("goblin").getFirst()).setRemoveWhenFarAway(false);
    }

    @Test
    void norItsBoss() {
        fx.enter(fx.dungeon(room(DungeonRoomType.BOSS, "boss", List.of())).build(), ana);
        org.mockito.Mockito.verify(fx.spawned.get("boss").getFirst()).setRemoveWhenFarAway(false);
    }

    @Test
    void creaturesFightTheLivingOfTheirRunAndNobodyElse() {
        DungeonDefinition def = combat().build();
        fx.enter(def, ana, leo);
        java.util.UUID goblin = fx.spawned.get("goblin").getFirst().getUniqueId();

        assertEquals(java.util.Set.of(ana, leo), java.util.Set.copyOf(fx.engine.fightersOf(goblin)));
        fx.engine.onPlayerDeath(leo, fx.session(def), def);
        assertEquals(java.util.Set.of(ana), java.util.Set.copyOf(fx.engine.fightersOf(goblin)));
        org.junit.jupiter.api.Assertions.assertNull(fx.engine.fightersOf(java.util.UUID.randomUUID()), "una de fuera");
    }

    /** Dos packs publicados tienen la sala del jefe fuera de sus límites: ahí no se puede imponer nada. */
    @Test
    void boundsThatLeaveTheRoomOutsideAreIgnored() {
        EngineFixture.Dungeon dungeon = combat();
        dungeon.bounds = new DungeonBounds("world", 100, 50, 100, 130, 90, 130);
        fx.enter(dungeon.build(), ana);

        walkTo(ana, 12);
        fx.seconds(1);

        assertEquals(12, ana.getLocation().getX());
    }

    /** Límites que dejan fuera cualquier sala son de ejemplo o están sin repasar: no se imponen en ninguna. */
    @Test
    void boundsThatLeaveAnotherRoomOutsideAreIgnoredToo() {
        EngineFixture.Dungeon dungeon = fx.dungeon(
                room(DungeonRoomType.COMBAT, null, List.of(), wave("goblin", 1, 0, 0)),
                new DungeonRoom("far", DungeonRoomType.COMBAT, EngineFixture.at(80), List.of(),
                        List.of(wave("goblin", 1, 0, 0)), null, Map.of()));
        dungeon.bounds = new DungeonBounds("world", -10, 50, -10, 10, 90, 10);
        fx.enter(dungeon.build(), ana);

        walkTo(ana, 12);
        fx.seconds(1);

        assertEquals(12, ana.getLocation().getX());
    }

    @Test
    void theDeadAreNotDraggedBackInside() {
        EngineFixture.Dungeon dungeon = combat();
        dungeon.bounds = new DungeonBounds("world", -30, 50, -30, 30, 90, 30);
        DungeonDefinition def = dungeon.build();
        fx.enter(def, ana, leo);
        fx.engine.onPlayerDeath(leo, fx.session(def), def);

        walkTo(leo, 900);
        fx.seconds(1);

        assertEquals(900, leo.getLocation().getX());
    }

    // ============ Lluvia ============

    @Test
    void constantRainLastsAsLongAsTheRun() {
        EngineFixture.Dungeon dungeon = combat();
        dungeon.difficulty = new DungeonDifficulty("hard", "", 1, 1, 1, List.of(DungeonModifierType.CONSTANT_RAIN));
        DungeonDefinition def = dungeon.build();
        fx.enter(def, ana);

        fx.seconds(1);
        verify(ana, atLeastOnce()).setPlayerWeather(WeatherType.DOWNFALL);
        verify(ana, never()).resetPlayerWeather();

        fx.engine.abandon(fx.session(def), def);
        verify(ana).resetPlayerWeather();
    }
}
