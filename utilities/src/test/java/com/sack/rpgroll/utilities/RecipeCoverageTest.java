package com.sack.rpgroll.utilities;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.energy.EnergyMeter;
import com.sack.rpgroll.utilities.energy.charge.PortableBattery;
import com.sack.rpgroll.utilities.machine.Upgrades;
import com.sack.rpgroll.utilities.materials.CompressionRecipes;
import com.sack.rpgroll.utilities.materials.MaterialItems;
import com.sack.rpgroll.utilities.materials.MaterialsConfig;
import com.sack.rpgroll.utilities.recipe.FirstTableRecipe;
import com.sack.rpgroll.utilities.recipe.RecipesConfigTest;
import com.sack.rpgroll.utilities.recipe.TableType;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** Con las recetas del jar se fabrica todo lo que registra el plugin, y se llega a T3 sin ninguna expansión. */
class RecipeCoverageTest {
    private final MaterialsConfig config = MaterialsConfig.load(ResourcePackTest.yaml("/materials.yml"), m -> true,
            id -> false);
    private final MaterialItems materials = new MaterialItems(null, config);

    /** Lo que solo hace una máquina de RPGRoll-Utilities-Machines, que comprueba que todo se puede fabricar. */
    static final Set<String> MADE_BY_MACHINES = Set.of("accumulator_stabilized", "silicon", "wafer_silicon", "graphite",
            "dust_enriched_iron", "dust_enriched_gold", "dust_enriched_copper", "scrap", "material_dense", "circuit_quantum",
            "processor_quantum", "crystal_stabilized", "material_transcendent");
    /** Lo de la mesa cuántica: pide algo de lo anterior. */
    private static final Set<String> NEEDS_MACHINES = Set.of("core_advanced", "component_dimensional", "energy_cable_t4",
            "energy_cable_t5", "accumulator_quantum");

    private static List<UtilRecipe> tableRecipes() throws Exception {
        List<UtilRecipe> out = RecipesConfigTest.bundledWithDevices().recipes();
        assertEquals(52, out.size());
        return out;
    }

    /** Las de las mesas, la primera mesa y la compresión. */
    private List<UtilRecipe> allRecipes() throws Exception {
        List<UtilRecipe> out = new ArrayList<>(tableRecipes());
        out.add(FirstTableRecipe.recipe());
        out.addAll(new CompressionRecipes(materials, config.bases(), null).recipes());
        return out;
    }

    private static Set<String> outputs(List<UtilRecipe> recipes) {
        Set<String> out = new TreeSet<>();
        recipes.forEach(r -> out.add(r.output().key()));
        return out;
    }

    @Test void everythingHasARecipe() throws Exception {
        Set<String> missing = new TreeSet<>(materials.ids());
        missing.add(PortableBattery.ID);
        missing.add(EnergyMeter.ID);
        // DebugBufferType no entra: solo existe con debug.test-devices
        for (DeviceType t : ResourcePackTest.baseTypes()) missing.add(t.id());
        assertTrue(missing.containsAll(List.of("gear", "compressed_sand_x5", "gen_coal", "station_advanced")),
                "faltan ids esperados en la lista: " + missing);
        missing.remove(Upgrades.FILTER);
        missing.removeAll(Upgrades.IDS); // su receta viene con las expansiones: sin máquinas no sirven
        missing.removeAll(MADE_BY_MACHINES);
        missing.removeAll(outputs(allRecipes()));
        assertEquals(Set.of(), missing, "ids sin receta");
    }

    /** Cada dispositivo de energía y mesa de blocks/ sale de alguna receta (la mesa básica, de la receta fija). */
    @Test void everyStockBlockHasARecipe() throws Exception {
        Set<String> ids = new TreeSet<>();
        ResourcePackTest.baseTypes().forEach(t -> ids.add(t.id()));
        assertEquals(new TreeSet<>(RecipesConfigTest.BASE_DEVICES), ids);
        ids.removeAll(outputs(allRecipes()));
        ids.removeAll(MADE_BY_MACHINES);
        assertEquals(Set.of(), ids, "dispositivos sin receta");
    }

    @Test void tierThreeIsReachableWithTheBaseOnly() throws Exception {
        List<UtilRecipe> all = allRecipes();
        Set<String> made = new TreeSet<>();
        boolean progress = true;
        while (progress) {
            progress = false;
            for (UtilRecipe r : all) {
                if (canMake(r, made)) progress |= made.add(r.output().key());
            }
        }
        Set<String> missing = outputs(tableRecipes());
        missing.removeAll(made);
        assertTrue(missing.containsAll(NEEDS_MACHINES), "ya no piden nada de una máquina: " + missing);
        missing.removeAll(NEEDS_MACHINES);
        assertEquals(Set.of(), missing, "salidas que no se pueden fabricar solo con la base");
    }

    /** Los bloques de blocks/ de la base traen su receta en su archivo, y solo piden cosas que se pueden fabricar. */
    @Test void baseBlocksHaveAValidCraft() throws Exception {
        Set<String> made = outputs(allRecipes());
        for (String id : List.of("tank_basic", "tank_industrial", "tank_advanced", "pump")) {
            var y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                    java.nio.file.Path.of("src/main/resources/blocks", id + ".yml").toFile());
            var def = com.sack.rpgroll.utilities.block.BlockFile.parse(id, y, t -> EnergyConfig.DEFAULTS.tier(t).capacity()).def();
            var c = com.sack.rpgroll.utilities.recipe.RecipesConfig.load(
                    com.sack.rpgroll.utilities.block.BlockFile.recipeSection(def, 1, 1), materials::has, id::equals, Set.of(),
                    t -> EnergyConfig.DEFAULTS.tier(t).capacity(), m -> true);
            assertEquals(List.of(), c.problems(), id);
            assertEquals(1, c.recipes().size(), id);
            assertTrue(canMake(c.recipes().get(0), made), id);
        }
    }

    private static boolean canMake(UtilRecipe r, Set<String> made) {
        boolean station = r.station().equals(UtilRecipe.CRAFTING)
                || IntStream.rangeClosed(r.tier(), 3).anyMatch(t -> made.contains(TableType.id(t)));
        boolean energy = r.energy() == 0 || made.containsAll(List.of("gen_coal", "energy_cable_t1"));
        return station && energy && r.inputs().stream().allMatch(p -> p.equals(Part.EMPTY)
                || Material.getMaterial(p.key()) != null || made.contains(p.key()));
    }
}
