package com.sack.rpgroll.utilities.machines;

import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockFile;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.machine.Upgrades;
import com.sack.rpgroll.utilities.materials.CompressionRecipes;
import com.sack.rpgroll.utilities.materials.MaterialItems;
import com.sack.rpgroll.utilities.materials.MaterialsConfig;
import com.sack.rpgroll.utilities.order.Plan;
import com.sack.rpgroll.utilities.order.Planner;
import com.sack.rpgroll.utilities.order.Way;
import com.sack.rpgroll.utilities.order.Ways;
import com.sack.rpgroll.utilities.recipe.FirstTableRecipe;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeRegistry;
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
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Los blocks/ y el recipes.yml de Machines leídos con las reglas de verdad, junto al recipes.yml de la base. */
class MachinesYmlTest {
    /** Lo que se funde en un horno y aquí importa: lo que da la trituradora, o lo que se puede triturar. */
    private static final Map<String, String> SMELTING = Map.ofEntries(Map.entry("RAW_IRON", "IRON_INGOT"),
            Map.entry("RAW_GOLD", "GOLD_INGOT"), Map.entry("RAW_COPPER", "COPPER_INGOT"), Map.entry("IRON_ORE", "IRON_INGOT"),
            Map.entry("GOLD_ORE", "GOLD_INGOT"), Map.entry("COPPER_ORE", "COPPER_INGOT"), Map.entry("COAL_ORE", "COAL"),
            Map.entry("DIAMOND_ORE", "DIAMOND"), Map.entry("COBBLESTONE", "STONE"), Map.entry("COBBLED_DEEPSLATE", "DEEPSLATE"),
            Map.entry("SAND", "GLASS"), Map.entry("CACTUS", "GREEN_DYE"));
    /** Lo que se corta en el cortapiedras y aquí importa: lo que da o gasta alguna máquina. */
    private static final List<UtilRecipe> CUTTING = List.of(cut("STONE", "STONE_SLAB", 2), cut("STONE", "STONE_BRICKS", 1),
            cut("SANDSTONE", "CUT_SANDSTONE", 1), cut("BRICKS", "BRICK_SLAB", 2), cut("COPPER_BLOCK", "CUT_COPPER", 4));
    /** Pepita, lingote y bloque, o gema y bloque: en la mesa vanilla, 9 por 1 en los dos sentidos. */
    private static final List<List<String>> STORAGE = List.of(List.of("IRON_NUGGET", "IRON_INGOT", "IRON_BLOCK"),
            List.of("GOLD_NUGGET", "GOLD_INGOT", "GOLD_BLOCK"), List.of("COPPER_NUGGET", "COPPER_INGOT", "COPPER_BLOCK"),
            List.of("RAW_IRON", "RAW_IRON_BLOCK"), List.of("RAW_GOLD", "RAW_GOLD_BLOCK"),
            List.of("RAW_COPPER", "RAW_COPPER_BLOCK"), List.of("COAL", "COAL_BLOCK"), List.of("REDSTONE", "REDSTONE_BLOCK"),
            List.of("LAPIS_LAZULI", "LAPIS_BLOCK"), List.of("DIAMOND", "DIAMOND_BLOCK"), List.of("EMERALD", "EMERALD_BLOCK"),
            List.of("BONE_MEAL", "BONE_BLOCK"));

    /** Las pociones de esta versión del juego. */
    private static final List<UtilRecipe> BREWING = com.sack.rpgroll.utilities.recipe.Brewing.read(java.util.Arrays.stream(
            org.bukkit.potion.PotionType.values()).map(t -> t.name().toLowerCase(java.util.Locale.ROOT)).toList(), t -> fail(t));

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
            "accumulator_industrial", "charging_station", "station_tech_basic", "station_industrial", "station_advanced",
            "station_quantum", "energy_cable_t4", "energy_cable_t5", "accumulator_quantum", "accumulator_stabilized");

    /** Recetas de mesa de la base: recipes.yml y los dispositivos. */
    private static final int TABLES = 52;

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
                id -> Optional.ofNullable(machines.get(id)), Map.of("smelting", smelting, "stonecutting", CUTTING, "brewing", BREWING,
                        "compression", compression.stream().filter(r -> r.id().startsWith("compress_")).toList(),
                        "decompression", compression.stream().filter(r -> r.id().startsWith("decompress_")).toList()), fixed,
                file("../utilities/src/main/resources/fluids.yml").getConfigurationSection("fluids").getKeys(false)::contains);
    }

    private static UtilRecipe cut(String in, String out, int amount) {
        return new UtilRecipe(("cut_" + in + "_" + out).toLowerCase(), "stonecutter", 0, 0, List.of(new Part(in, 1)), new Part(out, amount), 0);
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

    @Test void theFolderHasTheFortyOneMachinesAndTheirFrames() {
        assertEquals(Blocks.IDS.stream().sorted().toList(), Blocks.ids());
        // id, tier, entradas, salidas y una ranura por ingrediente: lo que daba MachineCatalog en la 4A
        assertEquals(List.of("furnace_electric 1 3 6 false", "crusher 2 3 6 false", "alloy_smelter 2 3 6 true",
                        "compactor 2 3 6 false", "press_industrial 2 3 6 false",
                        "ore_washer 3 3 6 false", "purifier 3 3 6 false", "distiller 2 1 1 false", "extruder 2 1 6 false",
                        "liquefier 3 3 1 false", "solidifier 3 1 6 false", "refinery 3 1 1 false", "crystallizer 3 3 6 false",
                        "pulverizer 2 3 6 false", "decompactor 2 3 6 false", "cutter 2 3 6 false", "separator 3 3 6 false",
                        "centrifuge 3 3 6 false", "enricher 3 3 6 false", "assembler 3 6 6 true", "recycler 3 3 6 false",
                        "molecular_fabricator 5 6 6 true",
                        "auto_crafter 3 6 6 false", "auto_enchanter 3 6 6 false", "disenchanter 3 6 6 false", "repairer 2 4 6 false",
                        "brewery_auto 3 6 6 false", "auto_sorter 2 6 0 false", "block_generator 2 1 6 false",
                        "mechanical_miner 2 0 6 false", "block_placer 2 6 0 false", "mechanical_user 2 6 6 false", "auto_fisher 2 0 6 false",
                        "item_collector 1 0 6 false", "xp_collector 2 0 0 false", "auto_feeder 2 6 0 false", "industrial_detector 2 0 0 false",
                        "furnace_industrial 3 6 6 false", "multiblock_refinery 4 1 6 false", "multiblock_processor 4 6 6 false",
                        "multiblock_assembler 4 6 6 true", "frame_industrial 3 0 0 false", "frame_quantum 4 0 0 false"),
                Blocks.IDS.stream().map(Blocks::def).map(d -> d.id() + " " + d.tier() + " " + d.inputs() + " " + d.outputs()
                        + " " + d.onePerIngredient()).toList());
        // capacidad de los dos depósitos de entrada y los dos de salida; 0 = no lo tiene
        Blocks.DRY.forEach(id -> assertEquals(List.of(0L, 0L, 0L, 0L), tanks(id), id));
        assertEquals(Map.of("ore_washer", List.of(8000L, 0L, 0L, 0L), "purifier", List.of(8000L, 0L, 0L, 0L),
                "distiller", List.of(8000L, 0L, 8000L, 0L), "extruder", List.of(8000L, 8000L, 0L, 0L),
                "liquefier", List.of(0L, 0L, 8000L, 8000L), "solidifier", List.of(8000L, 8000L, 0L, 0L),
                "refinery", List.of(8000L, 0L, 8000L, 0L), "crystallizer", List.of(8000L, 0L, 0L, 0L)),
                Blocks.WET.stream().collect(java.util.stream.Collectors.toMap(id -> id, MachinesYmlTest::tanks)));
        Blocks.LATE.forEach(id -> assertEquals(switch (id) {
            case "centrifuge" -> List.of(8000L, 0L, 8000L, 0L);
            case "enricher" -> List.of(16000L, 0L, 0L, 0L);
            default -> List.of(0L, 0L, 0L, 0L);
        }, tanks(id), id));
        Blocks.INSIDE.forEach(id -> assertEquals(switch (id) {
            case "auto_enchanter", "disenchanter" -> List.of(64_000L, 0L, 0L, 0L); // experiencia
            case "brewery_auto", "block_generator" -> List.of(8000L, 0L, 0L, 0L);
            default -> List.of(0L, 0L, 0L, 0L);
        }, tanks(id), id));
        Blocks.WORLD.forEach(id -> assertEquals(id.equals("xp_collector") ? List.of(0L, 0L, 64_000L, 0L) : List.of(),
                tanks(id), id));
        Blocks.BIG.forEach(id -> assertEquals(switch (id) {
            case "multiblock_refinery" -> List.of(64_000L, 64_000L, 64_000L, 64_000L);
            case "multiblock_processor" -> List.of(128_000L, 0L, 0L, 0L);
            default -> List.of(0L, 0L, 0L, 0L);
        }, tanks(id), id));
        Map<String, String> types = new HashMap<>(Map.ofEntries(Map.entry("auto_crafter", "crafter"), Map.entry("auto_enchanter", "enchanter"),
                Map.entry("disenchanter", "disenchanter"), Map.entry("repairer", "repairer"), Map.entry("auto_sorter", "sorter"),
                Map.entry("mechanical_miner", "miner"), Map.entry("block_placer", "placer"), Map.entry("mechanical_user", "user"),
                Map.entry("auto_fisher", "fisher"), Map.entry("item_collector", "collector"), Map.entry("xp_collector", "collector"),
                Map.entry("auto_feeder", "feeder"), Map.entry("industrial_detector", "detector")));
        Blocks.BIG.forEach(id -> types.put(id, "multiblock"));
        Blocks.FRAMES.forEach(id -> types.put(id, "frame"));
        Blocks.IDS.forEach(id -> assertEquals(types.getOrDefault(id, "machine"), Blocks.def(id).type(), id));
        Blocks.IDS.forEach(id -> assertTrue(Blocks.def(id).enabled(), id));
    }

    private static List<Long> tanks(String id) {
        return Blocks.def(id).tanks().stream().map(com.sack.rpgroll.utilities.api.TankSpec::capacity).toList();
    }

    /** Lo que la 4C-2 añadió a las de la 4A. */
    private static final Set<String> ADDED = Set.of("furnace_electric/dust_enriched_iron", "furnace_electric/dust_enriched_gold",
            "furnace_electric/dust_enriched_copper", "compactor/material_dense");

    /** Pasar de machines.yml a un archivo por bloque no cambia ninguna receta (copia de la 4A en los recursos de prueba). */
    @Test void sameRecipesAsBefore() {
        RecipesConfig before = load(List.of(new Source("Machines/machines.yml", yaml("/machines-4a.yml"))), List.of());
        RecipesConfig now = load(sources(Blocks.DRY), List.of());
        assertEquals(List.of(), before.problems());
        assertEquals(TABLES + 8 + 58, before.recipes().size());
        assertEquals(Set.of(), minus(before.recipes(), now.recipes()), "se perdieron");
        assertEquals(ADDED, minus(now.recipes(), before.recipes()).stream().map(UtilRecipe::id)
                .collect(java.util.stream.Collectors.toSet()), "aparecieron");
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
        assertEquals(8 + 17 + 7 + 8 + 6, tables(c).size());
        assertEquals(List.of(6, 32, 4, 15, 5, 9, 9, 1, 4, 10, 7, 1, 2, 47, 14, 3, 3, 3, 3, 7, 11, 3,
                        0, 0, 0, 0, 0, 0, 4, 0, 0, 0, 0, 0, 0, 0, 0, 6, 2, 6, 9, 0, 0),
                Blocks.IDS.stream().map(id -> of(c.recipes(), id).size()).toList());
        // Las del horno, las del cortapiedras y las 30 de comprimir o descomprimir funcionan sin ocupar el recetario
        assertEquals(SMELTING.size(), of(c.imported(), "furnace_electric").size());
        assertEquals(SMELTING.size(), of(c.imported(), "furnace_industrial").size());
        assertEquals(CUTTING.size(), of(c.imported(), "cutter").size());
        assertEquals(30, of(c.imported(), "compactor").size());
        assertEquals(30, of(c.imported(), "decompactor").size());
        assertEquals(BREWING.size(), of(c.imported(), "brewery_auto").size());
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

    /** Todo lo que hacen las mesas y las máquinas se puede fabricar desde cero: hasta los T5 y sin nada que se dé a mano. */
    @Test void everythingCanBeMadeFromScratch() {
        List<UtilRecipe> all = new ArrayList<>(load(List.of()).recipes());
        all.add(FirstTableRecipe.recipe());
        all.addAll(compression);
        Set<String> made = new TreeSet<>(Set.of("fluid:water", "fluid:lava")); // de la bomba o de un cubo
        boolean progress = true;
        while (progress) {
            progress = false;
            for (UtilRecipe r : all) {
                if (!canMake(r, made)) continue;
                for (Part p : r.shownOutputs()) progress |= made.add(p.key());
            }
        }
        for (UtilRecipe r : all) {
            for (Part p : r.shownOutputs()) assertTrue(made.contains(p.key()), r.id() + ": " + p.key());
        }
        Set<String> wanted = new TreeSet<>(materials.ids());
        wanted.addAll(BASE_DEVICES);
        wanted.addAll(Blocks.IDS);
        wanted.remove("filter_advanced"); // la tarjeta la trae Transport, con su receta
        wanted.removeAll(made);
        assertEquals(Set.of(), wanted, "sin forma de fabricarse");
    }

    private static boolean canMake(UtilRecipe r, Set<String> made) {
        boolean station = r.ticks() > 0 ? made.contains(r.station()) : r.station().equals(UtilRecipe.CRAFTING)
                || IntStream.rangeClosed(r.tier(), 4).anyMatch(t -> made.contains(TableType.id(t)));
        boolean energy = r.energy() == 0 || made.containsAll(List.of("gen_coal", "energy_cable_t1"));
        return station && energy && r.shownInputs().stream().allMatch(p -> p.equals(Part.EMPTY)
                || Material.getMaterial(p.key()) != null || made.contains(p.key()));
    }

    // ---- cadenas (4C-2) ----

    /** Lo más que sale de cada cosa partiendo de una de {@code start}, por el camino que más da en cada paso. */
    private static Map<String, Double> most(List<UtilRecipe> recipes, String start) {
        Map<String, Double> best = new HashMap<>(Map.of(start, 1.0));
        for (int round = 0; round < 200; round++) {
            boolean better = false;
            for (UtilRecipe r : recipes) {
                Map<String, Double> spend = new HashMap<>();
                r.inputs().stream().filter(p -> !p.equals(Part.EMPTY)).forEach(p -> spend.merge(p.key(), (double) p.amount(), Double::sum));
                r.fluidInputs().forEach((f, n) -> spend.merge("fluid:" + f, (double) n, Double::sum));
                Map<String, Double> give = new HashMap<>();
                if (!r.output().equals(Part.EMPTY)) give.put(r.output().key(), (double) r.output().amount());
                r.extras().forEach(e -> give.merge(e.key(), (double) e.amount(), Double::sum));
                r.fluidOutputs().forEach((f, n) -> give.merge("fluid:" + f, (double) n, Double::sum));
                for (var in : spend.entrySet()) {
                    Double have = best.get(in.getKey());
                    if (have == null) continue;
                    for (var out : give.entrySet()) {
                        double got = have / in.getValue() * out.getValue();
                        if (got > best.getOrDefault(out.getKey(), 0.0) + 1e-9) {
                            best.put(out.getKey(), got);
                            better = true;
                        }
                    }
                }
            }
            if (!better) return best;
        }
        throw new AssertionError("una vuelta con ganancia desde " + start);
    }

    /** Las de serie y las importadas, más empaquetar y desempaquetar en la mesa vanilla. Sin lo que devuelve la recicladora. */
    private List<UtilRecipe> wholeChain() {
        RecipesConfig c = load(List.of());
        List<UtilRecipe> all = new ArrayList<>(c.recipes().stream().filter(r -> !r.station().equals("recycler")).toList());
        all.addAll(c.imported());
        for (List<String> chain : STORAGE) {
            for (int i = 1; i < chain.size(); i++) {
                all.add(craft("pack", new Part(chain.get(i - 1), 9), new Part(chain.get(i), 1)));
                all.add(craft("unpack", new Part(chain.get(i), 1), new Part(chain.get(i - 1), 9)));
            }
        }
        return all;
    }

    /** max-yield-per-raw mira cada receta; esto, la cadena entera: bruto, enriquecido, lingote, polvo... */
    @Test void aRawOreNeverGivesMoreThanFourThroughAnyChain() {
        List<UtilRecipe> all = wholeChain();
        for (String metal : List.of("IRON", "GOLD", "COPPER")) {
            Map<String, Double> best = most(all, "RAW_" + metal);
            String low = metal.toLowerCase();
            for (String key : List.of(metal + "_INGOT", "dust_" + low, "dust_enriched_" + low)) {
                assertEquals(4.0, best.get(key), 1e-6, key); // el tope, y se alcanza con la enriquecedora
            }
            assertEquals(36.0, best.get(metal + "_NUGGET"), 1e-6, metal);
        }
    }

    /**
     * Fabricar una pieza por el camino más barato y reciclarla vale menos que la pieza, contando a la vez todo lo que
     * devuelve y la chatarra a lo que da en la pulverizadora.
     */
    @Test void recyclingAlwaysLoses() {
        List<UtilRecipe> all = wholeChain();
        Map<String, Double> cost = new HashMap<>();
        for (int round = 0; round < 200; round++) {
            for (UtilRecipe r : all) {
                if (r.output().equals(Part.EMPTY)) continue;
                double spend = 0;
                for (Part p : r.inputs()) {
                    if (!p.equals(Part.EMPTY)) spend += p.amount() * cost.getOrDefault(p.key(), Material.getMaterial(p.key()) != null ? 1.0 : 1e9);
                }
                if (spend > 0) cost.merge(r.output().key(), spend / r.output().amount(), Math::min);
            }
        }
        cost.put("scrap", cost.get("dust_iron") / 9);
        List<UtilRecipe> recycler = of(load(List.of()).recipes(), "recycler");
        assertEquals(11, recycler.size());
        for (UtilRecipe r : recycler) {
            double back = r.output().amount() * cost.getOrDefault(r.output().key(), 1.0);
            for (UtilRecipe.Extra e : r.extras()) back += e.amount() * cost.getOrDefault(e.key(), 1.0);
            double piece = cost.get(r.inputs().get(0).key());
            assertTrue(back < 0.8 * piece, r.id() + ": " + back + " de " + piece);
        }
    }

    // ---- fluidos (4B) ----

    private static UtilRecipe byId(RecipesConfig c, String id) {
        return c.recipes().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow(() -> new AssertionError(id));
    }

    /** Cuántos minerales brutos suelta de media (sin fortuna) un bloque de mineral, como los cuenta la trituradora. */
    private static int raws(String input) {
        return input.endsWith("_BLOCK") ? 9 : input.equals("COPPER_ORE") || input.equals("DEEPSLATE_COPPER_ORE") ? 3 : 1;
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

    // ---- interiores (4D-1) ----

    @Test void theInsideMachinesHaveTheirNumbers() {
        var bench = Blocks.def("auto_crafter").work();
        assertEquals(List.of(40, 800L, Set.of("minecraft")), List.of(bench.ticks(), bench.energy(), bench.namespaces()));
        for (String id : List.of("auto_enchanter", "disenchanter")) {
            var w = Blocks.def(id).work();
            assertEquals(List.of(200, 20_000L, 40, Set.of(), true), List.of(w.ticks(), w.energy(), w.xpPerLevel(), w.deny(), w.foreignItems()), id);
        }
        var repair = Blocks.def("repairer").work();
        assertEquals(List.of(100, 4_000L, true, true), List.of(repair.ticks(), repair.energy(), repair.mending(), repair.foreignItems()));
        var sort = Blocks.def("auto_sorter").work();
        assertEquals(List.of(16, 10L), List.of(sort.rate(), sort.energy()));
        assertTrue(Blocks.def("brewery_auto").strict());
        assertEquals(List.of("RPGRoll-Enchantments"), Blocks.def("disenchanter").yaml().getStringList("disable-with"));
        Blocks.IDS.stream().filter(id -> !id.equals("disenchanter")).forEach(id -> assertFalse(Blocks.def(id).yaml().contains("disable-with"), id));
    }

    /** Sacar un bloque del generador no sale más barato que triturando la piedra de la extrusora. */
    @Test void theGeneratorIsNotACheaperCrusher() {
        RecipesConfig c = load(List.of());
        long gravel = byId(c, "extruder/cobblestone").energy() + byId(c, "crusher/cobblestone").energy();
        long sand = gravel + byId(c, "crusher/gravel").energy();
        assertTrue(byId(c, "block_generator/gravel").energy() >= gravel);
        assertTrue(byId(c, "block_generator/sand").energy() >= sand);
        for (UtilRecipe r : of(c.recipes(), "block_generator")) {
            assertTrue(r.free() && r.catalyst().isEmpty() && r.fluidInputs().get("water") > 0, r.id());
        }
    }

    /** De agua y energía no salen metales ni gemas que la piedra de la extrusora no diera ya. */
    @Test void theGeneratorOpensNoNewOre() {
        List<UtilRecipe> all = wholeChain();
        java.util.function.Function<List<String>, Set<String>> valuable = starts -> starts.stream()
                .flatMap(s -> most(all, s).keySet().stream())
                .filter(k -> k.matches("(dust_|RAW_|molten_)?.*(iron|gold|copper|diamond|emerald|lapis|redstone|quartz|coal|IRON|GOLD|COPPER|DIAMOND"
                        + "|EMERALD|LAPIS|REDSTONE|QUARTZ|COAL|NETHERITE).*")).collect(java.util.stream.Collectors.toCollection(TreeSet::new));
        Set<String> stone = valuable.apply(List.of("COBBLESTONE", "STONE", "BASALT", "OBSIDIAN"));
        List<String> made = of(all, "block_generator").stream().map(r -> r.output().key()).toList();
        assertEquals(List.of("DIRT", "GRAVEL", "SAND", "CLAY"), made);
        Set<String> generator = valuable.apply(made);
        assertTrue(generator.contains("IRON_NUGGET"), "la prueba no ve la separadora");
        generator.removeAll(stone);
        assertEquals(Set.of(), generator);
        assertTrue(valuable.apply(List.of("RED_SAND")).contains("GOLD_NUGGET")); // por esto no da arena roja
        // Tampoco de lo que se pesca, que es gratis salvo por la energía
        var loot = Blocks.def("auto_fisher").world().loot();
        List<String> fished = Stream.of(loot.fish(), loot.junkItems(), loot.treasureItems()).flatMap(m -> m.keySet().stream()).toList();
        assertEquals(20, fished.size());
        assertEquals(Set.of(), valuable.apply(fished));
    }

    // ---- mundo (4D-2) ----

    @Test void theWorldMachinesHaveTheirNumbers() {
        assertEquals(List.of("mechanical_miner 40 800", "block_placer 20 200", "mechanical_user 20 400", "auto_fisher 400 6000",
                "item_collector 0 20", "xp_collector 0 20", "auto_feeder 0 200", "industrial_detector 0 20"), Blocks.WORLD.stream()
                .map(id -> id + " " + Blocks.def(id).world().ticks() + " " + Blocks.def(id).world().energy()).toList());
        assertEquals(List.of("item_collector 4 16", "xp_collector 6 16", "auto_feeder 5 4"), Stream.of("item_collector", "xp_collector",
                "auto_feeder").map(id -> id + " " + Blocks.def(id).world().radius() + " " + Blocks.def(id).world().rate()).toList());
        assertEquals("IRON_PICKAXE", Blocks.def("mechanical_miner").world().tool());
        assertEquals(com.sack.rpgroll.utilities.block.WorldSpec.ACTIONS, Blocks.def("mechanical_user").world().actions());
        assertTrue(Blocks.def("mechanical_user").world().foreignItems());
        assertEquals(12, Blocks.def("auto_fisher").world().minWater());
        assertEquals(24, Blocks.def("auto_feeder").world().maxAnimals());
        assertEquals(8, Blocks.def("industrial_detector").world().radius());
    }

    /** Picar piedra con el minero no sale más barato que sacarla de la extrusora. */
    @Test void miningIsNotACheaperExtruder() {
        assertTrue(Blocks.def("mechanical_miner").world().energy() >= byId(load(List.of()), "extruder/cobblestone").energy());
    }

    // ---- varios bloques (4E) ----

    @Test void theBigOnesHaveTheirBody() {
        assertEquals(List.of("furnace_industrial 3x3x3 26 frame_industrial 32", "multiblock_refinery 3x5x3 44 frame_quantum 16",
                "multiblock_processor 5x3x3 44 frame_quantum 16", "multiblock_assembler 5x2x3 29 frame_quantum 8"), Blocks.BIG.stream().map(id -> {
            var body = Blocks.def(id).body();
            var p = body.pattern();
            assertTrue(body.hidePieces(), id);
            assertEquals((p.width() - 1) / 2, p.left(), id); // el controlador, en medio
            return id + " " + p.width() + "x" + p.height() + "x" + p.depth() + " " + p.pieces().size() + " "
                    + String.join(",", new TreeSet<>(p.pieces().values())) + " " + body.batch();
        }).toList());
        for (String id : Blocks.FRAMES) assertEquals(4, Blocks.def(id).yaml().getInt("craft.amount"), id);
    }

    /** Las mismas de la pequeña, al mismo coste cada una. */
    @Test void theyDoEverythingTheSmallOnesDo() {
        RecipesConfig c = load(List.of());
        for (var e : Map.of("furnace_industrial", "furnace_electric", "multiblock_refinery", "distiller", "multiblock_processor", "enricher",
                "multiblock_assembler", "assembler").entrySet()) {
            for (List<UtilRecipe> all : List.of(c.recipes(), c.imported())) {
                Set<String> big = new HashSet<>();
                of(all, e.getKey()).forEach(r -> big.add(facts(r)));
                for (UtilRecipe r : of(all, e.getValue())) assertTrue(big.contains(facts(r)), e.getKey() + ": " + r.id());
            }
        }
    }

    private static String facts(UtilRecipe r) {
        return r.inputs() + " " + r.fluidInputs() + " " + r.catalyst() + " " + r.output() + " " + r.fluidOutputs() + " " + r.extras() + " "
                + r.ticks() + " " + r.energy();
    }

    /** Una tanda entera sin mejoras cabe en lo que su nivel puede recibir por tick. */
    @Test void aFullBatchFitsItsTransfer() {
        RecipesConfig c = load(List.of());
        for (String id : Blocks.BIG) {
            var tier = EnergyConfig.DEFAULTS.tier(Blocks.def(id).tier());
            for (UtilRecipe r : of(c.recipes(), id)) {
                if (id.equals("multiblock_assembler") && r.id().endsWith("processor_quantum")) continue; // 200 000 RE: va más lenta, no se para
                long perTick = (r.energy() * Blocks.def(id).body().batch() + r.ticks() - 1) / r.ticks();
                assertTrue(perTick <= tier.transfer(), r.id() + ": " + perTick + " de " + tier.transfer());
            }
        }
    }

    /** La refinería: menos RE por carbón que la refinadora, a cambio del grafito, y más que quemarlo. */
    @Test void theTowerIsPaidInGraphite() {
        RecipesConfig c = load(List.of());
        UtilRecipe tower = byId(c, "multiblock_refinery/fuel");
        assertEquals(Map.of("fuel", 1000L), tower.fluidOutputs());
        assertEquals(new Part("graphite", 1), tower.output());
        UtilRecipe refine = byId(c, "refinery/fuel");
        long same = tower.fluidInputs().get("crude_oil") / refine.fluidInputs().get("crude_oil") * refine.energy();
        long graphite = c.recipes().stream().filter(r -> r.output().key().equals("graphite") && r.ticks() > 0 && !Blocks.BIG.contains(r.station()))
                .mapToLong(r -> r.energy() / r.output().amount()).min().orElseThrow();
        assertTrue(tower.energy() >= same + graphite, tower.energy() + " < " + same + " + " + graphite);
        var burner = baseBlock("gen_combustion");
        var coalGen = baseBlock("gen_coal");
        UtilRecipe melt = byId(c, "liquefier/coal");
        double part = melt.fluidOutputs().get("crude_oil") / (double) tower.fluidInputs().get("crude_oil");
        double net = part * (tower.fluidOutputs().get("fuel") * burner.numbers().get("re-per-tick") / (double) burner.numbers().get("mb-per-tick")
                - tower.energy()) - melt.energy();
        assertEquals(38_000, net);
        assertTrue(net > coalGen.numbers().get("re-per-tick") * coalGen.fuels().get("COAL"));
    }

    /** El procesador hace lingotes: cuesta al menos lo que enriquecer y fundir por separado, y no da más. */
    @Test void theProcessorSavesStepsNotEnergy() {
        RecipesConfig c = load(List.of());
        for (String metal : List.of("iron", "gold", "copper")) {
            UtilRecipe one = byId(c, "multiblock_processor/" + metal + "_ingot");
            UtilRecipe enrich = byId(c, "enricher/raw_" + metal);
            assertEquals(enrich.fluidInputs(), one.fluidInputs());
            assertEquals(enrich.output().amount(), one.output().amount());
            assertEquals(enrich.extras().get(0).chance(), one.extras().get(0).chance());
            long smelt = byId(c, "furnace_electric/dust_enriched_" + metal).energy();
            assertTrue(one.energy() >= enrich.energy() + 4 * smelt, metal);
        }
    }

    @Test void theTwoPiecesCostWhatTheTableAsks() {
        RecipesConfig c = load(List.of());
        for (String piece : List.of("core_advanced", "component_dimensional")) {
            UtilRecipe table = byId(c, piece);
            UtilRecipe made = byId(c, "multiblock_assembler/" + piece);
            assertEquals(Set.copyOf(table.inputs()), Set.copyOf(made.inputs()));
            assertEquals(table.output(), made.output());
            assertEquals(List.of(600, 100_000L), List.of(made.ticks(), made.energy()));
        }
    }

    // --- Los pedidos de Storage, con las recetas de verdad ---

    private Ways ways(List<Way> vanilla) {
        RecipesConfig c = load(List.of());
        assertEquals(List.of(), c.problems());
        List<UtilRecipe> all = new ArrayList<>(List.of(FirstTableRecipe.recipe()));
        all.addAll(compression);
        all.addAll(c.recipes());
        all.addAll(c.imported());
        return Ways.of(new RecipeRegistry(all), new MachineRecipes(all), vanilla);
    }

    /** 100 000 de todo lo del juego que gasta alguna. */
    private static Planner.Ask ask(Ways ways, String key, long n, Predicate<Way> can) {
        Map<String, Long> stock = new HashMap<>();
        for (Way w : ways.all()) for (Way.Need need : w.needs()) for (String k : need.keys()) if (k.equals(k.toUpperCase(java.util.Locale.ROOT))) stock.put(k, 100_000L);
        return new Planner.Ask(key, n, stock, Map.of(), can, Map.of(), Set.of());
    }

    private static long diamonds(Plan p) {
        assertEquals(Plan.Verdict.OK, p.verdict());
        return p.spends().getOrDefault("DIAMOND", 0L) + 9 * p.spends().getOrDefault("DIAMOND_BLOCK", 0L);
    }

    /** El criterio de la fase: los mismos 64, con las máquinas, gastan menos de la mitad. */
    @Test void anOrderPicksTheMachinesThatSpendLess() {
        Ways ways = ways(List.of());
        Planner planner = new Planner(ways, 200_000, Long.MAX_VALUE, () -> 0);

        assertEquals(256, diamonds(planner.plan(ask(ways, "processor_advanced", 64, w -> w.kind() != Way.Kind.MACHINE))));
        assertEquals(96, diamonds(planner.plan(ask(ways, "processor_advanced", 64, w -> true))));
    }
}
