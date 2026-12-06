package com.sack.rpgroll.utilities.machines;

import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockFile;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.machine.Upgrades;
import com.sack.rpgroll.utilities.materials.CompressionRecipes;
import com.sack.rpgroll.utilities.materials.MaterialItems;
import com.sack.rpgroll.utilities.materials.MaterialsConfig;
import com.sack.rpgroll.utilities.recipe.FirstTableRecipe;
import com.sack.rpgroll.utilities.recipe.RecipesConfig;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Machine;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Source;
import com.sack.rpgroll.utilities.recipe.TableType;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** Los blocks/ y el recipes.yml de Machines leídos con las reglas de verdad, junto al recipes.yml de la base. */
class MachinesYmlTest {
    /** Lo que se funde en un horno y aquí importa: lo que da la trituradora, o lo que se puede triturar. */
    private static final Map<String, String> SMELTING = Map.ofEntries(Map.entry("RAW_IRON", "IRON_INGOT"),
            Map.entry("RAW_GOLD", "GOLD_INGOT"), Map.entry("RAW_COPPER", "COPPER_INGOT"), Map.entry("IRON_ORE", "IRON_INGOT"),
            Map.entry("GOLD_ORE", "GOLD_INGOT"), Map.entry("COPPER_ORE", "COPPER_INGOT"), Map.entry("COAL_ORE", "COAL"),
            Map.entry("DIAMOND_ORE", "DIAMOND"), Map.entry("COBBLESTONE", "STONE"), Map.entry("COBBLED_DEEPSLATE", "DEEPSLATE"),
            Map.entry("SAND", "GLASS"));
    /** Pepita, lingote y bloque, o gema y bloque: en la mesa vanilla, 9 por 1 en los dos sentidos. */
    private static final List<List<String>> STORAGE = List.of(List.of("IRON_NUGGET", "IRON_INGOT", "IRON_BLOCK"),
            List.of("GOLD_NUGGET", "GOLD_INGOT", "GOLD_BLOCK"), List.of("COPPER_NUGGET", "COPPER_INGOT", "COPPER_BLOCK"),
            List.of("RAW_IRON", "RAW_IRON_BLOCK"), List.of("RAW_GOLD", "RAW_GOLD_BLOCK"),
            List.of("RAW_COPPER", "RAW_COPPER_BLOCK"), List.of("COAL", "COAL_BLOCK"), List.of("REDSTONE", "REDSTONE_BLOCK"),
            List.of("LAPIS_LAZULI", "LAPIS_BLOCK"), List.of("DIAMOND", "DIAMOND_BLOCK"), List.of("EMERALD", "EMERALD_BLOCK"),
            List.of("BONE_MEAL", "BONE_BLOCK"));

    private final MaterialsConfig config = MaterialsConfig.load(yaml("/materials.yml"), m -> true, id -> false);
    private final MaterialItems materials = new MaterialItems(null, config);
    private final List<UtilRecipe> compression = new CompressionRecipes(materials, config.bases(), null).recipes();

    private static YamlConfiguration yaml(String resource) {
        var in = MachinesYmlTest.class.getResourceAsStream(resource);
        assertNotNull(in, resource);
        return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    /** Del disco: Machines y la base tienen los dos un recipes.yml. */
    private static YamlConfiguration file(String path) {
        File f = new File(path);
        assertTrue(f.isFile(), path);
        return YamlConfiguration.loadConfiguration(f);
    }

    /** Los dispositivos de la base con su receta en blocks/ (los tanques y la bomba nunca estuvieron en recipes.yml). */
    private static final List<String> BASE_DEVICES = List.of("energy_cable_t1", "energy_cable_t2", "energy_cable_t3",
            "gen_coal", "gen_biomass", "solar_panel", "gen_lava", "gen_combustion", "energy_cell", "battery_bank",
            "accumulator_industrial", "charging_station", "station_tech_basic", "station_industrial", "station_advanced");

    /** Lo que registra la base para esos bloques: un Source por archivo. */
    private static List<Source> baseDeviceSources() {
        List<Source> out = new ArrayList<>();
        for (String id : BASE_DEVICES) {
            BlockFile.Result r = BlockFile.parse(id, file("../utilities/src/main/resources/blocks/" + id + ".yml"),
                    t -> EnergyConfig.DEFAULTS.tier(t).capacity());
            assertNotNull(r.def(), id);
            out.add(new Source("blocks/" + id + ".yml", BlockFile.recipeSection(r.def(), 1.0, 1.0)));
        }
        return out;
    }

    /** Lo que registra Machines hoy: un Source por bloque, más sus mejoras. */
    private static List<Source> sources() {
        return sources(Blocks.IDS);
    }

    private static List<Source> sources(List<String> ids) {
        List<Source> out = new ArrayList<>();
        for (String id : ids) {
            out.add(new Source("Machines/blocks/" + id + ".yml", BlockFile.recipeSection(Blocks.def(id), 1.0, 1.0)));
        }
        out.add(new Source("Machines/recipes.yml", file("src/main/resources/recipes.yml")));
        return out;
    }

    private RecipesConfig load(List<UtilRecipe> extra) {
        return load(sources(), extra);
    }

    private RecipesConfig load(List<Source> machinesSources, List<UtilRecipe> extra) {
        List<UtilRecipe> fixed = new ArrayList<>(List.of(FirstTableRecipe.recipe()));
        fixed.addAll(compression);
        fixed.addAll(extra);
        List<UtilRecipe> smelting = SMELTING.entrySet().stream().map(e -> new UtilRecipe("smelt_" + e.getKey().toLowerCase(),
                "furnace", 0, 0, List.of(new Part(e.getKey(), 1)), new Part(e.getValue(), 1), 0)).toList();
        YamlConfiguration base = file("../utilities/src/main/resources/recipes.yml");
        Set<String> outputs = new HashSet<>(materials.ids());
        outputs.addAll(base.getConfigurationSection("recipes").getKeys(false)); // batería portátil y medidor
        outputs.addAll(BASE_DEVICES);
        outputs.addAll(Blocks.IDS);
        Map<String, Machine> machines = new HashMap<>();
        for (String id : Blocks.IDS) {
            BlockDef d = Blocks.def(id);
            machines.put(id, new Machine(d.tier(), d.inputs(), EnergyConfig.DEFAULTS.tier(d.tier()).capacity(), d.tanks()));
        }
        List<Source> all = new ArrayList<>(List.of(new Source("recipes.yml", base)));
        all.addAll(baseDeviceSources());
        all.addAll(machinesSources);
        return RecipesConfig.load(all, materials::has, outputs::contains, Set.of(),
                t -> t == 1 ? 0 : EnergyConfig.DEFAULTS.tier(t).capacity(), m -> true,
                id -> Optional.ofNullable(machines.get(id)), Map.of("smelting", smelting, "compression",
                        compression.stream().filter(r -> r.id().startsWith("compress_")).toList()), fixed,
                file("../utilities/src/main/resources/fluids.yml").getConfigurationSection("fluids").getKeys(false)::contains);
    }

    private static List<UtilRecipe> of(List<UtilRecipe> recipes, String station) {
        return recipes.stream().filter(r -> r.station().equals(station)).toList();
    }

    /** Las de mesa que trae Machines. */
    private static List<UtilRecipe> tables(RecipesConfig c) {
        Set<String> own = new HashSet<>(file("src/main/resources/recipes.yml").getConfigurationSection("recipes").getKeys(false));
        own.addAll(Blocks.IDS); // la receta de mesa de cada bloque lleva su id
        return c.recipes().stream().filter(r -> own.contains(r.id())).toList();
    }

    @Test void theFolderHasTheThirteenMachines() {
        assertEquals(Blocks.IDS.stream().sorted().toList(), Blocks.ids());
        // id, tier, entradas, salidas y una ranura por ingrediente: lo que daba MachineCatalog en la 4A
        assertEquals(List.of("furnace_electric 1 3 6 false", "crusher 2 3 6 false", "alloy_smelter 2 3 6 true",
                        "compactor 2 3 6 false", "press_industrial 2 3 6 false",
                        "ore_washer 3 3 6 false", "purifier 3 3 6 false", "distiller 2 1 1 false", "extruder 2 1 6 false",
                        "liquefier 3 3 1 false", "solidifier 3 1 6 false", "refinery 3 1 1 false", "crystallizer 3 3 6 false"),
                Blocks.IDS.stream().map(Blocks::def).map(d -> d.id() + " " + d.tier() + " " + d.inputs() + " " + d.outputs()
                        + " " + d.onePerIngredient()).toList());
        // capacidad de los dos depósitos de entrada y los dos de salida; 0 = no lo tiene
        Blocks.DRY.forEach(id -> assertEquals(List.of(0L, 0L, 0L, 0L), tanks(id), id));
        assertEquals(Map.of("ore_washer", List.of(8000L, 0L, 0L, 0L), "purifier", List.of(8000L, 0L, 0L, 0L),
                "distiller", List.of(8000L, 0L, 8000L, 0L), "extruder", List.of(8000L, 8000L, 0L, 0L),
                "liquefier", List.of(0L, 0L, 8000L, 8000L), "solidifier", List.of(8000L, 8000L, 0L, 0L),
                "refinery", List.of(8000L, 0L, 8000L, 0L), "crystallizer", List.of(8000L, 0L, 0L, 0L)),
                Blocks.WET.stream().collect(java.util.stream.Collectors.toMap(id -> id, MachinesYmlTest::tanks)));
        Blocks.IDS.forEach(id -> assertEquals("machine", Blocks.def(id).type(), id));
        Blocks.IDS.forEach(id -> assertTrue(Blocks.def(id).enabled(), id));
    }

    private static List<Long> tanks(String id) {
        return Blocks.def(id).tanks().stream().map(com.sack.rpgroll.utilities.api.TankSpec::capacity).toList();
    }

    /** Pasar de machines.yml a un archivo por bloque no cambia ninguna receta (copia de la 4A en los recursos de prueba). */
    @Test void sameRecipesAsBefore() {
        RecipesConfig before = load(List.of(new Source("Machines/machines.yml", yaml("/machines-4a.yml"))), List.of());
        RecipesConfig now = load(sources(Blocks.DRY), List.of());
        assertEquals(List.of(), before.problems());
        assertEquals(46 + 8 + 58, before.recipes().size());
        assertEquals(Set.of(), minus(before.recipes(), now.recipes()), "se perdieron");
        assertEquals(Set.of(), minus(now.recipes(), before.recipes()), "aparecieron");
        assertEquals(Set.of(), minus(before.imported(), now.imported()), "importadas perdidas");
        assertEquals(Set.of(), minus(now.imported(), before.imported()), "importadas nuevas");
    }

    private static Set<UtilRecipe> minus(List<UtilRecipe> a, List<UtilRecipe> b) {
        Set<UtilRecipe> out = new HashSet<>(a);
        b.forEach(out::remove);
        return out;
    }

    @Test void everyFileExplainsCopied() throws java.io.IOException {
        for (String id : Blocks.IDS) {
            String text = java.nio.file.Files.readString(Blocks.file(id));
            assertTrue(text.contains(".copied"), id);
            assertTrue(text.contains("/rpgu blocks validate"), id);
            assertTrue(text.contains("/srp publish"), id);
        }
    }

    @Test void bundledFileIsValid() {
        RecipesConfig c = load(List.of());
        assertEquals(List.of(), c.problems());
        assertEquals(8 + 8, tables(c).size());
        assertEquals(List.of(3, 32, 4, 14, 5, 9, 9, 1, 4, 10, 7, 1, 2), Blocks.IDS.stream().map(id -> of(c.recipes(), id).size()).toList());
        assertEquals(46 + 8 + 58 + 8 + 43, c.recipes().size());
        // Las del horno y las 30 de comprimir funcionan sin ocupar el recetario
        assertEquals(SMELTING.size(), of(c.imported(), "furnace_electric").size());
        assertEquals(30, of(c.imported(), "compactor").size());
    }

    @Test void everyMachineAndUpgradeHasARecipe() {
        Set<String> expected = new TreeSet<>(Upgrades.IDS);
        expected.addAll(Blocks.IDS);
        Set<String> made = new TreeSet<>();
        tables(load(List.of())).forEach(r -> made.add(r.output().key()));
        assertEquals(expected, made);
    }

    @Test void noLoopThroughVanillaStorageBlocks() {
        List<UtilRecipe> vanilla = new ArrayList<>();
        for (List<String> chain : STORAGE) {
            for (int i = 1; i < chain.size(); i++) {
                String small = chain.get(i - 1);
                String big = chain.get(i);
                vanilla.add(craft("pack_" + big, new Part(small, 9), new Part(big, 1)));
                vanilla.add(craft("unpack_" + big, new Part(big, 1), new Part(small, 9)));
            }
        }
        assertEquals(List.of(), load(vanilla).problems());
        // Y la prueba ve de verdad los bloques: un bloque que saliera más barato se omitiría
        vanilla.add(craft("cheap", new Part("IRON_BLOCK", 1), new Part("IRON_INGOT", 10)));
        assertTrue(load(vanilla).problems().stream().anyMatch(p -> p.reason().equals("gain")));
    }

    private static UtilRecipe craft(String id, Part in, Part out) {
        return new UtilRecipe(id, UtilRecipe.CRAFTING, 0, 0, List.of(in), out, 0);
    }

    @Test void oreIsNeverWorthMoreThanTwoDusts() {
        List<UtilRecipe> all = load(List.of()).recipes();
        for (String metal : List.of("IRON", "GOLD", "COPPER")) {
            String dust = "dust_" + metal.toLowerCase();
            UtilRecipe crush = only(of(all, "crusher"), "RAW_" + metal);
            assertEquals(new Part(dust, 2), crush.output(), metal);
            UtilRecipe smelt = only(of(all, "furnace_electric"), dust);
            assertEquals(new Part(metal + "_INGOT", 1), smelt.output());
            assertEquals(List.of(new Part(dust, 1)), smelt.inputs());
            assertEquals(new Part(dust, 1), only(of(all, "crusher"), metal + "_INGOT").output());
        }
    }

    /** La única receta que gasta solo eso. */
    private static UtilRecipe only(List<UtilRecipe> recipes, String input) {
        List<UtilRecipe> found = recipes.stream().filter(r -> r.inputs().size() == 1 && r.inputs().get(0).key().equals(input)).toList();
        assertEquals(1, found.size(), input);
        return found.get(0);
    }

    @Test void machinesNeedOnlyTheBase() {
        List<UtilRecipe> all = new ArrayList<>(load(List.of()).recipes().stream().filter(r -> r.ticks() == 0).toList());
        all.add(FirstTableRecipe.recipe());
        all.addAll(compression);
        Set<String> made = new TreeSet<>();
        boolean progress = true;
        while (progress) {
            progress = false;
            for (UtilRecipe r : all) {
                if (canMake(r, made)) progress |= made.add(r.output().key());
            }
        }
        for (UtilRecipe r : tables(load(List.of()))) assertTrue(made.contains(r.output().key()), r.id());
    }

    private static boolean canMake(UtilRecipe r, Set<String> made) {
        boolean station = r.station().equals(UtilRecipe.CRAFTING)
                || IntStream.rangeClosed(r.tier(), 3).anyMatch(t -> made.contains(TableType.id(t)));
        boolean energy = r.energy() == 0 || made.containsAll(List.of("gen_coal", "energy_cable_t1"));
        return station && energy && r.inputs().stream().allMatch(p -> p.equals(Part.EMPTY)
                || Material.getMaterial(p.key()) != null || made.contains(p.key()));
    }

    // ---- fluidos (4B) ----

    private static UtilRecipe byId(RecipesConfig c, String id) {
        return c.recipes().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow(() -> new AssertionError(id));
    }

    /** Cuántos minerales brutos suelta de media (sin fortuna) un bloque de mineral, como los cuenta la trituradora. */
    private static int raws(String input) {
        return input.equals("COPPER_ORE") || input.equals("DEEPSLATE_COPPER_ORE") ? 3 : 1;
    }

    @Test void washerAveragesTwoAndAHalf() {
        for (UtilRecipe r : of(load(List.of()).recipes(), "ore_washer")) {
            assertEquals(Map.of("water", 1000L), r.fluidInputs(), r.id());
            assertEquals(1, r.extras().size(), r.id());
            UtilRecipe.Extra e = r.extras().get(0);
            assertEquals(r.output().key(), e.key(), r.id());
            assertEquals(2.5, (r.output().amount() + e.amount() * e.chance()) / raws(r.inputs().get(0).key()), 1e-9, r.id());
        }
    }

    @Test void purifierYieldsThree() {
        List<UtilRecipe> all = load(List.of()).recipes();
        List<UtilRecipe> purifier = of(all, "purifier");
        for (UtilRecipe r : purifier) {
            assertEquals(Map.of("distilled_water", 1000L), r.fluidInputs(), r.id());
            assertEquals(List.of(), r.extras(), r.id());
            assertEquals(3 * raws(r.inputs().get(0).key()), r.output().amount(), r.id());
        }
        assertEquals(of(all, "ore_washer").stream().map(UtilRecipe::inputs).toList(), purifier.stream().map(UtilRecipe::inputs).toList());
    }

    /** Contando las extras como si salieran siempre, y los bloques de mineral por los brutos que sueltan. */
    @Test void noRecipeBreaksTheYieldCap() {
        for (UtilRecipe r : load(List.of()).recipes()) {
            if (r.inputs().size() != 1 || !r.inputs().get(0).key().matches("RAW_.*|(DEEPSLATE_)?(IRON|GOLD|COPPER)_ORE")) continue;
            int most = r.output().amount() + r.extras().stream().mapToInt(UtilRecipe.Extra::amount).sum();
            assertTrue(most <= 4 * raws(r.inputs().get(0).key()), r.id() + ": " + most);
        }
    }

    /** Metal fundido: 100 mB por lingote en los dos sentidos, así que no se gana nada por pasar por el líquido. */
    @Test void moltenMetalIsWorthItsIngot() {
        RecipesConfig c = load(List.of());
        for (String metal : List.of("iron", "gold", "copper")) {
            Map<String, Long> ingot = Map.of("molten_" + metal, 100L);
            assertEquals(ingot, byId(c, "liquefier/" + metal + "_ingot").fluidOutputs());
            assertEquals(ingot, byId(c, "liquefier/dust_" + metal).fluidOutputs());
            UtilRecipe back = byId(c, "solidifier/" + metal + "_ingot");
            assertEquals(ingot, back.fluidInputs());
            assertEquals(new Part(metal.toUpperCase() + "_INGOT", 1), back.output());
            UtilRecipe block = byId(c, "solidifier/" + metal + "_block");
            assertEquals(Map.of("molten_" + metal, 900L), block.fluidInputs());
            assertEquals(new Part(metal.toUpperCase() + "_BLOCK", 1), block.output());
        }
    }

    @Test void extruderKeepsItsLiquidsButForObsidian() {
        RecipesConfig c = load(List.of());
        Map<String, Long> both = Map.of("water", 1000L, "lava", 1000L);
        for (String free : List.of("cobblestone", "stone", "basalt")) {
            UtilRecipe r = byId(c, "extruder/" + free);
            assertTrue(r.free(), free);
            assertEquals(both, r.catalyst(), free);
            assertEquals(Map.of(), r.fluidInputs(), free);
        }
        UtilRecipe obsidian = byId(c, "extruder/obsidian");
        assertEquals(Map.of("lava", 1000L), obsidian.fluidInputs());
        assertEquals(Map.of("water", 1000L), obsidian.catalyst());
    }

    /** Un dispositivo de serie de la base, tal como va en su jar. */
    private static com.sack.rpgroll.utilities.block.BlockDef baseBlock(String id) {
        var y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                java.nio.file.Path.of("../utilities/src/main/resources/blocks", id + ".yml").toFile());
        return com.sack.rpgroll.utilities.block.BlockFile.parse(id, y, t -> EnergyConfig.DEFAULTS.tier(t).capacity()).def();
    }

    /** Carbón, crudo, combustible y energía rinde más que quemar el carbón, ya pagadas las dos máquinas. */
    @Test void chainBeatsCoal() {
        RecipesConfig c = load(List.of());
        var coalGen = baseBlock("gen_coal");
        var burner = baseBlock("gen_combustion");
        UtilRecipe refine = byId(c, "refinery/fuel");
        long perCoal = coalGen.numbers().get("re-per-tick") * coalGen.fuels().get("COAL");
        long perCoalBlock = coalGen.numbers().get("re-per-tick") * coalGen.fuels().get("COAL_BLOCK");
        long perFuel = burner.numbers().get("re-per-tick") / burner.numbers().get("mb-per-tick");
        for (String coal : List.of("coal", "coal_block")) {
            UtilRecipe melt = byId(c, "liquefier/" + coal);
            long crude = melt.fluidOutputs().get("crude_oil");
            long operations = crude / refine.fluidInputs().get("crude_oil");
            assertEquals(crude, operations * refine.fluidInputs().get("crude_oil"), coal);
            long net = operations * (refine.fluidOutputs().get("fuel") * perFuel - refine.energy()) - melt.energy();
            assertEquals(coal.equals("coal") ? 42_000 : 378_000, net, coal);
            assertTrue(net > (coal.equals("coal") ? perCoal : perCoalBlock), coal);
        }
    }
}
