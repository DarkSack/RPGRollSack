package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.mobs.encounter.AltarCheck.Reason;
import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EncounterStartTest {

    private final EncounterWorld w = new EncounterWorld();
    private final AltarListener listener = new AltarListener(w.service, w.encounters, w.offerings, w.lang);
    private MockedStatic<VariantApplier> attributes;

    @BeforeEach
    void open() {
        attributes = FakeMob.attributes();
    }

    @AfterEach
    void close() {
        attributes.close();
    }

    private PlayerInteractEvent click(Player player, Block block, EquipmentSlot hand) {
        PlayerInteractEvent event = mock(PlayerInteractEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getClickedBlock()).thenReturn(block);
        when(event.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        when(event.getHand()).thenReturn(hand);
        when(event.useInteractedBlock()).thenReturn(Event.Result.ALLOW);
        listener.onClick(event);
        return event;
    }

    @Test
    void withoutTheOfferingItSaysWhat() {
        Player ana = w.player("ana", 1, 1);
        w.holding(ana, 0);
        click(ana, w.block, EquipmentSlot.HAND);
        verify(w.lang).send(eq(ana), eq("boss.needs"), any(Object[].class));
        assertTrue(w.service.active().isEmpty());
    }

    /** Cuatro bloques de oro: con tres, el tercero acababa puesto encima del altar y lo tapaba. */
    @Test
    void tooFewOfAnOfferingAreNotPlacedOnTheAltar() {
        Player ana = w.player("ana", 1, 1);
        w.holding(ana, 0);
        verify(click(ana, w.block, EquipmentSlot.HAND)).setCancelled(true);
        when(ana.isSneaking()).thenReturn(true);
        verify(click(ana, w.block, EquipmentSlot.HAND), never()).setCancelled(true);
    }

    /** Un altar que es un cofre se sigue abriendo; con la ofrenda en la mano, llama al jefe. */
    @Test
    void aChestAltarStillOpens() {
        when(w.block.getState(false)).thenReturn(mock(org.bukkit.block.Chest.class));
        Player ana = w.player("ana", 1, 1);
        w.holding(ana, 0);
        verify(click(ana, w.block, EquipmentSlot.HAND), never()).setCancelled(true);
        verify(w.lang).send(eq(ana), eq("boss.needs"), any(Object[].class));
        w.holding(ana, 1);
        verify(click(ana, w.block, EquipmentSlot.HAND)).setCancelled(true);
        assertEquals(1, w.service.active().size());
    }

    @Test
    void theOfferingOpensIt() {
        Player ana = w.player("ana", 1, 1);
        int[] hand = w.holding(ana, 3);
        verify(click(ana, w.block, EquipmentSlot.HAND)).setCancelled(true);
        assertEquals(2, hand[0]);
        assertEquals(1, w.service.active().size());
        verify(w.engine, never()).spawnMob(any(), any());
        w.pass(5);
        verify(w.engine).spawnMob(any(), any());
        verify(w.boss.entity).setPersistent(false);
    }

    @Test
    void aClosedAltarKeepsTheOffering() {
        Player ana = w.player("ana", 1, 1);
        int[] hand = w.holding(ana, 1);
        when(w.ground.covered(any(), eq(20.0))).thenReturn(true);
        assertEquals(Optional.of(Reason.PROTECTED), w.service.start(ana, w.altar, w.block));
        assertEquals(1, hand[0]);
        assertTrue(w.service.active().isEmpty());
    }

    @Test
    void startsOnceForTwoClicks() {
        Player ana = w.player("ana", 1, 1);
        Player beto = w.player("beto", -1, 1);
        int[] first = w.holding(ana, 1);
        int[] second = w.holding(beto, 1);
        click(ana, w.block, EquipmentSlot.HAND);
        click(beto, w.block, EquipmentSlot.HAND);
        assertEquals(1, w.service.active().size());
        assertEquals(0, first[0]);
        assertEquals(1, second[0]);
        verify(w.lang).send(eq(beto), eq("boss.closed.too_close"), any(Object[].class));
    }

    @Test
    void theOtherHandDoesNotCount() {
        Player ana = w.player("ana", 1, 1);
        w.holding(ana, 1);
        click(ana, w.block, EquipmentSlot.OFF_HAND);
        assertTrue(w.service.active().isEmpty());
        verifyNoInteractions(w.lang);
    }

    @Test
    void returnsTheOfferingIfTheBossCannotAppear() {
        when(w.engine.spawnMob(any(), any())).thenReturn(Optional.empty());
        Player ana = w.player("ana", 1, 1);
        w.holding(ana, 1);
        w.service.start(ana, w.altar, w.block);
        w.pass(5);
        assertTrue(w.service.active().isEmpty());
        verify(w.world).dropItem(any(), eq(w.offering));
    }

    private double healthWith(int group) {
        for (int i = 0; i < group; i++) {
            w.player("p" + i, 1, i % 5);
        }
        w.fight(w.players.getFirst());
        return w.boss.value("max_health");
    }

    @Test
    void healthGrowsWithTheGroup() {
        assertEquals(550, healthWith(3), 0.01);
        assertEquals(550, w.boss.health, 0.01);
    }

    @Test
    void healthStopsAtEightPlayers() {
        assertEquals(1300, healthWith(20), 0.01);
    }

    @Test
    void difficultyMultipliesIt() {
        w.difficulty = 1.5;
        assertEquals(375, healthWith(1), 0.01);
    }

    @Test
    void switchedOffItIsJustABlock() {
        w.on = false;
        Player ana = w.player("ana", 1, 1);
        w.holding(ana, 1);
        verify(click(ana, w.block, EquipmentSlot.HAND), never()).setCancelled(true);
        verifyNoInteractions(w.lang);
        assertTrue(w.service.active().isEmpty());
        verify(w.ground, never()).openShare(any(), org.mockito.ArgumentMatchers.anyDouble(), anyInt());
    }

}
