package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ArenaTest {

    private final EncounterWorld w = new EncounterWorld();
    private MockedStatic<VariantApplier> attributes;

    @BeforeEach
    void open() {
        attributes = FakeMob.attributes();
    }

    @AfterEach
    void close() {
        attributes.close();
    }

    @Test
    void fifteenSecondsAlone() {
        Player ana = w.player("ana", 1, 1);
        w.fight(ana);
        w.move(ana, 30, 0);
        w.pass(15);
        assertEquals(1, w.service.active().size());
        w.pass(1);
        assertTrue(w.service.active().isEmpty());
        verify(w.boss.entity).remove();
        verify(w.engine).forget(w.boss.entity);
        verify(w.world, never()).dropItem(any(), any());
    }

    @Test
    void comingBackResetsTheCount() {
        Player ana = w.player("ana", 1, 1);
        w.fight(ana);
        w.move(ana, 30, 0);
        w.pass(10);
        w.move(ana, 1, 1);
        w.pass(1);
        w.move(ana, 30, 0);
        w.pass(10);
        assertEquals(1, w.service.active().size());
    }

    @Test
    void joiningLateCounts() {
        Player ana = w.player("ana", 1, 1);
        Encounter fight = w.fight(ana);
        Player beto = w.player("beto", 25, 0);
        assertEquals(List.of(ana), w.service.participants(fight));
        w.move(beto, 19, 0);
        assertEquals(List.of(ana, beto), w.service.participants(fight));
        assertEquals(List.of(ana, beto), w.service.playersOf(w.boss.entity));
        assertEquals(250, w.boss.value("max_health"), 0.01);
    }

    @Test
    void creativeSpectatorAndDeadDoNotCount() {
        Encounter fight = w.fight(w.player("ana", 1, 1));
        when(w.player("beto", 1, 2).getGameMode()).thenReturn(GameMode.CREATIVE);
        when(w.player("caro", 1, 2).getGameMode()).thenReturn(GameMode.SPECTATOR);
        when(w.player("dani", 1, 2).isDead()).thenReturn(true);
        assertEquals(1, w.service.participants(fight).size());
    }

    @Test
    void highAboveIsOutside() {
        Player ana = w.player("ana", 1, 1);
        Encounter fight = w.fight(ana);
        when(ana.getLocation()).thenAnswer(call -> new Location(w.world, 1, 82, 1));
        assertTrue(w.service.participants(fight).isEmpty());
    }

    @Test
    void theBossComesBack() {
        w.fight(w.player("ana", 1, 1));
        w.x = 24;
        w.pass(1);
        assertTrue(Math.hypot(w.x, w.z) < 20);
    }

    @Test
    void timeRunsOut() {
        w.fight(w.player("ana", 1, 1));
        w.pass(29 * 60);
        assertEquals(1, w.service.active().size());
        w.pass(61);
        assertTrue(w.service.active().isEmpty());
    }

    @Test
    void aTowerGetsAVisit() {
        Player ana = w.player("ana", 1, 1);
        w.fight(ana);
        when(w.ground.reaches(any(), any())).thenReturn(false);
        w.pass(9);
        verify(w.ground, never()).visit(any(), any());
        w.pass(3);
        verify(w.ground).visit(w.boss.entity, ana);
    }

    private void takeOff() {
        var flight = new com.sack.rpgroll.mobs.flight.Flight(
                new com.sack.rpgroll.mobs.flight.FlightDefinition(7, 0.5, 60_000, 1000, 6, 4000));
        flight.next(0, 30, 0, false);
        flight.next(1000, 30, 0, false);
        w.state.flight(flight);
    }

    @Test
    void aFlyingBossDoesNotBlink() {
        w.fight(w.player("ana", 1, 1));
        takeOff();
        when(w.ground.reaches(any(), any())).thenReturn(false);
        w.pass(25);
        verify(w.ground, never()).visit(any(), any());
    }

    /** Vuelve sobre el centro, no al suelo. */
    @Test
    void aFlyingBossOutsideComesBackInTheAir() {
        w.fight(w.player("ana", 1, 1));
        takeOff();
        w.x = 60;
        w.pass(0.5);
        assertEquals(0.5, w.x);
        assertEquals(0.5, w.z);
    }

    @Test
    void theBarIsForTheGroup() {
        Player ana = w.player("ana", 1, 1);
        w.fight(ana);
        w.pass(1);
        verify(w.engine, atLeastOnce()).refreshBar(eq(w.boss.entity), any());
    }

    /** Otro plugin, o la dificultad pacífica, se lo llevó sin matarlo. */
    @Test
    void aVanishedBossReturnsTheOffering() {
        w.fight(w.player("ana", 1, 1));
        when(w.boss.entity.isValid()).thenReturn(false);
        w.pass(1);
        assertTrue(w.service.active().isEmpty());
        verify(w.world).dropItem(any(), eq(w.offering));
    }

    /** Alejarse descarga el chunk y se lo lleva antes de los 15 segundos: eso es irse, no un fallo. */
    @Test
    void leavingFastDoesNotReturnTheOffering() {
        Player ana = w.player("ana", 1, 1);
        w.fight(ana);
        w.move(ana, 500, 0);
        when(w.boss.entity.isValid()).thenReturn(false);
        w.pass(1);
        assertTrue(w.service.active().isEmpty());
        verify(w.world, never()).dropItem(any(), any());
    }

    // ============ Recargar y apagar ============

    @Test
    void reloadKeepsGoing() {
        w.fight(w.player("ana", 1, 1));
        w.service.reload();
        assertEquals(1, w.service.active().size());
        verify(w.boss.entity, never()).remove();
    }

    @Test
    void reloadWithoutTheMobEndsAndReturnsTheOffering() {
        w.fight(w.player("ana", 1, 1));
        w.mobs.clear();
        w.service.reload();
        assertTrue(w.service.active().isEmpty());
        verify(w.boss.entity).remove();
        verify(w.world).dropItem(any(), eq(w.offering));
    }

    @Test
    void reloadWithoutTheAltarOrSwitchedOffEndsToo() {
        w.fight(w.player("ana", 1, 1));
        when(w.encounters.get("guardian")).thenReturn(Optional.empty());
        w.service.reload();
        assertTrue(w.service.active().isEmpty());

        EncounterWorld other = new EncounterWorld();
        other.fight(other.player("ana", 1, 1));
        other.on = false;
        other.service.reload();
        assertTrue(other.service.active().isEmpty());
    }

    @Test
    void disableDropsTheOffering() {
        w.fight(w.player("ana", 1, 1));
        w.service.stopAll();
        verify(w.boss.entity).remove();
        verify(w.world).dropItem(any(), eq(w.offering));
        assertFalse(w.service.active().iterator().hasNext());
    }

}
