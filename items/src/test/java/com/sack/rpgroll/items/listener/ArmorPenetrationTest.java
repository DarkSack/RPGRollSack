package com.sack.rpgroll.items.listener;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.stat.Stats;
import com.sack.rpgroll.items.instance.ItemInstanceService;
import com.sack.rpgroll.items.stat.ItemStatEngine;

import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Optional;

/** La penetración de quien golpea ignora parte de la defensa de los ítems, y nada de su resistencia. */
class ArmorPenetrationTest {

    private final Player attacker = mock(Player.class);
    private final Player victim = mock(Player.class);
    private final EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
    private ItemTriggerListener listener;

    @BeforeEach
    void setUp() {
        ItemInstanceService instances = mock(ItemInstanceService.class);
        when(instances.getId(any())).thenReturn(Optional.empty());
        ItemStatEngine stats = mock(ItemStatEngine.class);
        when(stats.getStat(victim, "defense")).thenReturn(8.0);
        when(stats.getStat(victim, "resistance")).thenReturn(2.0);
        PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getArmorContents()).thenReturn(new ItemStack[0]);
        when(victim.getInventory()).thenReturn(inventory);
        when(event.getEntity()).thenReturn(victim);
        when(event.getDamage()).thenReturn(20.0);
        listener = new ItemTriggerListener(null, instances, null, null, null, stats, null, null);
    }

    private void hitBy(Entity damager, double penetration) {
        when(event.getDamager()).thenReturn(damager);
        try (MockedStatic<Stats> stats = mockStatic(Stats.class)) {
            stats.when(() -> Stats.bonus(attacker, Stats.ARMOR_PENETRATION)).thenReturn(penetration);
            listener.onPlayerDamage(event);
        }
    }

    @Test
    void halfThePenetrationIgnoresHalfTheDefense() {
        hitBy(attacker, 50);
        verify(event).setDamage(14.0);
    }

    @Test
    void anArrowCarriesThePenetrationOfItsShooter() {
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(attacker);
        hitBy(arrow, 50);
        verify(event).setDamage(14.0);
    }

    @Test
    void itNeverIgnoresMoreThanAllOfIt() {
        hitBy(attacker, 400);
        verify(event).setDamage(18.0);
    }

    @Test
    void aCreatureMeetsTheWholeDefense() {
        hitBy(mock(Zombie.class), 50);
        verify(event).setDamage(10.0);
    }
}
