package com.sack.rpgroll.mobs.overhaul.variant;

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** El arco y la armadura se siguen dibujando sobre una criatura invisible: con modelo, al jugador le llegan vacíos. */
class HiddenEquipmentTest {

    private final UUID id = UUID.randomUUID();
    private final Skeleton skeleton = mock(Skeleton.class);
    private final Player player = mock(Player.class);
    private final ItemStack bow = mock(ItemStack.class);
    private final VariantRuntime runtime = mock(VariantRuntime.class);
    private final VariantDefinition variant = mock(VariantDefinition.class);
    private final Set<UUID> modeled = new HashSet<>(Set.of(id));
    private final List<Runnable> later = new ArrayList<>();
    private final HiddenEquipment hidden = new HiddenEquipment(runtime, later::add);

    @BeforeEach
    void setUp() {
        EntityEquipment gear = mock(EntityEquipment.class);
        when(gear.getItem(EquipmentSlot.HAND)).thenReturn(bow);
        when(skeleton.getEquipment()).thenReturn(gear);
        when(skeleton.getUniqueId()).thenReturn(id);
        when(skeleton.isValid()).thenReturn(true);
        when(skeleton.getTrackedBy()).thenReturn(Set.of(player));
        when(runtime.modeled()).thenReturn(modeled);
        when(runtime.variantOf(skeleton)).thenReturn(Optional.of(variant));
        when(variant.rules()).thenReturn(VariantRules.NONE);
    }

    private void nextTick() {
        List.copyOf(later).forEach(Runnable::run);
        later.clear();
    }

    @SuppressWarnings("unchecked")
    private Map<EquipmentSlot, ItemStack> sent() {
        ArgumentCaptor<Map<EquipmentSlot, ItemStack>> sent = ArgumentCaptor.forClass(Map.class);
        verify(player).sendEquipmentChange(eq(skeleton), sent.capture());
        return sent.getValue();
    }

    private void assertEmptyHands() {
        Map<EquipmentSlot, ItemStack> sent = sent();
        assertEquals(6, sent.size());
        assertTrue(sent.values().stream().allMatch(java.util.Objects::isNull));
    }

    @Test
    void emptyHandsWhenTheModelGoesOn() {
        hidden.onModel(skeleton, true);
        nextTick();
        assertEmptyHands();
    }

    /** El aviso llega antes que la propia criatura: al momento, el cliente aún no la conoce. */
    @Test
    void emptyHandsForWhoeverStartsSeeingIt() {
        when(skeleton.getTrackedBy()).thenReturn(Set.of());
        hidden.onTrack(new PlayerTrackEntityEvent(player, skeleton));
        verify(player, never()).sendEquipmentChange(any(), anyMap());
        nextTick();
        assertEmptyHands();
    }

    @Test
    void emptyHandsAfterChangingGear() {
        hidden.onChange(new EntityEquipmentChangedEvent(skeleton, Map.of()));
        nextTick();
        assertEmptyHands();
    }

    /** Desde 26.3, al tensar el arco el servidor lo vuelve a enseñar sin avisar con ningún evento. */
    @Test
    void emptyHandsEachTimeItDrawsItsBow() {
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getEntity(id)).thenReturn(skeleton);
            hidden.run();
            verify(player, never()).sendEquipmentChange(any(), anyMap());

            when(skeleton.isHandRaised()).thenReturn(true);
            hidden.run();
            hidden.run();
            assertEmptyHands();

            when(skeleton.isHandRaised()).thenReturn(false);
            hidden.run();
            when(skeleton.isHandRaised()).thenReturn(true);
            hidden.run();
            verify(player, times(2)).sendEquipmentChange(eq(skeleton), anyMap());
        }
    }

    @Test
    void realGearWhenTheModelGoes() {
        modeled.clear();
        hidden.onModel(skeleton, false);
        nextTick();
        assertEquals(bow, sent().get(EquipmentSlot.HAND));
    }

    /** Perdió el modelo antes de que tocara enviarlo. */
    @Test
    void nothingIsHiddenWithoutItsModel() {
        hidden.onTrack(new PlayerTrackEntityEvent(player, skeleton));
        modeled.clear();
        nextTick();
        verify(player, never()).sendEquipmentChange(any(), anyMap());
    }

    @Test
    void hideEquipmentFalseLeavesItAlone() {
        when(variant.rules()).thenReturn(new VariantRules(null, Set.of(), Set.of(), false, Map.of()));
        hidden.onModel(skeleton, true);
        hidden.onTrack(new PlayerTrackEntityEvent(player, skeleton));
        nextTick();
        verify(player, never()).sendEquipmentChange(any(), anyMap());
    }
}
