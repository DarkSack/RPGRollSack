package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MachineTypeTest {
    private static final UtilRecipe IRON = recipe("crusher/raw_iron", 2000, 100, new Part("dust_iron", 2), new Part("RAW_IRON", 1));
    private static final Set<String> MATERIALS = Set.of("dust_iron", "dust_coal", "ingot_steel", Upgrades.SPEED,
            Upgrades.EFFICIENCY, Upgrades.PARALLEL);

    private final FakeStacks stacks = new FakeStacks();
    private int created; // cuántos ítems nuestros se crearon
    private final RecipeItems items = new RecipeItems(
            id -> {
                created++;
                return MATERIALS.contains(id) ? Optional.of(stacks.of("PAPER#" + id, 1)) : Optional.empty();
            },
            s -> Optional.of(stacks.kind(s)).filter(k -> k.startsWith("PAPER#")).map(k -> k.split("#")[1]).filter(MATERIALS::contains),
            s -> stacks.kind(s).startsWith("PAPER#"), m -> stacks.of(m.name(), 1), stacks);
    private MachineRecipes recipes = new MachineRecipes(List.of(IRON));
    private final List<DeviceView> pushed = new ArrayList<>();
    private MachineType type = type(new MachineSpec("crusher", 2, 3, false));
    private Device d = device();

    MachineTypeTest() {
        stacks.max = k -> k.startsWith("PAPER#upgrade_") ? 1 : 64;
    }

    private static UtilRecipe recipe(String id, long energy, int ticks, Part out, Part... in) {
        return new UtilRecipe(id, "crusher", 2, 0, List.of(in), out, energy, ticks);
    }

    private MachineType type(MachineSpec spec) {
        return new MachineType(spec, EnergyConfig.DEFAULTS, () -> recipes, () -> items, pushed::add);
    }

    private Device device() {
        Device out = new Device(UUID.randomUUID(), type, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(type.inventorySize(), stacks));
        EnergySpec.setStored(out, 100_000);
        return out;
    }

    private int put(String kind, int amount) {
        return d.inventory.insert(stacks.of(kind, amount), false);
    }

    private void upgrades(String id, int n) {
        for (int i = 0; i < n; i++) assertEquals(1, put("PAPER#" + id, 1));
    }

    /** Cuántos hay de ese tipo entre dos ranuras. */
    private int count(String kind, int from, int to) {
        int n = 0;
        for (int i = from; i < to; i++) {
            var s = d.inventory.get(i);
            if (s.getAmount() > 0 && kind.equals(stacks.kind(s))) n += s.getAmount();
        }
        return n;
    }

    private int in(String kind) { return count(kind, 0, 6); }
    private int out(String kind) { return count(kind, 6, 12); }

    private void tick(int times) {
        for (int i = 0; i < times; i++) type.tick(d, 10);
    }

    private void fillOutput(String kind, int slots) {
        for (int i = 0; i < slots; i++) assertTrue(d.inventory.insertAll(List.of(stacks.of(kind, 64)), 6, 12, false));
    }

    @Test void theTypeFollowsItsSpecAndItsTier() {
        assertEquals("crusher", type.id());
        assertEquals(2, type.tier());
        assertEquals(18, type.inventorySize());
        assertEquals(10, type.tickInterval());
        assertFalse(type.essential());
        assertEquals(new EnergySpec(100_000, 500, 0, EnergyRole.CONSUMER, 0), type.energy());
        assertEquals("rpgroll_utilities:crusher_on", type.model(DeviceState.PROCESSING));
        assertNull(type.model(DeviceState.NO_ENERGY));
        assertThrows(IllegalArgumentException.class, () -> new MachineSpec("x", 6, 1, false));
        assertThrows(IllegalArgumentException.class, () -> new MachineSpec("x", 0, 1, false));
        assertThrows(IllegalArgumentException.class, () -> new MachineSpec("x", 1, 0, false));
        assertThrows(IllegalArgumentException.class, () -> new MachineSpec("x", 1, 7, false));
    }

    @Test void oneOperationTakesExactTimeAndEnergy() {
        assertEquals(1, put("RAW_IRON", 1));
        tick(9);
        assertEquals(DeviceState.PROCESSING, d.state());
        assertEquals(1, in("RAW_IRON")); // lo que se procesa sigue a la vista hasta el final
        assertEquals(0, out("PAPER#dust_iron"));
        assertEquals(98_200, EnergySpec.stored(d));
        tick(1);
        assertEquals(0, in("RAW_IRON"));
        assertEquals(2, out("PAPER#dust_iron"));
        assertEquals(98_000, EnergySpec.stored(d));
        assertNull(d.data(MachineType.JOB));
        tick(1);
        assertEquals(DeviceState.NO_INPUT, d.state());
        assertEquals(98_000, EnergySpec.stored(d));
        assertEquals(11, pushed.size()); // empuja en cada tick, también parada
    }

    private static final UtilRecipe SLAB = recipe("crusher/slab", 100, 10, new Part("STONE_SLAB", 2), new Part("STONE", 1));
    private static final UtilRecipe BRICKS = recipe("crusher/bricks", 100, 10, new Part("STONE_BRICKS", 1), new Part("STONE", 1));

    /** Con lo mismo se pueden hacer dos cosas: sin elegir, la primera; elegida, solo esa. */
    @Test void aChosenRecipeWinsOverTheOthersWithTheSameInput() {
        recipes = new MachineRecipes(List.of(SLAB, BRICKS, IRON));
        assertEquals(List.of(), type.options(d)); // vacía no hay nada que elegir
        put("STONE", 3);
        assertEquals(List.of(SLAB, BRICKS), type.options(d));
        tick(1);
        assertEquals(2, out("STONE_SLAB"));
        type.pick(d, -1); // de automática, hacia atrás: la última
        assertEquals(BRICKS, type.picked(d));
        tick(1);
        assertEquals(1, out("STONE_BRICKS"));
        assertEquals(2, out("STONE_SLAB"));
        type.pick(d, 1);
        assertNull(type.picked(d));
        type.pick(d, 1);
        assertEquals(SLAB, type.picked(d));
    }

    @Test void theChoiceDoesNotStopOtherInputsAndComesBack() {
        recipes = new MachineRecipes(List.of(SLAB, BRICKS, IRON));
        put("STONE", 1);
        type.pick(d, -1);
        tick(1);
        assertEquals(1, out("STONE_BRICKS"));
        put("RAW_IRON", 1);
        assertEquals(List.of(), type.options(d)); // el hierro solo da una cosa
        tick(10);
        assertEquals(2, out("PAPER#dust_iron"));
        put("STONE", 1);
        tick(1);
        assertEquals(2, out("STONE_BRICKS"));
        recipes = new MachineRecipes(List.of(SLAB, IRON)); // un datapack la quita
        assertNull(type.picked(d));
        put("STONE", 1);
        tick(1);
        assertEquals(2, out("STONE_SLAB"));
    }

    /** Sin nada dentro no hay entre qué elegir: el clic del reloj deja de elegir. */
    @Test void withNothingInsideAClickGoesBackToAutomatic() {
        recipes = new MachineRecipes(List.of(SLAB, BRICKS));
        put("STONE", 1);
        type.pick(d, -1);
        tick(1);
        assertEquals(BRICKS, type.picked(d));
        type.pick(d, 1);
        assertNull(type.picked(d));
    }

    /** Si la elegida no cabe, no se hace otra en su lugar. */
    @Test void aChosenRecipeThatDoesNotFitWaits() {
        recipes = new MachineRecipes(List.of(SLAB, BRICKS));
        put("STONE", 1);
        type.pick(d, -1);
        fillOutput("STONE_SLAB", 5);
        assertTrue(d.inventory.insertAll(List.of(stacks.of("STONE_SLAB", 1)), 6, 12, false));
        tick(1);
        assertEquals(DeviceState.OUTPUT_FULL, d.state());
        assertEquals(1, in("STONE"));
    }

    /** Una pieza renombrada o encantada lleva el mismo id, pero no es la limpia: reciclarla la perdería. */
    @Test void onlyCleanPiecesAreRecycled() {
        recipes = new MachineRecipes(List.of(recipe("crusher/recycle_ingot_steel", 100, 10, new Part("dust_iron", 1),
                new Part("ingot_steel", 1)), IRON));
        assertTrue(type.accepts(d, 0, stacks.of("PAPER#ingot_steel", 1)));
        assertFalse(type.accepts(d, 0, stacks.of("PAPER#ingot_steel#renombrado", 1)));
        assertTrue(type.accepts(d, 0, stacks.of("RAW_IRON", 1)));
    }

    @Test void bigElapsedDoesSeveralOperations() {
        put("RAW_IRON", 5);
        type.tick(d, 250);
        assertEquals(3, in("RAW_IRON"));
        assertEquals(4, out("PAPER#dust_iron"));
        assertEquals(95_000, EnergySpec.stored(d));
        assertEquals(50, MachineJob.decode(d.data(MachineType.JOB)).progress());
    }

    @Test void stopsAndResumesWithoutEnergy() {
        put("RAW_IRON", 1);
        EnergySpec.setStored(d, 1000);
        tick(6);
        assertEquals(DeviceState.NO_ENERGY, d.state());
        assertEquals(0, EnergySpec.stored(d));
        assertEquals(50, MachineJob.decode(d.data(MachineType.JOB)).progress());
        EnergySpec.setStored(d, 1000);
        tick(5);
        assertEquals(2, out("PAPER#dust_iron"));
        assertEquals(0, EnergySpec.stored(d));
    }

    @Test void fullOutputConsumesNothing() {
        fillOutput("SAND", 6);
        put("RAW_IRON", 3);
        tick(5);
        assertEquals(DeviceState.OUTPUT_FULL, d.state());
        assertEquals(3, in("RAW_IRON"));
        assertEquals(100_000, EnergySpec.stored(d));
        assertNull(d.data(MachineType.JOB));
    }

    /** Parada por salida llena, una máquina prueba cada receta una vez por tick, no una por ranura y por operación. */
    @Test void aFullOutputCostsLittle() {
        fillOutput("SAND", 6);
        upgrades(Upgrades.PARALLEL, 3);
        assertEquals(192, put("RAW_IRON", 192));
        created = 0;
        tick(1);
        assertEquals(DeviceState.OUTPUT_FULL, d.state());
        assertEquals(1, created);
    }

    @Test void parallelShrinksToFit() {
        fillOutput("SAND", 5);
        assertTrue(d.inventory.insertAll(List.of(stacks.of("PAPER#dust_iron", 60)), 6, 12, false)); // caben 4
        upgrades(Upgrades.PARALLEL, 3);
        put("RAW_IRON", 10);
        tick(1);
        assertEquals(new MachineJob("crusher/raw_iron", 2, 100, 40, 10), MachineJob.decode(d.data(MachineType.JOB)));
        tick(9);
        assertEquals(8, in("RAW_IRON"));
        assertEquals(64, out("PAPER#dust_iron"));
        assertEquals(96_000, EnergySpec.stored(d));
        tick(1);
        assertEquals(DeviceState.OUTPUT_FULL, d.state());
    }

    @Test void lateInputsDoNotRideAlong() {
        upgrades(Upgrades.PARALLEL, 3);
        put("RAW_IRON", 1);
        tick(9);
        put("RAW_IRON", 63);
        tick(1);
        assertEquals(63, in("RAW_IRON"));
        assertEquals(2, out("PAPER#dust_iron"));
        assertEquals(98_000, EnergySpec.stored(d));
    }

    @Test void upgradesApplyToTheNextJob() {
        put("RAW_IRON", 2);
        tick(5);
        upgrades(Upgrades.SPEED, 4);
        tick(4);
        assertEquals(0, out("PAPER#dust_iron"));
        tick(1); // la primera, en sus 100 ticks
        assertEquals(2, out("PAPER#dust_iron"));
        assertEquals(98_000, EnergySpec.stored(d));
        tick(1);
        assertEquals(new MachineJob("crusher/raw_iron", 1, 44, 56, 10), MachineJob.decode(d.data(MachineType.JOB)));
    }

    @Test void removedInputsCancelTheJob() {
        put("RAW_IRON", 1);
        tick(5);
        d.inventory.extract(0, 1, false);
        tick(1);
        assertNull(d.data(MachineType.JOB));
        assertEquals(0, out("PAPER#dust_iron"));
        assertEquals(DeviceState.NO_INPUT, d.state());
        assertEquals(99_000, EnergySpec.stored(d)); // lo gastado no vuelve, como en un horno
    }

    /** Quitar parte de lo que se procesa en paralelo: se hacen solo las que quedan. */
    @Test void removingSomeInputsFinishesTheRest() {
        upgrades(Upgrades.PARALLEL, 3);
        put("RAW_IRON", 4);
        tick(5);
        d.inventory.extract(0, 3, false);
        tick(5);
        assertEquals(0, in("RAW_IRON"));
        assertEquals(2, out("PAPER#dust_iron"));
    }

    @Test void vanishedRecipeDropsTheJob() {
        put("RAW_IRON", 1);
        tick(5);
        recipes = new MachineRecipes(List.of());
        tick(20);
        assertNull(d.data(MachineType.JOB));
        assertEquals(1, in("RAW_IRON"));
        assertEquals(0, out("PAPER#dust_iron"));
        assertEquals(99_000, EnergySpec.stored(d));
    }

    /** Una recarga cambia la salida a mitad: si ya no cabe, espera terminada y nada se pierde. */
    @Test void aFinishedJobWaitsIfItsNewOutputDoesNotFit() {
        fillOutput("SAND", 5);
        assertTrue(d.inventory.insertAll(List.of(stacks.of("PAPER#dust_iron", 62)), 6, 12, false));
        put("RAW_IRON", 1);
        tick(5);
        recipes = new MachineRecipes(List.of(recipe("crusher/raw_iron", 2000, 100, new Part("dust_iron", 3), new Part("RAW_IRON", 1))));
        tick(6);
        assertEquals(DeviceState.OUTPUT_FULL, d.state());
        assertEquals(1, in("RAW_IRON"));
        assertEquals(98_000, EnergySpec.stored(d));
        d.inventory.extract(11, 10, false);
        tick(1);
        assertEquals(0, in("RAW_IRON"));
        assertEquals(55, out("PAPER#dust_iron"));
        assertEquals(98_000, EnergySpec.stored(d));
    }

    @Test void resumesAfterReload() {
        put("RAW_IRON", 1);
        tick(5);
        d = Device.fromRow(d.toRow(), type, stacks);
        tick(4);
        assertEquals(0, out("PAPER#dust_iron"));
        tick(1);
        assertEquals(2, out("PAPER#dust_iron"));
        assertEquals(98_000, EnergySpec.stored(d));
    }

    @Test void corruptJobStartsOver() {
        put("RAW_IRON", 1);
        d.data(MachineType.JOB, "crusher/raw_iron|99|1|0|1");
        tick(9);
        assertEquals(0, out("PAPER#dust_iron"));
        tick(1);
        assertEquals(2, out("PAPER#dust_iron"));
    }

    /** Si la de la primera ranura no cabe, se hace la de la siguiente. */
    @Test void aBlockedRecipeDoesNotStopTheOthers() {
        recipes = new MachineRecipes(List.of(IRON, recipe("crusher/stone", 2000, 100, new Part("SAND", 1), new Part("STONE", 1))));
        fillOutput("SAND", 5);
        assertTrue(d.inventory.insertAll(List.of(stacks.of("SAND", 10)), 6, 12, false));
        put("RAW_IRON", 1);
        put("STONE", 1);
        tick(10);
        assertEquals(1, in("RAW_IRON"));
        assertEquals(331, out("SAND"));
    }

    @Test void severalIngredientsAndSplitStacksAreCounted() {
        recipes = new MachineRecipes(List.of(recipe("crusher/steel", 0, 10, new Part("ingot_steel", 2), new Part("dust_iron", 70),
                new Part("dust_coal", 1))));
        EnergySpec.setStored(d, 0); // sin coste no necesita energía
        put("PAPER#dust_iron", 64);
        put("PAPER#dust_coal", 2);
        tick(3);
        assertEquals(DeviceState.NO_INPUT, d.state());
        put("PAPER#dust_iron", 10);
        tick(1);
        assertEquals(2, out("PAPER#ingot_steel"));
        assertEquals(4, in("PAPER#dust_iron"));
        assertEquals(1, in("PAPER#dust_coal"));
    }

    @Test void slotsOnlyTakeWhatTheyShould() {
        assertEquals(0, put("RAW_IRON#renamed", 1));
        assertEquals(0, put("SAND", 1)); // sin receta aquí
        assertEquals(0, put("PAPER#battery", 1));
        for (int slot = 0; slot < 18; slot++) {
            assertEquals(slot < 3, type.accepts(d, slot, stacks.of("RAW_IRON", 1)), "mineral en " + slot);
            assertEquals(slot >= 12 && slot < 16, type.accepts(d, slot, stacks.of("PAPER#" + Upgrades.SPEED, 1)), "mejora en " + slot);
            assertFalse(type.accepts(d, slot, stacks.of("PAPER#dust_iron", 1)));
        }
        assertEquals(192, put("RAW_IRON", 250));
        for (int i = 0; i < 4; i++) assertEquals(1, put("PAPER#" + Upgrades.SPEED, 1));
        assertEquals(0, put("PAPER#" + Upgrades.SPEED, 1));
    }

    @Test void oneSlotPerIngredientLeavesRoomForTheRest() {
        recipes = new MachineRecipes(List.of(recipe("crusher/steel", 0, 10, new Part("ingot_steel", 2), new Part("dust_iron", 2),
                new Part("dust_coal", 2))));
        type = type(new MachineSpec("crusher", 2, 3, true));
        d = device();
        assertEquals(64, put("PAPER#dust_iron", 64));
        assertEquals(0, put("PAPER#dust_iron", 64));
        assertEquals(64, put("PAPER#dust_coal", 64));
        d.inventory.extract(0, 10, false);
        assertEquals(10, put("PAPER#dust_iron", 64)); // en su ranura sí se completa
    }

    @Test void parallelUpgradesMultiplyOutputAndCostAlike() {
        upgrades(Upgrades.PARALLEL, 4);
        put("RAW_IRON", 9);
        tick(10);
        assertEquals(8, out("PAPER#dust_iron")); // 4 a la vez, nunca 5
        assertEquals(92_000, EnergySpec.stored(d));
    }

    @Test void nothingIsMarkedDirtyWhileIdle() {
        tick(1);
        d.dirty = false;
        tick(5);
        assertFalse(d.dirty);
        put("RAW_IRON", 1);
        tick(1);
        assertTrue(d.dirty);
    }

    @Test void machineSpecKeepsTheOldConstructor() {
        assertEquals(6, new MachineSpec("x", 1, 3, false).outputSlots());
        assertEquals(2, new MachineSpec("x", 1, 3, 2, false).outputSlots());
        assertThrows(IllegalArgumentException.class, () -> new MachineSpec("x", 1, 3, 0, false));
        assertThrows(IllegalArgumentException.class, () -> new MachineSpec("x", 1, 3, 7, false));
    }

    @Test void lookDrivesModelsAndMenu() {
        com.sack.rpgroll.utilities.block.BlockLook[] look = {new com.sack.rpgroll.utilities.block.BlockLook("a:off", "a:on", "machine_a")};
        MachineType t = new MachineType(new MachineSpec("crusher", 2, 3, false), EnergyConfig.DEFAULTS, () -> recipes,
                () -> items, pushed::add, () -> look[0]);
        assertEquals("a:off", t.itemModel());
        assertEquals("a:on", t.model(DeviceState.PROCESSING));
        assertNull(t.model(DeviceState.OFF));
        assertEquals("machine_a", t.menu());
        look[0] = new com.sack.rpgroll.utilities.block.BlockLook("b:off", "b:on", "machine_generic");
        assertEquals("b:off", t.itemModel());
        assertEquals("b:on", t.model(DeviceState.PROCESSING));
        assertEquals("machine_generic", t.menu());
        // Sin aspecto propio, el de la 4A
        assertEquals("rpgroll_utilities:crusher", type.itemModel());
        assertEquals("rpgroll_utilities:crusher_on", type.model(DeviceState.PROCESSING));
        assertEquals("machine_crusher", type.menu());
    }

    @Test void hiddenInputsAreIgnored() {
        type = type(new MachineSpec("crusher", 2, 2, false));
        d = device();
        assertTrue(d.inventory.insertAll(List.of(stacks.of("RAW_IRON", 5)), 3, 4, false)); // escondida: quedó de antes
        tick(20);
        assertEquals(DeviceState.NO_INPUT, d.state());
        assertEquals(5, count("RAW_IRON", 3, 4));
        assertFalse(type.accepts(d, 3, stacks.of("RAW_IRON", 1)));
    }

    @Test void hiddenOutputsAreNotFilled() {
        type = type(new MachineSpec("crusher", 2, 3, 1, false));
        d = device();
        fillOutput("SAND", 1);
        put("RAW_IRON", 3);
        tick(20);
        assertEquals(DeviceState.OUTPUT_FULL, d.state());
        assertEquals(0, count("PAPER#dust_iron", 7, 12));
        assertEquals(3, in("RAW_IRON"));
        assertFalse(type.accepts(d, 8, stacks.of("PAPER#dust_iron", 1)));
    }

    /** Una cervecería: con «velocidad larga» elegida espera a la redstone; en automático, no. */
    @Test void strictDoesOnlyTheChosenRecipe() {
        Part bottles = new Part("GLASS_BOTTLE", 3);
        Part wart = new Part("NETHER_WART", 1);
        Part sugar = new Part("SUGAR", 1);
        UtilRecipe swift = recipe("crusher/swift", 100, 10, new Part("GLASS", 1), bottles, wart, sugar);
        UtilRecipe longer = recipe("crusher/longer", 100, 10, new Part("PAPER", 1), bottles, wart, sugar, new Part("REDSTONE", 1));
        UtilRecipe strength = recipe("crusher/strength", 100, 10, new Part("BONE", 1), bottles, wart, new Part("BLAZE_POWDER", 1));
        recipes = new MachineRecipes(List.of(swift, longer, strength));
        for (boolean strict : new boolean[] {true, false}) {
            type = new MachineType(new MachineSpec("crusher", 2, 6, false), EnergyConfig.DEFAULTS, () -> recipes, () -> items, pushed::add,
                    () -> com.sack.rpgroll.utilities.block.BlockLook.of("crusher"), () -> com.sack.rpgroll.utilities.fluid.FluidsConfig.NONE,
                    java.util.random.RandomGenerator::getDefault, strict);
            d = device();
            put("GLASS_BOTTLE", 9);
            put("SUGAR", 2);
            assertEquals(strict ? List.of(longer, swift) : List.of(), type.options(d)); // las que usan todo lo de dentro
            put("NETHER_WART", 3);
            type.pick(d, 1);
            assertEquals(strict ? longer : null, type.picked(d));
            tick(3);
            assertEquals(strict ? 0 : 2, out("GLASS"));
            assertEquals(0, out("PAPER"));
            if (!strict) continue;
            assertEquals(DeviceState.NO_INPUT, d.state());
            put("REDSTONE", 1);
            tick(3);
            assertEquals(1, out("PAPER"));
            assertEquals(0, out("GLASS")); // la elección sigue aunque ya no haya redstone
            put("BLAZE_POWDER", 1);
            assertEquals(3, type.options(d).size()); // ninguna gasta las tres cosas: las que gastan alguna
            type.pick(d, -1);
            assertNull(type.picked(d));
            tick(3);
            assertEquals(1, out("GLASS")); // en automático, las dos que se pueden
            assertEquals(1, out("BONE"));
        }
    }

    // --- Con el turno de un pedido ---

    private void turn(Turn.Phase phase, String recipe, long todo) { Turn.set(d, new Turn.Held(UUID.randomUUID(), UUID.randomUUID(), phase, recipe, todo, 0, 0)); }

    @Test void heldItOnlyMakesWhatTheOrderNeeds() {
        recipes = new MachineRecipes(List.of(SLAB, BRICKS, IRON));
        put("STONE", 5);
        d.data(MachineType.PICK, SLAB.id());
        turn(Turn.Phase.HELD, BRICKS.id(), 3);
        tick(10);
        assertEquals(3, out("STONE_BRICKS"));
        assertEquals(2, in("STONE"), "ni una más");
        assertEquals(DeviceState.NO_INPUT, d.state());
        assertEquals(3, Turn.held(d).made());
        assertEquals(0, Turn.held(d).todo());
        assertEquals(SLAB, type.picked(d));
        Turn.set(d, null);
        tick(3);
        assertEquals(4, out("STONE_SLAB"), "lo que eligió su dueño");
    }

    @Test void heldForARecipeThatIsGoneItStandsStill() {
        recipes = new MachineRecipes(List.of(SLAB));
        put("STONE", 5);
        turn(Turn.Phase.HELD, BRICKS.id(), 3);
        tick(5);
        assertEquals(5, in("STONE"));
        assertEquals(DeviceState.NO_INPUT, d.state());
    }

    @Test void heldNobodyPutsThingsIn() {
        turn(Turn.Phase.HELD, IRON.id(), 1);
        assertEquals(0, put("RAW_IRON", 5));
        upgrades(Upgrades.SPEED, 1);
        assertTrue(type.load(d, List.of(stacks.of("RAW_IRON", 5)), false), "su pedido, sí");
        turn(Turn.Phase.ASKED, "", 0);
        assertEquals(5, put("RAW_IRON", 5), "a mano aún se puede");
    }

    @Test void askedItFinishesItsOwn() {
        put("RAW_IRON", 2);
        turn(Turn.Phase.ASKED, "", 0);
        tick(21);
        assertEquals(4, out("PAPER#dust_iron"));
        assertFalse(type.vacant(d), "sus salidas siguen dentro");
        d.inventory.extract(6, 64, false);
        assertTrue(type.vacant(d));
    }

    @Test void withUpgradesItIsWorthMore() {
        assertEquals(1, type.cycle(d));
        assertEquals(1.0, type.pace(d));
        upgrades(Upgrades.PARALLEL, 1);
        assertEquals(2, type.cycle(d));
        upgrades(Upgrades.SPEED, 1);
        assertEquals(2 / 0.75, type.pace(d), 0.001);
    }
}
