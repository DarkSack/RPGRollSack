package com.sack.rpgroll.dungeons.natural;

import com.sack.rpgroll.dungeons.natural.NaturalDefinition.PlacementType;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.Terrain;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NaturalParserTest {

    private final NaturalParser parser = new NaturalParser();

    private NaturalDefinition parse(String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return parser.parse(config);
    }

    @Test
    void fullFileParses() {
        NaturalDefinition n = parse("""
                id: forgotten_crypt
                enabled: true
                display-name: "&7Cripta olvidada"
                structure: forgotten_crypt
                biomes:
                  - "#minecraft:is_forest"
                  - "#minecraft:is_taiga"
                  - minecraft:plains
                  - minecraft:meadow
                spacing: 40
                separation: 16
                salt: 0
                placement:
                  type: surface
                  sink: 6
                terrain: bury
                avoid:
                  structure-set: minecraft:villages
                  chunks: 6
                guardians:
                  - entity: SKELETON
                    amount: 3
                  - entity: ZOMBIE
                    amount: 2
                loot-table: minecraft:chests/simple_dungeon
                respawn: never
                """);

        assertEquals("forgotten_crypt", n.id());
        assertTrue(n.enabled());
        assertEquals("&7Cripta olvidada", n.displayName());
        assertEquals("forgotten_crypt", n.structureId());
        assertEquals(List.of("#minecraft:is_forest", "#minecraft:is_taiga", "minecraft:plains", "minecraft:meadow"),
                n.biomes());
        assertEquals(40, n.spacing());
        assertEquals(16, n.separation());
        assertEquals(NaturalParser.defaultSalt("forgotten_crypt"), n.salt());
        assertEquals(new NaturalDefinition.Placement(PlacementType.SURFACE, 6, 0, 60), n.placement());
        assertEquals(Terrain.BURY, n.terrain());
        assertEquals(new NaturalDefinition.Avoid("minecraft:villages", 6), n.avoid());
        assertEquals(List.of(new GuardianSpec(null, "SKELETON", null, 3), new GuardianSpec(null, "ZOMBIE", null, 2)),
                n.guardians());
        assertEquals("minecraft:chests/simple_dungeon", n.lootTable());
        assertEquals(-1, n.respawnMillis());
    }

    @Test
    void defaultsApply() {
        NaturalDefinition n = parse("""
                id: ruina
                structure: ruina
                """);

        assertTrue(n.enabled());
        assertEquals("ruina", n.displayName());
        assertEquals(List.of(), n.biomes());
        assertEquals(32, n.spacing());
        assertEquals(16, n.separation());
        assertEquals(NaturalParser.defaultSalt("ruina"), n.salt());
        assertEquals(new NaturalDefinition.Placement(PlacementType.SURFACE, 0, 0, 60), n.placement());
        assertEquals(Terrain.BEARD_THIN, n.terrain());
        assertNull(n.avoid());
        assertEquals(List.of(), n.guardians());
        assertNull(n.lootTable());
        assertEquals(-1, n.respawnMillis());
    }

    @Test
    void fixedHeightDefaultsToBury() {
        NaturalDefinition n = parse("""
                id: ruina
                structure: ruina
                placement:
                  type: fixed-height
                """);

        assertEquals(new NaturalDefinition.Placement(PlacementType.FIXED_HEIGHT, 0, 0, 60), n.placement());
        assertEquals(Terrain.BURY, n.terrain());
    }

    @Test
    void fixedHeightReadsRange() {
        NaturalDefinition n = parse("""
                id: ruina
                structure: ruina
                placement:
                  type: fixed-height
                  min-y: 30
                  max-y: 90
                terrain: encapsulate
                """);

        assertEquals(new NaturalDefinition.Placement(PlacementType.FIXED_HEIGHT, 0, 30, 90), n.placement());
        assertEquals(Terrain.ENCAPSULATE, n.terrain());
    }

    @Test
    void missingStructureThrows() {
        assertThrows(IllegalArgumentException.class, () -> parse("id: ruina"));
    }

    @Test
    void missingIdThrows() {
        assertThrows(IllegalArgumentException.class, () -> parse("structure: ruina"));
    }

    @Test
    void avoidChunksClampedTo16() {
        NaturalDefinition n = parse("""
                id: ruina
                structure: ruina
                avoid:
                  structure-set: minecraft:villages
                  chunks: 40
                """);

        assertEquals(16, n.avoid().chunks());
    }

    @Test
    void spacingAndSeparationAreClampedButNotFixed() {
        NaturalDefinition n = parse("""
                id: ruina
                structure: ruina
                spacing: 4
                separation: 8
                """);

        assertEquals(4, n.spacing());
        assertEquals(8, n.separation());
        assertEquals(4096, parse("id: a\nstructure: a\nspacing: 99999").spacing());
        assertEquals(1, parse("id: a\nstructure: a\nspacing: -3").spacing());
    }

    @Test
    void respawnDurationParsed() {
        NaturalDefinition n = parse("""
                id: ruina
                structure: ruina
                respawn: 7d
                """);

        assertEquals(604_800_000L, n.respawnMillis());
    }

    @Test
    void mobGuardianKeepsFallback() {
        NaturalDefinition n = parse("""
                id: ruina
                structure: ruina
                guardians:
                  - mob: forest_goblin
                    fallback: ZOMBIE
                    amount: 2
                  - entity: SKELETON
                    burns-in-day: true
                """);

        assertEquals(List.of(new GuardianSpec("forest_goblin", null, "ZOMBIE", 2),
                new GuardianSpec(null, "SKELETON", null, 1, true)), n.guardians());
    }

    @Test
    void defaultSaltIsStableAndPositive() {
        int salt = NaturalParser.defaultSalt("forgotten_crypt");

        assertEquals(salt, NaturalParser.defaultSalt("forgotten_crypt"));
        assertTrue(salt >= 0);
        assertNotEquals(salt, NaturalParser.defaultSalt("otra_ruina"));
    }
}
