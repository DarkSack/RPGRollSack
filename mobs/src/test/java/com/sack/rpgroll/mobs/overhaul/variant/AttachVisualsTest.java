package com.sack.rpgroll.mobs.overhaul.variant;

import com.sack.rpgroll.common.reskin.EntityReskinService;

import org.bukkit.Bukkit;
import org.bukkit.entity.Zombie;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AttachVisualsTest {

    /** Al cargar un chunk la criatura ya es válida, pero tocarla ahí hace que Paper escupa una traza. */
    @Test
    void aLoadedCreatureGetsItsModelOnTheNextTick() {

        Plugin plugin = mock(Plugin.class);
        when(plugin.getName()).thenReturn("RPGRoll-Mobs");
        when(plugin.namespace()).thenReturn("rpgroll-mobs");
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        Zombie zombie = mock(Zombie.class);
        when(zombie.isValid()).thenReturn(true);
        when(zombie.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        AtomicInteger attached = new AtomicInteger();

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
             MockedStatic<EntityReskinService> skins = mockStatic(EntityReskinService.class)) {
            bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
            VariantApplier applier = new VariantApplier(plugin);
            applier.modelHook((entity, variant) -> attached.incrementAndGet());

            applier.attachVisuals(zombie, mock(VariantDefinition.class));
            assertEquals(0, attached.get());

            ArgumentCaptor<Runnable> next = ArgumentCaptor.forClass(Runnable.class);
            verify(scheduler).runTask(eq(plugin), next.capture());
            next.getValue().run();
            assertEquals(1, attached.get());
        }
    }
}
