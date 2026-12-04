package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.DeviceRow.FluidAmount;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.fluid.FluidDef;
import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Extra;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.*;

/** Máquinas con depósitos, salidas extra, recetas libres y cubos (fase 4B-2). */
class MachineFluidsTest {
    private static final Set<String> MATERIALS = Set.of("dust_iron", "crystal_energy");
    private static final FluidsConfig FLUIDS = new FluidsConfig(Map.of(
            "water", new FluidDef("water", Map.of(), 1, Material.WATER_BUCKET, Material.WATER),
            "lava", new FluidDef("lava", Map.of(), 2, Material.LAVA_BUCKET, Material.LAVA),
            "distilled_water", new FluidDef("distilled_water", Map.of(), 3, null, null)), List.of());

    private static List<TankSpec> tanks(long in0, long in1, long out0, long out1) {
        return List.of(new TankSpec(FluidRole.INPUT, in0), new TankSpec(FluidRole.INPUT, in1),
                new TankSpec(FluidRole.OUTPUT, out0), new TankSpec(FluidRole.OUTPUT, out1));
    }

    private static UtilRecipe recipe(String id, List<Part> in, Map<String, Long> fluidIn, Part out, Map<String, Long> fluidOut,
                                     Map<String, Long> catalyst, List<Extra> extras, long energy, int ticks) {
        return new UtilRecipe(id, id.substring(0, id.indexOf('/')), 3, 0, in, out, energy, ticks, fluidIn, fluidOut,
                catalyst, extras);
    }

    static final UtilRecipe WASH = recipe("ore_washer/raw_iron", List.of(new Part("RAW_IRON", 1)), Map.of("water", 1000L),
            new Part("dust_iron", 2), Map.of(), Map.of(), List.of(new Extra("dust_iron", 1, 0.5)), 6400, 160);
    static final UtilRecipe DISTILL = recipe("distiller/water", List.of(), Map.of("water", 1000L), Part.EMPTY,
            Map.of("distilled_water", 1000L), Map.of(), List.of(), 2000, 100);
    static final UtilRecipe OBSIDIAN = recipe("extruder/obsidian", List.of(), Map.of("lava", 1000L), new Part("OBSIDIAN", 1),
            Map.of(), Map.of("water", 1000L), List.of(), 2000, 100);
    static final UtilRecipe COBBLE = recipe("extruder/cobblestone", List.of(), Map.of(), new Part("COBBLESTONE", 1), Map.of(),
            Map.of("water", 1000L, "lava", 1000L), List.of(), 200, 20);
    static final UtilRecipe STONE = recipe("extruder/stone", List.of(), Map.of(), new Part("STONE", 1), Map.of(),
            Map.of("water", 1000L, "lava", 1000L), List.of(), 400, 40);
    static final UtilRecipe WATER_COBBLE = recipe("extruder/wet", List.of(), Map.of(), new Part("COBBLESTONE", 1), Map.of(),
            Map.of("water", 1000L), List.of(), 200, 20);

    private final FakeStacks stacks = new FakeStacks();
    private final RecipeItems items = new RecipeItems(
            id -> MATERIALS.contains(id) ? Optional.of(stacks.of("PAPER#" + id, 1)) : Optional.empty(),
            s -> Optional.ofNullable(stacks.kind(s)).filter(k -> k.startsWith("PAPER#")).map(k -> k.substring(6)),
            s -> stacks.kind(s).startsWith("PAPER#"), m -> stacks.of(m.name(), 1), stacks);
    private final Deque<Double> rolls = new ArrayDeque<>();
    private final RandomGenerator random = new RandomGenerator() {
        @Override public long nextLong() { return 0; }
        @Override public double nextDouble() { return rolls.isEmpty() ? 0.99 : rolls.poll(); }
    };
    private MachineType type;
    private Device d;

    MachineFluidsTest() {
        stacks.max = k -> k.endsWith("_BUCKET") ? 1 : k.equals("BUCKET") ? 16 : 64;
    }

    private void machine(String id, int in, int out, List<TankSpec> tanks, UtilRecipe... recipes) {
        MachineRecipes r = new MachineRecipes(List.of(recipes));
        type = new MachineType(new MachineSpec(id, 3, in, out, false, tanks), EnergyConfig.DEFAULTS, () -> r, () -> items,
                v -> { }, () -> com.sack.rpgroll.utilities.block.BlockLook.of(id), () -> FLUIDS, () -> random);
        d = new Device(UUID.randomUUID(), type, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(type.inventorySize(), stacks));
        EnergySpec.setStored(d, 100_000);
    }

    private void washer(long tank0, long tank1) {
        machine("ore_washer", 3, 6, tanks(tank0, tank1, 0, 0), WASH);
    }

    private int put(String kind, int amount) {
        return d.inventory.insert(stacks.of(kind, amount), false);
    }

    private int count(String kind, int from, int to) {
        int n = 0;
        for (int i = from; i < to; i++) {
            ItemStack s = d.inventory.get(i);
            if (s.getAmount() > 0 && kind.equals(stacks.kind(s))) n += s.getAmount();
        }
        return n;
    }

    private int out(String kind) { return count(kind, 6, 12); }

    private void ticks(int ticks) {
        for (int i = 0; i < ticks / 10; i++) type.tick(d, 10);
    }

    @Test void tanksFollowTheSpec() {
        washer(8000, 0);
        assertEquals(tanks(8000, 0, 0, 0), type.tanks());
        assertEquals(16, MachineType.BUCKET_IN);
        assertEquals(17, MachineType.BUCKET_OUT);
        assertEquals(tanks(0, 0, 0, 0), new MachineSpec("x", 1, 1, false).tanks());
        assertThrows(IllegalArgumentException.class, () -> new MachineSpec("x", 1, 1, 1, false, tanks(1, 1, 1, 1).subList(0, 3)));
        assertThrows(IllegalArgumentException.class, () -> new MachineSpec("x", 1, 1, 1, false,
                List.of(new TankSpec(FluidRole.OUTPUT, 1), new TankSpec(FluidRole.INPUT, 1), new TankSpec(FluidRole.OUTPUT, 1),
                        new TankSpec(FluidRole.OUTPUT, 1))));
    }

    @Test void inputTanksOnlyTakeFluidsSomeRecipeWants() {
        washer(8000, 0);
        assertEquals(0, d.fluids.fill("lava", 1000, false));
        assertEquals(1000, d.fluids.fill("water", 1000, false));
    }

    /** Un tanque de agua pegado a la extrusora la empuja sin parar: la lava que llega después tiene que caber. */
    @Test void automaticWaterLeavesRoomForLava() {
        machine("extruder", 1, 6, tanks(8000, 8000, 0, 0), OBSIDIAN);
        for (int i = 0; i < 200; i++) d.fluids.fill("water", 250, false);
        assertEquals(2000, d.fluids.fill("lava", 2000, false));
        ticks(220);
        assertEquals(2, out("OBSIDIAN"));
        assertEquals(8000, d.fluids.amount(0));
    }

    @Test void washerMakesTwoAndSometimesThree() {
        washer(8000, 0);
        put("RAW_IRON", 2);
        d.fluids.fill("water", 2000, false);
        rolls.add(0.4);
        rolls.add(0.6);
        ticks(160);
        assertEquals(3, out("PAPER#dust_iron"));
        ticks(160);
        assertEquals(5, out("PAPER#dust_iron"));
        assertEquals(0, count("RAW_IRON", 0, 6));
        assertEquals(0, d.fluids.amount(0));
        assertNull(d.fluids.fluid(0));
        assertEquals(100_000 - 2 * 6400, EnergySpec.stored(d));
    }

    @Test void withoutWaterTheWasherWaits() {
        washer(8000, 0);
        put("RAW_IRON", 1);
        d.fluids.fill("water", 999, false);
        ticks(160);
        assertEquals(DeviceState.NO_INPUT, d.state());
        assertEquals(1, count("RAW_IRON", 0, 6));
    }

    @Test void extrasMustFitAtTheirMaximum() {
        washer(8000, 0);
        for (int i = 0; i < 5; i++) assertTrue(d.inventory.insertAll(List.of(stacks.of("STONE", 64)), 6, 12, false));
        assertTrue(d.inventory.insertAll(List.of(stacks.of("PAPER#dust_iron", 62)), 6, 12, false));
        put("RAW_IRON", 1);
        d.fluids.fill("water", 1000, false);
        ticks(160);
        assertEquals(DeviceState.OUTPUT_FULL, d.state());
        assertEquals(1, count("RAW_IRON", 0, 6));
        assertEquals(1000, d.fluids.amount(0));
        assertEquals(62, out("PAPER#dust_iron"));
        d.inventory.extract(11, 1, false); // ahora caben 3
        ticks(160);
        assertEquals(0, count("RAW_IRON", 0, 6));
    }

    @Test void fluidOutputMustFit() {
        machine("distiller", 1, 1, tanks(8000, 0, 8000, 0), DISTILL);
        d.fluids.load(Map.of(0, new FluidAmount("water", 1000), 2, new FluidAmount("distilled_water", 7500)));
        ticks(100);
        assertEquals(DeviceState.OUTPUT_FULL, d.state());
        assertEquals(1000, d.fluids.amount(0));
        d.fluids.drain(2, 500, false);
        ticks(100);
        assertEquals(0, d.fluids.amount(0));
        assertEquals(8000, d.fluids.amount(2));
        assertEquals("distilled_water", d.fluids.fluid(2));
    }

    @Test void catalystIsNotSpent() {
        machine("extruder", 1, 6, tanks(8000, 8000, 0, 0), COBBLE, STONE);
        d.fluids.fill("water", 1000, false);
        d.fluids.fill("lava", 1000, false);
        ticks(40);
        assertEquals(2, out("COBBLESTONE"));
        assertEquals(1000, d.fluids.amount(0));
        assertEquals(1000, d.fluids.amount(1));
    }

    @Test void catalystBelowItsAmountStops() {
        machine("extruder", 1, 6, tanks(8000, 8000, 0, 0), COBBLE);
        d.fluids.fill("water", 1000, false);
        d.fluids.fill("lava", 999, false);
        ticks(20);
        assertEquals(DeviceState.NO_INPUT, d.state());
        assertEquals(0, out("COBBLESTONE"));
    }

    @Test void freeRecipeUsesPick() {
        machine("extruder", 1, 6, tanks(8000, 8000, 0, 0), COBBLE, STONE);
        d.data(MachineType.PICK, "extruder/stone");
        d.fluids.fill("water", 1000, false);
        d.fluids.fill("lava", 1000, false);
        ticks(40);
        assertEquals(1, out("STONE"));
        assertEquals(0, out("COBBLESTONE"));
    }

    @Test void freeRecipeWithoutPickTakesFirstAffordable() {
        machine("extruder", 1, 6, tanks(8000, 8000, 0, 0), OBSIDIAN, WATER_COBBLE);
        d.fluids.fill("water", 1000, false);
        ticks(20);
        assertEquals(1, out("COBBLESTONE"));
        d.fluids.fill("lava", 1000, false);
        ticks(100);
        assertEquals(1, out("OBSIDIAN"));
        assertEquals(0, d.fluids.amount(1));
        assertEquals(1000, d.fluids.amount(0)); // el agua es catalizador
    }

    @Test void aPickThatCannotStartWaits() {
        machine("extruder", 1, 6, tanks(8000, 8000, 0, 0), OBSIDIAN, WATER_COBBLE);
        d.data(MachineType.PICK, "extruder/obsidian");
        d.fluids.fill("water", 1000, false);
        ticks(40);
        assertEquals(0, out("COBBLESTONE"));
        assertEquals(DeviceState.NO_INPUT, d.state());
    }

    @Test void aPickOfAnotherMachineIsIgnored() {
        machine("extruder", 1, 6, tanks(8000, 8000, 0, 0), WATER_COBBLE);
        d.data(MachineType.PICK, "crusher/raw_iron");
        d.fluids.fill("water", 1000, false);
        ticks(20);
        assertEquals(1, out("COBBLESTONE"));
    }

    @Test void itemRecipesGoBeforeFreeOnes() {
        UtilRecipe ice = recipe("extruder/ice", List.of(new Part("SNOWBALL", 4)), Map.of("water", 1000L), new Part("ICE", 1),
                Map.of(), Map.of(), List.of(), 200, 20);
        machine("extruder", 1, 6, tanks(8000, 8000, 0, 0), WATER_COBBLE, ice);
        put("SNOWBALL", 4);
        d.fluids.fill("water", 2000, false);
        ticks(20);
        assertEquals(1, out("ICE"));
        assertEquals(0, out("COBBLESTONE"));
    }

    @Test void hiddenTankIsNotUsed() {
        washer(0, 8000);
        d.fluids.load(Map.of(0, new FluidAmount("water", 1000)));
        put("RAW_IRON", 1);
        ticks(160);
        assertEquals(DeviceState.NO_INPUT, d.state());
        assertEquals(1000, d.fluids.amount(0));
        assertEquals(1, count("RAW_IRON", 0, 6));
    }

    @Test void bucketSlotsAcceptWhatTheMachineCanUse() {
        washer(8000, 0);
        assertTrue(type.accepts(d, MachineType.BUCKET_IN, stacks.of("WATER_BUCKET", 1)));
        assertFalse(type.accepts(d, MachineType.BUCKET_IN, stacks.of("LAVA_BUCKET", 1)));
        assertFalse(type.accepts(d, MachineType.BUCKET_IN, stacks.of("BUCKET", 1))); // sin depósito de salida
        assertFalse(type.accepts(d, MachineType.BUCKET_OUT, stacks.of("WATER_BUCKET", 1)));
        assertFalse(type.accepts(d, MachineType.BUCKET_IN, stacks.of("STONE", 1)));
        machine("distiller", 1, 1, tanks(8000, 0, 8000, 0), DISTILL);
        assertTrue(type.accepts(d, MachineType.BUCKET_IN, stacks.of("BUCKET", 1)));
        machine("crusher", 1, 6, tanks(0, 0, 0, 0));
        assertFalse(type.accepts(d, MachineType.BUCKET_IN, stacks.of("WATER_BUCKET", 1)));
        assertFalse(type.accepts(d, MachineType.BUCKET_IN, stacks.of("BUCKET", 1)));
        assertFalse(type.hiddenSlots().contains(MachineType.BUCKET_IN));
        assertFalse(type.hiddenSlots().contains(MachineType.BUCKET_OUT));
    }

    @Test void bucketsAreHandledEachTick() {
        machine("distiller", 1, 1, tanks(8000, 0, 8000, 0), DISTILL);
        assertEquals(1, put("WATER_BUCKET", 1));
        assertEquals("WATER_BUCKET", stacks.kind(d.inventory.get(MachineType.BUCKET_IN)));
        ticks(10);
        assertEquals("BUCKET", stacks.kind(d.inventory.get(MachineType.BUCKET_OUT)));
        assertEquals(1000, d.fluids.amount(0));
    }
}
