package com.sack.rpgroll.utilities.fluid;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FluidsConfigTest {
    private static final Set<Material> ITEMS = Set.of(Material.WATER_BUCKET, Material.LAVA_BUCKET, Material.MILK_BUCKET, Material.STONE);
    private static final Set<Material> BLOCKS = Set.of(Material.WATER, Material.LAVA, Material.STONE);

    private static YamlConfiguration resource(String path) throws Exception {
        try (var in = FluidsConfigTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    private static FluidsConfig load(YamlConfiguration y) {
        return FluidsConfig.load(y, ITEMS::contains, BLOCKS::contains);
    }

    @Test
    void defaultsLoad() throws Exception {
        FluidsConfig c = load(resource("/fluids.yml"));
        assertEquals(List.of(), c.problems());
        assertEquals(List.of("water", "milk", "lava", "distilled_water", "crude_oil", "fuel", "molten_iron", "molten_gold",
                "molten_copper", "experience"), List.copyOf(c.fluids().keySet()));
        FluidDef water = c.fluids().get("water");
        assertEquals(Material.WATER_BUCKET, water.bucket());
        assertEquals(Material.WATER, water.block());
        assertEquals(0x3F76E4, water.color());
        assertEquals("Agua", water.names().get("es"));
        assertEquals("Water", water.names().get("en"));
        assertNotNull(water.names().get("pt_BR"));
        assertEquals(Material.MILK_BUCKET, c.fluids().get("milk").bucket());
        assertNull(c.fluids().get("milk").block());
        FluidDef fuel = c.fluids().get("fuel");
        assertNull(fuel.bucket());
        assertNull(fuel.block());
        assertEquals(0xC9A227, fuel.color());
        assertEquals(Material.LAVA, c.fluids().get("lava").block());
        assertNull(c.fluids().get("tar"));
    }

    @Test
    void badEntriesAreSkipped() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                fluids:
                  good: {name: {es: Bueno, en: Good, pt_BR: Bom}, color: "#102030"}
                  Bad-Id: {name: {es: X}, color: "#102030"}
                  no_color: {name: {es: X}, color: "rojo"}
                  bad_bucket: {name: {es: X}, color: "#102030", bucket: WATER}
                  unknown_bucket: {name: {es: X}, color: "#102030", bucket: NOT_A_THING}
                  bad_block: {name: {es: X}, color: "#102030", block: WATER_BUCKET}
                """);
        FluidsConfig c = load(y);
        assertEquals(Set.of("good"), c.fluids().keySet());
        assertEquals(0x102030, c.fluids().get("good").color());
        assertEquals(List.of("Bad-Id: id", "no_color: color", "bad_bucket: bucket", "unknown_bucket: bucket",
                "bad_block: block"), c.problems());
    }

    @Test
    void missingSectionGivesNothing() {
        FluidsConfig c = load(new YamlConfiguration());
        assertTrue(c.fluids().isEmpty());
        assertTrue(c.problems().isEmpty());
    }

    /** Un servidor instalado antes de la 4D no tiene la experiencia en su archivo; lo demás que falte lo quitó el dueño. */
    @Test
    void experienceComesFromTheJarIfTheFileDoesNotNameIt() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("fluids: {water: {color: '#102030'}}");
        FluidsConfig c = FluidsConfig.load(y, resource("/fluids.yml"), ITEMS::contains, BLOCKS::contains);
        assertEquals(List.of("water", "experience"), List.copyOf(c.fluids().keySet()));
        assertEquals(List.of(), c.problems());
        assertNull(c.get(Experience.FLUID).bucket());
        y.loadFromString("fluids: {experience: {color: '#010203'}}");
        assertEquals(0x010203, FluidsConfig.load(y, resource("/fluids.yml"), ITEMS::contains, BLOCKS::contains).get("experience").color());
        y.loadFromString("fluids: {experience: {color: verde}}");
        assertEquals(List.of("experience: color"), FluidsConfig.load(y, resource("/fluids.yml"), ITEMS::contains, BLOCKS::contains).problems());
    }
}
