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

    /** Una caída entre el disparo y el rearme deja TRIGGERED en disco: se carga en COOLDOWN ya vencido para que el tick la rearme. */
    @Test
    void triggeredPlacementLoadsAsExpiredCooldown() throws Exception {
        Files.writeString(new File(data, "locations.yml").toPath(), """
                locations:
                  atascada:
                    trap-id: landmine
                    world: world
                    x: 1
                    y: 2
                    z: 3
                    state: TRIGGERED
                    cooldown-expires-at: 999999999999
                """);
        PlacedTrapManager manager = manager();
        manager.load();
        PlacedTrap placed = manager.get("atascada").get();
        assertEquals(TrapState.COOLDOWN, placed.state());
        assertEquals(0L, placed.cooldownExpiresAtMillis());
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
        manager.flushIfDirty();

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

    private org.bukkit.World world() {
        org.bukkit.World world = mock(org.bukkit.World.class);
        when(world.getName()).thenReturn("world");
        return world;
    }

    private PlacedTrap owned(PlacedTrap p, UUID owner) {
        return new PlacedTrap(p.placementId(), p.trapId(), p.world(), p.x(), p.y(), p.z(), p.x2(), p.y2(), p.z2(),
                p.state(), p.chargesRemaining(), p.cooldownExpiresAtMillis(), owner, p.camouflage());
    }

    private String fileText() throws Exception {
        return Files.readString(new File(data, "locations.yml").toPath());
    }

    @Test
    void zoneSpanningTwoChunksIsInBoth() {
        PlacedTrapManager manager = manager();
        org.bukkit.World w = world();
        PlacedTrap zone = manager.addZone("gas", new org.bukkit.Location(w, 14, 5, 2), new org.bukkit.Location(w, 18, 7, 4), 1);
        assertTrue(manager.inChunk("world", 0, 0).contains(zone));
        assertTrue(manager.inChunk("world", 1, 0).contains(zone));
        assertFalse(manager.inChunk("world", 2, 0).contains(zone));
        assertTrue(manager.inChunk("otro", 0, 0).isEmpty());
    }

    @Test
    void radiusReachesNeighbourChunk() {
        PlacedTrapManager manager = manager();
        org.bukkit.World w = world();
        PlacedTrap near = manager.addPoint("landmine", new org.bukkit.Location(w, 15, 5, 5), 1);
        assertFalse(manager.inChunk("world", 1, 0).contains(near));
        PlacedTrapManager other = manager();
        other.setRadiusLookup(id -> 3);
        other.load();
        assertTrue(other.inChunk("world", 1, 0).contains(other.get(near.placementId()).get()));
        assertTrue(other.inChunk("world", 0, 0).contains(other.get(near.placementId()).get()));
    }

    @Test
    void removeDropsFromIndex() {
        PlacedTrapManager manager = manager();
        PlacedTrap p = manager.addPoint("landmine", new org.bukkit.Location(world(), 1, 2, 3), 1);
        assertTrue(manager.inChunk("world", 0, 0).contains(p));
        manager.remove(p.placementId());
        assertTrue(manager.inChunk("world", 0, 0).isEmpty());
    }

    @Test
    void updateDoesNotWriteUntilFlush() throws Exception {
        PlacedTrapManager manager = manager();
        PlacedTrap p = manager.addPoint("landmine", new org.bukkit.Location(world(), 1, 2, 3), 5);
        String before = fileText();
        manager.update(p.withCharges(4));
        manager.update(p.withCharges(3));
        manager.update(p.withCharges(2));
        assertEquals(before, fileText());
        assertTrue(manager.flushIfDirty());
        assertEquals(2, YamlConfiguration.loadConfiguration(new File(data, "locations.yml"))
                .getInt("locations." + p.placementId() + ".charges-remaining"));
        assertFalse(manager.flushIfDirty());
    }

    @Test
    void addAndRemoveWriteImmediately() {
        PlacedTrapManager manager = manager();
        PlacedTrap p = manager.addPoint("landmine", new org.bukkit.Location(world(), 1, 2, 3), 1);
        PlacedTrapManager other = manager();
        other.load();
        assertTrue(other.get(p.placementId()).isPresent());
        manager.remove(p.placementId());
        PlacedTrapManager third = manager();
        third.load();
        assertTrue(third.get(p.placementId()).isEmpty());
    }

    @Test
    void countOwnedBy() {
        PlacedTrapManager manager = manager();
        org.bukkit.World w = world();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        for (int i = 0; i < 4; i++) {
            PlacedTrap p = manager.addPoint("landmine", new org.bukkit.Location(w, i, 2, 3), 1);
            if (i < 3) {
                manager.update(owned(p, i < 2 ? a : b));
            }
        }
        assertEquals(2, manager.countOwnedBy(a));
        assertEquals(1, manager.countOwnedBy(b));
    }

    @Test
    void reindexAfterRadiusChange() {
        PlacedTrapManager manager = manager();
        PlacedTrap p = manager.addPoint("landmine", new org.bukkit.Location(world(), 15, 5, 5), 1);
        assertFalse(manager.inChunk("world", 1, 0).contains(p));
        double[] radius = {3};
        manager.setRadiusLookup(id -> radius[0]);
        assertTrue(manager.inChunk("world", 1, 0).contains(p));
        radius[0] = 0;
        manager.reindex();
        assertFalse(manager.inChunk("world", 1, 0).contains(p));
        radius[0] = 3;
        manager.reindex();
        assertTrue(manager.inChunk("world", 1, 0).contains(p));
        radius[0] = 0;
        manager.reindex();
        assertFalse(manager.inChunk("world", 1, 0).contains(p));
    }

    @Test
    void ownerOrCamouflageChangeWritesImmediately() {
        PlacedTrapManager manager = manager();
        PlacedTrap p = manager.addPoint("landmine", new org.bukkit.Location(world(), 1, 2, 3), 5);
        UUID owner = UUID.randomUUID();
        PlacedTrap withOwner = owned(p, owner);
        manager.update(withOwner);
        PlacedTrapManager other = manager();
        other.load();
        assertEquals(owner, other.get(p.placementId()).get().owner());
        manager.update(withOwner.withCamouflage(Material.DIAMOND_BLOCK));
        other.load();
        assertEquals(Material.DIAMOND_BLOCK, other.get(p.placementId()).get().camouflage());
        manager.update(withOwner.withCamouflage(Material.DIAMOND_BLOCK).withCharges(2));
        other.load();
        assertEquals(5, other.get(p.placementId()).get().chargesRemaining());
        assertTrue(manager.flushIfDirty());
        other.load();
        assertEquals(2, other.get(p.placementId()).get().chargesRemaining());
    }

    @Test
    void updateOfRemovedTrapDoesNotResurrect() throws Exception {
        PlacedTrapManager manager = manager();
        PlacedTrap p = manager.addPoint("landmine", new org.bukkit.Location(world(), 1, 2, 3), 5);
        manager.remove(p.placementId());
        manager.update(p.withCharges(1));
        assertTrue(manager.get(p.placementId()).isEmpty());
        assertTrue(manager.inChunk("world", 0, 0).isEmpty());
        assertFalse(manager.flushIfDirty());
        assertFalse(fileText().contains(p.placementId()));
    }

    private void writeTraps(String... ids) throws Exception {
        StringBuilder sb = new StringBuilder("locations:\n");
        for (String id : ids) {
            sb.append("  ").append(id).append(":\n    trap-id: landmine\n    world: world\n")
                    .append("    x: 1\n    y: 2\n    z: 3\n    state: ARMED\n");
        }
        Files.writeString(new File(data, "locations.yml").toPath(), sb.toString());
    }

    @Test
    void loadAvisaAlListenerDeBajasYAltas() throws Exception {
        PlacedTrapManager manager = manager();
        PlacedTrapListener listener = mock(PlacedTrapListener.class);
        manager.setListener(listener);

        writeTraps("a", "b");
        manager.load();
        org.mockito.Mockito.verify(listener, org.mockito.Mockito.times(2)).onAdded(org.mockito.ArgumentMatchers.any());

        writeTraps("c");
        manager.load();
        org.mockito.Mockito.verify(listener, org.mockito.Mockito.times(2)).onRemoved(org.mockito.ArgumentMatchers.any());
        org.mockito.Mockito.verify(listener, org.mockito.Mockito.times(3)).onAdded(org.mockito.ArgumentMatchers.any());
    }
}
