package com.sack.rpgroll.utilities.block;

import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.recipe.RecipesConfig;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Machine;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Source;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BlockFileTest {
    /** Como el blocks/crusher.yml de Machines, con tres recetas. */
    static final String CRUSHER = """
            type: machine
            tier: 2
            name: {es: Trituradora, en: Crusher, pt_BR: Triturador}
            slots: {inputs: 3, outputs: 6, one_per_ingredient: false}
            craft: {tier: 2, ingredients: {casing_industrial: 1, motor: 1, gear: 4, FLINT: 4, circuit_basic: 1}}
            ticks: 100
            energy: 2000
            recipes:
              raw_iron: {ingredients: {RAW_IRON: 1}, output: dust_iron, amount: 2}
              iron_ingot: {ingredients: {IRON_INGOT: 1}, output: dust_iron, ticks: 50}
              coal: {ingredients: {COAL: 1}, output: dust_coal, energy: 900}
            """;

    static YamlConfiguration yaml(String text) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(text);
        } catch (InvalidConfigurationException e) {
            throw new AssertionError(e);
        }
        return y;
    }

    private static BlockFile.Result parse(String id, String text) {
        return BlockFile.parse(id, yaml(text), tier -> EnergyConfig.DEFAULTS.tier(tier).capacity());
    }

    private static String reason(String text) {
        BlockFile.Result r = parse("x", text);
        assertNull(r.def(), text);
        return r.reason();
    }

    @Test void crusherFileParses() {
        BlockFile.Result r = parse("crusher", CRUSHER);
        assertNull(r.reason());
        BlockDef d = r.def();
        assertEquals("crusher", d.id());
        assertEquals("machine", d.type());
        assertTrue(d.enabled());
        assertEquals(2, d.tier());
        assertEquals(3, d.inputs());
        assertEquals(6, d.outputs());
        assertFalse(d.onePerIngredient());
        assertEquals(Map.of("es", "Trituradora", "en", "Crusher", "pt_BR", "Triturador"), d.names());
    }

    @Test void eachReasonInOrder() {
        String ok = "type: machine\ntier: 1\nslots: {inputs: 1}\n";
        assertEquals("id", parse("Bad-Id", ok).reason());
        assertEquals("type", reason("tier: 1\nslots: {inputs: 1}\n"));
        assertEquals("type", reason("type: quarry\ntier: 2\nslots: {inputs: 1}\n"));
        assertEquals("type", reason("type: quarry\ntier: 9\n")); // el tipo va antes que el nivel
        assertEquals("tier", reason("type: machine\nslots: {inputs: 1}\n"));
        assertEquals("tier", reason("type: machine\ntier: 0\nslots: {inputs: 1}\n"));
        assertEquals("tier", reason("type: machine\ntier: 6\nslots: {inputs: 1}\n"));
        assertEquals("tier", reason("type: machine\ntier: 1.5\nslots: {inputs: 1}\n"));
        assertEquals("slots", reason("type: machine\ntier: 1\n"));
        assertEquals("slots", reason("type: machine\ntier: 1\nslots: {outputs: 2}\n"));
        assertEquals("slots", reason("type: machine\ntier: 1\nslots: {inputs: 7}\n"));
        assertEquals("slots", reason("type: machine\ntier: 1\nslots: {inputs: 1, outputs: 0}\n"));
        assertEquals("slots", reason("type: machine\ntier: 1\nslots: {inputs: 1, one_per_ingredient: si}\n"));
        assertEquals("name", reason(ok + "name: Trituradora\n"));
        assertEquals("name", reason(ok + "name: {es: [a, b]}\n"));
        assertEquals("model", reason(ok + "model: sin_namespace\n"));
        assertEquals("model", reason(ok + "model_on: 'Mal:Modelo'\n"));
        assertEquals("menu", reason(ok + "menu: 'machine-x'\n"));
        assertEquals("craft", reason(ok + "craft: 3\n"));
        assertEquals("enabled", reason(ok + "enabled: quizas\n"));
        assertNotNull(parse("x", ok).def());
    }

    @Test void missingOptionalFieldsAreNull() {
        BlockDef d = parse("x", "type: machine\ntier: 1\nslots: {inputs: 2}\n").def();
        assertNull(d.model());
        assertNull(d.modelOn());
        assertNull(d.menu());
        assertTrue(d.enabled());
        assertEquals(Map.of(), d.names());
        BlockDef off = parse("x", "type: machine\nenabled: false\ntier: 1\nslots: {inputs: 2}\n"
                + "model: 'my_pack:thing'\nmodel_on: 'my_pack:thing/on'\nmenu: machine_crusher\n").def();
        assertFalse(off.enabled());
        assertEquals("my_pack:thing", off.model());
        assertEquals("my_pack:thing/on", off.modelOn());
        assertEquals("machine_crusher", off.menu());
    }

    @Test void recipeSectionMatchesTheOldFormat() {
        BlockDef d = parse("crusher", CRUSHER).def();
        YamlConfiguration s = BlockFile.recipeSection(d, 1.0, 1.0);
        ConfigurationSection m = s.getConfigurationSection("machines.crusher");
        assertEquals(Set.of("ticks", "energy", "recipes"), m.getKeys(false));
        assertEquals(100, m.getInt("ticks"));
        assertEquals(2000, m.getInt("energy"));
        assertEquals(Set.of("raw_iron", "iron_ingot", "coal"), m.getConfigurationSection("recipes").getKeys(false));
        assertEquals(2, m.getInt("recipes.raw_iron.amount"));
        assertEquals("dust_iron", m.getString("recipes.raw_iron.output"));
        assertEquals(1, m.getInt("recipes.raw_iron.ingredients.RAW_IRON"));
        assertEquals(4, s.getInt("recipes.crusher.ingredients.gear"));
        assertEquals(2, s.getInt("recipes.crusher.tier"));
        // Sin craft no hay sección recipes; con import se copia
        BlockDef bare = parse("f", "type: machine\ntier: 1\nslots: {inputs: 1}\nticks: 100\nenergy: 1000\n"
                + "import: smelting\n").def();
        YamlConfiguration b = BlockFile.recipeSection(bare, 1.0, 1.0);
        assertFalse(b.contains("recipes"));
        assertEquals("smelting", b.getString("machines.f.import"));
        BlockDef recycler = parse("r", "type: machine\ntier: 3\nslots: {inputs: 1}\nticks: 100\nenergy: 1000\n"
                + "recycle: {return-percent: 40, items: [gear]}\n").def();
        YamlConfiguration c = BlockFile.recipeSection(recycler, 1.0, 1.0);
        assertEquals(40, c.getInt("machines.r.recycle.return-percent"));
        assertEquals(List.of("gear"), c.getStringList("machines.r.recycle.items"));
    }

    @Test void multipliersAreApplied() {
        BlockDef d = parse("crusher", CRUSHER).def();
        YamlConfiguration s = BlockFile.recipeSection(d, 0.75, 1.5);
        assertEquals(150, s.getInt("machines.crusher.ticks"));
        assertEquals(1500, s.getInt("machines.crusher.energy"));
        assertEquals(75, s.getInt("machines.crusher.recipes.iron_ingot.ticks"));
        assertEquals(675, s.getInt("machines.crusher.recipes.coal.energy"));
        assertFalse(s.contains("machines.crusher.recipes.raw_iron.ticks"));
        assertEquals(667, BlockFile.recipeSection(d, 0.3333, 1.0).getInt("machines.crusher.energy"));
        // Un valor que no es número llega tal cual, para que RecipesConfig dé su motivo
        BlockDef bad = parse("b", "type: machine\ntier: 1\nslots: {inputs: 1}\nticks: mucho\n").def();
        assertEquals("mucho", BlockFile.recipeSection(bad, 2.0, 2.0).getString("machines.b.ticks"));
    }

    @Test void multiplierOutOfRangeSkipsTheRecipe() {
        BlockDef d = parse("crusher", CRUSHER).def();
        YamlConfiguration s = BlockFile.recipeSection(d, 1.0, 0.01);
        Set<String> ids = Set.of("dust_iron", "dust_coal");
        RecipesConfig c = RecipesConfig.load(List.of(new Source("Machines/blocks/crusher.yml", s)), ids::contains,
                id -> true, Set.of(), t -> 1_000_000L, m -> true,
                id -> id.equals("crusher") ? Optional.of(new Machine(2, 3, 100_000L)) : Optional.empty(), Map.of(), List.of());
        assertTrue(c.problems().contains(new Problem("Machines/blocks/crusher.yml", "crusher/raw_iron", "ticks")),
                c.problems().toString());
    }

    @Test void badMultiplierFallsBackToOne() {
        for (Object raw : new Object[] {0, -1, "x", Double.NaN, Double.POSITIVE_INFINITY}) {
            List<String> warns = new ArrayList<>();
            assertEquals(1.0, BlockFile.multiplier(raw, warns::add), String.valueOf(raw));
            assertEquals(1, warns.size(), String.valueOf(raw));
        }
        List<String> warns = new ArrayList<>();
        assertEquals(2.0, BlockFile.multiplier(2, warns::add));
        assertEquals(1.0, BlockFile.multiplier(null, warns::add)); // ausente: sin aviso
        assertEquals(List.of(), warns);
    }

    private static List<Long> capacities(BlockDef d) {
        return d.tanks().stream().map(TankSpec::capacity).toList();
    }

    @Test void tankParses() {
        BlockDef d = parse("tank_basic", "type: tank\ntier: 1\ncapacity: 16000\nslots: 3\nfluids: x\n"
                + "craft: {tier: 1, ingredients: {GLASS: 4}}\n").def();
        assertEquals("tank", d.type());
        assertEquals(List.of(new TankSpec(FluidRole.BUFFER, 16_000)), d.tanks());
        assertNull(d.pump());
        // Solo su craft: no es una máquina de recetas
        YamlConfiguration s = BlockFile.recipeSection(d, 1.0, 1.0);
        assertEquals(Set.of("recipes"), s.getKeys(false));
        assertEquals(4, s.getInt("recipes.tank_basic.ingredients.GLASS"));
        // Sin craft, la sección existe y está vacía: si faltara, RecipeLoader lo daría por roto
        BlockDef bare = parse("t", "type: tank\ntier: 1\ncapacity: 1\n").def();
        assertTrue(BlockFile.recipeSection(bare, 1.0, 1.0).isConfigurationSection("recipes"));
    }

    @Test void pumpDefaults() {
        BlockDef d = parse("pump", "type: pump\ntier: 2\n").def();
        assertEquals(List.of(new TankSpec(FluidRole.OUTPUT, 8_000)), d.tanks());
        assertEquals(new PumpSpec(8, 16, 20, 200), d.pump());
        BlockDef own = parse("pump", "type: pump\ntier: 2\ncapacity: 4000\nradius: {horizontal: 2, down: 3}\n"
                + "interval: 40\nenergy: 0\n").def();
        assertEquals(List.of(new TankSpec(FluidRole.OUTPUT, 4_000)), own.tanks());
        assertEquals(new PumpSpec(2, 3, 40, 0), own.pump());
        assertEquals(new PumpSpec(8, 3, 20, 200), parse("pump", "type: pump\ntier: 2\nradius: {down: 3}\n").def().pump());
    }

    @Test void machineFluidsParse() {
        String ok = "type: machine\ntier: 1\nslots: {inputs: 1}\n";
        assertEquals(List.of(0L, 0L, 0L, 0L), capacities(parse("x", ok).def()));
        BlockDef d = parse("x", ok + "fluids: [{role: input, capacity: 8000}, {role: output, capacity: 4000}]\n").def();
        assertEquals(List.of(8_000L, 0L, 4_000L, 0L), capacities(d));
        assertEquals(List.of(FluidRole.INPUT, FluidRole.INPUT, FluidRole.OUTPUT, FluidRole.OUTPUT),
                d.tanks().stream().map(TankSpec::role).toList());
        assertEquals(List.of(1L, 3L, 2L, 4L), capacities(parse("x", ok + "fluids: [{role: input, capacity: 1}, "
                + "{role: output, capacity: 2}, {role: input, capacity: 3}, {role: output, capacity: 4}]\n").def()));
    }

    @Test void fluidBlockReasons() {
        String m = "type: machine\ntier: 1\nslots: {inputs: 1}\n";
        for (String bad : List.of("fluids: 3", "fluids: [3]", "fluids: [{role: input}]", "fluids: [{role: buffer, capacity: 5}]",
                "fluids: [{role: input, capacity: 0}]", "fluids: [{role: input, capacity: 1000001}]",
                "fluids: [{role: input, capacity: 1}, {role: input, capacity: 1}, {role: input, capacity: 1}]")) {
            assertEquals("fluids", reason(m + bad + "\n"), bad);
        }
        String t = "type: tank\ntier: 1\n";
        for (String bad : List.of("", "capacity: 0", "capacity: 10000001", "capacity: 1.5")) {
            assertEquals("capacity", reason(t + bad + "\n"), bad);
        }
        String p = "type: pump\ntier: 2\n";
        assertEquals("capacity", reason(p + "capacity: 999\n"));
        assertEquals("capacity", reason(p + "capacity: 1000001\n"));
        for (String bad : List.of("8", "{horizontal: 0}", "{horizontal: 17}", "{down: 0}", "{down: 65}", "{down: x}")) {
            assertEquals("radius", reason(p + "radius: " + bad + "\n"), bad);
        }
        assertEquals("interval", reason(p + "interval: 0\n"));
        assertEquals("interval", reason(p + "interval: 1201\n"));
        assertEquals("energy", reason(p + "energy: -1\n"));
        assertEquals("energy", reason(p + "energy: 100001\n")); // más que el búfer de su nivel
        assertNotNull(parse("pump", p + "energy: 100000\n").def());
    }

    /** Un cambio en los depósitos o en la bomba pide reiniciar. */
    @Test void tankFieldsAreRestartOnly() {
        String t = "type: tank\ntier: 1\ncapacity: ";
        assertNotEquals(parse("x", t + "5\n").def().restart(), parse("x", t + "6\n").def().restart());
        assertEquals(parse("x", t + "5\n").def().restart(), parse("x", t + "5\nname: {es: Otro}\n").def().restart());
        String p = "type: pump\ntier: 2\n";
        assertNotEquals(parse("x", p).def().restart(), parse("x", p + "interval: 40\n").def().restart());
    }

    // ---- dispositivos de la base (tipos nuevos) ----

    private static BlockDef def(String id, String text) {
        BlockFile.Result r = parse(id, text);
        assertNull(r.reason(), text);
        return r.def();
    }

    @Test void cableReadsTransfer() {
        assertEquals(Map.of("transfer", 8000L), def("cable_super", "{type: cable, tier: 2, transfer: 8000}").numbers());
        assertEquals(Map.of(), def("cable_x", "{type: cable, tier: 2}").numbers());
        assertEquals("transfer", reason("{type: cable, tier: 1, transfer: 0}"));
    }

    @Test void fuelGeneratorReadsItsFuels() {
        BlockDef d = def("gen_coal", "{type: generator_fuel, tier: 1, re-per-tick: 20, fuels: {COAL: 1600, COAL_BLOCK: 16000}}");
        assertEquals(Map.of("COAL", 1600L, "COAL_BLOCK", 16000L), d.fuels());
        assertEquals(Map.of("re-per-tick", 20L), d.numbers());
        assertEquals("re-per-tick", reason("{type: generator_fuel, tier: 1, fuels: {COAL: 1600}}"));
    }

    /** Un ítem que esta versión de Minecraft no tiene (renombrado, quitado) se salta; el generador sigue con los demás. */
    @Test void unknownFuelIsSkipped() {
        BlockFile.Result r = parse("gen_biomass", "{type: generator_fuel, tier: 1, re-per-tick: 4, fuels: {NOT_A_THING: 10, wheat: 200}}");
        assertEquals(Map.of("WHEAT", 200L), r.def().fuels());
        assertEquals(List.of("NOT_A_THING"), r.unknownMaterials());
        assertEquals(List.of(), parse("gen_coal", "{type: generator_fuel, tier: 1, re-per-tick: 20, fuels: {COAL: 1}}").unknownMaterials());
    }

    @Test void fuelsWithoutAKnownItemAreRejected() {
        assertEquals("fuels", reason("{type: generator_fuel, tier: 1, re-per-tick: 20, fuels: {NOT_A_THING: 10}}"));
        assertEquals("fuels", reason("{type: generator_fuel, tier: 1, re-per-tick: 20, fuels: {NOT_A_THING: 0}}"));
        assertEquals("fuels", reason("{type: generator_fuel, tier: 1, re-per-tick: 20, fuels: {}}"));
        assertEquals("fuels", reason("{type: generator_fuel, tier: 1, re-per-tick: 20}"));
        assertEquals("fuels", reason("{type: generator_fuel, tier: 1, re-per-tick: 20, fuels: {COAL: 0}}"));
    }

    /** Las cifras de un generador que el archivo no trae salen del archivo de serie, si es del mismo type. */
    @Test void missingGeneratorNumbersComeFromTheStockFile() {
        YamlConfiguration stock = yaml("{type: generator_lava, tier: 1, re-per-tick: 40, re-per-bucket: 20000, name: {es: Lava}}");
        YamlConfiguration y = yaml("{type: generator_lava, tier: 1, re-per-bucket: 40000}");
        BlockFile.fillFromStock(y, stock);
        assertEquals(Map.of("re-per-tick", 40L, "re-per-bucket", 40000L),
                BlockFile.parse("gen_lava", y, tier -> 100_000L).def().numbers());
        assertFalse(y.contains("name"), "solo las cifras");
        YamlConfiguration other = yaml("{type: solar, tier: 1}");
        BlockFile.fillFromStock(other, stock);
        assertFalse(other.contains("re-per-tick"), "otro type no toma nada");
        BlockFile.fillFromStock(other, null);
    }

    @Test void rateAboveTheBufferIsRejected() {
        assertEquals("re-per-tick", reason("{type: generator_fuel, tier: 1, re-per-tick: 10001, fuels: {COAL: 1}}"));
        assertEquals("re-per-tick", reason("{type: solar, tier: 1, re-per-tick: 10001}"));
        assertEquals(Map.of("re-per-tick", 10000L), def("sun", "{type: solar, tier: 1, re-per-tick: 10000}").numbers());
    }

    @Test void lavaBucketMustBeAMultiple() {
        assertEquals("re-per-bucket", reason("{type: generator_lava, tier: 1, re-per-tick: 40, re-per-bucket: 20001}"));
        assertEquals(Map.of("re-per-tick", 40L, "re-per-bucket", 20000L),
                def("gen_lava", "{type: generator_lava, tier: 1, re-per-tick: 40, re-per-bucket: 20000}").numbers());
    }

    @Test void combustionNeedsItsUse() {
        assertEquals("mb-per-tick", reason("{type: generator_combustion, tier: 2, re-per-tick: 100, mb-per-tick: 8001}"));
        assertEquals(Map.of("re-per-tick", 100L, "mb-per-tick", 1L),
                def("gen_combustion", "{type: generator_combustion, tier: 2, re-per-tick: 100, mb-per-tick: 1}").numbers());
    }

    @Test void batteryKeepsTierDefaults() {
        assertEquals(Map.of(), def("energy_cell", "{type: battery, tier: 1}").numbers());
        assertEquals(Map.of("capacity", 50000L, "transfer", 10L),
                def("cell_big", "{type: charging_station, tier: 1, capacity: 50000, transfer: 10}").numbers());
        assertEquals("capacity", reason("{type: battery, tier: 1, capacity: 0}"));
    }

    @Test void tableOnlyForItsFourIds() {
        assertEquals(2, def("station_industrial", "{type: table, tier: 2}").tier());
        assertEquals("id", parse("my_table", "{type: table, tier: 2}").reason());
        assertEquals("id", parse("station_industrial", "{type: table, tier: 3}").reason());
        assertEquals(4, def("station_quantum", "{type: table, tier: 4}").tier());
        assertEquals("id", parse("station_mega", "{type: table, tier: 4}").reason());
        assertEquals("id", parse("station_quantum", "{type: table, tier: 5}").reason());
        assertEquals("enabled", parse("station_industrial", "{type: table, tier: 2, enabled: false}").reason());
    }

    @Test void numbersAndFuelsNeedARestart() {
        String base = "{type: generator_fuel, tier: 1, name: {es: A}, re-per-tick: %d, fuels: {COAL: %d}}";
        BlockDef a = def("g", base.formatted(20, 1600));
        assertNotEquals(a.restart(), def("g", base.formatted(30, 1600)).restart());
        assertNotEquals(a.restart(), def("g", base.formatted(20, 800)).restart());
        assertEquals(a.restart(), def("g", base.replace("es: A", "es: B").formatted(20, 1600)).restart());
    }

    @Test void tiersFourAndFiveAreValid() {
        BlockDef four = parse("x", "type: battery\ntier: 4\n").def();
        BlockDef five = parse("y", "type: machine\ntier: 5\nslots: {inputs: 1}\n").def();
        assertEquals(4, four.tier());
        assertEquals(5, five.tier());
    }

    private static final String XP = "fluids: [{role: input, capacity: 64000}]";

    @Test void workMachinesParse() {
        BlockDef r = TestBlocks.def("r", "{type: repairer, tier: 2, slots: {inputs: 4}, ticks: 100, energy: 4000}");
        assertEquals(new WorkSpec(100, 4000, 40, Set.of(), Set.of("minecraft"), true, true, 16), r.work());
        assertEquals(6, r.outputs());
        BlockDef e = TestBlocks.def("e", "{type: enchanter, tier: 3, slots: {inputs: 6, outputs: 2}, ticks: 200, energy: 20000,"
                + " xp-per-level: 7, enchantments: {deny: [Mending, 'otro:raro']}, foreign-items: false, " + XP + "}");
        assertEquals(Set.of("minecraft:mending", "otro:raro"), e.work().deny());
        assertEquals(7, e.work().xpPerLevel());
        assertFalse(e.work().foreignItems());
        assertEquals(2, e.outputs());
        BlockDef s = TestBlocks.def("s", "{type: sorter, tier: 2, slots: {inputs: 6}, energy: 10, rate: 32}");
        assertEquals(0, s.outputs());
        assertEquals(32, s.work().rate());
        assertEquals("rpgroll_utilities:machine_generic", BlockLook.generic("sorter", 2, false).model());
    }

    @Test void workMachineReasons() {
        for (var c : Map.of("type: repairer, slots: {inputs: 1}, ticks: 100, energy: 1", "slots",
                "type: repairer, slots: {inputs: 2}, energy: 1", "ticks",
                "type: crafter, slots: {inputs: 6}, ticks: 1, energy: 1", "ticks",
                "type: crafter, slots: {inputs: 6}, ticks: 5, energy: 99999999", "energy",
                "type: crafter, slots: {inputs: 6}, ticks: 5, energy: 1, namespaces: todos", "namespaces",
                "type: enchanter, slots: {inputs: 2}, ticks: 5, energy: 1", "fluids", // sin depósito de experiencia
                "type: repairer, slots: {inputs: 2}, ticks: 5, energy: 1, mending: quiza", "mending",
                "type: sorter, slots: {inputs: 6, outputs: 1}, energy: 1", "slots",
                "type: sorter, slots: {inputs: 6}, energy: 1, rate: 65", "rate").entrySet()) {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> TestBlocks.def("x", "{tier: 2, " + c.getKey() + "}"), c.getKey());
            assertEquals("x: " + c.getValue(), ex.getMessage(), c.getKey());
        }
    }

    @Test void multipliersReachTheWorkMachines() {
        BlockDef r = TestBlocks.def("r", "{type: repairer, tier: 2, slots: {inputs: 4}, ticks: 100, energy: 4000}").scaled(1.5, 0.5, 1_000_000);
        assertEquals(50, r.work().ticks());
        assertEquals(6000, r.work().energy());
        assertEquals(5, TestBlocks.def("r", "{type: repairer, tier: 2, slots: {inputs: 4}, ticks: 10, energy: 0}").scaled(1, 0.01, 1).work().ticks());
    }

    @Test void disableWithIsAListAndNeverForTables() {
        String m = "type: machine, tier: 2, slots: {inputs: 3}, ticks: 100, energy: 2000, ";
        assertEquals(List.of("A", "B"), TestBlocks.def("x", "{" + m + "disable-with: [A, B]}").disableWith());
        assertEquals("x: disable-with", assertThrows(IllegalArgumentException.class,
                () -> TestBlocks.def("x", "{" + m + "disable-with: A}")).getMessage());
        assertEquals("station_industrial: disable-with", assertThrows(IllegalArgumentException.class,
                () -> TestBlocks.def("station_industrial", "{type: table, tier: 2, disable-with: [A]}")).getMessage());
    }

    @Test void pickStrictIsOnlyForMachines() {
        String m = "tier: 2, slots: {inputs: 3}, ticks: 100, energy: 2000, ";
        assertTrue(TestBlocks.def("x", "{type: machine, " + m + "pick: strict}").strict());
        BlockDef off = TestBlocks.def("x", "{type: machine, " + m + "enabled: true}");
        assertFalse(off.strict());
        assertNotEquals(off.restart(), TestBlocks.def("x", "{type: machine, " + m + "pick: strict}").restart());
        for (String bad : List.of("type: machine, pick: libre, ", "type: machine, pick: true, ", "type: repairer, pick: strict, ")) {
            assertEquals("x: pick", assertThrows(IllegalArgumentException.class, () -> TestBlocks.def("x", "{" + bad + m + "}")).getMessage());
        }
    }

    private static final String LOOT = "loot: {junk: 10, treasure: 5, fish: {COD: 60}, junk-items: {STICK: 5}, treasure-items: {SADDLE: 1}}";

    private static String worldReason(String fields) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> TestBlocks.def("x", "{tier: 2, " + fields + "}"), fields);
        return e.getMessage().substring("x: ".length());
    }

    @Test void frontMachinesParse() {
        BlockDef m = TestBlocks.def("m", "{type: miner, tier: 2, ticks: 40, energy: 800, deny: [bedrock, SPAWNER]}");
        assertEquals(0, m.inputs());
        assertEquals(6, m.outputs());
        assertEquals("IRON_PICKAXE", m.world().tool());
        assertEquals(Set.of("BEDROCK", "SPAWNER"), m.world().deny());
        assertEquals(40, m.world().ticks());
        assertEquals(800, m.world().energy());
        assertEquals("rpgroll_utilities:machine_generic", BlockLook.generic("miner", 2, false).model());
        BlockDef p = TestBlocks.def("p", "{type: placer, tier: 2, slots: {inputs: 3, outputs: 0}, ticks: 20, energy: 200}");
        assertEquals(3, p.inputs());
        assertEquals(0, p.outputs());
        BlockDef u = TestBlocks.def("u", "{type: user, tier: 2, ticks: 20, energy: 400}");
        assertEquals(WorldSpec.ACTIONS, u.world().actions());
        assertTrue(u.world().foreignItems());
        assertEquals(Set.of("till", "wax"), TestBlocks.def("u", "{type: user, tier: 2, ticks: 20, energy: 400, actions: [Till, wax]}").world().actions());
        BlockDef f = TestBlocks.def("f", "{type: fisher, tier: 2, ticks: 400, energy: 6000, " + LOOT + "}");
        assertEquals(12, f.world().minWater());
        assertEquals("COD", f.world().loot().draw(0.5, 0));
        assertEquals("STICK", f.world().loot().draw(0.09, 0));
        assertNull(m.work());
    }

    @Test void zoneMachinesParse() {
        BlockDef c = TestBlocks.def("c", "{type: collector, collects: items, tier: 1, radius: 4, energy: 20}");
        assertEquals(6, c.outputs());
        assertEquals(16, c.world().rate());
        assertEquals(4, c.world().radius());
        assertFalse(c.world().experience());
        assertEquals(List.of(), c.tanks().stream().filter(t -> t.capacity() > 0).toList());
        BlockDef x = TestBlocks.def("x", "{type: collector, collects: experience, tier: 2, radius: 6, energy: 20, capacity: 64000}");
        assertEquals(0, x.outputs());
        assertTrue(x.world().experience());
        assertEquals(new TankSpec(FluidRole.BUFFER, 64_000), x.tanks().get(2));
        BlockDef a = TestBlocks.def("a", "{type: feeder, tier: 2, radius: 5, energy: 200, rate: 4}");
        assertEquals(24, a.world().maxAnimals());
        assertEquals(6, a.inputs());
        assertEquals(0, a.outputs());
        BlockDef d = TestBlocks.def("d", "{type: detector, tier: 2, radius: 8, energy: 20}");
        assertEquals(0, d.inputs() + d.outputs());
    }

    @Test void worldMachineReasons() {
        String miner = "type: miner, ticks: 40, energy: 800, ";
        assertEquals("ticks", worldReason("type: miner, energy: 800"));
        assertEquals("ticks", worldReason("type: miner, ticks: 4, energy: 800"));
        assertEquals("energy", worldReason("type: miner, ticks: 40"));
        assertEquals("energy", worldReason("type: miner, ticks: 5, energy: 25001"));
        assertEquals("tool", worldReason(miner + "tool: STICK"));
        assertEquals("tool", worldReason(miner + "tool: 3"));
        assertEquals("deny", worldReason(miner + "deny: STONE"));
        assertEquals("slots", worldReason(miner + "slots: {inputs: 1}"));
        assertEquals("slots", worldReason(miner + "slots: {outputs: 7}"));
        assertEquals("slots", worldReason(miner + "slots: 3"));
        assertEquals("slots", worldReason("type: placer, ticks: 20, energy: 1, slots: {outputs: 1}"));
        String user = "type: user, ticks: 20, energy: 1, ";
        assertEquals("actions", worldReason(user + "actions: [bailar]"));
        assertEquals("actions", worldReason(user + "actions: []"));
        assertEquals("foreign-items", worldReason(user + "foreign-items: quiza"));
        String fisher = "type: fisher, ticks: 400, energy: 1, ";
        assertEquals("loot", worldReason(fisher + "min-water: 12"));
        assertEquals("min-water", worldReason(fisher + LOOT + ", min-water: 65"));
        assertEquals("loot", worldReason(fisher + LOOT.replace("junk: 10", "junk: 96")));
        assertEquals("loot", worldReason(fisher + LOOT.replace("COD: 60", "COD: 0")));
        assertEquals("loot", worldReason(fisher + LOOT.replace("{COD: 60}", "{}")));
        assertEquals("loot", worldReason(fisher + LOOT.replace("COD: 60", "PEZ_QUE_NO_EXISTE: 60")));
        String zone = "radius: 4, energy: 20, ";
        assertEquals("collects", worldReason("type: collector, " + zone + "rate: 4"));
        assertEquals("collects", worldReason("type: collector, collects: almas, " + zone + "rate: 4"));
        assertEquals("radius", worldReason("type: feeder, energy: 20, radius: 17"));
        assertEquals("radius", worldReason("type: feeder, energy: 20, radius: 0"));
        assertEquals("rate", worldReason("type: feeder, " + zone + "rate: 65"));
        assertEquals("max-animals", worldReason("type: feeder, " + zone + "max-animals: 257"));
        assertEquals("energy", worldReason("type: detector, radius: 4, energy: 5001"));
        assertEquals("slots", worldReason("type: detector, " + zone + "slots: {inputs: 1}"));
        assertEquals("slots", worldReason("type: collector, collects: experience, " + zone + "slots: {outputs: 1}"));
        assertEquals("capacity", worldReason("type: collector, collects: experience, " + zone + "capacity: 10"));
    }

    @Test void unknownMaterialsAreSkipped() {
        BlockFile.Result r = parse("m", "type: miner\ntier: 2\nticks: 40\nenergy: 800\ndeny: [STONE, BLOQUE_FUTURO]\n");
        assertEquals(Set.of("STONE"), r.def().world().deny());
        assertEquals(List.of("BLOQUE_FUTURO"), r.unknownMaterials());
        r = parse("f", "{type: fisher, tier: 2, ticks: 400, energy: 1, " + LOOT.replace("COD: 60", "COD: 60, PEZ_FUTURO: 3") + "}");
        assertEquals(Map.of("COD", 60), r.def().world().loot().fish());
        assertEquals(List.of("PEZ_FUTURO"), r.unknownMaterials());
    }

    @Test void worldNumbersScaleAndNeedARestart() {
        String m = "{type: miner, tier: 2, ticks: 40, energy: 800, tool: ";
        BlockDef d = TestBlocks.def("m", m + "IRON_PICKAXE}");
        assertEquals(20, d.scaled(1.5, 0.5, 100_000).world().ticks());
        assertEquals(1200, d.scaled(1.5, 0.5, 100_000).world().energy());
        assertEquals(5000, TestBlocks.def("a", "{type: feeder, tier: 2, radius: 5, energy: 200}").scaled(100, 1, 100_000).world().energy());
        assertNotEquals(d.restart(), TestBlocks.def("m", m + "DIAMOND_PICKAXE}").restart());
    }

    // ---- varios bloques (4E) ----

    private static final String BIG = """
            type: multiblock
            tier: 3
            operations: 32
            pattern:
              - ["#C#", "###", "###"]
              - ["###", "###", "###"]
              - ["###", "# #", "###"]
            pieces: {"#": frame_industrial}
            slots: {inputs: 6}
            from: [furnace_electric]
            """;

    @Test void aFrameOnlyNeedsItsTier() {
        BlockDef d = def("frame_industrial", "type: frame\ntier: 3\ncraft: {tier: 3, ingredients: {gear: 1}, amount: 4}\n");
        assertNull(d.body());
        YamlConfiguration s = BlockFile.recipeSection(d, 1, 1);
        assertEquals(4, s.getInt("recipes.frame_industrial.amount"));
        assertFalse(s.contains("machines"));
    }

    @Test void aMultiblockIsAMachineWithABody() {
        BlockDef d = def("furnace_industrial", BIG + "fluids: [{role: input, capacity: 5000}]\npick: strict\nticks: 100\nenergy: 5\n");
        assertEquals(6, d.inputs());
        assertEquals(6, d.outputs());
        assertEquals(5000, d.tanks().getFirst().capacity());
        assertTrue(d.strict());
        assertEquals(32, d.body().batch());
        assertTrue(d.body().hidePieces());
        assertEquals(25, d.body().pattern().pieces().size());
        assertFalse(def("x", BIG + "hide-pieces: false\n").body().hidePieces());
        assertNull(def("crusher", CRUSHER).body());
        ConfigurationSection m = BlockFile.recipeSection(d, 1, 1).getConfigurationSection("machines.furnace_industrial");
        assertEquals(List.of("furnace_electric"), m.getStringList("from"));
        assertEquals(100, m.getInt("ticks"));
    }

    @Test void multiblockReasons() {
        assertEquals("slots", reason(BIG.replace("slots: {inputs: 6}\n", "")));
        for (String bad : List.of("operations: 0", "operations: 65", "operations: x", "")) {
            assertEquals("operations", reason(BIG.replace("operations: 32", bad)), bad);
        }
        for (String bad : List.of("- [\"#C#\", \"###\"]", "- [\"###\", \"###\", \"###\"]", "- 3", "- [\"#C#\", 5, \"###\"]")) {
            assertEquals("pattern", reason(BIG.replace("- [\"#C#\", \"###\", \"###\"]", bad)), bad);
        }
        assertEquals("pattern", reason(BIG.replaceAll("(?s)pattern:.*pieces", "pieces")));
        assertEquals("pattern", reason(BIG.replace("\"#\": frame", "\"x\": frame")));
        for (String bad : List.of("pieces: 3", "pieces: {}", "pieces: {\"##\": a}", "pieces: {\"C\": a}", "pieces: {\"#\": Mal-Id}", "pieces: {\"#\": 3}")) {
            assertEquals("pieces", reason(BIG.replace("pieces: {\"#\": frame_industrial}", bad)), bad);
        }
        assertEquals("hide-pieces", reason(BIG + "hide-pieces: quizas\n"));
        for (String bad : List.of("from: furnace_electric", "from: [3]", "from: [Mal-Id]", "from: []")) {
            assertEquals("from", reason(BIG.replace("from: [furnace_electric]", bad)), bad);
        }
        assertEquals("model", reason(BIG + "model_whole: mal\n"));
    }

    @Test void theBodyNeedsARestart() {
        assertEquals(def("x", BIG).restart(), def("x", BIG).restart());
        assertNotEquals(def("x", BIG).restart(), def("x", BIG.replace("operations: 32", "operations: 16")).restart());
        assertNotEquals(def("x", BIG).restart(), def("x", BIG.replace("\"# #\"", "\"###\"")).restart());
        assertNotEquals(def("x", BIG).restart(), def("x", BIG + "hide-pieces: false\n").restart());
        assertEquals(def("x", BIG).restart(), def("x", BIG.replace("from: [furnace_electric]", "from: [crusher]")).restart());
    }

    @Test void linkBridgeAndSignalFiles() {
        for (String role : List.of("send", "receive", "both")) for (String reach : List.of("world", "dimensional")) {
            assertNotNull(parse("x", "{type: link, tier: 4, role: " + role + ", reach: " + reach + "}").def());
        }
        assertEquals("role", reason("{type: link, tier: 4, reach: world}"));
        assertEquals("role", reason("{type: link, tier: 4, role: all, reach: world}"));
        assertEquals("role", reason("{type: link, tier: 4, role: 1, reach: world}"));
        assertEquals("reach", reason("{type: link, tier: 4, role: send}"));
        assertEquals("reach", reason("{type: link, tier: 4, role: send, reach: far}"));
        assertNotNull(parse("x", "{type: bridge, tier: 2}").def());
        assertNotNull(parse("x", "{type: indexer, tier: 4}").def());
        assertNotNull(parse("x", "{type: signal, tier: 2}").def());
    }

    @Test void diskFields() {
        assertEquals(1_024, parse("d", "{type: disk, tier: 3, bytes: 1024}").def().numbers().get("bytes"));
        assertEquals("bytes", parse("d", "{type: disk, tier: 3}").reason());
        assertEquals("bytes", parse("d", "{type: disk, tier: 3, bytes: 63}").reason());
        assertEquals("bytes", parse("d", "{type: disk, tier: 3, bytes: 1099511627777}").reason());
        assertNotEquals(parse("d", "{type: disk, tier: 3, bytes: 64}").def().restart(), parse("d", "{type: disk, tier: 3, bytes: 65}").def().restart());
    }

    @Test void drawerFields() {
        BlockFile.Result r = parse("d", "{type: drawer, tier: 1, bins: 1, capacity: 2048}");
        assertNull(r.reason());
        assertEquals(java.util.Map.of("bins", 1L, "capacity", 2048L), r.def().numbers());
        assertNotEquals(r.def().restart(), parse("d", "{type: drawer, tier: 1, bins: 1, capacity: 100}").def().restart());
        assertEquals("bins", parse("d", "{type: drawer, tier: 1, bins: 3, capacity: 2048}").reason());
        assertEquals("bins", parse("d", "{type: drawer, tier: 1, capacity: 2048}").reason());
        assertEquals("capacity", parse("d", "{type: drawer, tier: 1, bins: 1, capacity: 0}").reason());
        assertEquals("capacity", parse("d", "{type: drawer, tier: 1, bins: 1}").reason());
    }

    @Test void aCompactingDrawerHasOneBin() {
        BlockFile.Result r = parse("d", "{type: drawer, tier: 3, compacting: true, capacity: 1024}");
        assertNull(r.reason());
        assertEquals(java.util.Map.of("bins", 1L, "capacity", 1024L, "compacting", 1L), r.def().numbers());
        assertEquals("bins", parse("d", "{type: drawer, tier: 3, bins: 4, compacting: true, capacity: 1024}").reason());
        assertEquals("compacting", parse("d", "{type: drawer, tier: 3, bins: 1, compacting: a veces, capacity: 1024}").reason());
        assertEquals(java.util.Map.of("bins", 4L, "capacity", 9L), parse("d", "{type: drawer, tier: 3, bins: 4, compacting: false, capacity: 9}").def().numbers());
    }

    @Test void aChestHasWholePages() {
        assertEquals(java.util.Map.of("slots", 135L), parse("d", "{type: chest, tier: 2, slots: 135}").def().numbers());
        for (String bad : new String[]{"0", "54", "100", "315", "muchos"}) assertEquals("slots", parse("d", "{type: chest, tier: 2, slots: " + bad + "}").reason(), bad);
        assertEquals("slots", parse("d", "{type: chest, tier: 2}").reason());
    }

    @Test void aTrashSaysWhatItDeletes() {
        assertEquals("item", parse("t", "{type: trash, tier: 1, of: item}").def().only());
        assertEquals(java.util.Map.of("rate", 100L), parse("t", "{type: trash, tier: 1, of: fluid, rate: 100}").def().numbers());
        assertEquals("of", reason("{type: trash, tier: 1}"));
        assertEquals("of", reason("{type: trash, tier: 1, of: todo}"));
        assertEquals("rate", reason("{type: trash, tier: 1, of: energy}"));
        assertEquals("rate", reason("{type: trash, tier: 1, of: fluid, rate: 9000}"));
    }

    @Test void aTankCanBeOfOneFluid() {
        assertEquals("experience", parse("t", "{type: tank, tier: 1, capacity: 10, fluid: experience}").def().only());
        assertNull(parse("t", "{type: tank, tier: 1, capacity: 10}").def().only());
        assertEquals("fluid", reason("{type: tank, tier: 1, capacity: 10, fluid: 5}"));
        assertNotEquals(parse("t", "{type: tank, tier: 1, capacity: 10}").def().restart(), parse("t", "{type: tank, tier: 1, capacity: 10, fluid: lava}").def().restart());
    }
}
