package com.sack.rpgroll.mobs.overhaul.action;

import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Husk;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GrabActionTest {

    private final World world = mock(World.class);
    private final FakeMob<Husk> boss = new FakeMob<>(Husk.class, EntityType.HUSK, world, Map.of("max_health", 900.0));
    private final ActiveMobState state = new ActiveMobState(boss.entity.getUniqueId(), "mimic", List.of());
    private final List<Entity> riders = new ArrayList<>();
    private final Deque<Runnable> later = new ArrayDeque<>();
    private final List<Double> hits = new ArrayList<>();
    private final Player ana = player();
    private final Player beto = player();
    private final GrabAction grab = new GrabAction(id -> Optional.of(state), (task, delay) -> later.add(task),
            () -> 1000);
    private MockedStatic<com.sack.rpgroll.mobs.overhaul.variant.VariantApplier> attributes;

    @BeforeEach
    void open() {
        attributes = FakeMob.attributes();
        when(boss.entity.addPassenger(any())).thenAnswer(call -> riders.add(call.getArgument(0)));
        when(boss.entity.removePassenger(any())).thenAnswer(call -> riders.remove(call.<Entity>getArgument(0)));
        when(boss.entity.getPassengers()).thenAnswer(call -> List.copyOf(riders));
    }

    @AfterEach
    void close() {
        attributes.close();
    }

    private Player player() {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.isValid()).thenReturn(true);
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        doAnswer(call -> hits.add(call.getArgument(0))).when(player).damage(anyDouble(), any(Entity.class));
        return player;
    }

    private void grab(Player player) {
        grab.run(new MobAction("GRAB", Map.of("duration", "3s", "damage", "12", "release-percent", "5")),
                new MobActionContext(boss.entity, null, player));
    }

    /** Cada pasada son dos ticks. */
    private void pass(int ticks) {
        for (int i = 0; i < ticks / 2 && !later.isEmpty(); i++) {
            later.poll().run();
        }
    }

    @Test
    void sharesItsDamageAndLetsGo() {
        grab(ana);
        assertEquals(List.of(ana), riders);
        assertEquals(4000, state.nextAttackMillis(), "con la boca llena no ataca");
        pass(58);
        assertEquals(List.of(4.0, 4.0), hits);
        assertEquals(List.of(ana), riders);
        pass(2);
        assertEquals(List.of(4.0, 4.0, 4.0), hits);
        assertEquals(List.of(), riders);
        assertTrue(later.isEmpty());
    }

    @Test
    void enoughDamageFreesThem() {
        grab(ana);
        boss.health -= 44;
        pass(2);
        assertEquals(List.of(ana), riders);
        boss.health -= 1;
        pass(2);
        assertEquals(List.of(), riders);
    }

    @Test
    void neverHoldsWhoIsGone() {
        grab(ana);
        when(ana.isDead()).thenReturn(true);
        pass(2);
        assertEquals(List.of(), riders);

        grab(beto);
        when(beto.getGameMode()).thenReturn(GameMode.SPECTATOR);
        pass(2);
        assertEquals(List.of(), riders);
        assertEquals(List.of(), hits);
    }

    /** Un teletransporte lo baja sin avisar. */
    @Test
    void aTeleportEndsIt() {
        grab(ana);
        riders.clear();
        pass(60);
        assertEquals(List.of(), hits);
        assertTrue(later.isEmpty());
    }

    @Test
    void onlyOneAtATime() {
        grab(ana);
        grab(beto);
        assertEquals(List.of(ana), riders);
    }

    @Test
    void sneakingDoesNotFreeThem() {
        grab(ana);
        EntityDismountEvent off = mock(EntityDismountEvent.class);
        when(off.getEntity()).thenReturn(ana);
        when(off.getDismounted()).thenReturn(boss.entity);
        grab.onDismount(off);
        verify(off, never()).setCancelled(true);
        when(ana.isSneaking()).thenReturn(true);
        grab.onDismount(off);
        verify(off).setCancelled(true);

        pass(60);
        EntityDismountEvent after = mock(EntityDismountEvent.class);
        when(after.getEntity()).thenReturn(ana);
        when(after.getDismounted()).thenReturn(boss.entity);
        grab.onDismount(after);
        verify(after, never()).setCancelled(true);
    }

    /** El juego guarda la montura con quien se va: el jefe desaparecería. */
    @Test
    void quittingOrStoppingLetsGoFirst() {
        grab(ana);
        PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
        when(quit.getPlayer()).thenReturn(ana);
        grab.onQuit(quit);
        assertEquals(List.of(), riders);
        grab(beto);
        grab.stop();
        assertEquals(List.of(), riders);
    }

}
