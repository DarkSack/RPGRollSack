package com.sack.rpgroll.items.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.items.core.ItemDefinition;
import com.sack.rpgroll.items.core.ItemManager;
import com.sack.rpgroll.items.instance.ItemInstanceService;
import com.sack.rpgroll.items.registry.ActionRegistry;
import com.sack.rpgroll.items.stat.ItemStatEngine;

import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

/** Una acción que hace daño (DAMAGE, EXPLOSION) lanza otro evento de daño: no puede volver a disparar lo que la lanzó. */
class OwnDamageTest {

    private final Player attacker = player();
    private final Player victim = player();
    private final ActionRegistry actions = mock(ActionRegistry.class);
    private int runs;
    private ItemTriggerListener listener;

    @BeforeEach
    void setUp() {
        ItemInstanceService instances = mock(ItemInstanceService.class);
        when(instances.getId(any())).thenReturn(Optional.of("arma"));
        ItemManager items = mock(ItemManager.class);
        ItemDefinition definition = mock(ItemDefinition.class, RETURNS_DEEP_STUBS);
        when(items.get("arma")).thenReturn(Optional.of(definition));
        ItemStatEngine stats = mock(ItemStatEngine.class);
        when(stats.getStat(attacker, "damage")).thenReturn(10.0);
        listener = new ItemTriggerListener(items, instances, actions, null, null, stats, null, null);
    }

    private static Player player() {
        Player player = mock(Player.class);
        ItemStack item = mock(ItemStack.class, RETURNS_DEEP_STUBS);
        PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getItemInMainHand()).thenReturn(item);
        when(inventory.getArmorContents()).thenReturn(new ItemStack[] {item});
        when(player.getInventory()).thenReturn(inventory);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        return player;
    }

    private static EntityDamageByEntityEvent hit(Entity by, LivingEntity to) {
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getDamager()).thenReturn(by);
        when(event.getEntity()).thenReturn(to);
        when(event.getDamage()).thenReturn(3.0);
        return event;
    }

    /** Cada acción lanza {@code nested}, con un tope para que el fallo no agote la pila. */
    private void everyActionCauses(Runnable nested) {
        doAnswer(call -> {
            if (++runs < 20) {
                nested.run();
            }
            return null;
        }).when(actions).executeAll(any(), any());
    }

    @Test
    void theDamageOfAnEntityHitActionIsNotAnotherHit() {
        EntityDamageByEntityEvent own = hit(attacker, victim);
        everyActionCauses(() -> listener.onEntityHit(own));

        listener.onEntityHit(hit(attacker, victim));
        assertEquals(1, runs);
        verify(own, never()).setDamage(anyDouble());

        listener.onEntityHit(hit(attacker, victim));
        assertEquals(2, runs, "el siguiente golpe sí la dispara");
    }

    @Test
    void twoArmorsThatHurtBackDoNotAnswerForever() {
        everyActionCauses(() -> {
            listener.onPlayerDamage(hit(mock(Entity.class), attacker));
            listener.onPlayerDamage(hit(mock(Entity.class), victim));
        });

        listener.onPlayerDamage(hit(mock(Entity.class), victim));
        assertEquals(2, runs, "una vez cada uno");
    }
}
