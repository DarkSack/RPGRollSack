package com.sack.rpgroll.traps.listener;

import com.sack.rpgroll.traps.condition.TrapConditionEvaluator;
import com.sack.rpgroll.traps.core.TrapManager;
import com.sack.rpgroll.traps.core.TrapState;
import com.sack.rpgroll.traps.engine.TrapEngine;
import com.sack.rpgroll.traps.location.PlacedTrap;
import com.sack.rpgroll.traps.location.PlacedTrapManager;
import com.sack.rpgroll.traps.registry.TrapActionRegistry;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Salpicadura de una poción de trampa con dueño: no toca al dueño ni a sus aliados. */
class TrapKillListenerTest {

    private static final UUID OWNER = UUID.randomUUID();

    private final PlacedTrapManager placed = mock(PlacedTrapManager.class);
    private final TrapKillListener listener;

    TrapKillListenerTest() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getConfig()).thenReturn(new YamlConfiguration());
        TrapEngine engine = new TrapEngine(plugin, mock(TrapManager.class), placed, mock(TrapActionRegistry.class),
                mock(TrapConditionEvaluator.class));
        listener = new TrapKillListener(placed, engine);
    }

    @Test
    void ownedPotionMarksPlacementAndOwner() {
        ThrownPotion potion = mock(ThrownPotion.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(potion.getPersistentDataContainer()).thenReturn(pdc);

        TrapKillListener.markOwnedPotion(potion, new PlacedTrap("p1", "gas", "world", 1, 2, 3, null, null, null,
                TrapState.ARMED, 3, 0, OWNER, null));
        TrapKillListener.markOwnedPotion(potion, new PlacedTrap("p2", "gas", "world", 1, 2, 3, null, null, null,
                TrapState.ARMED, 3, 0));
        TrapKillListener.markOwnedPotion(potion, null);

        verify(pdc).set(TrapKillListener.OWNED_POTION_PLACEMENT, PersistentDataType.STRING, "p1");
        verify(pdc).set(TrapKillListener.OWNED_POTION_OWNER, PersistentDataType.STRING, OWNER.toString());
        verify(pdc, never()).set(eq(TrapKillListener.OWNED_POTION_PLACEMENT), eq(PersistentDataType.STRING),
                eq("p2"));
    }

    @Test
    void splashSkipsOwnerEvenIfThePlacementIsGone() {
        when(placed.get("p1")).thenReturn(Optional.empty());
        ThrownPotion potion = mock(ThrownPotion.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(potion.getPersistentDataContainer()).thenReturn(pdc);
        when(pdc.get(TrapKillListener.OWNED_POTION_PLACEMENT, PersistentDataType.STRING)).thenReturn("p1");
        when(pdc.get(TrapKillListener.OWNED_POTION_OWNER, PersistentDataType.STRING)).thenReturn(OWNER.toString());
        Player owner = mock(Player.class);
        when(owner.getUniqueId()).thenReturn(OWNER);
        Zombie zombie = mock(Zombie.class);
        PotionSplashEvent event = mock(PotionSplashEvent.class);
        when(event.getEntity()).thenReturn(potion);
        when(event.getAffectedEntities()).thenReturn(List.of(owner, zombie));

        listener.onSplash(event);

        verify(event).setIntensity(owner, 0);
        verify(event, never()).setIntensity(eq(zombie), anyDouble());
    }

    @Test
    void unmarkedPotionSplashesAsAlways() {
        ThrownPotion potion = mock(ThrownPotion.class);
        when(potion.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        PotionSplashEvent event = mock(PotionSplashEvent.class);
        when(event.getEntity()).thenReturn(potion);

        listener.onSplash(event);

        verify(event, never()).setIntensity(any(), anyDouble());
    }
}
