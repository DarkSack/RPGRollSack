package com.sack.rpgroll.utilities.block;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Los 15 dispositivos de serie de la base, en blocks/: las mismas cifras, recetas y nombres que tenían en código. */
class BaseBlocksTest {
    /** id, tipo, tier, números y combustibles de hoy. */
    private record Stock(String type, int tier, Map<String, Long> numbers, Map<String, Long> fuels) {}

    private static final List<String> BIOMASS = List.of("WHEAT", "WHEAT_SEEDS", "BEETROOT", "BEETROOT_SEEDS", "CARROT",
            "POTATO", "MELON_SLICE", "PUMPKIN", "SUGAR_CANE", "KELP", "BAMBOO", "CACTUS", "APPLE", "SWEET_BERRIES",
            "OAK_SAPLING", "SPRUCE_SAPLING", "BIRCH_SAPLING", "JUNGLE_SAPLING", "ACACIA_SAPLING", "DARK_OAK_SAPLING",
            "CHERRY_SAPLING", "MANGROVE_PROPAGULE", "OAK_LEAVES", "SPRUCE_LEAVES", "BIRCH_LEAVES", "JUNGLE_LEAVES",
            "ACACIA_LEAVES", "DARK_OAK_LEAVES", "SHORT_GRASS", "FERN", "VINE", "ROTTEN_FLESH");

    private static final Map<String, Stock> STOCK = new LinkedHashMap<>();
    static {
        for (int t = 1; t <= 5; t++) STOCK.put("energy_cable_t" + t, new Stock("cable", t, Map.of(), Map.of()));
        STOCK.put("gen_coal", new Stock("generator_fuel", 1, Map.of("re-per-tick", 20L),
                Map.of("COAL", 1_600L, "CHARCOAL", 1_600L, "COAL_BLOCK", 16_000L)));
        STOCK.put("gen_biomass", new Stock("generator_fuel", 1, Map.of("re-per-tick", 10L),
                BIOMASS.stream().collect(Collectors.toMap(Function.identity(), m -> 200L))));
        STOCK.put("solar_panel", new Stock("solar", 1, Map.of("re-per-tick", 4L), Map.of()));
        STOCK.put("gen_lava", new Stock("generator_lava", 1, Map.of("re-per-tick", 40L, "re-per-bucket", 20_000L), Map.of()));
        STOCK.put("gen_combustion", new Stock("generator_combustion", 2, Map.of("re-per-tick", 100L, "mb-per-tick", 1L),
                Map.of()));
        STOCK.put("energy_cell", new Stock("battery", 1, Map.of(), Map.of()));
        STOCK.put("battery_bank", new Stock("battery", 2, Map.of(), Map.of()));
        STOCK.put("accumulator_industrial", new Stock("battery", 3, Map.of(), Map.of()));
        STOCK.put("accumulator_quantum", new Stock("battery", 4, Map.of(), Map.of()));
        STOCK.put("accumulator_stabilized", new Stock("battery", 5, Map.of(), Map.of()));
        STOCK.put("charging_station", new Stock("charging_station", 1, Map.of(), Map.of()));
        STOCK.put("station_tech_basic", new Stock("table", 1, Map.of(), Map.of()));
        STOCK.put("station_industrial", new Stock("table", 2, Map.of(), Map.of()));
        STOCK.put("station_advanced", new Stock("table", 3, Map.of(), Map.of()));
        STOCK.put("station_quantum", new Stock("table", 4, Map.of(), Map.of()));
    }

    /** Las recetas que traía recipes.yml antes de pasar a cada archivo. */
    private static final Map<String, String> CRAFTS = Map.ofEntries(
            Map.entry("energy_cable_t1", "{tier: 1, ingredients: {wire: 4, CLAY_BALL: 1}, amount: 4}"),
            Map.entry("gen_coal", "{tier: 1, ingredients: {casing_basic: 1, FURNACE: 1, coil: 2, gear: 2}}"),
            Map.entry("solar_panel", "{tier: 1, ingredients: {casing_basic: 1, GLASS: 3, LAPIS_LAZULI: 3, circuit_basic: 1}}"),
            Map.entry("gen_lava", "{tier: 1, ingredients: {casing_basic: 1, BUCKET: 1, BRICKS: 4, coil: 4, circuit_basic: 1}}"),
            Map.entry("gen_biomass", "{tier: 1, ingredients: {casing_basic: 1, COMPOSTER: 1, coil: 2, gear: 2}}"),
            Map.entry("energy_cell", "{tier: 1, ingredients: {casing_basic: 1, coil: 2, circuit_basic: 1, REDSTONE_BLOCK: 1}}"),
            Map.entry("charging_station", "{tier: 1, ingredients: {casing_basic: 1, plate_metal: 2, coil: 2, circuit_basic: 2}}"),
            Map.entry("station_industrial",
                    "{tier: 1, ingredients: {casing_basic: 2, circuit_basic: 2, gear: 4, coil: 2, SMITHING_TABLE: 1}}"),
            Map.entry("energy_cable_t2", "{tier: 2, ingredients: {wire: 4, alloy_conductive: 1, CLAY_BALL: 1}, amount: 4}"),
            Map.entry("battery_bank",
                    "{tier: 2, ingredients: {casing_industrial: 1, cell_component: 4, circuit_advanced: 1, alloy_conductive: 2}}"),
            Map.entry("gen_combustion", "{tier: 2, ingredients: {casing_industrial: 1, motor: 1, piston_industrial: 2,"
                    + " BUCKET: 1, circuit_advanced: 1}}"),
            Map.entry("station_advanced", "{tier: 2, ingredients: {casing_industrial: 2, circuit_advanced: 2, motor: 2,"
                    + " piston_industrial: 2, alloy_reinforced: 2}}"),
            Map.entry("energy_cable_t3", "{tier: 3, ingredients: {crystal_energy: 1, alloy_conductive: 2, GLASS: 2}, amount: 4}"),
            Map.entry("accumulator_industrial",
                    "{tier: 3, ingredients: {casing_advanced: 1, crystal_energy: 4, cell_component: 4, processor: 1}}"),
            Map.entry("station_quantum",
                    "{tier: 3, ingredients: {casing_advanced: 2, processor_advanced: 2, crystal_energy: 4, alloy_ender: 4}}"),
            Map.entry("energy_cable_t4", "{tier: 4, ingredients: {dust_enriched_copper: 2, alloy_conductive: 2,"
                    + " crystal_energy: 1, GLASS: 2}, amount: 4}"),
            Map.entry("energy_cable_t5", "{tier: 4, ingredients: {dust_enriched_copper: 4, crystal_stabilized: 1,"
                    + " component_dimensional: 1, GLASS: 2}, amount: 4}"),
            Map.entry("accumulator_quantum", "{tier: 4, ingredients: {casing_advanced: 1, material_dense: 4, graphite: 8,"
                    + " core_advanced: 1, processor_quantum: 1}}"));

    /** Sin receta de mesa: la hace la fabricadora molecular. */
    private static final String FABRICATED = "accumulator_stabilized";

    private static YamlConfiguration file(String id) {
        File f = new File("src/main/resources/blocks/" + id + ".yml");
        assertTrue(f.isFile(), f.getPath());
        return YamlConfiguration.loadConfiguration(f);
    }

    private static Map<String, Object> flat(ConfigurationSection s) {
        return s == null ? null : new java.util.TreeMap<>(s.getValues(true).entrySet().stream()
                .filter(e -> !(e.getValue() instanceof ConfigurationSection))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
    }

    @Test void stockFilesAreTodaysDevices() {
        STOCK.forEach((id, want) -> {
            BlockDef d = TestBlocks.stock(id);
            assertEquals(want.type(), d.type(), id);
            assertEquals(want.tier(), d.tier(), id);
            assertTrue(d.enabled(), id);
            assertEquals(want.numbers(), d.numbers(), id);
            assertEquals(want.fuels(), d.fuels(), id);
            assertNull(d.model(), id); // el arte es el de su id en el pack
            assertNull(d.menu(), id);
        });
    }

    /** Ningún renovable supera a uno de combustible del mismo nivel (la tabla de balance). */
    @Test void renewableNeverBeatsFuelOfSameTier() {
        long coal = TestBlocks.stock("gen_coal").numbers().get("re-per-tick");
        long lava = TestBlocks.stock("gen_lava").numbers().get("re-per-tick");
        long solar = TestBlocks.stock("solar_panel").numbers().get("re-per-tick");
        long biomass = TestBlocks.stock("gen_biomass").numbers().get("re-per-tick");
        assertTrue(solar <= coal && biomass <= coal && solar <= lava);
        assertEquals(32_000, coal * TestBlocks.stock("gen_coal").fuels().get("COAL"));
        assertEquals(20_000, TestBlocks.stock("gen_lava").numbers().get("re-per-bucket"));
    }

    @Test void stockCraftsAreTodays() throws Exception {
        for (String id : STOCK.keySet()) {
            ConfigurationSection craft = file(id).getConfigurationSection("craft");
            if (id.equals(FABRICATED)) {
                assertNull(craft, id);
                continue;
            }
            if (id.equals("station_tech_basic")) {
                assertNull(craft, id); // su receta es la fija de la mesa de crafteo
                continue;
            }
            YamlConfiguration want = new YamlConfiguration();
            want.loadFromString("craft: " + CRAFTS.get(id));
            assertEquals(flat(want.getConfigurationSection("craft")), flat(craft), id);
        }
    }

}
