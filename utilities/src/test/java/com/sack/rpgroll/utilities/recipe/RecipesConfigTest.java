package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.block.BlockFile;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.materials.MaterialsConfig;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Source;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

public class RecipesConfigTest {
    private static final Set<String> DEVICES = Set.of("energy_cable_t1", "energy_cable_t2", "energy_cable_t3",
            "gen_coal", "gen_lava", "gen_biomass", "gen_combustion", "solar_panel", "energy_cell", "charging_station", "battery_bank",
            "accumulator_industrial", "station_industrial", "station_advanced", "battery_portable", "energy_meter",
            "energy_cable_t4", "energy_cable_t5", "accumulator_quantum", "accumulator_stabilized", "station_quantum");
    private static final Set<String> RESERVED = Set.of("station_tech_basic", "compress_dirt");

    private static YamlConfiguration resource(String path) throws Exception {
        try (var in = RecipesConfigTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    private static Set<String> ingredientIds() throws Exception {
        MaterialsConfig m = MaterialsConfig.load(resource("/materials.yml"), x -> true, id -> false);
        Set<String> ids = new HashSet<>(m.tiers().keySet());
        for (Material base : m.bases()) {
            for (int n = 1; n <= 5; n++) ids.add("compressed_" + base.name().toLowerCase() + "_x" + n);
        }
        return ids;
    }

    private static RecipesConfig load(ConfigurationSection y, Set<String> ingredients, Set<String> outputs) {
        return RecipesConfig.load(y, ingredients::contains, outputs::contains, RESERVED,
                t -> EnergyConfig.DEFAULTS.tier(t).capacity(), m -> true);
    }

    /** El recipes.yml del jar, solo. */
    public static RecipesConfig bundled() throws Exception {
        Set<String> ing = ingredientIds();
        Set<String> out = new HashSet<>(ing);
        out.addAll(DEVICES);
        return load(resource("/recipes.yml"), ing, out);
    }

    /** Los dispositivos de la base con su receta en blocks/ (los tanques y la bomba nunca estuvieron en recipes.yml). */
    public static final List<String> BASE_DEVICES = List.of("energy_cable_t1", "energy_cable_t2", "energy_cable_t3",
            "gen_coal", "gen_biomass", "solar_panel", "gen_lava", "gen_combustion", "energy_cell", "battery_bank",
            "accumulator_industrial", "charging_station", "station_tech_basic", "station_industrial", "station_advanced",
            "energy_cable_t4", "energy_cable_t5", "accumulator_quantum", "accumulator_stabilized", "station_quantum");

    /** Un Source por archivo del jar, como el que la base registra para cada bloque. */
    public static List<Source> baseDeviceSources() throws Exception {
        List<Source> out = new ArrayList<>();
        for (String id : BASE_DEVICES) {
            BlockFile.Result r = BlockFile.parse(id, resource("/blocks/" + id + ".yml"),
                    t -> EnergyConfig.DEFAULTS.tier(t).capacity());
            assertNotNull(r.def(), id);
            out.add(new Source("blocks/" + id + ".yml", BlockFile.recipeSection(r.def(), 1, 1)));
        }
        return out;
    }

    /** Lo que carga la base al arrancar: recipes.yml y el craft de los 20 dispositivos; también lo usa RecipeCoverageTest. */
    public static RecipesConfig bundledWithDevices() throws Exception {
        Set<String> ing = ingredientIds();
        Set<String> out = new HashSet<>(ing);
        out.addAll(DEVICES);
        out.add("station_tech_basic");
        List<Source> all = new ArrayList<>(List.of(new Source(RecipesConfig.BASE_FILE, resource("/recipes.yml"))));
        all.addAll(baseDeviceSources());
        return RecipesConfig.load(all, ing::contains, out::contains, RESERVED,
                t -> t == 1 ? 10_000 : t == 2 ? 100_000 : 1_000_000, m -> true, id -> java.util.Optional.empty(),
                java.util.Map.of(), List.of());
    }

    private static YamlConfiguration yaml(String text) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.load(new StringReader(text));
        return y;
    }

    /** Los ids a, b, c, d, e, f, g, h, i valen de ingrediente y de salida. */
    private static RecipesConfig small(String text) throws Exception {
        Set<String> ids = Set.of("a", "b", "c", "d", "gear");
        return load(yaml(text), ids, ids);
    }

    /** Sus recetas están ahora en el craft de su archivo de blocks/. */
    @Test
    void bundledFileHasNoBaseDevice() throws Exception {
        Set<String> keys = resource("/recipes.yml").getConfigurationSection("recipes").getKeys(false);
        assertEquals(List.of(), BASE_DEVICES.stream().filter(keys::contains).toList());
    }

    @Test
    void bundledFileHas34ValidRecipes() throws Exception {
        RecipesConfig c = bundled();
        assertEquals(List.of(), c.problems());
        assertEquals(34, c.recipes().size());
        for (int t = 1; t <= 4; t++) {
            int tier = t;
            List<UtilRecipe> of = c.recipes().stream().filter(r -> r.tier() == tier).toList();
            assertEquals(t == 1 ? 14 : t == 2 ? 13 : t == 3 ? 5 : 2, of.size());
            long energy = t == 1 ? 0 : t == 2 ? 1000 : t == 3 ? 10000 : 100000;
            assertTrue(of.stream().allMatch(r -> r.energy() == energy), "energía de T" + t);
        }
    }

    /** Las recetas de los dispositivos de la base están en el craft de su archivo de blocks/. */
    @Test
    void bundledFileHasNoBaseDeviceRecipe() throws Exception {
        List<String> ids = bundled().recipes().stream().map(UtilRecipe::id).toList();
        for (String id : List.of("energy_cable_t1", "energy_cable_t2", "energy_cable_t3", "gen_coal", "gen_biomass",
                "solar_panel", "gen_lava", "gen_combustion", "energy_cell", "battery_bank", "accumulator_industrial",
                "charging_station", "station_tech_basic", "station_industrial", "station_advanced")) {
            assertFalse(ids.contains(id), id);
        }
        assertTrue(ids.containsAll(List.of("battery_portable", "energy_meter")));
    }

    @Test
    void noTierOneRecipeUsesDiamondOrObsidianDust() throws Exception {
        for (UtilRecipe r : bundled().recipes()) {
            if (r.tier() != 1) continue;
            assertTrue(r.inputs().stream().noneMatch(p -> p.key().equals("dust_diamond")
                    || p.key().equals("dust_obsidian")), r.id());
        }
        MaterialsConfig m = MaterialsConfig.load(resource("/materials.yml"), x -> true, id -> false);
        assertEquals(2, m.tiers().get("dust_diamond"));
        assertEquals(2, m.tiers().get("dust_obsidian"));
    }

    @Test
    void badRecipesAreSkippedWithAReason() throws Exception {
        RecipesConfig c = small("""
                recipes:
                  Bad-Id: {tier: 1, ingredients: {COAL: 1}}
                  compress_dirt: {tier: 1, ingredients: {COAL: 1}}
                  tier_text: {tier: "1", ingredients: {COAL: 1}}
                  tier_five: {tier: 5, ingredients: {COAL: 1}}
                  tier_zero: {tier: 0, ingredients: {COAL: 1}}
                  tier_big: {tier: 5000000000, ingredients: {COAL: 1}}
                  tier_missing: {ingredients: {COAL: 1}}
                  not_a_section: 5
                  no_ingredients: {tier: 1}
                  ing_list: {tier: 1, ingredients: [COAL]}
                  ing_ten: {tier: 1, ingredients: {a: 1, b: 1, c: 1, d: 1, COAL: 1, IRON_INGOT: 1, GOLD_INGOT: 1, COPPER_INGOT: 1, DIAMOND: 1, EMERALD: 1}}
                  ing_zero: {tier: 1, ingredients: {COAL: 0}}
                  ing_65: {tier: 1, ingredients: {COAL: 65}}
                  ing_double: {tier: 1, ingredients: {COAL: 1.5}}
                  ing_air: {tier: 1, ingredients: {AIR: 1}}
                  ing_unknown: {tier: 1, ingredients: {NOPE_ITEM: 1}}
                  ing_device: {tier: 1, ingredients: {gen_coal: 1}}
                  ing_mixed_case: {tier: 1, ingredients: {Coal: 1}}
                  out_vanilla: {tier: 1, ingredients: {COAL: 1}, output: IRON_INGOT}
                  out_unknown: {tier: 1, ingredients: {COAL: 1}, output: nothing}
                  out_missing_id: {tier: 1, ingredients: {COAL: 1}}
                  amount_double: {tier: 1, ingredients: {COAL: 1}, output: a, amount: 1.5}
                  amount_zero: {tier: 1, ingredients: {COAL: 1}, output: a, amount: 0}
                  energy_t1: {tier: 1, ingredients: {COAL: 1}, output: a, energy: 1}
                  energy_over: {tier: 2, ingredients: {COAL: 1}, output: a, energy: 100001}
                  energy_text: {tier: 2, ingredients: {COAL: 1}, output: a, energy: "5"}
                  good: {tier: 2, ingredients: {COAL: 2}, output: a, amount: 3, energy: 100000}
                """);
        assertEquals(List.of("good"), c.recipes().stream().map(UtilRecipe::id).toList());
        assertEquals(List.of(
                new Problem("Bad-Id", "id"), new Problem("compress_dirt", "id"),
                new Problem("tier_text", "tier"), new Problem("tier_five", "tier"), new Problem("tier_zero", "tier"), new Problem("tier_big", "tier"),
                new Problem("tier_missing", "tier"), new Problem("not_a_section", "tier"),
                new Problem("no_ingredients", "ingredients"), new Problem("ing_list", "ingredients"),
                new Problem("ing_ten", "ingredients"), new Problem("ing_zero", "ingredients"),
                new Problem("ing_65", "ingredients"), new Problem("ing_double", "ingredients"),
                new Problem("ing_air", "ingredients"), new Problem("ing_unknown", "ingredients"),
                new Problem("ing_device", "ingredients"), new Problem("ing_mixed_case", "ingredients"),
                new Problem("out_vanilla", "output"), new Problem("out_unknown", "output"),
                new Problem("out_missing_id", "output"),
                new Problem("amount_double", "amount"), new Problem("amount_zero", "amount"),
                new Problem("energy_t1", "energy"), new Problem("energy_over", "energy"),
                new Problem("energy_text", "energy")), c.problems());
        UtilRecipe good = c.recipes().get(0);
        assertEquals(new UtilRecipe.Part("a", 3), good.output());
        assertEquals("station_industrial", good.station());
        assertEquals(100_000, good.energy());
    }

    /** {@code small} acepta cualquier material como ítem: lo que los descarta es ser LEGACY. */
    @Test
    void legacyMaterialsAreNotIngredients() throws Exception {
        RecipesConfig c = small("""
                recipes:
                  a: {tier: 1, ingredients: {LEGACY_DIAMOND: 1}}
                  b: {tier: 1, ingredients: {DIAMOND: 1}}
                """);
        assertEquals(List.of(new Problem("a", "ingredients")), c.problems());
        assertEquals(List.of("b"), c.recipes().stream().map(UtilRecipe::id).toList());
    }

    @Test
    void cycleSkipsTheRecipeThatClosesIt() throws Exception {
        RecipesConfig c = small("""
                recipes:
                  a: {tier: 1, ingredients: {b: 1}}
                  b: {tier: 1, ingredients: {c: 1}}
                  c: {tier: 1, ingredients: {a: 1}}
                  d: {tier: 1, ingredients: {d: 1}}
                """);
        assertEquals(List.of("a", "b"), c.recipes().stream().map(UtilRecipe::id).toList());
        assertEquals(List.of(new Problem("c", "cycle"), new Problem("d", "cycle")), c.problems());
    }

    @Test
    void invalidDefaultEnergyFallsBack() throws Exception {
        RecipesConfig c = small("""
                energy: {2: -5, 3: "x"}
                recipes:
                  a: {tier: 2, ingredients: {COAL: 1}}
                  b: {tier: 3, ingredients: {COAL: 1}}
                """);
        assertEquals(List.of(1000L, 10000L), c.recipes().stream().map(UtilRecipe::energy).toList());
        assertEquals(List.of(new Problem("energy.2", "energy"), new Problem("energy.3", "energy")), c.problems());
    }

    /** La mesa cuántica: sin energy en la receta ni energy.4 en el archivo, 100 000 RE. */
    @Test
    void tier4TableRecipeUsesTheDefaultEnergy() throws Exception {
        RecipesConfig c = small("""
                recipes:
                  a: {tier: 4, ingredients: {COAL: 1}}
                """);
        assertEquals(List.of(), c.problems());
        UtilRecipe r = c.recipes().get(0);
        assertEquals(4, r.tier());
        assertEquals("station_quantum", r.station());
        assertEquals(100_000, r.energy());
    }

    @Test
    void energy4IsRead() throws Exception {
        RecipesConfig ok = small("energy: {4: 250000}\nrecipes:\n  a: {tier: 4, ingredients: {COAL: 1}}\n");
        assertEquals(250_000, ok.recipes().get(0).energy());
        RecipesConfig bad = small("energy: {4: -1}\nrecipes:\n  a: {tier: 4, ingredients: {COAL: 1}}\n");
        assertEquals(100_000, bad.recipes().get(0).energy());
        assertEquals(List.of(new Problem("energy.4", "energy")), bad.problems());
    }

    /** No hay mesa T5: los materiales T5 los hace la fabricadora molecular. */
    @Test
    void tier5TableRecipeIsSkipped() throws Exception {
        RecipesConfig c = small("recipes:\n  a: {tier: 5, ingredients: {COAL: 1}}\n");
        assertEquals(List.of(), c.recipes());
        assertEquals(List.of(new Problem("a", "tier")), c.problems());
    }

    @Test
    void bundledFileHasTheTier4Energy() throws Exception {
        assertEquals(100_000, resource("/recipes.yml").getLong("energy.4"));
    }
}
