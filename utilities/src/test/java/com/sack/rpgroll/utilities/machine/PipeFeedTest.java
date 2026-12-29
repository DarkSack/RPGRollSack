package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockFile;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.RecipesConfig;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Lo que una máquina de recetas admite de una tubería, por la que llega de todo y sin orden. */
class PipeFeedTest {
    private static final List<UtilRecipe> BREWING = com.sack.rpgroll.utilities.recipe.Brewing.read(java.util.Arrays.stream(
            org.bukkit.potion.PotionType.values()).map(t -> t.name().toLowerCase(java.util.Locale.ROOT)).toList(), t -> { });
    private final FakeStacks stacks = new FakeStacks();
    private final RecipeItems items = new RecipeItems(id -> Optional.of(stacks.of(id, 1)), s -> Optional.of(stacks.kind(s)), s -> false,
            m -> stacks.of(m.name(), 1), stacks);

    { stacks.light = true; }

    private Device machine(int inputs, boolean one, boolean strict, UtilRecipe... recipes) {
        MachineRecipes all = new MachineRecipes(List.of(recipes));
        MachineType t = new MachineType(new MachineSpec("m", 1, inputs, one), EnergyConfig.DEFAULTS, () -> all, () -> items, d -> { },
                () -> com.sack.rpgroll.utilities.block.BlockLook.of("m"), () -> com.sack.rpgroll.utilities.fluid.FluidsConfig.NONE,
                () -> new Random(1), strict);
        Device d = new Device(UUID.randomUUID(), t, new BlockPos("w", 0, 0, 0), UUID.randomUUID(), "PRIVATE", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(18, stacks));
        d.inventory.setFilter((i, s) -> t.accepts(d, i, s));
        return d;
    }

    /** Con depósitos de entrada; lo que hay se mira sin fluids.yml, que aquí no hace falta. */
    private Device wet(int inputs, int tanks, boolean strict, UtilRecipe... recipes) {
        MachineRecipes all = new MachineRecipes(List.of(recipes));
        MachineSpec spec = new MachineSpec("m", 1, inputs, 6, false, List.of(
                new TankSpec(FluidRole.INPUT, 8_000), new TankSpec(FluidRole.INPUT, tanks > 1 ? 8_000 : 0),
                new TankSpec(FluidRole.OUTPUT, 0), new TankSpec(FluidRole.OUTPUT, 0)));
        MachineType t = new MachineType(spec, EnergyConfig.DEFAULTS, () -> all, () -> items, d -> { }, () -> com.sack.rpgroll.utilities.block.BlockLook.of("m"),
                () -> com.sack.rpgroll.utilities.fluid.FluidsConfig.NONE, () -> new Random(1), strict);
        Device d = new Device(UUID.randomUUID(), t, new BlockPos("w", 0, 0, 0), UUID.randomUUID(), "PRIVATE", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(18, stacks));
        d.inventory.setFilter((i, s) -> t.accepts(d, i, s));
        return d;
    }

    private static UtilRecipe wetRecipe(String id, String fluid, String... in) {
        return new UtilRecipe(id, "m", 1, 0, Stream.of(in).map(k -> new Part(k, 2)).toList(), new Part("out_" + id, 1), 1, 10,
                Map.of(fluid, 1_000L), Map.of(), Map.of(), List.of());
    }

    private static long pour(Device d, String fluid, long n) {
        return ((WorkMachine) d.type).pipeFluid(d, fluid) ? d.fluids.fill(fluid, n, false) : 0;
    }

    @Test void aLiquidWaitsForItsIngredient() {
        Device d = wet(3, 1, false, wetRecipe("a", "water", "iron"), wetRecipe("b", "lava", "gold"));
        assertEquals(0, pour(d, "water", 250));           // vacía, aún no se sabe cuál hará falta
        assertEquals(8, feed(d, "gold", 8));
        assertEquals(0, pour(d, "water", 250));
        assertEquals(250, pour(d, "lava", 250));
        assertEquals(250, pour(d, "lava", 250));          // el que ya tiene, siempre
        assertEquals(0, feed(d, "iron", 8));              // el agua no cabría hasta que se gaste la lava
        assertEquals(1_000, d.fluids.fill("lava", 1_000, false)); // pegada o con cubo, como hoy
    }

    @Test void withATankForEachNothingWaits() {
        Device d = wet(3, 2, false, wetRecipe("a", "water", "iron"), wetRecipe("b", "lava", "gold"));
        assertEquals(250, pour(d, "water", 250));
        assertEquals(250, pour(d, "lava", 250));
        assertEquals(8, feed(d, "iron", 8));
        assertEquals(8, feed(d, "gold", 8));
    }

    @Test void theOnlyLiquidFillsAnEmptyMachine() {
        Device d = wet(3, 1, false, wetRecipe("a", "water", "iron"), wetRecipe("b", "water", "gold"));
        assertEquals(250, pour(d, "water", 250));
        assertEquals(8, feed(d, "iron", 8));
        assertEquals(8, feed(d, "gold", 8));
    }

    @Test void aLiquidSpentAloneAlwaysEnters() {
        Device d = wet(3, 1, false, wetRecipe("a", "water"), wetRecipe("b", "lava", "gold"));
        assertEquals(8, feed(d, "gold", 8));
        assertEquals(250, pour(d, "water", 250));
        assertEquals(8, feed(d, "gold", 8));              // el agua se irá sola
    }

    @Test void withAChosenRecipeOnlyItsLiquid() {
        Device d = wet(3, 1, true, wetRecipe("a", "water", "iron"), wetRecipe("b", "lava", "gold"));
        d.data(MachineType.PICK, "b");
        assertEquals(0, pour(d, "water", 250));
        assertEquals(250, pour(d, "lava", 250));
    }

    private static UtilRecipe recipe(String id, String... in) {
        return new UtilRecipe(id, "m", 1, 0, Stream.of(in).map(k -> new Part(k, 2)).toList(), new Part("out_" + id, 1), 1, 10);
    }

    private int feed(Device d, String key, int n) {
        var s = stacks.of(key, n);
        return d.inventory.insert(s, false, ((WorkMachine) d.type).pipeSlots(d, s));
    }

    @Test void onlyWhatSomeRecipeUsesTogetherWithWhatIsInside() {
        Device d = machine(3, true, false, recipe("steel", "iron", "coal"), recipe("bronze", "copper", "tin"), recipe("alloy", "iron", "copper", "gold"));
        assertEquals(16, feed(d, "iron", 16));
        assertEquals(0, feed(d, "tin", 16));
        assertEquals(16, feed(d, "copper", 16));          // con hierro, para la de tres
        assertEquals(0, feed(d, "coal", 16));             // ya no: con cobre dentro no hay receta que gaste los tres
        assertEquals(16, feed(d, "gold", 16));
        assertEquals(0, feed(d, "stone", 16));
    }

    @Test void anIngredientDoesNotTakeTwoSlots() {
        Device d = machine(3, false, false, recipe("steel", "iron", "coal"));
        assertEquals(60, feed(d, "iron", 60));
        assertEquals(4, feed(d, "iron", 20));
        assertEquals(0, feed(d, "iron", 20));
        assertEquals(20, feed(d, "coal", 20));
        assertEquals(0, d.inventory.get(2).getAmount());
    }

    @Test void whatIsProcessedAloneEntersAsUsual() {
        Device d = machine(3, false, false, recipe("dust", "iron"), recipe("ingot", "gold"));
        for (int i = 0; i < 2; i++) assertEquals(64, feed(d, "iron", 64));
        assertEquals(64, feed(d, "gold", 64));
        assertEquals(0, feed(d, "gold", 64));
    }

    /** Lo que se irá solo no cuenta como compañero de nadie. */
    @Test void whatLeavesAloneDoesNotBlockTheOthers() {
        Device d = machine(3, false, false, recipe("dust", "sand"), recipe("steel", "iron", "coal"));
        assertEquals(8, feed(d, "sand", 8));
        assertEquals(8, feed(d, "iron", 8));
        assertEquals(8, feed(d, "coal", 8));
    }

    @Test void withAChosenRecipeOnlyItsIngredients() {
        Device d = machine(3, false, true, recipe("steel", "iron", "coal"), recipe("bronze", "copper", "tin"), recipe("dust", "sand"));
        d.data(MachineType.PICK, "bronze");
        assertEquals(0, feed(d, "iron", 8));
        assertEquals(0, feed(d, "sand", 8));
        assertEquals(8, feed(d, "tin", 8));
        assertEquals(8, feed(d, "copper", 8));
    }

    @Test void neverAnUpgrade() {
        Device d = machine(3, false, false, recipe("dust", "iron"));
        String upgrade = Upgrades.IDS.iterator().next();
        assertTrue(d.type.accepts(d, MachineType.UPGRADE, stacks.of(upgrade, 1)));
        assertEquals(0, feed(d, upgrade, 1));
        assertTrue(d.inventory.insert(stacks.of(upgrade, 1), true) > 0); // pegada a otra o a mano, como siempre
    }

    /** Con todos los ingredientes de todas sus recetas llegando sin parar y sin orden, ninguna máquina de Machines se atasca. */
    @TestFactory Stream<DynamicTest> noMachineJams() {
        List<UtilRecipe> all = catalog();
        List<String> several = all.stream().filter(r -> r.ticks() > 0 && r.inputs().size() > 1).map(UtilRecipe::station)
                .distinct().sorted().toList();
        assertTrue(several.containsAll(List.of("alloy_smelter", "assembler", "molecular_fabricator")), several.toString());
        return several.stream().map(id -> DynamicTest.dynamicTest(id, () -> run(defs.get(id), all)));
    }

    /** Lo mismo con todos los líquidos de fluids.yml, como en una línea de conductos universales. */
    @TestFactory Stream<DynamicTest> noMachineJamsWithLiquids() {
        List<UtilRecipe> all = catalog();
        List<String> wet = all.stream().filter(r -> r.ticks() > 0 && !(r.fluidInputs().isEmpty() && r.catalyst().isEmpty()))
                .map(UtilRecipe::station).distinct().sorted().toList();
        assertTrue(wet.containsAll(List.of("brewery_auto", "extruder", "ore_washer", "solidifier", "multiblock_refinery")), wet.toString());
        return wet.stream().map(id -> DynamicTest.dynamicTest(id, () -> soak(defs.get(id), all)));
    }

    private void soak(BlockDef def, List<UtilRecipe> all) {
        List<UtilRecipe> own = all.stream().filter(r -> r.station().equals(def.id()) && r.ticks() > 0)
                .map(r -> new UtilRecipe(r.id(), "m", r.tier(), 0, r.inputs(),
                        r.output().equals(Part.EMPTY) ? Part.EMPTY : new Part("DIRT", 1), 0, 10, r.fluidInputs(), r.fluidOutputs(),
                        r.catalyst(), List.of())).toList();
        MachineRecipes recipes = new MachineRecipes(own);
        MachineSpec spec = new MachineSpec("m", 1, def.inputs(), def.outputs(), def.onePerIngredient(), def.tanks());
        MachineType t = new MachineType(spec, EnergyConfig.DEFAULTS, () -> recipes, () -> items, x -> { }, () -> com.sack.rpgroll.utilities.block.BlockLook.of("m"),
                () -> com.sack.rpgroll.utilities.fluid.FluidsConfig.NONE, () -> new Random(1), def.strict());
        Device d = new Device(UUID.randomUUID(), t, new BlockPos("w", 0, 0, 0), UUID.randomUUID(), "PRIVATE", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(18, stacks));
        d.inventory.setFilter((i, s) -> t.accepts(d, i, s));
        List<String> offers = new ArrayList<>(own.stream().flatMap(r -> r.inputs().stream()).map(Part::key).distinct().sorted().toList());
        YamlConfiguration.loadConfiguration(new File("src/main/resources/fluids.yml")).getConfigurationSection("fluids").getKeys(false)
                .forEach(f -> offers.add(UtilRecipe.FLUID + f));
        Random order = new Random(7);
        int stopped = 0;
        int worked = 0;
        for (int round = 0; round < 300 && worked < 40 && stopped <= 20; round++) {
            Collections.shuffle(offers, order);
            for (String k : offers) {
                if (k.startsWith(UtilRecipe.FLUID)) pour(d, k.substring(UtilRecipe.FLUID.length()), 1_000); else feed(d, k, 16);
            }
            EnergySpec.setStored(d, d.type.energy().capacity());
            d.type.tick(d, 10);
            int made = 0;
            for (int i = MachineType.OUTPUT; i < MachineType.UPGRADE; i++) made += d.inventory.extract(i, 64, false).getAmount();
            for (int i = 0; i < d.fluids.size(); i++) if (d.fluids.role(i) == FluidRole.OUTPUT) made += (int) d.fluids.drain(i, 64_000, false);
            stopped = made > 0 ? 0 : stopped + 1;
            if (made > 0) worked++;
        }
        assertTrue(worked == 40, def.id() + ": parada tras " + worked + " vueltas; dentro " + d.fluids.snapshot() + " de " + offers);
    }

    private final Map<String, BlockDef> defs = new HashMap<>();

    /** Las recetas de las máquinas de Machines, leídas de sus archivos. */
    private List<UtilRecipe> catalog() {
        File dir = new File("../utilities-machines/src/main/resources/blocks");
        List<RecipesConfig.Source> sources = new ArrayList<>();
        for (File f : dir.listFiles()) {
            String id = f.getName().replace(".yml", "");
            BlockDef d = BlockFile.parse(id, YamlConfiguration.loadConfiguration(f), t -> 1_000_000_000L).def();
            if (!d.type().equals("machine") && !d.type().equals("multiblock")) continue;
            defs.put(id, d);
            sources.add(new RecipesConfig.Source("blocks/" + id + ".yml", BlockFile.recipeSection(d, 1, 1)));
        }
        RecipesConfig all = RecipesConfig.load(sources, k -> true, k -> true, java.util.Set.of(), t -> 1_000_000_000L, m -> true,
                id -> Optional.ofNullable(defs.get(id)).map(d -> new RecipesConfig.Machine(d.tier(), d.inputs(), 1_000_000_000L, d.tanks())),
                Map.of("brewing", BREWING), List.of(), f -> true);
        return Stream.concat(all.recipes().stream(), all.imported().stream()).toList();
    }

    private void run(BlockDef def, List<UtilRecipe> all) {
        // Sin fluidos: aquí solo cuenta el orden en que llegan los objetos
        List<UtilRecipe> own = all.stream().filter(r -> r.station().equals(def.id()) && r.ticks() > 0 && !r.inputs().isEmpty())
                .map(r -> new UtilRecipe(r.id(), "m", r.tier(), 0, r.inputs(), new Part("DIRT", 1), 0, 10)).toList();
        Device d = machine(def.inputs(), def.onePerIngredient(), def.strict(), own.toArray(UtilRecipe[]::new));
        List<String> keys = new ArrayList<>(own.stream().flatMap(r -> r.inputs().stream()).map(Part::key).distinct().sorted().toList());
        Random order = new Random(7);
        int made = 0;
        for (int round = 0; round < 400 && made < 50; round++) {
            Collections.shuffle(keys, order);
            for (String k : keys) feed(d, k, 16);
            EnergySpec.setStored(d, d.type.energy().capacity());
            d.type.tick(d, 10);
            for (int i = MachineType.OUTPUT; i < MachineType.UPGRADE; i++) made += d.inventory.extract(i, 64, false).getAmount();
        }
        assertTrue(made >= 50, def.id() + ": " + made + " con " + keys);
    }

    @Test void heldByAnOrderOnlyItsLiquidEnters() {
        Device d = wet(3, 2, false, wetRecipe("a", "water", "iron"), wetRecipe("b", "lava", "gold"));
        Turn.set(d, new Turn.Held(UUID.randomUUID(), UUID.randomUUID(), Turn.Phase.HELD, "b", 1, 0, 0));
        assertEquals(0, pour(d, "water", 250));
        assertEquals(0, d.fluids.fill("water", 250, false), "ni pegada ni con un cubo");
        assertEquals(250, pour(d, "lava", 250));
        assertEquals(0, feed(d, "gold", 8));
        Turn.set(d, null);
        assertEquals(250, pour(d, "water", 250));
        assertEquals(8, feed(d, "gold", 8));
    }

    /** Si no, nunca se vaciaría. */
    @Test void askedForItsTurnItStartsNothingThatSpendsOnlyLiquid() {
        for (boolean strict : new boolean[] {false, true}) {
            Device d = wet(3, 1, strict, wetRecipe("a", "water"));
            if (strict) d.data(MachineType.PICK, "a");
            EnergySpec.setStored(d, 10_000);
            d.fluids.fill("water", 8_000, false);
            d.type.tick(d, 5);
            Turn.set(d, new Turn.Held(UUID.randomUUID(), UUID.randomUUID(), Turn.Phase.ASKED, "", 0, 0, 0));
            for (int i = 0; i < 10; i++) d.type.tick(d, 10);
            assertEquals(1, d.inventory.get(MachineType.OUTPUT).getAmount(), "acaba la que hacía");
            assertEquals(7_000, d.fluids.amount(0));
        }
    }
}
