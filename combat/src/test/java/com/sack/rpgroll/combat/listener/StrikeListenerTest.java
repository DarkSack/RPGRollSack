package com.sack.rpgroll.combat.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.combat.damage.DamageRules;
import com.sack.rpgroll.combat.damage.HitInput;
import com.sack.rpgroll.combat.engine.Strike;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

class StrikeListenerTest {

    private final Player attacker = mock(Player.class);
    private final LivingEntity target = mock(LivingEntity.class);
    private final Strike strike = new Strike(attacker, target, new HitInput(1.5, 1, 1, 1, false, false, 0, false),
            new DamageRules(true, 1, 1, 0, 0, 1, 1, 0), 1, 0);
    private Strike current = strike;
    private final StrikeListener listener = new StrikeListener(() -> current, (victim, damage) -> { });

    private static EntityDamageByEntityEvent event(Entity damager, Entity entity, DamageCause cause) {
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getDamager()).thenReturn(damager);
        when(event.getEntity()).thenReturn(entity);
        when(event.getCause()).thenReturn(cause);
        when(event.getDamage()).thenReturn(10.0);
        when(event.getFinalDamage()).thenReturn(7.0);
        return event;
    }

    @Test
    void ourHitIsScaledAndCountsAsLanded() {
        EntityDamageByEntityEvent event = event(attacker, target, DamageCause.ENTITY_ATTACK);
        listener.onStrike(event);
        verify(event).setDamage(15.0);
        assertFalse(strike.landed());
        listener.onLanded(event);
        assertTrue(strike.landed());
        assertEquals(7, strike.dealt(), 1e-9);
    }

    @Test
    void theVanillaSweepOfOurHitIsCancelled() {
        EntityDamageByEntityEvent sweep = event(attacker, mock(LivingEntity.class), DamageCause.ENTITY_SWEEP_ATTACK);
        listener.onStrike(sweep);
        verify(sweep).setCancelled(true);
    }

    /** Un giro que da a diez gasta el arma una vez, como el barrido vanilla. */
    @Test
    void onlyTheMainTargetWearsTheWeapon() {
        PlayerItemDamageEvent main = wear(attacker);
        listener.onWear(main);
        verify(main, never()).setCancelled(true);

        current = new Strike(attacker, target, new HitInput(1, 1, 1, 1, false, false, 1, false),
                new DamageRules(true, 1, 1, 0, 0, 1, 1, 0), 1, 0);
        PlayerItemDamageEvent extra = wear(attacker);
        PlayerItemDamageEvent someoneElse = wear(mock(Player.class));
        listener.onWear(extra);
        listener.onWear(someoneElse);
        verify(extra).setCancelled(true);
        verify(someoneElse, never()).setCancelled(true);
    }

    private static PlayerItemDamageEvent wear(Player player) {
        PlayerItemDamageEvent event = mock(PlayerItemDamageEvent.class);
        ItemStack weapon = mock(ItemStack.class);
        PlayerInventory inventory = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.getItemInMainHand()).thenReturn(weapon);
        when(event.getPlayer()).thenReturn(player);
        when(event.getItem()).thenReturn(weapon);
        return event;
    }

    @Test
    void otherHitsAreLeftAlone() {
        EntityDamageByEntityEvent other = event(mock(Player.class), target, DamageCause.ENTITY_ATTACK);
        listener.onStrike(other);
        current = null;
        EntityDamageByEntityEvent vanilla = event(attacker, target, DamageCause.ENTITY_ATTACK);
        listener.onStrike(vanilla);
        verify(other, never()).setDamage(anyDouble());
        verify(vanilla, never()).setDamage(anyDouble());
    }
}
