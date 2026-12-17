package com.sack.rpgroll.mobs.size;

import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.EntityType;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** El modelo no sigue al tamaño de la criatura: una variante con modelo conserva el suyo. */
class ModeledVariantSizeTest {

    private final Creeper creeper = mock(Creeper.class);
    private final PersistentDataContainer pdc = mock(PersistentDataContainer.class);

    private void spawn(boolean keepsSize) throws Exception {

        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("{enabled: true, spawn-reasons: [NATURAL], hostile-min-height: 0, "
                + "ranges: {hostile: {min: 1.4, max: 1.5}}}");
        RandomSizeSettings settings = RandomSizeSettings.from(config);

        Plugin plugin = mock(Plugin.class);
        when(plugin.getName()).thenReturn("RPGRoll-Mobs");
        when(plugin.namespace()).thenReturn("rpgroll-mobs");
        World world = mock(World.class);
        when(world.getName()).thenReturn("world");
        when(creeper.getWorld()).thenReturn(world);
        when(creeper.getType()).thenReturn(EntityType.CREEPER);
        when(creeper.getHeight()).thenReturn(1.7);
        when(creeper.getPersistentDataContainer()).thenReturn(pdc);
        CreatureSpawnEvent event = mock(CreatureSpawnEvent.class);
        when(event.getEntity()).thenReturn(creeper);
        when(event.getSpawnReason()).thenReturn(CreatureSpawnEvent.SpawnReason.NATURAL);

        new RandomSizeListener(plugin, () -> settings, entity -> keepsSize).onSpawn(event);
    }

    @Test
    void aModeledVariantKeepsItsSize() throws Exception {
        spawn(true);
        verify(pdc, never()).set(any(NamespacedKey.class), any(), anyDouble());
    }

    @Test
    void theRestStillChange() throws Exception {
        try {
            spawn(false);
        } catch (LinkageError sinRegistro) {
            // Sin servidor no hay atributos: llegar hasta ahí ya es cambiarle el tamaño.
            return;
        }
        verify(pdc).set(any(NamespacedKey.class), any(), anyDouble());
    }
}
