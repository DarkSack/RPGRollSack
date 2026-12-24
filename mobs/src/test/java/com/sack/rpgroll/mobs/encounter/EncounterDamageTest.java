package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;

import net.kyori.adventure.text.Component;

import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A quién le hace daño qué, y quién cobra. */
class EncounterDamageTest {

    private final EncounterWorld w = new EncounterWorld();
    private final EncounterListener listener = new EncounterListener(w.service);
    private MockedStatic<VariantApplier> attributes;

    @BeforeEach
    void open() {
        attributes = FakeMob.attributes();
    }

    @AfterEach
    void close() {
        attributes.close();
    }

    private boolean cancelled(LivingEntity victim, Entity damager, DamageCause cause) {
        EntityDamageEvent event = damager == null ? mock(EntityDamageEvent.class)
                : mock(EntityDamageByEntityEvent.class);
        when(event.getEntity()).thenReturn(victim);
        when(event.getCause()).thenReturn(cause);
        if (event instanceof EntityDamageByEntityEvent by) {
            when(by.getDamager()).thenReturn(damager);
        }
        boolean[] cancelled = {false};
        org.mockito.Mockito.doAnswer(call -> cancelled[0] = call.getArgument(0)).when(event)
                .setCancelled(org.mockito.ArgumentMatchers.anyBoolean());
        listener.onDamage(event);
        return cancelled[0];
    }

    private static Arrow arrow(Player shooter) {
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(shooter);
        return arrow;
    }

    @Test
    void onlyWhoIsInsideHurtsIt() {
        Player ana = w.player("ana", 1, 1);
        Player outside = w.player("beto", 25, 0);
        w.fight(ana);
        assertEquals(false, cancelled(w.boss.entity, ana, DamageCause.ENTITY_ATTACK));
        assertEquals(false, cancelled(w.boss.entity, arrow(ana), DamageCause.PROJECTILE));
        assertEquals(true, cancelled(w.boss.entity, outside, DamageCause.ENTITY_ATTACK));
        assertEquals(true, cancelled(w.boss.entity, arrow(outside), DamageCause.PROJECTILE));
        assertEquals(true, cancelled(w.boss.entity, mock(IronGolem.class), DamageCause.ENTITY_ATTACK));
    }

    /** Quien pega desde fuera se entera de por qué no hace daño; a los de dentro no se les dice nada. */
    @Test
    void whoHitsFromOutsideIsTold() {
        Player ana = w.player("ana", 1, 1);
        Player outside = w.player("beto", 25, 0);
        Component told = Component.text("fuera");
        when(w.lang.component("boss.outside")).thenReturn(told);
        w.fight(ana);
        cancelled(w.boss.entity, ana, DamageCause.ENTITY_ATTACK);
        cancelled(w.boss.entity, arrow(outside), DamageCause.PROJECTILE);
        verify(ana, never()).sendActionBar(any(Component.class));
        verify(outside).sendActionBar(told);
    }

    /** La dificultad sube su vida y también su daño, y una fase no lo borra. */
    @Test
    void difficultyRaisesItsDamageToo() {
        w.difficulty = 1.5;
        w.fight(w.player("ana", 1, 1));
        assertEquals(1.25, w.state.statMultiplier("damage"), 1e-9);
        w.state.setStatMultipliers(java.util.Map.of("damage", 1.2));
        assertEquals(1.5, w.state.statMultiplier("damage"), 1e-9);
        assertEquals(1, w.state.statMultiplier("health"), 1e-9);
    }

    @Test
    void withoutDifficultyItsDamageIsItsOwn() {
        w.fight(w.player("ana", 1, 1));
        assertEquals(1, w.state.statMultiplier("damage"), 1e-9);
    }

    @Test
    void burningAndPoisonCount() {
        w.fight(w.player("ana", 1, 1));
        for (DamageCause cause : List.of(DamageCause.FIRE_TICK, DamageCause.POISON, DamageCause.WITHER,
                DamageCause.MAGIC, DamageCause.KILL, DamageCause.VOID)) {
            assertEquals(false, cancelled(w.boss.entity, null, cause), cause.name());
        }
    }

    @Test
    void trapsDoNot() {
        w.fight(w.player("ana", 1, 1));
        for (DamageCause cause : List.of(DamageCause.LAVA, DamageCause.FALL, DamageCause.SUFFOCATION, DamageCause.FIRE,
                DamageCause.BLOCK_EXPLOSION, DamageCause.CONTACT, DamageCause.DROWNING, DamageCause.CRAMMING)) {
            assertEquals(true, cancelled(w.boss.entity, null, cause), cause.name());
        }
    }

    @Test
    void anyOtherCreatureIsUntouched() {
        w.fight(w.player("ana", 1, 1));
        assertEquals(false, cancelled(mock(IronGolem.class), null, DamageCause.LAVA));
    }

    /** El servidor no deja pasar de 1024 de vida: un jefe de 2048 recibe la mitad de daño. */
    @Test
    void theHealthTheServerRefusesIsTakenFromTheDamage() {
        w.fight(w.player("ana", 1, 1)).toughness = 2;
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        when(event.getEntity()).thenReturn(w.boss.entity);
        when(event.getCause()).thenReturn(DamageCause.ENTITY_ATTACK);
        when(event.getDamage()).thenReturn(10.0);
        listener.onToughness(event);
        verify(event).setDamage(5.0);
    }

    // ============ Premio ============

    private void hit(Player player, double damage) {
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getEntity()).thenReturn(w.boss.entity);
        when(event.getDamager()).thenReturn(player);
        when(event.getCause()).thenReturn(DamageCause.ENTITY_ATTACK);
        when(event.getFinalDamage()).thenReturn(damage);
        listener.onHurt(event);
        w.boss.health = Math.max(0, w.boss.health - damage);
    }

    private Set<java.util.UUID> winners() {
        EntityDeathEvent event = mock(EntityDeathEvent.class);
        when(event.getEntity()).thenReturn(w.boss.entity);
        listener.onDeath(event);
        return w.state.winners();
    }

    @Test
    void underFivePercentGetsNothing() {
        Player ana = w.player("ana", 1, 1);
        Player beto = w.player("beto", 2, 1);
        w.fight(ana);
        w.boss.attributes.get("max_health").setBaseValue(250);
        w.boss.health = 250;
        hit(beto, 12);
        hit(ana, 238);
        assertEquals(Set.of(ana.getUniqueId()), winners());
        assertTrue(w.service.active().isEmpty());
        verify(w.cooldowns).start(ana, w.altar);
        verify(w.cooldowns, never()).start(eq(beto), any());
        verify(w.lang).send(eq(beto), eq("boss.too_little"), any(Object[].class));
        verify(w.world, never()).dropItem(any(), any());
    }

    @Test
    void onCooldownGetsNothing() {
        Player ana = w.player("ana", 1, 1);
        w.fight(ana);
        when(w.cooldowns.left(ana, w.altar)).thenReturn(60_000L);
        hit(ana, 250);
        assertEquals(Set.of(), winners());
        verify(w.lang).send(eq(ana), eq("boss.still_waiting"), any(Object[].class));
    }

    @Test
    void winsEvenIfDeadOrOutside() {
        Player ana = w.player("ana", 1, 1);
        Player beto = w.player("beto", 2, 1);
        w.fight(ana);
        hit(ana, 100);
        hit(beto, 100);
        when(ana.isDead()).thenReturn(true);
        w.move(beto, 90, 0);
        assertEquals(Set.of(ana.getUniqueId(), beto.getUniqueId()), winners());
    }

    /** El último golpe no cuenta más de lo que le quedaba. */
    @Test
    void overkillIsNotContribution() {
        Player ana = w.player("ana", 1, 1);
        Player beto = w.player("beto", 2, 1);
        w.fight(ana);
        double full = w.boss.health;
        hit(ana, full - 1);
        hit(beto, 9999);
        assertEquals(Set.of(ana.getUniqueId()), winners());
    }

    @Test
    void whoLeftTheServerIsOut() {
        Player ana = w.player("ana", 1, 1);
        w.fight(ana);
        hit(ana, 250);
        w.online.clear();
        ArgumentCaptor<Player> any = ArgumentCaptor.forClass(Player.class);
        assertEquals(Set.of(), winners());
        verify(w.cooldowns, never()).start(any.capture(), any());
    }

}
