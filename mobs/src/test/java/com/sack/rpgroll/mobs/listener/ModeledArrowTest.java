package com.sack.rpgroll.mobs.listener;

import org.bukkit.entity.Arrow;
import org.bukkit.entity.Husk;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La flecha que FreeMinecraftModels convierte en daño sin causante vuelve a ser de quien la disparó. */
class ModeledArrowTest {

    private record Strike(LivingEntity victim, double damage, Projectile projectile) {
    }

    private int tick = 100;
    private final List<Strike> strikes = new ArrayList<>();
    private final Husk boss = mock(Husk.class);
    private final Arrow arrow = mock(Arrow.class);
    private final ModeledArrowListener listener = new ModeledArrowListener(() -> tick, victim -> victim == boss,
            (victim, damage, projectile) -> strikes.add(new Strike(victim, damage, projectile)));

    private static <E extends EntityDamageEvent> E damage(Class<E> type, LivingEntity victim, DamageCause cause) {
        E event = mock(type);
        when(event.getEntity()).thenReturn(victim);
        when(event.getCause()).thenReturn(cause);
        when(event.getDamage()).thenReturn(7.0);
        return event;
    }

    @Test
    void theArrowGetsItsShooterBack() {
        listener.hit(boss, arrow);
        EntityDamageEvent anonymous = damage(EntityDamageEvent.class, boss, DamageCause.CUSTOM);
        listener.onDamage(anonymous);
        verify(anonymous).setCancelled(true);
        assertEquals(List.of(new Strike(boss, 7, arrow)), strikes);
    }

    @Test
    void onlyOncePerArrow() {
        listener.hit(boss, arrow);
        listener.onDamage(damage(EntityDamageEvent.class, boss, DamageCause.CUSTOM));
        EntityDamageEvent other = damage(EntityDamageEvent.class, boss, DamageCause.CUSTOM);
        listener.onDamage(other);
        verify(other, never()).setCancelled(anyBoolean());
        assertEquals(1, strikes.size());
    }

    @Test
    void otherDamageIsNotTouched() {
        listener.hit(boss, arrow);
        for (EntityDamageEvent event : List.of(damage(EntityDamageEvent.class, boss, DamageCause.LAVA),
                damage(EntityDamageEvent.class, mock(Husk.class), DamageCause.CUSTOM),
                damage(EntityDamageByEntityEvent.class, boss, DamageCause.CUSTOM))) {
            listener.onDamage(event);
            verify(event, never()).setCancelled(anyBoolean());
        }
        assertEquals(List.of(), strikes);
    }

    /** Una flecha que no llegó a hacer daño no se apropia del golpe de otro plugin más tarde. */
    @Test
    void anOldArrowIsForgotten() {
        listener.hit(boss, arrow);
        tick++;
        listener.onDamage(damage(EntityDamageEvent.class, boss, DamageCause.CUSTOM));
        assertEquals(List.of(), strikes);
    }

    @Test
    void modelsOfOtherPluginsAreTheirs() {
        Husk foreign = mock(Husk.class);
        listener.hit(foreign, arrow);
        listener.onDamage(damage(EntityDamageEvent.class, foreign, DamageCause.CUSTOM));
        assertEquals(List.of(), strikes);
    }

    /** El golpe devuelto entra dentro del otro: no puede volver a empezar. */
    @Test
    void theStrikeItselfIsNotAnArrowAgain() {
        ModeledArrowListener[] self = new ModeledArrowListener[1];
        self[0] = new ModeledArrowListener(() -> tick, victim -> true, (victim, damage, projectile) -> {
            strikes.add(new Strike(victim, damage, projectile));
            self[0].onDamage(damage(EntityDamageEvent.class, victim, DamageCause.CUSTOM));
        });
        self[0].hit(boss, arrow);
        self[0].onDamage(damage(EntityDamageEvent.class, boss, DamageCause.CUSTOM));
        assertEquals(1, strikes.size());
    }

}
