package com.sack.rpgroll.items.listener;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.combat.MeleeHit;
import com.sack.rpgroll.items.core.ItemDefinition;
import com.sack.rpgroll.items.core.ItemManager;
import com.sack.rpgroll.items.durability.DurabilityService;
import com.sack.rpgroll.items.instance.ItemInstanceService;
import com.sack.rpgroll.items.registry.ActionRegistry;
import com.sack.rpgroll.items.stat.ItemStatEngine;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

/** Un ataque en área de RPGRoll-Combat gasta el arma una vez, no una por objetivo. */
class AreaHitDurabilityTest {

    private final Player attacker = mock(Player.class, RETURNS_DEEP_STUBS);
    private final LivingEntity target = mock(LivingEntity.class);
    private final EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
    private final DurabilityService durability = mock(DurabilityService.class);
    private ItemTriggerListener listener;

    @BeforeEach
    void setUp() {
        ItemStack weapon = mock(ItemStack.class);
        // Simulado: el isAir() de verdad pide un servidor en marcha.
        Material type = mock(Material.class);
        when(weapon.getType()).thenReturn(type);
        when(attacker.getInventory().getItemInMainHand()).thenReturn(weapon);
        ItemDefinition definition = mock(ItemDefinition.class, RETURNS_DEEP_STUBS);
        when(definition.abilities()).thenReturn(List.of());
        when(definition.durability().enabled()).thenReturn(true);
        when(definition.durability().degradePerUse()).thenReturn(1);
        ItemInstanceService instances = mock(ItemInstanceService.class);
        when(instances.getId(weapon)).thenReturn(Optional.of("espada"));
        ItemManager manager = mock(ItemManager.class);
        when(manager.get("espada")).thenReturn(Optional.of(definition));
        when(event.getDamager()).thenReturn(attacker);
        when(event.getEntity()).thenReturn(target);
        listener = new ItemTriggerListener(manager, instances, mock(ActionRegistry.class), null, durability,
                mock(ItemStatEngine.class), null, null);
    }

    @Test
    void theMainTargetWearsIt() {
        MeleeHit.during(attacker, target, 1, false, () -> listener.onEntityHit(event));
        verify(durability).degrade(eq(attacker), any(), any(), eq(1));
    }

    @Test
    void theOthersDoNot() {
        MeleeHit.during(attacker, target, 1, true, () -> listener.onEntityHit(event));
        verify(durability, never()).degrade(any(), any(), any(), anyInt());
    }
}
