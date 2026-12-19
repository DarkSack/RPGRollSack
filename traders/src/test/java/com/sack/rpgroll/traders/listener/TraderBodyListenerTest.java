package com.sack.rpgroll.traders.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.fakes.Pdc;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.spawn.TraderSpawnService;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

class TraderBodyListenerTest {

    final UUID instance = UUID.randomUUID();
    final TraderDef goblin = Fixtures.trader("cave_goblin");
    final TraderSpawnService spawns = mock(TraderSpawnService.class);
    final LangManager lang = mock(LangManager.class);
    final MutableClock clock = new MutableClock();
    final List<TraderVisit> opened = new ArrayList<>();
    final Player player = mock(Player.class);
    final Villager body = Pdc.on(mock(Villager.class));
    final Villager other = Pdc.on(mock(Villager.class));
    final TraderBodyListener listener =
            new TraderBodyListener(spawns, (p, visit) -> opened.add(visit), lang, clock);

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("Bob");
        when(spawns.traderOf(instance)).thenReturn(Optional.of(goblin));
        body.getPersistentDataContainer().set(new NamespacedKey("rpgroll-traders", "trader"),
                PersistentDataType.STRING, instance.toString());
    }

    PlayerInteractEntityEvent interact(Entity entity, EquipmentSlot hand) {
        PlayerInteractEntityEvent e = new PlayerInteractEntityEvent(player, entity, hand);
        listener.onInteract(e);
        return e;
    }

    @Test
    void rightAndLeftClickOpenTheShop() {
        assertTrue(interact(body, EquipmentSlot.HAND).isCancelled());
        clock.advance(Duration.ofSeconds(1));
        PrePlayerAttackEntityEvent hit = new PrePlayerAttackEntityEvent(player, body, true);
        listener.onAttack(hit);
        assertTrue(hit.isCancelled());
        assertEquals(List.of(new TraderVisit(goblin, instance), new TraderVisit(goblin, instance)), opened);
        verify(lang, org.mockito.Mockito.times(2)).send(player, "trader.says", "trader", goblin.displayName(), "line",
                "&7¿Brilla algo en tu mochila, Bob?");
    }

    @Test
    void offHandIsCancelledButOpensNothing() {
        assertTrue(interact(body, EquipmentSlot.OFF_HAND).isCancelled());
        assertTrue(opened.isEmpty());
    }

    @Test
    void twoFastClicksOpenOnce() {
        interact(body, EquipmentSlot.HAND);
        clock.advance(Duration.ofMillis(100));
        interact(body, EquipmentSlot.HAND);
        assertEquals(1, opened.size());
    }

    @Test
    void bodyCannotBeHurtTransformedOrMounted() {
        EntityDamageEvent damage = mock(EntityDamageEvent.class);
        when(damage.getEntity()).thenReturn(body);
        listener.onDamage(damage);
        verify(damage).setCancelled(true);
        EntityTransformEvent transform = mock(EntityTransformEvent.class);
        when(transform.getEntity()).thenReturn(body);
        listener.onTransform(transform);
        verify(transform).setCancelled(true);
        for (EntityMountEvent mount : List.of(new EntityMountEvent(body, other), new EntityMountEvent(other, body))) {
            listener.onMount(mount);
            assertTrue(mount.isCancelled());
        }
    }

    @Test
    void killedBodyDropsNothing() {
        EntityDeathEvent death = mock(EntityDeathEvent.class);
        when(death.getEntity()).thenReturn(body);
        List<ItemStack> drops = new ArrayList<>(List.of(mock(ItemStack.class)));
        when(death.getDrops()).thenReturn(drops);
        listener.onDeath(death);
        assertTrue(drops.isEmpty());
        verify(death).setDroppedExp(0);
    }

    @Test
    void otherEntitiesAreLeftAlone() {
        assertEquals(false, interact(other, EquipmentSlot.HAND).isCancelled());
        EntityDamageEvent damage = mock(EntityDamageEvent.class);
        when(damage.getEntity()).thenReturn(other);
        listener.onDamage(damage);
        verify(damage, never()).setCancelled(anyBoolean());
        EntityDeathEvent death = mock(EntityDeathEvent.class);
        when(death.getEntity()).thenReturn(other);
        listener.onDeath(death);
        verify(death, never()).setDroppedExp(anyInt());
        assertTrue(opened.isEmpty());
        verify(lang, never()).send(any(), any(), any(Object[].class));
    }

    EntitySpawnEvent cancelledSpawn(Entity entity) {
        EntitySpawnEvent e = new EntitySpawnEvent(entity);
        e.setCancelled(true);
        listener.onSpawn(e);
        return e;
    }

    @Test
    void regionCannotCancelAPermanentButCanCancelATemporary() {
        assertTrue(cancelledSpawn(body).isCancelled());
        assertTrue(cancelledSpawn(other).isCancelled());
        when(spawns.permanent(instance)).thenReturn(true);
        assertEquals(false, cancelledSpawn(body).isCancelled());
    }
}
