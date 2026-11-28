package com.sack.rpgroll.traps.location;

import com.sack.rpgroll.traps.core.TrapState;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PlacedTrapManagerTest {

    @TempDir File data;

    private PlacedTrapManager manager() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getDataFolder()).thenReturn(data);
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        return new PlacedTrapManager(plugin);
    }

    /** Las minas que ya explotaron antes de este arreglo quedaron guardadas como DEPLETED: se limpian al cargar. */
    @Test
    void loadDropsDepletedPlacementsAndRewritesTheFile() throws Exception {
        Files.writeString(new File(data, "locations.yml").toPath(), """
                locations:
                  viva:
                    trap-id: landmine
                    world: world
                    x: 1
                    y: 2
                    z: 3
                    state: ARMED
                    charges-remaining: 1
                  gastada:
                    trap-id: landmine
                    world: world
                    x: 4
                    y: 5
                    z: 6
                    state: DEPLETED
                    charges-remaining: 0
                """);

        PlacedTrapManager manager = manager();
        manager.load();

        assertEquals(1, manager.getAll().size());
        assertTrue(manager.get("viva").isPresent());
        assertEquals(TrapState.ARMED, manager.get("viva").get().state());
        YamlConfiguration saved = YamlConfiguration.loadConfiguration(new File(data, "locations.yml"));
        assertFalse(saved.contains("locations.gastada"));
        assertTrue(saved.contains("locations.viva"));
    }
}
