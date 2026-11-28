package com.sack.rpgroll.traps.location;

import com.sack.rpgroll.traps.core.TrapState;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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

    @Test
    void oldFileLoadsWithoutOwner() throws Exception {
        Files.writeString(new File(data, "locations.yml").toPath(), """
                locations:
                  vieja:
                    trap-id: landmine
                    world: world
                    x: 1
                    y: 2
                    z: 3
                    state: ARMED
                """);
        PlacedTrapManager manager = manager();
        manager.load();
        PlacedTrap placed = manager.get("vieja").get();
        assertNull(placed.owner());
        assertNull(placed.camouflage());
        assertFalse(placed.isOwned());
    }

    @Test
    void ownerAndCamouflageRoundTrip() {
        PlacedTrapManager manager = manager();
        org.bukkit.World world = mock(org.bukkit.World.class);
        when(world.getName()).thenReturn("world");
        PlacedTrap base = manager.addPoint("landmine", new org.bukkit.Location(world, 1, 2, 3), 1);
        UUID owner = UUID.randomUUID();
        PlacedTrap p = base.withCamouflage(Material.DIAMOND_BLOCK);
        manager.update(new PlacedTrap(p.placementId(), p.trapId(), p.world(), p.x(), p.y(), p.z(), null, null, null,
                p.state(), p.chargesRemaining(), p.cooldownExpiresAtMillis(), owner, p.camouflage()));

        PlacedTrapManager reloaded = manager();
        reloaded.load();
        PlacedTrap back = reloaded.get(base.placementId()).get();
        assertEquals(owner, back.owner());
        assertEquals(Material.DIAMOND_BLOCK, back.camouflage());
        assertTrue(back.isOwned());
    }

    private static final String BAD = """
            locations:
              rota:
                trap-id: landmine
                world: world
                x: 1
                y: 2
                z: 3
                state: ARMED
                charges-remaining: 2
                owner: "%s"
                camouflage: "%s"
            """;

    @Test
    void unreadableCamouflageKeepsTheTrap() throws Exception {
        Files.writeString(new File(data, "locations.yml").toPath(),
                BAD.formatted("123e4567-e89b-12d3-a456-426614174000", "BLOQUE_QUE_YA_NO_EXISTE"));
        PlacedTrapManager manager = manager();
        manager.load();
        PlacedTrap placed = manager.get("rota").get();
        assertNull(placed.camouflage());
        assertEquals(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"), placed.owner());
        assertEquals(2, placed.chargesRemaining());
    }

    @Test
    void unreadableOwnerKeepsTheTrapAndTheRawValueOnSave() throws Exception {
        Files.writeString(new File(data, "locations.yml").toPath(), BAD.formatted("no-es-un-uuid", "DIRT"));
        PlacedTrapManager manager = manager();
        manager.load();
        PlacedTrap placed = manager.get("rota").get();
        assertNull(placed.owner());
        assertEquals(Material.DIRT, placed.camouflage());
        manager.update(placed.withCharges(1));
        manager.save();
        YamlConfiguration saved = YamlConfiguration.loadConfiguration(new File(data, "locations.yml"));
        assertEquals("no-es-un-uuid", saved.getString("locations.rota.owner"));
        assertEquals(1, saved.getInt("locations.rota.charges-remaining"));
    }
}
