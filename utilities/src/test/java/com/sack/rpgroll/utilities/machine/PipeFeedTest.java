package com.sack.rpgroll.utilities.machine;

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
    private final FakeStacks stacks = new FakeStacks();
    private final RecipeItems items = new RecipeItems(id -> Optional.of(stacks.of(id, 1)), s -> Optional.of(stacks.kind(s)), s -> false,
            m -> stacks.of(m.name(), 1), stacks);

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
        File dir = new File("../utilities-machines/src/main/resources/blocks");
        Map<String, BlockDef> defs = new HashMap<>();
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
                Map.of(), List.of(), f -> true);
        List<String> several = all.recipes().stream().filter(r -> r.ticks() > 0 && r.inputs().size() > 1).map(UtilRecipe::station)
                .distinct().sorted().toList();
        assertTrue(several.containsAll(List.of("alloy_smelter", "assembler", "molecular_fabricator")), several.toString());
        return several.stream().map(id -> DynamicTest.dynamicTest(id, () -> run(defs.get(id), all.recipes())));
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
}
