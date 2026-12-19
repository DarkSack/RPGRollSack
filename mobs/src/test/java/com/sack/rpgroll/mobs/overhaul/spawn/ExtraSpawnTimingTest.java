package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantManager;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Las apariciones extra se cuelgan de un spawn que ya nadie va a cancelar. */
class ExtraSpawnTimingTest {

    private final ExtraSpawnManager extras = mock(ExtraSpawnManager.class);
    private final MobInstanceService instances = mock(MobInstanceService.class);
    private final SpawnRuleEngine engine = new SpawnRuleEngine(mock(VariantManager.class),
            VanillaEntityCatalog::empty, mock(VariantApplier.class), mock(VariantRuntime.class),
            new SpawnCaps(PerformanceSettings.DEFAULTS), extras, mock(SpawnContextFactory.class), instances,
            type -> true);

    private CreatureSpawnEvent natural() {
        Creeper creeper = mock(Creeper.class);
        when(creeper.getType()).thenReturn(EntityType.CREEPER);
        when(instances.isRpgMob(creeper)).thenReturn(true);
        Location at = mock(Location.class);
        when(at.getBlock()).thenReturn(mock(Block.class));
        World world = mock(World.class);
        when(at.getWorld()).thenReturn(world);
        when(world.getName()).thenReturn("world");
        when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);
        CreatureSpawnEvent event = mock(CreatureSpawnEvent.class);
        when(event.getEntity()).thenReturn(creeper);
        when(event.getLocation()).thenReturn(at);
        when(event.getSpawnReason()).thenReturn(CreatureSpawnEvent.SpawnReason.NATURAL);
        when(extras.onNaturalSpawn(any(), any(), any(), any())).thenReturn(List.of());
        return event;
    }

    @Test
    void extrasWaitUntilTheSpawnIsFinal() throws Exception {
        CreatureSpawnEvent event = natural();
        engine.onSpawn(event);
        verify(extras, never()).onNaturalSpawn(any(), any(), any(), any());
        // biomeKey necesita el registro de un servidor; aquí solo importa cuándo se piden las extra.
        try (MockedStatic<SpawnContextFactory> biomes = mockStatic(SpawnContextFactory.class)) {
            engine.onSpawned(event);
        }
        verify(extras).onNaturalSpawn(any(), any(), any(), any());

        EventHandler handler = SpawnRuleEngine.class.getMethod("onSpawned", CreatureSpawnEvent.class)
                .getAnnotation(EventHandler.class);
        assertEquals(EventPriority.MONITOR, handler.priority());
        assertTrue(handler.ignoreCancelled());
    }
}
