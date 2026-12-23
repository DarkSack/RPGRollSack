package com.sack.rpgroll.mobs.engine;

import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobManager;
import com.sack.rpgroll.mobs.core.MobModel;
import com.sack.rpgroll.mobs.core.MobPhase;
import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.listener.MobCombatListener;

import org.bukkit.Bukkit;
import org.bukkit.entity.Husk;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.entity.Villager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PhaseInvulnerableTest {

    private final MobEngine engine = mock(MobEngine.class);
    private final MobInstanceService instances = mock(MobInstanceService.class);
    private final MobManager mobs = mock(MobManager.class);
    private final Husk mob = mock(Husk.class);
    private final ActiveMobState state = new ActiveMobState(UUID.randomUUID(), "boss", List.of());

    private static MobPhase phase(long invulnerable) {
        return new MobPhase("two", 50, null, null, null, null, null, null, null, Map.of(), invulnerable);
    }

    private MobCombatListener listener() {
        MobDefinition definition = new MobDefinition("boss", null, null, null, 1, null, null, null,
                MobModel.defaults("HUSK"), null, null, null, null, null, null, null, null, null, null, null, null);
        when(mob.getUniqueId()).thenReturn(state.entityId());
        when(instances.getDefinitionId(mob)).thenReturn(Optional.of("boss"));
        when(mobs.get("boss")).thenReturn(Optional.of(definition));
        when(engine.getState(any())).thenReturn(Optional.of(state));
        return new MobCombatListener(engine, instances, mobs, mock(JavaPlugin.class));
    }

    private EntityDamageEvent damage(DamageCause cause) {
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        when(event.getEntity()).thenReturn(mob);
        when(event.getCause()).thenReturn(cause);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getScheduler).thenReturn(mock(BukkitScheduler.class));
            listener().onDamage(event);
        }
        return event;
    }

    @Test
    void noDamageRightAfterThePhase() {
        state.enterPhase(phase(60_000));
        verify(damage(DamageCause.ENTITY_ATTACK)).setCancelled(true);
    }

    @Test
    void killStillWorks() {
        state.enterPhase(phase(60_000));
        verify(damage(DamageCause.KILL), never()).setCancelled(true);
        verify(damage(DamageCause.VOID), never()).setCancelled(true);
    }

    @Test
    void zeroByDefault() {
        state.enterPhase(phase(0));
        verify(damage(DamageCause.ENTITY_ATTACK), never()).setCancelled(true);
    }

    /** Mientras avisa no muerde: el golpe del juego se anula. */
    @Test
    void doesNotBiteWhileItWarns() {
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        Villager victim = mock(Villager.class);
        when(event.getDamager()).thenReturn(mob);
        when(event.getEntity()).thenReturn(victim);
        when(event.getCause()).thenReturn(DamageCause.ENTITY_ATTACK);
        state.attacking(true);
        listener().onNativeAttack(event);
        verify(event).setCancelled(true);
    }

}
