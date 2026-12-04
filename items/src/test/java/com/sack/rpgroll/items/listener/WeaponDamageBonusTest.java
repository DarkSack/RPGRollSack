package com.sack.rpgroll.items.listener;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.combat.MeleeHit;
import com.sack.rpgroll.items.instance.ItemInstanceService;
import com.sack.rpgroll.items.stat.ItemStatEngine;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

/** El bono plano de un arma sigue el tamaño del ataque: un golpe flojo de un combo no lo suma entero. */
class WeaponDamageBonusTest {

    private final Player attacker = mock(Player.class);
    private final LivingEntity target = mock(LivingEntity.class);
    private final EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
    private ItemTriggerListener listener;

    @BeforeEach
    void setUp() {
        ItemInstanceService instances = mock(ItemInstanceService.class);
        when(instances.getId(any())).thenReturn(Optional.empty());
        ItemStatEngine stats = mock(ItemStatEngine.class);
        when(stats.getStat(attacker, "damage")).thenReturn(10.0);
        when(attacker.getInventory()).thenReturn(mock(PlayerInventory.class));
        when(event.getDamager()).thenReturn(attacker);
        when(event.getEntity()).thenReturn(target);
        when(event.getDamage()).thenReturn(6.0);
        listener = new ItemTriggerListener(null, instances, null, null, null, stats, null, null);
    }

    @Test
    void aNormalHitAddsItWhole() {
        listener.onEntityHit(event);
        verify(event).setDamage(16.0);
    }

    @Test
    void aCombatHitAddsItsShare() {
        MeleeHit.during(attacker, target, 0.5, false, () -> listener.onEntityHit(event));
        verify(event).setDamage(11.0);
    }
}
