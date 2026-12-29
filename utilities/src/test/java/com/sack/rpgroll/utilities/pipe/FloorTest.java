package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.machine.Turn;
import com.sack.rpgroll.utilities.machine.Turn.Mode;
import com.sack.rpgroll.utilities.machine.Turn.Phase;
import com.sack.rpgroll.utilities.machine.Upgrades;
import com.sack.rpgroll.utilities.order.Floor;
import com.sack.rpgroll.utilities.order.Order.State;
import com.sack.rpgroll.utilities.order.Order.Why;
import com.sack.rpgroll.utilities.order.Orders;
import com.sack.rpgroll.utilities.order.Orders.Did;
import com.sack.rpgroll.utilities.order.Orders.Event;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.order.Plan;
import com.sack.rpgroll.utilities.order.ProcessorType;
import com.sack.rpgroll.utilities.order.Way;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Extra;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;

/** Los pasos de máquina de un pedido: a quién se los da, qué recoge y cuándo las suelta. */
class FloorTest extends OrdersFixture {
    static final UtilRecipe GRAVEL_ = recipe("crusher/gravel", "crusher", new Part("GRAVEL", 1), 20, List.of(), Map.of(), new Part("COBBLESTONE", 1));
    static final UtilRecipe SAND_ = recipe("crusher/sand", "crusher", new Part("SAND", 1), 20, List.of(), Map.of(), new Part("GRAVEL", 1));
    static final UtilRecipe GLASS_ = recipe("furnace/glass", "furnace", new Part("GLASS", 1), 40, List.of(), Map.of(), new Part("SAND", 2), new Part("COAL", 1));
    static final UtilRecipe CLAY_ = recipe("mixer/clay", "mixer", new Part("CLAY", 1), 20, List.of(), Map.of("water", 1_000L), new Part("DIRT", 1));

    private final Map<String, UtilRecipe> made = new HashMap<>();
    private MachineRecipes machineRecipes;
    private final List<Device> machines = new ArrayList<>();
    private final MachineType crusher = type(new MachineSpec("crusher", 2, 3, false));
    private final MachineType furnace = type(new MachineSpec("furnace", 2, 3, false));
    private final MachineType mixer = type(new MachineSpec("mixer", 2, 3, 6, false, List.of(new TankSpec(FluidRole.INPUT, 4_000), new TankSpec(FluidRole.INPUT, 0),
            new TankSpec(FluidRole.OUTPUT, 1_000), new TankSpec(FluidRole.OUTPUT, 0))));

    static UtilRecipe recipe(String id, String station, Part out, int ticks, List<Extra> extras, Map<String, Long> fluids, Part... in) {
        return new UtilRecipe(id, station, 2, 0, List.of(in), out, 100, ticks, fluids, Map.of(), Map.of(), extras);
    }

    private MachineType type(MachineSpec spec) {
        return new MachineType(spec, EnergyConfig.DEFAULTS, () -> machineRecipes, () -> items, d -> { }, () -> BlockLook.of(spec.id()), () -> CONFIG, () -> new Random(1));
    }

    private void teach(UtilRecipe... all) {
        for (UtilRecipe r : all) {
            made.put(r.id(), r);
            recipes.removeIf(w -> w.id().equals(r.id()));
            recipes.add(new Way(r.id(), Way.Kind.MACHINE, r.station(), 2, java.util.Arrays.stream(r.inputs().toArray(Part[]::new)).map(p -> need(p.amount(), p.key())).toList(),
                    Map.of(r.output().key(), r.output().amount()), List.of(), r.ticks(), r.energy(), r.fluidInputs().keySet()));
        }
        machineRecipes = new MachineRecipes(List.copyOf(made.values()));
    }

    private void forget(String id) {
        made.remove(id);
        recipes.removeIf(w -> w.id().equals(id));
        machineRecipes = new MachineRecipes(List.copyOf(made.values()));
    }

    @BeforeEach void teachAll() { teach(GRAVEL_, SAND_, GLASS_, CLAY_); }

    /** Colgada bajo la tubería {@code x}. */
    private Device machine(MachineType t, int x) {
        Device d = put(t, at(x, -1, 0));
        EnergySpec.setStored(d, t.energy().capacity());
        machines.add(d);
        return d;
    }

    /** Una vuelta de todo: medio segundo. */
    private void turn(int times) {
        for (int i = 0; i < times; i++) {
            clock += 500;
            world.now += 10;
            PROCESSOR.tick(processor, 10);
            written();
            for (Device m : machines) if (!asleep.contains(m.pos.chunk()) && index.at(m.pos).orElse(null) == m) m.type.tick(m, 10);
            orders.sweep();
        }
    }

    private void done() {
        for (int i = 0; i < 3_000 && !orders.free(processor); i++) turn(1);
        assertTrue(orders.free(processor), () -> order().state() + " " + order().why() + " " + order().spot() + " " + order().outs());
        turn(1);
        for (Device m : machines) assertTrue(Turn.open(m), "suelta " + m.pos);
    }

    private void waits(Why why, String reason, Device where) {
        turn(6);
        assertEquals(why, order().why());
        assertEquals(reason, order().spot().reason());
        assertEquals(where == null ? null : where.pos, order().spot().at());
    }

    private static int in(Device m, String kind) { return count(m, 0, kind); }
    private static int out(Device m, String kind) { return count(m, 6, kind); }

    private static int count(Device m, int from, String kind) {
        int n = 0;
        for (int i = from; i < from + 6; i++) if (!STACKS.empty(m.inventory.get(i)) && STACKS.kind(m.inventory.get(i)).equals(kind)) n += m.inventory.get(i).getAmount();
        return n;
    }

    private Map<String, Long> all() {
        Map<String, Long> out = everything();
        for (Device m : machines) for (int i = 0; i < 12; i++) {
            ItemStack s = m.inventory.get(i);
            if (!STACKS.empty(s)) out.merge(STACKS.kind(s), (long) s.getAmount(), Long::sum);
        }
        return out;
    }

    // --- De principio a fin ---

    @Test void threeLevelsInTwoKinds() {
        chest(at(3, 1, 0), of(COBBLESTONE, 40), of(COAL, 30));
        machine(crusher, 4);
        machine(crusher, 5);
        machine(furnace, 6);
        assertEquals(Set.of("crusher", "furnace"), orders.stations(terminal));

        assertEquals(Did.OK, ask("GLASS", 10, 0, false));
        done();
        assertEquals(Map.of("COBBLESTONE", 20L, "COAL", 20L, "GLASS", 10L), all());
        assertEquals(List.of(new Orders.Note(ANA, Event.DONE, "GLASS", 10)), notes);
        assertEquals(PROCESSOR.energy().capacity(), EnergySpec.stored(processor), "la energía es de cada máquina");
    }

    @Test void fourAlikeShareAStep() {
        chest(at(3, 1, 0), of(COBBLESTONE, 64));
        for (int x = 4; x < 8; x++) machine(crusher, x);
        ask("GRAVEL", 64, 0, false);
        turn(2);
        for (Device m : machines) assertEquals(Phase.HELD, Turn.of(m).orElseThrow().phase());
        for (int i = 0; i < 20; i++) {
            turn(1);
            for (Device m : machines) assertTrue(in(m, "COBBLESTONE") <= 2, "dos tandas por delante, como mucho");
        }
        done();
        assertEquals(Map.of("GRAVEL", 64L), all());
        assertEquals(4, orders.speed(terminal, "crusher"));
    }

    @Test void twoStepsAtOnce() {
        chest(at(3, 1, 0), of(COBBLESTONE, 64), of(SAND, 64), of(COAL, 64));
        teach(recipe("press/wall", "press", new Part("BRICKS", 1), 20, List.of(), Map.of(), new Part("GRAVEL", 1), new Part("GLASS", 1)));
        Device a = machine(crusher, 4);
        Device b = machine(furnace, 5);
        machine(type(new MachineSpec("press", 2, 3, false)), 6);
        ask("BRICKS", 1, 0, false);
        turn(2);
        assertEquals("crusher/gravel", Turn.held(a).recipe());
        assertEquals("furnace/glass", Turn.held(b).recipe());
        done();
    }

    @Test void aBatchWithUpgradesTakesMore() {
        chest(at(3, 1, 0), of(COBBLESTONE, 64));
        Device m = machine(crusher, 4);
        m.inventory.set(MachineType.UPGRADE, STACKS.of(Upgrades.PARALLEL, 1));
        ask("GRAVEL", 64, 0, false);
        turn(2);
        assertTrue(in(m, "COBBLESTONE") + out(m, "GRAVEL") > 0);
        done();
        assertEquals(Map.of("GRAVEL", 64L), all());
    }

    /** Diez de cada una por operación, en pilas de dieciséis: hacen falta varias ranuras. */
    @Test void anIngredientOfMoreThanAStack() {
        STACKS.max = k -> k.equals("SNOWBALL") ? 16 : k.equals("BUCKET_OF_FISH") ? 1 : 64;
        teach(recipe("crusher/ice", "crusher", new Part("ICE", 1), 20, List.of(), Map.of(), new Part("SNOWBALL", 40)),
                recipe("crusher/meal", "crusher", new Part("BONE_MEAL", 1), 20, List.of(), Map.of(), new Part("TROPICAL_FISH_BUCKET", 2)));
        STACKS.max = k -> k.equals("SNOWBALL") ? 16 : k.equals("TROPICAL_FISH_BUCKET") ? 1 : 64;
        chest(at(3, 1, 0), of(SNOWBALL, 16), of(SNOWBALL, 16), of(SNOWBALL, 16), of(SNOWBALL, 16), of(SNOWBALL, 16));
        chest(at(3, -1, 0), of(TROPICAL_FISH_BUCKET, 1), of(TROPICAL_FISH_BUCKET, 1), of(TROPICAL_FISH_BUCKET, 1), of(TROPICAL_FISH_BUCKET, 1));
        machine(crusher, 4);
        ask("ICE", 2, 0, false);
        done();
        assertEquals(2, all().get("ICE"));
        ask("BONE_MEAL", 2, 0, false);
        done();
        assertEquals(Map.of("ICE", 2L, "BONE_MEAL", 2L), all());
    }

    @Test void theLuckyExtrasAreCollectedToo() {
        teach(recipe("crusher/gravel", "crusher", new Part("GRAVEL", 1), 20, List.of(new Extra("FLINT", 1, 1.0)), Map.of(), new Part("COBBLESTONE", 1)));
        chest(at(3, 1, 0), of(COBBLESTONE, 10));
        machine(crusher, 4);
        ask("GRAVEL", 10, 0, false);
        done();
        assertEquals(Map.of("GRAVEL", 10L, "FLINT", 10L), all());
    }

    @Test void oneThatOnlySpendsLiquidMakesTheExactAmount() {
        teach(recipe("mixer/ice", "mixer", new Part("ICE", 1), 20, List.of(), Map.of("water", 100L)));
        Device m = machine(mixer, 4);
        chest(at(3, 1, 0));
        m.fluids.fill("water", 4_000, false);
        ask("ICE", 7, 0, false);
        turn(80);
        assertTrue(orders.free(processor));
        assertEquals(7, count(at(3, 1, 0), ICE));
    }

    // --- El turno ---

    @Test void aBusyOneFinishesItsOwnFirst() {
        chest(at(3, 1, 0), of(COBBLESTONE, 4));
        Device m = machine(crusher, 4);
        m.inventory.set(0, STACKS.of("GRAVEL", 3));
        m.type.tick(m, 10);
        m.data(MachineType.PICK, "crusher/sand");
        ask("GRAVEL", 4, 0, false);
        turn(3);
        assertEquals(Phase.ASKED, Turn.of(m).orElseThrow().phase());
        assertEquals(Why.MACHINE, order().why());
        turn(10);
        assertEquals(Phase.ASKED, Turn.of(m).orElseThrow().phase(), "sus salidas siguen dentro");
        for (int i = 6; i < 12; i++) m.inventory.set(i, null); // salen por donde siempre
        turn(3);
        assertEquals("crusher/gravel", Turn.held(m).recipe());
        done();
        assertEquals("crusher/sand", m.data(MachineType.PICK), "lo que eligió su dueño no se toca");
        assertEquals(4, all().get("GRAVEL"));
    }

    @Test void onlyWhenFreeAndNever() {
        chest(at(3, 1, 0), of(COBBLESTONE, 4));
        Device m = machine(crusher, 4);
        m.inventory.set(0, STACKS.of("GRAVEL", 1));
        Turn.cycle(m, 1);
        assertEquals(Mode.FREE_ONLY, Turn.mode(m));
        ask("GRAVEL", 2, 0, false);
        waits(Why.MACHINE, "busy", m);
        assertTrue(Turn.open(m));
        Turn.cycle(m, 1);
        assertEquals(Mode.NO, Turn.mode(m));
        for (int i = 0; i < 12; i++) m.inventory.set(i, null);
        waits(Why.MACHINE, "none", null);
        assertEquals("crusher", order().spot().what());
        assertEquals(Set.of(), orders.stations(terminal));
        Turn.cycle(m, 1);
        assertEquals(Mode.SHARE, Turn.mode(m));
        done();
    }

    @Test void afterAMinuteItGoesBackToItsOwnAndAnotherIsTried() {
        chest(at(3, 1, 0), of(COBBLESTONE, 4));
        Device stuck = machine(crusher, 4);
        stuck.inventory.set(0, STACKS.of("COAL", 1)); // no lo gasta nunca
        ask("GRAVEL", 2, 0, false);
        turn(3);
        assertEquals(Phase.ASKED, Turn.of(stuck).orElseThrow().phase());
        clock += Floor.PATIENCE;
        turn(3);
        assertTrue(Turn.open(stuck));
        waits(Why.MACHINE, "input", stuck);
        machine(crusher, 5); // una nueva en la red, sin volver a pedir
        done();
        assertEquals(1, in(stuck, "COAL"));
    }

    /** Una mina que la llena sin parar: con tres pilas dentro tarda más de un minuto, pero trabaja. */
    @Test void theMinuteOnlyCountsWhileItDoesNotWork() {
        chest(at(3, 1, 0), of(COBBLESTONE, 4));
        Device m = machine(crusher, 4);
        for (int i = 0; i < 3; i++) m.inventory.set(i, STACKS.of("COBBLESTONE", 64));
        ask("GRAVEL", 2, 0, false);
        turn(3);
        for (int i = 0; i < 4; i++) {
            clock += Floor.PATIENCE;
            turn(1);
            assertEquals(Phase.ASKED, Turn.of(m).orElseThrow().phase(), "trabajando");
        }
        for (int i = 0; i < 3; i++) m.inventory.set(i, null);
        m.inventory.set(0, STACKS.of("COAL", 1));
        turn(3);
        assertEquals(Phase.ASKED, Turn.of(m).orElseThrow().phase(), "se acaba de atascar");
        clock += Floor.PATIENCE;
        turn(1);
        assertTrue(Turn.open(m), "un minuto parada");
    }

    @Test void aFullOneSaysSo() {
        chest(at(3, 1, 0), of(COBBLESTONE, 4));
        Device m = machine(crusher, 4);
        m.inventory.set(0, STACKS.of("GRAVEL", 1));
        for (int i = 6; i < 12; i++) m.inventory.set(i, STACKS.of("DIRT", 64));
        ask("GRAVEL", 2, 0, false);
        turn(3);
        clock += Floor.PATIENCE;
        turn(1);
        waits(Why.MACHINE, "output", m);
    }

    @Test void anotherOrderDoesNotTakeIt() {
        chest(at(3, 1, 0), of(COBBLESTONE, 64));
        Device m = machine(crusher, 4);
        Device other = processor(at(6, 0, -1), 0);
        ask("GRAVEL", 30, 0, false);
        turn(2);
        UUID first = Turn.of(m).orElseThrow().order();
        assertEquals(Did.OK, ask("GRAVEL", 2, 0, false));
        for (int i = 0; i < 6; i++) {
            PROCESSOR.tick(other, 10);
            turn(1);
        }
        assertEquals(first, Turn.of(m).orElseThrow().order());
        assertEquals(Why.MACHINE, orders.of(other).orElseThrow().why());
        assertEquals("order", orders.of(other).orElseThrow().spot().reason());
        for (int i = 0; i < 400; i++) {
            PROCESSOR.tick(other, 10);
            turn(1);
        }
        assertTrue(orders.free(other) && orders.free(processor));
        assertEquals(Map.of("COBBLESTONE", 32L, "GRAVEL", 32L), all());
    }

    @Test void aClosedFaceIsNotJoined() {
        chest(at(3, 1, 0), of(COBBLESTONE, 4));
        Device m = machine(crusher, 4);
        Session seen = see();
        Plan plan = plan(seen, "GRAVEL", 1, 0);
        for (int f = 0; f < 6; f++) while (Faces.mode(m, f) != Faces.Mode.OFF) Faces.cycle(m, f);
        world.now += 200;
        assertEquals(Set.of(), orders.stations(terminal));
        assertEquals(Did.NO_PROCESSOR, orders.start(ana, terminal, seen, plan, false));
    }

    @Test void oneOfSomebodyElseDoesNotWork() {
        Device m = device(crusher, at(4, -1, 0), new UUID(0, 99));
        grid.activate(m);
        index.put(m);
        assertEquals(Set.of(), orders.stations(terminal));
    }

    /** La primera acaba con lo suyo mucho antes que la segunda: vuelve a ser de su dueño. */
    @Test void withNothingLeftItIsLetGoWhileTheOrderGoesOn() {
        chest(at(3, 1, 0), of(COBBLESTONE, 4), of(COAL, 64));
        Device first = machine(crusher, 4);
        Device last = machine(furnace, 5);
        EnergySpec.setStored(last, 0);
        ask("GLASS", 2, 0, false);
        turn(60);
        assertEquals(State.WORKING, order().state());
        assertTrue(Turn.open(first));
        assertFalse(Turn.open(last));
        assertEquals(Why.ENERGY, order().why());
        assertEquals(last.pos, order().spot().at());
        EnergySpec.setStored(last, furnace.energy().capacity());
        done();
    }

    // --- Pararse ---

    @Test void withoutTheLiquidItSaysWhich() {
        chest(at(3, 1, 0), of(DIRT, 4));
        Device m = machine(mixer, 4);
        ask("CLAY", 2, 0, false);
        turn(6);
        assertEquals(Why.LIQUID, order().why());
        assertEquals("water", order().spot().what());
        assertEquals(m.pos, order().spot().at());
        assertEquals(0, m.fluids.fill("lava", 500, false), "solo lo que pide");
        assertEquals(2_000, m.fluids.fill("water", 2_000, false));
        done();
        assertEquals(2, all().get("CLAY"));
    }

    @Test void oneWithAnotherLiquidInsideIsNoGood() {
        chest(at(3, 1, 0), of(DIRT, 4));
        teach(recipe("mixer/mud", "mixer", new Part("MUD", 1), 20, List.of(), Map.of("lava", 100L), new Part("DIRT", 1)));
        Device m = machine(mixer, 4);
        m.fluids.fill("lava", 50, false);
        ask("CLAY", 1, 0, false);
        waits(Why.MACHINE, "tank", m);
        assertTrue(Turn.open(m));
    }

    @Test void unloadedTheOthersGoOnAndThenItWaits() {
        chest(at(3, 1, 0), of(COBBLESTONE, 40));
        for (int x = 9; x <= 16; x++) put(PIPE, at(x, 0, 0));
        Device near = machine(crusher, 4);
        Device far = machine(crusher, 16);
        ask("GRAVEL", 20, 0, false);
        turn(2);
        assertEquals(2, order().outs().size());
        index.remove(far.id);
        asleep.add(far.pos.chunk());
        orders.left(far);
        turn(200);
        assertEquals(Why.UNLOADED, order().why());
        assertEquals(far.pos, order().spot().at());
        assertTrue(Turn.open(near));
        asleep.clear();
        index.put(far);
        orders.arrived(far);
        done();
        assertEquals(Map.of("COBBLESTONE", 20L, "GRAVEL", 20L), all());
    }

    /** Un arranque sin su expansión: sigue ahí aunque no aparezca, y al volver sigue con lo suyo. */
    @Test void ofAnExpansionThatIsMissingItIsNotLost() {
        chest(at(3, 1, 0), of(COBBLESTONE, 40));
        Device m = machine(crusher, 4);
        ask("GRAVEL", 20, 0, false);
        turn(2);
        index.remove(m.id);
        orders.left(m);
        dormant.add(m.pos);
        turn(20);
        assertEquals(1, order().outs().size());
        dormant.clear();
        index.put(m);
        orders.arrived(m);
        done();
        assertEquals(Map.of("COBBLESTONE", 20L, "GRAVEL", 20L), all());
    }

    @Test void cancelledItDoesNotWaitForOneOfAMissingExpansion() {
        chest(at(3, 1, 0), of(COBBLESTONE, 40));
        Device m = machine(crusher, 4);
        ask("GRAVEL", 20, 0, false);
        turn(2);
        index.remove(m.id);
        orders.left(m);
        dormant.add(m.pos);
        orders.cancel(processor, "Ana");
        turn(20);
        assertTrue(orders.free(processor));
    }

    /** De una en una y con una sola salida, la llena en cada tanda: no está parada. */
    @Test void fillingItsOutputEachTimeIsNotStopping() {
        STACKS.max = k -> k.equals("GRAVEL") ? 1 : 64;
        chest(at(3, 1, 0), of(COBBLESTONE, 8));
        Device m = machine(type(new MachineSpec("crusher", 2, 3, 1, false, crusher.spec().tanks())), 4);
        ask("GRAVEL", 6, 0, false);
        turn(2);
        while (!orders.free(processor)) {
            assertNotEquals(Why.SPACE, order().why());
            for (int i = 0; i < 4; i++) m.type.tick(m, 10); // más deprisa que el procesador: se le llena
            turn(1);
        }
        assertEquals(6, all().get("GRAVEL"));
    }

    @Test void aFullOutputTankIsSpace() {
        UtilRecipe wet = new UtilRecipe("mixer/wet", "mixer", 2, 0, List.of(new Part("DIRT", 1)), new Part("MUD", 1), 100, 20, Map.of(), Map.of("water", 600L), Map.of(), List.of());
        teach(wet);
        chest(at(3, 1, 0), of(DIRT, 4));
        Device m = machine(mixer, 4);
        ask("MUD", 2, 0, false);
        waits(Why.SPACE, "machine", m);
        assertEquals(1, order().done(0));
        m.fluids.drain(2, 600, false);
        done();
    }

    /** Sin sitio en el procesador, lo hecho y lo que vuelve esperan en la máquina. */
    @Test void withAFullProcessorNothingIsLost() {
        chest(at(3, 1, 0), of(COBBLESTONE, 8));
        Device m = machine(crusher, 4);
        ask("GRAVEL", 8, 0, false);
        turn(2);
        List<Integer> junk = new ArrayList<>();
        for (int i = 0; i < ProcessorType.KINDS; i++) if (processor.bins.free(i)) {
            processor.bins.add(i, STACKS.of("J" + i, 1), 1, false);
            junk.add(i);
        }
        turn(20);
        assertEquals(Why.SPACE, order().why());
        assertTrue(out(m, "GRAVEL") > 0);
        assertFalse(orders.release(m, "Ana"), "ni soltándola");
        assertFalse(Turn.open(m));
        junk.forEach(i -> processor.bins.remove(i, 1, false));
        done();
        assertEquals(Map.of("GRAVEL", 8L), all());
    }

    // --- Cancelar y perder ---

    @Test void cancellingBringsBackWhatIsInside() {
        chest(at(3, 1, 0), of(COBBLESTONE, 40));
        Device a = machine(crusher, 4);
        machine(crusher, 5);
        ask("GRAVEL", 20, 0, false);
        turn(5);
        assertTrue(in(a, "COBBLESTONE") > 0);
        Map<String, Long> before = all();
        orders.cancel(processor, "Ana");
        for (Device m : machines) {
            assertTrue(Turn.open(m));
            assertEquals(0, in(m, "COBBLESTONE") + out(m, "GRAVEL"));
        }
        assertEquals(before, all());
        done();
        assertEquals(40, all().get("COBBLESTONE") + all().get("GRAVEL"));
        assertEquals(Event.CANCELLED, notes.getFirst().event());
    }

    @Test void oneUnloadedWhenCancellingComesBackLater() {
        chest(at(3, 1, 0), of(COBBLESTONE, 40));
        for (int x = 9; x <= 16; x++) put(PIPE, at(x, 0, 0));
        Device far = machine(crusher, 16);
        ask("GRAVEL", 20, 0, false);
        turn(2);
        index.remove(far.id);
        asleep.add(far.pos.chunk());
        orders.cancel(processor, "Ana");
        turn(20);
        assertEquals(Why.UNLOADED, order().why());
        assertTrue(PROCESSOR.empty(processor), "lo demás ya está en su sitio");
        asleep.clear();
        index.put(far);
        done();
        assertEquals(40, all().getOrDefault("COBBLESTONE", 0L) + all().getOrDefault("GRAVEL", 0L));
    }

    @Test void aBrokenOneLosesItsPart() {
        chest(at(3, 1, 0), of(COBBLESTONE, 20));
        Device m = machine(crusher, 4);
        ask("GRAVEL", 20, 0, false);
        turn(2);
        int inside = in(m, "COBBLESTONE");
        assertTrue(inside > 0);
        index.remove(m.id);
        machine(crusher, 5);
        turn(200);
        assertEquals(Why.LOST, order().why());
        assertEquals(inside, order().left(0));
        assertEquals(inside, in(m, "COBBLESTONE"), "va en su ítem");
        m.data("x", "y");
        orders.placed(m);
        assertTrue(Turn.open(m), "su ítem ya no es de nadie");
    }

    @Test void lettingItGoGivesBackAndAnotherIsUsed() {
        chest(at(3, 1, 0), of(COBBLESTONE, 40));
        Device m = machine(crusher, 4);
        ask("GRAVEL", 20, 0, false);
        turn(3);
        assertTrue(orders.workingFor(m).isPresent());
        assertTrue(orders.release(m, "Beto"));
        assertTrue(Turn.open(m));
        assertEquals(0, in(m, "COBBLESTONE"));
        waits(Why.MACHINE, "released", m);
        assertTrue(Turn.open(m), "no se la vuelve a llevar enseguida");
        machine(crusher, 5);
        done();
        assertEquals(20, all().get("GRAVEL"));
    }

    @Test void lettingItGoWithoutItsProcessorLeavesItInside() {
        chest(at(3, 1, 0), of(COBBLESTONE, 40));
        Device m = machine(crusher, 4);
        ask("GRAVEL", 20, 0, false);
        turn(2);
        int inside = in(m, "COBBLESTONE");
        index.remove(processor.id);
        assertTrue(orders.workingFor(m).isEmpty());
        assertTrue(orders.release(m, "Beto"));
        assertTrue(Turn.open(m));
        assertEquals(inside, in(m, "COBBLESTONE"));
        index.put(processor);
        Turn.cycle(m, 2);
        turn(3);
        assertFalse(order().outs().containsKey(m.id), "la da por perdida, como si se hubiera roto");
    }

    // --- Las que se quedan solas ---

    @Test void anOrderThatIsGoneLetsThemGo() {
        Device m = machine(crusher, 4);
        Turn.set(m, new Turn.Held(processor.id, UUID.randomUUID(), Phase.HELD, "crusher/gravel", 2, 0, clock));
        m.inventory.set(0, STACKS.of("COBBLESTONE", 2));
        orders.arrived(m);
        orders.sweep();
        assertTrue(Turn.open(m));
        assertEquals(2, in(m, "COBBLESTONE"));
    }

    @Test void withoutItsProcessorAnEmptyOneWaitsFiveMinutes() {
        Device empty = machine(crusher, 4);
        Device full = machine(crusher, 5);
        full.inventory.set(0, STACKS.of("COBBLESTONE", 2));
        for (Device m : machines) {
            Turn.set(m, new Turn.Held(UUID.randomUUID(), UUID.randomUUID(), Phase.HELD, "crusher/gravel", m == full ? 2 : 0, 0, clock));
            orders.arrived(m);
        }
        clock += Floor.AWAY;
        orders.sweep();
        assertFalse(Turn.open(empty));
        clock++;
        orders.sweep();
        assertTrue(Turn.open(empty));
        assertFalse(Turn.open(full), "con algo dentro, espera");
    }

    // --- Recetas que cambian ---

    @Test void aRecipeThatIsGoneBringsBackWhatWasInside() {
        chest(at(3, 1, 0), of(COBBLESTONE, 10));
        Device m = machine(crusher, 4);
        ask("GRAVEL", 10, 0, false);
        turn(2);
        forget("crusher/gravel");
        turn(6);
        assertEquals(Why.RECIPE, order().why());
        assertEquals(0, in(m, "COBBLESTONE"));
        assertTrue(Turn.open(m));
        orders.cancel(processor, "Ana");
        done();
        assertEquals(10, all().getOrDefault("COBBLESTONE", 0L) + all().getOrDefault("GRAVEL", 0L));
    }

    @Test void oneThatNowAsksForMoreNeverCountsWhatItDidNotMake() {
        chest(at(3, 1, 0), of(COBBLESTONE, 10));
        machine(crusher, 4);
        ask("GRAVEL", 10, 0, false);
        turn(4);
        teach(recipe("crusher/gravel", "crusher", new Part("GRAVEL", 1), 20, List.of(), Map.of(), new Part("COBBLESTONE", 3)));
        long did = order().done(0);
        turn(300);
        assertEquals(Why.LOST, order().why());
        long gravel = all().get("GRAVEL");
        assertEquals(gravel, order().done(0));
        assertTrue(gravel >= did);
        assertEquals(0, new TreeSet<>(order().outs().keySet()).size());
    }

    // --- Un corte ---

    @Test void afterACutItGoesOnWhereItWas() {
        chest(at(3, 1, 0), of(COBBLESTONE, 40));
        Device m = machine(crusher, 4);
        ask("GRAVEL", 20, 0, false);
        turn(7);
        Device again = Device.fromRow(processor.toRow(), PROCESSOR, STACKS);
        Device machine = Device.fromRow(m.toRow(), crusher, STACKS);
        for (Device d : List.of(processor, m)) {
            grid.deactivate(d);
            index.remove(d.id);
        }
        machines.clear();
        for (Device d : List.of(again, machine)) {
            grid.activate(d);
            index.put(d);
        }
        machines.add(machine);
        processor = again;
        assertEquals(State.WORKING, order().state());
        done();
        assertEquals(Map.of("COBBLESTONE", 20L, "GRAVEL", 20L), all());
        assertTrue(saved.contains(m), "la máquina se guarda con él");
        assertEquals(DeviceState.OFF, processor.state());
        assertTrue(processor.inventory.get(ProcessorType.TABLE).getAmount() == 0);
    }

    /** Por la misma red llega de todo a las máquinas de siempre. */
    @Test void withATurnNothingEntersByAPipe() {
        Device m = machine(crusher, 4);
        PipeRoutes routes = new PipeRoutes(grid, (a, b) -> true, (a, b) -> { }, d -> null, STACKS, crossings(world, () -> world.now, index));
        assertEquals(3, routes.send(processor, STACKS.of("GRAVEL", 3), false, null));
        Turn.set(m, new Turn.Held(processor.id, processor.id, Phase.ASKED, "", 0, 0, clock));
        assertEquals(0, routes.send(processor, STACKS.of("GRAVEL", 3), false, null));
        Turn.set(m, new Turn.Held(processor.id, processor.id, Phase.HELD, "crusher/gravel", 0, 0, clock));
        assertEquals(0, routes.send(processor, STACKS.of("GRAVEL", 3), false, null));
        Turn.set(m, null);
        assertEquals(3, routes.send(processor, STACKS.of("GRAVEL", 3), false, null));
    }

    // --- Perder una parte ---

    /** Lo de dentro se va con la máquina rota; solo se vuelve a pedir eso. */
    @Test void aBrokenMachineLosesItsPartAndOnlyThatIsOrderedAgain() {
        chest(at(3, 1, 0), of(COBBLESTONE, 32));
        Device m = machine(crusher, 4);
        ask("GRAVEL", 16, 0, false);
        turn(2);
        int inside = in(m, "COBBLESTONE");
        assertTrue(inside > 0 && inside < 16);
        index.remove(m.id);
        nets.forget();
        machine(crusher, 5);
        for (int i = 0; i < 200 && order().why() != Why.LOST; i++) turn(1);
        assertEquals(Why.LOST, order().why());
        assertEquals(inside, orders.rest(processor, order()));
        UUID before = order().id();
        Plan p = missing();
        assertEquals(Map.of("COBBLESTONE", (long) inside), p.spends());
        assertEquals(Did.OK, orders.again(ana, terminal, see(), processor, order(), p));
        assertEquals(before, order().id());
        done();
        assertEquals(inside, in(m, "COBBLESTONE"), "lo suyo sigue en su ítem");
        assertEquals(16, all().get("GRAVEL"));
        assertEquals(new Orders.Note(ANA, Event.DONE, "GRAVEL", 16), notes.getLast());
    }

    /** Lo que ya lleva se gasta antes que lo del almacén. */
    @Test void whatItHoldsIsUsedFirst() {
        chest(at(3, 1, 0), of(COBBLESTONE, 16), of(COAL, 8));
        machine(crusher, 4);
        machine(furnace, 5);
        ask("GLASS", 4, 0, false);
        while (((ProcessorType) processor.type).held(processor, "SAND") + ((ProcessorType) processor.type).held(processor, "GRAVEL") == 0) turn(1);
        forget("furnace/glass");
        for (int i = 0; i < 400 && order().why() != Why.RECIPE; i++) turn(1);
        assertEquals(Why.RECIPE, order().why());
        assertEquals(Plan.Verdict.CANNOT, missing().verdict());
        assertNotEquals(Did.OK, again());
        teach(recipe("furnace/glass2", "furnace", new Part("GLASS", 1), 20, List.of(), Map.of(), new Part("SAND", 1)));
        assertEquals(Map.of(), missing().spends());
        assertEquals(Did.OK, again());
        done();
        assertEquals(4, all().get("GLASS"));
    }

    @Test void onlyTheOneWhoAskedAndOnlyWhenItIsStopped() {
        chest(at(3, 1, 0), of(COBBLESTONE, 16));
        machine(crusher, 4);
        ask("GRAVEL", 8, 0, false);
        turn(2);
        assertFalse(orders.stuck(processor));
        assertEquals(Did.NO_PERMISSION, again());
        forget("crusher/gravel");
        for (int i = 0; i < 400 && !orders.stuck(processor); i++) turn(1);
        teach(GRAVEL_);
        Plan p = missing();
        org.mockito.Mockito.when(ana.getUniqueId()).thenReturn(new UUID(0, 8));
        assertEquals(Did.NO_PERMISSION, orders.again(ana, terminal, see(), processor, order(), p));
        org.mockito.Mockito.when(ana.getUniqueId()).thenReturn(ANA);
        enabled = false;
        assertEquals(Did.OFF, orders.again(ana, terminal, see(), processor, order(), p));
        enabled = true;
        assertEquals(Did.NO_PERMISSION, orders.again(ana, terminal, see(), processor, null, p), "ya es otro");
        assertEquals(Did.NO_PROCESSOR, orders.again(ana, put(TERMINAL, at(40, 5, 0)), see(), processor, order(), p), "de otra red");
        machines.getFirst().data("orders", "NO");
        assertEquals(Did.NO_PROCESSOR, orders.again(ana, terminal, see(), processor, order(), p), "la máquina ya no quiere");
        machines.getFirst().data("orders", null);
        assertEquals(Did.OK, orders.again(ana, terminal, see(), processor, order(), p));
        done();
        assertEquals(8, all().get("GRAVEL"));
    }

    // --- Apagado ---

    @Test void turnedOffInTheConfigTheOnesUnderWayFinish() {
        chest(at(3, 1, 0), of(COBBLESTONE, 16));
        machine(crusher, 4);
        ask("GRAVEL", 8, 0, false);
        enabled = false;
        done();
        assertEquals(8, all().get("GRAVEL"));
        assertEquals(Did.OFF, ask("GRAVEL", 8, 0, false));
    }

    /** Sin Storage las máquinas se quedan lo de dentro y vuelven a lo suyo; el procesador no pierde nada. */
    @Test void withoutStorageMachinesGoBackToTheirs() {
        chest(at(3, 1, 0), of(COBBLESTONE, 16));
        Device m = machine(crusher, 4);
        ask("GRAVEL", 16, 0, false);
        turn(2);
        assertFalse(Turn.open(m));
        Map<String, Long> had = all();
        storage = false;
        String written = processor.data("order");
        turn(1);
        assertTrue(Turn.open(m));
        turn(20);
        assertEquals(had.values().stream().mapToLong(x -> x).sum(), all().values().stream().mapToLong(x -> x).sum());
        assertEquals(written, processor.data("order"));
        assertEquals(Did.OFF, ask("GRAVEL", 1, 0, false));
        storage = true;
        for (int i = 0; i < 12; i++) m.inventory.set(i, STACKS.air()); // su dueño se lleva lo que se quedó
        for (int i = 0; i < 400 && order().why() != Why.LOST; i++) turn(1);
        assertEquals(Why.LOST, order().why());
        chest(at(6, 1, 0), of(COBBLESTONE, 16));
        assertEquals(Did.OK, again());
        done();
        assertEquals(16, all().get("GRAVEL"));
    }

    /** El que se pidió cancelar sin estar cargado. */
    @Test void cancelledAsSoonAsItLoads() {
        chest(at(3, 1, 0), of(COBBLESTONE, 16));
        machine(crusher, 4);
        ask("GRAVEL", 16, 0, false);
        turn(2);
        orders.drop(order().id(), "Sack");
        orders.drop(UUID.randomUUID(), "Sack");
        done();
        assertEquals(Event.CANCELLED, notes.getLast().event());
        assertEquals(16, all().values().stream().mapToLong(x -> x).sum());
        org.mockito.Mockito.verify(audit).record(org.mockito.ArgumentMatchers.eq("Sack"), org.mockito.ArgumentMatchers.eq("order.cancel"), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }
}
