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
    final PipeRoutes routes = new PipeRoutes(grid, (a, b) -> mutual.test(a, b), (a, b) -> moved.add(List.of(a, b)), chests::get, STACKS);

    private static final class Chest implements Target {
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
}
