package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.pipe.PipeFixture.Box;
import com.sack.rpgroll.utilities.pipe.PipeRoutes.Priority;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.world.FakeWorld;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class PipeRoutesTest {
    private static final int EAST = 2;
    private static final int WEST = 3;

    final DeviceGrid grid = new DeviceGrid(Pipes::part, Pipes::closed);
    final List<List<Device>> moved = new ArrayList<>();
    /** El cofre de cada insertador: cuánto le cabe, su prioridad y cuál es. */
    final Map<Device, Chest> chests = new HashMap<>();
    BiPredicate<Device, Device> mutual = (a, b) -> a.owner.equals(b.owner);
    final FakeWorld world = new FakeWorld();
    final com.sack.rpgroll.utilities.device.ChunkIndex index = new com.sack.rpgroll.utilities.device.ChunkIndex();
    final Crossings crossings = crossings(world, () -> world.now, index);
    final PipeRoutes routes = new PipeRoutes(grid, (a, b) -> mutual.test(a, b), (a, b) -> moved.add(List.of(a, b)), chests::get, STACKS, crossings);

    private static class Chest implements Target {
        final Device end;
        final Priority priority;
        final BlockPos at;
        int room;
        int has;

        Chest(Device end, Priority priority, int room) {
            this.end = end;
            this.priority = priority;
            this.room = room;
            this.at = end.pos.neighbours().get(Front.face(end));
        }

        @Override public Device device() { return end; }
        @Override public Priority priority() { return priority; }
        @Override public BlockPos chest() { return at; }
        @Override public int has(ItemStack s) { return has; }

        @Override public int insert(ItemStack s, boolean simulate) {
            int in = Math.min(room, s.getAmount());
            if (!simulate) {
                room -= in;
                has += in;
            }
            return in;
        }
    }

    private Device put(DeviceType t, int x, int y, int z) {
        Device d = device(t, x, y, z);
        grid.activate(d);
        return d;
    }

    private void tubes(int from, int to) {
        for (int x = from; x <= to; x++) put(PIPE, x, 0, 0);
    }

    /** Un insertador encima de la tubería {@code x}, mirando hacia arriba. */
    private Chest inserter(int x, Priority p, int room) {
        Device d = device(end("inserter", (e, t) -> { }), x, 1, 0);
        Front.set(d, 4);
        grid.activate(d);
        Chest c = new Chest(d, p, room);
        chests.put(d, c);
        return c;
    }

    private static ItemStack iron(int n) { return STACKS.of("iron", n); }

    private static int has(Device d) { return d.inventory.count(iron(1), d.inventory.size()); }

    @Test void itTakesTurns() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 3);
        List<Device> to = List.of(put(new Box(9), 1, 0, 1), put(new Box(9), 2, 0, 1), put(new Box(9), 3, 0, 1));
        for (int i = 0; i < 6; i++) assertEquals(4, routes.send(from, EAST, iron(4)));
        for (Device d : to) assertEquals(8, has(d));
        assertEquals(6, moved.size());
        assertTrue(moved.stream().allMatch(m -> m.getFirst() == from));
        assertTrue(from.dirty && to.stream().allMatch(d -> d.dirty));
    }

    /** En un servidor entran y salen chunks con tuberías a cada rato: si eso reiniciara los turnos, el primero se quedaría con todo. */
    @Test void aChangeElsewhereDoesNotRestartTheTurns() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 3);
        List<Device> to = List.of(put(new Box(9), 1, 0, 1), put(new Box(9), 2, 0, 1), put(new Box(9), 3, 0, 1));
        for (int i = 0; i < 6; i++) {
            assertEquals(4, routes.send(from, EAST, iron(4)));
            Device far = put(PIPE, 50 + i, 0, 0);
            grid.deactivate(far);
        }
        for (Device d : to) assertEquals(8, has(d));
    }

    @Test void nothingGoesOutThroughAFaceWithoutAPipe() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 1);
        put(new Box(9), 2, 0, 0);
        assertEquals(0, routes.send(from, WEST, iron(4)));
        assertEquals(4, routes.send(from, EAST, iron(4)));
    }

    @Test void thePriorityGoesFirstAndTheRestFollows() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 4);
        Chest low = inserter(1, Priority.LOW, 100);
        Chest high = inserter(2, Priority.HIGH, 10);
        Device machine = put(new Box(9), 3, 0, 1);         // normal
        for (int i = 0; i < 8; i++) machine.inventory.insert(STACKS.of("dirt", 64), false);
        machine.inventory.insert(iron(60), false);
        assertEquals(20, routes.send(from, EAST, iron(20)));
        assertEquals(List.of(10, 64, 6), List.of(high.has, has(machine), low.has));
        assertEquals(20, routes.send(from, EAST, iron(20)));
        assertEquals(26, low.has);
    }

    @Test void whatFitsNowhereStays() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 2);
        inserter(1, Priority.NORMAL, 3);
        inserter(2, Priority.NORMAL, 4);
        assertEquals(7, routes.send(from, EAST, iron(20)));
        moved.clear();
        assertEquals(0, routes.send(from, EAST, iron(20)));
        assertEquals(List.of(), moved);
    }

    @Test void balancedGoesToTheOneWithLess() {
        Device from = put(end("extractor", (d, t) -> { }), 0, 0, 0);
        Front.set(from, WEST);
        grid.recheck();
        tubes(1, 3);
        Chest a = inserter(1, Priority.NORMAL, 100);
        Chest b = inserter(2, Priority.NORMAL, 100);
        Chest c = inserter(3, Priority.NORMAL, 100);
        a.has = 20;
        c.has = 9;
        BlockPos chest = at(-1, 0, 0);
        for (int i = 0; i < 3; i++) assertEquals(8, routes.send(from, iron(8), true, chest));
        assertEquals(List.of(20, 16, 17), List.of(a.has, b.has, c.has));
        for (int i = 0; i < 3; i++) routes.send(from, iron(8), false, chest);
        assertEquals(List.of(28, 24, 25), List.of(a.has, b.has, c.has));
        assertEquals(List.of(), moved);                    // de cofre a cofre no cambia ninguna máquina
    }

    @Test void nothingComesBackToWhereItCameFrom() {
        Device from = put(end("transfer_node", (d, t) -> { }), 0, 0, 0);
        Front.set(from, WEST);
        grid.recheck();
        tubes(1, 2);
        Chest own = new Chest(from, Priority.HIGH, 100);
        chests.put(from, own);
        Device same = device(end("inserter", (e, t) -> { }), -1, 0, 1);
        Front.set(same, 0);                                // otro insertador en el mismo cofre
        grid.activate(same);
        for (int x = -1; x <= 1; x++) put(PIPE, x, 0, 2);
        put(PIPE, 1, 0, 1);
        Chest twin = new Chest(same, Priority.HIGH, 100);
        chests.put(same, twin);
        assertEquals(from.pos.neighbours().get(WEST), twin.at);
        assertEquals(0, routes.send(from, iron(8), false, own.at));
        Chest other = inserter(2, Priority.LOW, 100);
        assertEquals(8, routes.send(from, iron(8), false, own.at));
        assertEquals(List.of(0, 0, 8), List.of(own.has, twin.has, other.has));
    }

    @Test void theFrontOfAnEndIsNotAWayOut() {
        Device from = put(end("extractor", (d, t) -> { }), 0, 0, 0);
        Front.set(from, EAST);
        grid.recheck();
        tubes(1, 1);
        Chest c = inserter(1, Priority.NORMAL, 100);
        assertEquals(0, routes.send(from, iron(8), false, null));
        assertEquals(0, c.has);
    }

    @Test void aFaceMayTouchTwoNetworks() {
        Device from = device(new Box(9), 0, 0, 0);
        grid.extent(from, Set.of(at(0, 5, 0)));            // de varios bloques
        grid.activate(from);
        put(PIPE, 1, 0, 0);
        put(PIPE, 1, 5, 0);
        Device a = put(new Box(9), 2, 0, 0);
        Device b = put(new Box(9), 2, 5, 0);
        for (int i = 0; i < 9; i++) a.inventory.insert(STACKS.of("dirt", 64), false);
        assertEquals(8, routes.send(from, EAST, iron(8)));
        assertEquals(List.of(0, 8), List.of(has(a), has(b)));
        assertEquals(2, grid.graph().networks().size());
    }

    @Test void aLoopOfPipesIsOneNetwork() {
        Device from = put(new Box(9), -1, 0, 0);
        for (BlockPos p : List.of(at(0, 0, 0), at(1, 0, 0), at(1, 0, 1), at(0, 0, 1))) put(PIPE, p.x(), p.y(), p.z());
        Device to = put(new Box(9), 2, 0, 0);
        assertEquals(8, routes.send(from, EAST, iron(8)));
        assertEquals(8, has(to));
        assertEquals(1, moved.size());
    }

    @Test void twoThatPassToEachOtherLoseNothing() {
        Device a = put(new Box(9), 0, 0, 0);
        put(PIPE, 1, 0, 0);
        Device b = put(new Box(9), 2, 0, 0);
        a.inventory.insert(iron(30), false);
        b.inventory.insert(iron(20), false);
        for (int i = 0; i < 5; i++) {
            a.inventory.extract(0, routes.send(a, EAST, iron(Math.min(8, a.inventory.get(0).getAmount()))), false);
            b.inventory.extract(0, routes.send(b, WEST, iron(Math.min(8, b.inventory.get(0).getAmount()))), false);
            assertEquals(50, has(a) + has(b));
        }
    }

    /** Un cuerpo de varios bloques que la tubería toca por dos sitios recibe una vez, por turnos con los demás. */
    @Test void aBigOneIsOneTarget() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 4);
        Device big = device(new Box(9), 2, 0, 1);
        grid.extent(big, Set.of(at(3, 0, 1)));
        grid.activate(big);
        Device small = put(new Box(9), 4, 0, 1);
        for (int i = 0; i < 4; i++) routes.send(from, EAST, iron(4));
        assertEquals(List.of(8, 8), List.of(has(big), has(small)));
    }

    @Test void strangersDoNotShareEvenThroughSomeoneElsesPipe() {
        Device from = put(new Box(9), 0, 0, 0);
        put(PIPE, 1, 0, 0);
        Device foreign = device(new Box(9), at(2, 0, 0), new UUID(0, 2));
        grid.activate(foreign);
        assertEquals(0, routes.send(from, EAST, iron(4)));
        mutual = (a, b) -> true;
        assertEquals(4, routes.send(from, EAST, iron(4)));
    }

    @Test void theOnesThatCannotReceiveAreSkipped() {
        Device from = put(new Box(9), 0, 0, 0);
        put(PIPE, 1, 0, 0);
        Device to = put(new Box(9), 2, 0, 0);
        to.busy = true;
        assertEquals(0, routes.send(from, EAST, iron(4)));
        to.busy = false;
        to.state = DeviceState.PENDING;
        assertEquals(0, routes.send(from, EAST, iron(4)));
        to.state = DeviceState.OFF;
        assertEquals(4, routes.send(from, EAST, iron(4)));
        grid.deactivate(to);
        assertEquals(0, routes.send(from, EAST, iron(4)));
        Device end = device(end("inserter", (e, t) -> { }), 1, 1, 0);
        Front.set(end, 4);
        grid.activate(end);                                // sin cofre: no hay destino
        assertEquals(0, routes.send(from, EAST, iron(4)));
    }

    @Test void aMachineReceivesOnlyThroughAnInputFaceThatTouchesThePipe() {
        RecipeItems items = new RecipeItems(id -> Optional.empty(), s -> Optional.of(STACKS.kind(s)), s -> false, m -> STACKS.of(m.name(), 1), STACKS);
        MachineRecipes recipes = new MachineRecipes(List.of(new UtilRecipe("r", "m", 1, 0, List.of(new Part("iron", 1)), new Part("gold", 1), 1, 1)));
        MachineType type = new MachineType(new MachineSpec("m", 1, 3, false), EnergyConfig.DEFAULTS, () -> recipes, () -> items, d -> { });
        Device from = put(new Box(9), 0, 0, 0);
        put(PIPE, 1, 0, 0);
        Device to = device(type, 2, 0, 0);
        to.inventory.setFilter((i, s) -> type.accepts(to, i, s));
        grid.activate(to);
        assertEquals(4, routes.send(from, EAST, iron(4)));
        Faces.cycle(to, WEST);                             // OUT: las demás, de entrada, no tocan la tubería
        assertEquals(0, routes.send(from, EAST, iron(4)));
        Faces.cycle(to, WEST);
        assertEquals(0, routes.send(from, EAST, iron(4)));
        Faces.cycle(to, WEST);
        assertEquals(4, routes.send(from, EAST, iron(4)));
    }

    // --- Puentes: tuberías 1–2, puente en 3 hacia el este, tuberías 4–5 ---

    private Device bridge(int x, int face) {
        Device d = device(BRIDGE, x, 0, 0);
        Front.set(d, face);
        grid.activate(d);
        return d;
    }

    @Test void aBridgeLetsThingsThroughOneWay() {
        Device a = put(new Box(9), 0, 0, 0);
        tubes(1, 2);
        Device bridge = bridge(3, EAST);
        tubes(4, 5);
        Device b = put(new Box(9), 6, 0, 0);
        assertEquals(4, routes.send(a, EAST, iron(4)));
        assertEquals(4, has(b));
        assertEquals(4, crossings.lastMinute(bridge, Carry.ITEM));
        assertEquals(List.of(List.of(a, b)), moved);       // el puente no guarda nada
        assertEquals(0, routes.send(b, WEST, iron(4)));
        Front.set(bridge, WEST);
        grid.recheck();
        assertEquals(0, routes.send(a, EAST, iron(4)));
        assertEquals(4, routes.send(b, WEST, iron(4)));
        assertEquals(4, has(a));
    }

    @Test void aBridgeWorksTouchingTheMachines() {
        Device a = put(new Box(9), 0, 0, 0);
        bridge(1, EAST);
        Device b = put(new Box(9), 2, 0, 0);
        assertEquals(4, routes.send(a, EAST, iron(4)));
        assertEquals(4, has(b));
        assertEquals(0, routes.send(b, WEST, iron(4)));
        assertEquals(0, routes.send(a, WEST, iron(4)));
    }

    @Test void whatIsOnTheOtherSideIsOneMore() {
        Device a = put(new Box(9), 0, 0, 0);
        tubes(1, 2);
        Device here = put(new Box(9), 1, 0, 1);
        bridge(3, EAST);
        tubes(4, 5);
        Device there = put(new Box(9), 4, 0, 1);
        for (int i = 0; i < 6; i++) routes.send(a, EAST, iron(4));
        assertEquals(List.of(12, 12), List.of(has(here), has(there)));
        Chest high = inserter(5, Priority.HIGH, 5);
        routes.send(a, EAST, iron(6));
        assertEquals(5, high.has);
        assertEquals(25, has(here) + has(there));
    }

    @Test void severalBridgesLetThroughWhatAllOfThemLet() {
        Device a = put(new Box(9), 0, 0, 0);
        tubes(1, 1);
        Device first = bridge(2, EAST);
        Device second = bridge(3, EAST);                   // pegado al otro
        tubes(4, 4);
        Device b = put(new Box(9), 5, 0, 0);
        Filter.mark(first, 0, iron(1), ITEMS, STACKS);
        Filter.mark(first, 1, STACKS.of("gold", 1), ITEMS, STACKS);
        Filter.mark(second, 0, STACKS.of("gold", 1), ITEMS, STACKS);
        Filter.toggle(second);                             // todas menos el oro
        assertEquals(4, routes.send(a, EAST, iron(4)));
        assertEquals(0, routes.send(a, EAST, STACKS.of("gold", 4)));
        assertEquals(0, routes.send(a, EAST, STACKS.of("dirt", 4)));
        assertEquals(4, has(b));
    }

    @Test void withTwoSideBySideTheOneThatLetsItIsUsed() {
        Device a = put(new Box(9), 0, 0, 0);
        put(PIPE, 1, 0, 0);
        put(PIPE, 1, 0, 1);
        Device shut = bridge(2, EAST);
        Crossing.toggle(shut, Carry.ITEM);
        Device open = device(BRIDGE, 2, 0, 1);
        Front.set(open, EAST);
        grid.activate(open);
        put(PIPE, 3, 0, 0);
        put(PIPE, 3, 0, 1);
        Device b = put(new Box(9), 4, 0, 0);
        assertEquals(4, routes.send(a, EAST, iron(4)));
        assertEquals(4, has(b));
        assertEquals(List.of(0L, 4L), List.of(crossings.lastMinute(shut, Carry.ITEM), crossings.lastMinute(open, Carry.ITEM)));
    }

    /** 1 → 3 → 5 y de vuelta a 1 por otro lado. */
    @Test void aCircleEndsAndNothingComesBack() {
        Device from = device(end("extractor", (d, t) -> { }), 0, 0, 0);
        Front.set(from, WEST);
        grid.activate(from);
        put(PIPE, 1, 0, 0);
        bridge(2, EAST);
        put(PIPE, 3, 0, 0);
        put(PIPE, 3, 0, 1);
        Device back = device(BRIDGE, 2, 0, 1);
        Front.set(back, WEST);
        grid.activate(back);
        put(PIPE, 1, 0, 1);
        put(PIPE, 1, 0, 2);                                // la del principio va por z = 2
        Device twin = device(end("inserter", (e, t) -> { }), 0, 0, 1);
        Front.set(twin, WEST);
        grid.activate(twin);
        Chest same = new Chest(from, Priority.HIGH, 100);  // el cofre del que sale
        chests.put(twin, new Chest(twin, Priority.HIGH, 100) {
            @Override public BlockPos chest() { return same.at; }
        });
        assertEquals(0, routes.send(from, iron(8), false, same.at));
        Chest other = inserter(3, Priority.LOW, 100);
        assertEquals(8, routes.send(from, iron(8), false, same.at));
        assertEquals(8, other.has);
    }

    @Test void strangersDoNotShareAcrossABridge() {
        Device a = put(new Box(9), 0, 0, 0);
        bridge(1, EAST);
        Device foreign = device(new Box(9), at(2, 0, 0), new UUID(0, 2));
        grid.activate(foreign);
        assertEquals(0, routes.send(a, EAST, iron(4)));
        grid.access((who, owner, access) -> who.equals(owner), () -> 0);
        Device alien = device(new Box(9), at(0, 0, 5), new UUID(0, 2));
        grid.activate(alien);                              // detrás de un puente que no es suyo
        Device bridge = device(BRIDGE, 1, 0, 5);
        Front.set(bridge, EAST);
        grid.activate(bridge);
        put(new Box(9), 2, 0, 5);
        mutual = (x, y) -> true;
        assertEquals(0, routes.send(alien, EAST, iron(4)));
    }

    @Test void theSignalOfTheBridgeCounts() {
        Device a = put(new Box(9), 0, 0, 0);
        Device bridge = bridge(1, EAST);
        put(new Box(9), 2, 0, 0);
        com.sack.rpgroll.utilities.world.Redstone.cycle(bridge); // solo con señal
        assertEquals(0, routes.send(a, EAST, iron(4)));
        world.powered = true;
        assertEquals(4, routes.send(a, EAST, iron(4)));
    }

    // --- Enlaces ---

    private Device put(DeviceType t, BlockPos p) {
        Device d = device(t, p, OWNER);
        index.put(d);
        grid.activate(d);
        return d;
    }

    private void link(Device from, Device to) {
        Links.toggle(from, to.id);
        grid.refresh(from);
    }

    @Test void aLinkReachesAnotherWorld() {
        Device a = put(new Box(9), 0, 0, 0);
        put(PIPE, 1, 0, 0);
        Device s = put(PORTAL, at(2, 0, 0));
        Device r = put(PORTAL, new BlockPos("w_nether", 900, 70, 900));
        Device b = put(new Box(9), new BlockPos("w_nether", 901, 70, 900));
        LinkType.flip(r);
        link(s, r);
        assertEquals(4, routes.send(a, EAST, iron(4)));
        assertEquals(4, has(b));
        assertEquals(List.of(List.of(a, b)), moved);
        assertEquals(List.of(4L, 4L), List.of(crossings.lastMinute(s, Carry.ITEM), crossings.lastMinute(r, Carry.ITEM)));
        assertEquals(0, routes.send(b, WEST, iron(4)));    // no vuelve

        index.remove(r.id);                                // se descarga
        grid.deactivate(r);
        assertEquals(0, routes.send(a, EAST, iron(4)));
        index.put(r);
        grid.activate(r);
        assertEquals(4, routes.send(a, EAST, iron(4)));

        index.remove(r.id);                                // roto y puesto en otro sitio
        grid.deactivate(r);
        Device again = new Device(r.id, PORTAL, new BlockPos("w_nether", 10, 70, 10), OWNER, "TRUSTED", DeviceState.OFF, r.data,
                new com.sack.rpgroll.utilities.device.DeviceInventory(0, STACKS));
        index.put(again);
        grid.activate(again);
        assertEquals(0, routes.send(a, EAST, iron(4)));
        Device c = put(new Box(9), new BlockPos("w_nether", 11, 70, 10));
        assertEquals(4, routes.send(a, EAST, iron(4)));
        assertEquals(List.of(8, 4), List.of(has(b), has(c)));
    }

    @Test void eightReceiversTakeTurns() {
        Device a = put(new Box(9), 0, 0, 0);
        Device s = put(SENDER, at(1, 0, 0));
        List<Device> to = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            link(s, put(RECEIVER, at(i * 10, 0, 0)));
            to.add(put(new Box(9), at(i * 10 + 1, 0, 0)));
        }
        for (int i = 0; i < 16; i++) assertEquals(1, routes.send(a, EAST, iron(1)));
        for (Device d : to) assertEquals(2, has(d));
    }

    @Test void aReceiverInTheSameNetworkGivesNoSecondTurn() {
        Device a = put(new Box(9), 0, 0, 0);
        put(PIPE, 1, 0, 0);
        Device s = put(SENDER, at(1, 0, 1));
        link(s, put(RECEIVER, at(1, 0, -1)));
        Device x = put(new Box(9), 1, 1, 0);
        Device y = put(new Box(9), 2, 0, 0);
        for (int i = 0; i < 4; i++) assertEquals(1, routes.send(a, EAST, iron(1)));
        assertEquals(List.of(2, 2), List.of(has(x), has(y)));
        assertEquals(0, crossings.lastMinute(s, Carry.ITEM));
    }

    // --- Fase 6A: cajones ---

    private final com.sack.rpgroll.utilities.store.DrawerType drawer = new com.sack.rpgroll.utilities.store.DrawerType(
            com.sack.rpgroll.utilities.block.TestBlocks.def("cajon", "{type: drawer, tier: 1, bins: 1, capacity: 100}"),
            () -> com.sack.rpgroll.utilities.block.BlockLook.of("cajon"), STACKS, null, d -> { });

    private Device drawer(int x, int has) {
        Device d = put(drawer, x, 0, 1);
        if (has > 0) d.bins.add(0, iron(1), has, false);
        return d;
    }

    @Test void aDrawerTakesWhatItAlreadyHoldsWithoutAnInserter() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 2);
        Device empty = drawer(1, 0);
        Device iron = drawer(2, 1);
        assertEquals(8, routes.send(from, EAST, iron(8)));
        assertEquals(0, empty.bins.amount(0));
        assertEquals(9, iron.bins.amount(0));
        assertEquals(List.of(List.of(from, iron)), moved);
        assertEquals(0, routes.send(from, EAST, STACKS.of("iron#name", 8)));
    }

    @Test void theMachineEatsBeforeTheDrawer() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 2);
        Device kept = drawer(1, 1);
        Device machine = put(new Box(1), 2, 0, 1);
        assertEquals(64, routes.send(from, EAST, iron(64)));
        assertEquals(64, has(machine));
        assertEquals(5, routes.send(from, EAST, iron(5)));
        assertEquals(6, kept.bins.amount(0));
    }

    @Test void theOneThatHoldsItGoesBeforeAChestOfTheSamePriorityAndThenTheNext() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 3);
        Chest chest = inserter(1, Priority.LOW, 1000);
        Device a = drawer(2, 95);
        Device b = drawer(3, 97);
        assertEquals(20, routes.send(from, EAST, iron(20)));
        assertEquals(List.of(100L, 100L, 12), List.of(a.bins.amount(0), b.bins.amount(0), chest.has));
    }

    @Test void theExcessIsDiscardedOnlyWhenNothingElseHasRoom() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 2);
        Device full = drawer(1, 100);
        com.sack.rpgroll.utilities.store.DrawerType.toggleVoids(full);
        Chest low = inserter(2, Priority.LOW, 10);
        assertEquals(10, routes.send(from, EAST, iron(10)));
        assertEquals(10, low.has);
        assertEquals(7, routes.send(from, EAST, iron(7)));
        assertEquals(100, full.bins.amount(0));
        assertEquals(0, routes.send(from, EAST, STACKS.of("gold", 7)), "solo lo suyo");
        com.sack.rpgroll.utilities.store.DrawerType.toggleVoids(full);
        assertEquals(0, routes.send(from, EAST, iron(7)));
    }

    @Test void aDrawerOfSomeoneElseIsNotUsed() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 1);
        drawer(1, 1);
        mutual = (a, b) -> false;
        assertEquals(0, routes.send(from, EAST, iron(4)));
    }

    @Test void whatReachesAControllerGoesToTheDrawerThatHoldsIt() {
        var wall = new com.sack.rpgroll.utilities.store.DrawerWall(index, (a, b) -> a.owner.equals(b.owner), () -> 0);
        var type = new com.sack.rpgroll.utilities.store.ControllerType(com.sack.rpgroll.utilities.block.TestBlocks.def("c", "{type: drawer_controller, tier: 2}"),
                () -> com.sack.rpgroll.utilities.block.BlockLook.of("c"), wall, STACKS);
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 2);
        put(type, 1, 0, 1);
        index.put(grid.at(at(1, 0, 1)));
        Device near = drawer(2, 90);                       // toca la tubería y es de la pared
        Device far = device(drawer, 2, 0, 2);
        far.bins.add(0, iron(1), 1, false);
        Device gold = device(drawer, 1, 0, 2);
        com.sack.rpgroll.utilities.store.StorePriority.cycle(far);
        for (Device d : List.of(near, far, gold)) index.put(d);
        assertEquals(64, routes.send(from, EAST, iron(64)));
        assertEquals(List.of(90L, 65L), List.of(near.bins.amount(0), far.bins.amount(0)), "su prioridad manda");
        assertEquals(45, routes.send(from, EAST, iron(64)));
        assertEquals(List.of(100L, 100L), List.of(near.bins.amount(0), far.bins.amount(0)));
        assertTrue(gold.bins.free(0));
        com.sack.rpgroll.utilities.store.DrawerType.toggleVoids(far);
        assertEquals(3, routes.send(from, EAST, iron(3)));
        assertTrue(moved.stream().allMatch(m -> m.getLast().type == drawer), "se guarda el cajón, no el controlador");
    }


    @Test void theTrashComesAfterEverybody() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 3);
        var type = new com.sack.rpgroll.utilities.store.TrashType(com.sack.rpgroll.utilities.block.TestBlocks.def("t", "{type: trash, tier: 1, of: item}"), () -> com.sack.rpgroll.utilities.block.BlockLook.of("t"), () -> CONFIG, () -> ITEMS, STACKS,
                new com.sack.rpgroll.utilities.store.TrashLog(org.mockito.Mockito.mock(com.sack.rpgroll.utilities.audit.AuditLog.class), STACKS::kind), d -> { });
        Device bin = put(type, 1, 0, 1);
        Device low = drawer(2, 90);
        Device gold = put(from.type, 0, 0, 9);
        assertEquals(10, routes.send(from, EAST, iron(64)), "sin marcas no recibe nada");
        assertTrue(com.sack.rpgroll.utilities.machine.Filter.mark(bin, 0, iron(1), ITEMS, STACKS));
        low.bins.remove(0, 30, false);
        assertEquals(64, routes.send(from, EAST, iron(64)));
        assertEquals(100, low.bins.amount(0), "antes, el de prioridad baja");
        assertEquals(0, bin.inventory.count(iron(1), 18), "no guarda nada");
        assertEquals(0, routes.send(from, EAST, STACKS.of("IRON_INGOT#named", 5)));
    }

    // --- Fase 6B: unidades de discos ---

    private final com.sack.rpgroll.utilities.disk.DiskFixture disks = new com.sack.rpgroll.utilities.disk.DiskFixture(STACKS, d -> { });

    private Device drive(int x) {
        Device d = disks.drive(at(x, 0, 1), OWNER, "disk_1k");
        grid.activate(d);
        return d;
    }

    @Test void aDriveTakesAnythingWithoutAnInserterAfterTheMachines() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 2);
        Device drive = drive(1);
        Device machine = put(new Box(1), 2, 0, 1);
        assertEquals(64, routes.send(from, EAST, iron(64)));
        assertEquals(64, has(machine));
        assertEquals(5, routes.send(from, EAST, iron(5)));
        assertEquals(java.util.Map.of("iron", 5L), disks.all(drive));
        assertEquals(List.of(from, drive), moved.getLast());
    }

    @Test void theDrawerThatHoldsItGoesBeforeTheDrive() {
        Device from = put(new Box(9), 0, 0, 0);
        tubes(1, 2);
        Device drive = drive(1);
        Device kept = drawer(2, 98);
        assertEquals(5, routes.send(from, EAST, iron(5)));
        assertEquals(100, kept.bins.amount(0));
        assertEquals(java.util.Map.of("iron", 3L), disks.all(drive));
        com.sack.rpgroll.utilities.api.EnergySpec.setStored(drive, 0);
        disks.type.tick(drive, 20);
        assertEquals(0, routes.send(from, EAST, iron(5)), "sin energía no recibe");
    }
}
