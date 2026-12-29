package com.sack.rpgroll.utilities.pipe;

import org.bukkit.Material;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.chest.ChestWorld.Kind;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.store.DrawerType;
import com.sack.rpgroll.utilities.pipe.EndWork.Why;
import com.sack.rpgroll.utilities.pipe.PipeFixture.Box;
import com.sack.rpgroll.utilities.pipe.PipeRoutes.Priority;
import com.sack.rpgroll.utilities.world.Front;
import com.sack.rpgroll.utilities.world.Redstone;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;

class EndWorkTest extends EndFixture {
    final BlockPos from = at(-1, 0, 0);
    final BlockPos to = at(4, 0, 0);

    /** cofre · extractor · dos tubos · insertador · cofre */
    private Device line() {
        chest(to);
        tubes(1, 2);
        end("inserter", 3, EAST);
        return end("extractor", 0, WEST);
    }

    private void mark(Device d, int i, String kind) {
        assertTrue(Filter.mark(d, i, STACKS.of(kind, 1), items, STACKS));
    }

    @Test void sixteenPerPassHoweverManySlotsTheyComeFrom() {
        chest(from, of(IRON_INGOT, 10), of(GOLD_INGOT, 3), null, of(IRON_INGOT, 64));
        Device d = line();
        tick(d);
        assertEquals(List.of(13, 3), List.of(count(to, IRON_INGOT), count(to, GOLD_INGOT)));
        assertEquals(List.of(61, 0), List.of(count(from, IRON_INGOT), count(from, GOLD_INGOT)));
        assertEquals(Why.WORKING, work.why(d));
        assertEquals(List.of(), moved); // de cofre a cofre: ninguna máquina que guardar
        for (int i = 0; i < 4; i++) tick(d);
        assertEquals(74, count(to, IRON_INGOT));
        assertTrue(chests.pending());
        assertEquals(Map.of("sale extractor", 77, "entra inserter", 77), flow);
    }

    @Test void intoAMachine() {
        chest(from, of(COAL, 20));
        tubes(1, 1);
        Device d = end("extractor", 0, WEST);
        Device box = device(new Box(9), 2, 0, 0);
        grid.activate(box);
        tick(d);
        assertEquals(16, box.inventory.get(0).getAmount());
        assertEquals(4, count(from, COAL));
        assertEquals(List.of(List.of(box, box)), moved); // se guarda ella, con la cuenta del cofre
    }

    @Test void theFilterSkipsWhatItDoesNotLet() {
        chest(from, of(DIRT, 64), of(IRON_INGOT, 5), of(STONE, 5));
        Device d = line();
        mark(d, 0, "IRON_INGOT");
        mark(d, 8, "STONE");
        tick(d);
        assertEquals(List.of(0, 5, 5), List.of(count(to, DIRT), count(to, IRON_INGOT), count(to, STONE)));
        tick(d);
        assertEquals(Why.FILTERED, work.why(d));
        Filter.toggle(d);
        for (int i = 0; i < 2; i++) tick(d);
        assertEquals(16, count(to, DIRT));
    }

    @Test void theInserterHasItsOwnFilter() {
        chest(from, of(DIRT, 5), of(IRON_INGOT, 5));
        chest(to);
        tubes(1, 2);
        Device in = end("inserter", 3, EAST);
        mark(in, 0, "IRON_INGOT");
        Device d = end("extractor", 0, WEST);
        tick(d);
        assertEquals(List.of(0, 5), List.of(count(to, DIRT), count(to, IRON_INGOT)));
        assertEquals(Why.WORKING, work.why(in));
    }

    /** Un objeto que no quiere nadie no tapa a los demás, y no se prueba otra vez en la misma pasada. */
    @Test void whatNobodyWantsDoesNotStopTheRest() {
        chest(from, of(DIRT, 5), of(DIRT, 5), of(IRON_INGOT, 5));
        Device d = line();
        Device box = device(new Box(9), 2, 0, 1);
        List<String> offered = new ArrayList<>();
        box.inventory.setFilter((i, s) -> {
            if (i == 0) offered.add(STACKS.kind(s));
            return false;
        });
        grid.activate(box);
        Device in = grid.at(at(3, 0, 0));
        mark(in, 0, "IRON_INGOT");
        tick(d);
        assertEquals(5, count(to, IRON_INGOT));
        assertEquals(10, count(from, DIRT));
        assertEquals(1, offered.stream().filter("DIRT"::equals).count());
    }

    @Test void idleItLooksLessAndLess() {
        chest(from);
        Device d = line();
        tick(d);                                       // 0: vacío, y a los 20
        chest(from, of(IRON_INGOT, 64));
        tick(d);                                       // 10
        assertEquals(0, count(to, IRON_INGOT));
        tick(d);                                       // 20
        assertEquals(16, count(to, IRON_INGOT));
        tick(d);                                       // 30: trabajando, cada diez
        assertEquals(32, count(to, IRON_INGOT));
        chest(from);
        tick(d);                                       // 40 → 60
        tick(d);
        tick(d);                                       // 60 → 100
        chest(from, of(IRON_INGOT, 64));
        for (int i = 0; i < 3; i++) tick(d);           // 70, 80, 90
        assertEquals(32, count(to, IRON_INGOT));
        tick(d);                                       // 100
        assertEquals(48, count(to, IRON_INGOT));
    }

    @Test void itIsLitWhileThingsMoveAndABitMore() {
        chest(from, of(IRON_INGOT, 16));
        Device d = line();
        Device in = grid.at(at(3, 0, 0));
        tick(d, in);
        assertEquals(List.of(DeviceState.ON, DeviceState.ON), List.of(d.state, in.state));
        for (int i = 0; i < 5; i++) tick(d, in);       // sin nada más que mover
        assertEquals(DeviceState.ON, d.state);
        for (int i = 0; i < 2; i++) tick(d, in);
        assertEquals(List.of(DeviceState.OFF, DeviceState.OFF), List.of(d.state, in.state));
        assertNotEquals(d.type.model(DeviceState.ON), d.type.model(DeviceState.OFF));
    }

    @Test void theSignalDecides() {
        chest(from, of(IRON_INGOT, 64));
        Device d = line();
        Redstone.cycle(d);                             // solo con señal
        tick(d);
        assertEquals(Why.NO_SIGNAL, work.why(d));
        world.powered = true;
        Redstone.cycle(grid.at(at(3, 0, 0)));
        Redstone.cycle(grid.at(at(3, 0, 0)));          // el insertador, solo sin ella
        for (int i = 0; i < 3; i++) tick(d);
        assertEquals(0, count(to, IRON_INGOT));
        assertEquals(Why.FULL, work.why(d));
        assertEquals(Why.NO_SIGNAL, work.why(grid.at(at(3, 0, 0))));
        Redstone.cycle(grid.at(at(3, 0, 0)));
        for (int i = 0; i < 5; i++) tick(d);
        assertTrue(count(to, IRON_INGOT) > 0);
    }

    private void custom(BlockPos p, ItemStack has) {
        chest(p, has);
        customs.put(p, p);
        world.uses.put(p, true);
    }

    @Test void betweenContainersOfOtherPlugins() {
        custom(from, of(IRON_INGOT, 5_000));
        Device d = line();
        boxes.remove(to);
        custom(to, null);
        for (int i = 0; i < 4; i++) tick(d);
        assertEquals(List.of(4_936, 64), List.of(count(from, IRON_INGOT), count(to, IRON_INGOT)));
        assertEquals(Why.WORKING, work.why(d));
    }

    /** El extremo mira a otro de sus bloques: es el mismo contenedor. */
    @Test void byAnyOfItsBlocks() {
        BlockPos anchor = at(-1, 1, 0);
        custom(anchor, of(IRON_INGOT, 20));
        customs.put(from, anchor);
        tick(line());
        assertEquals(16, count(to, IRON_INGOT));
    }

    /** Quién usa el contenedor lo dice su plugin, no si se puede romper el bloque. */
    @Test void itsPluginSaysWhoMayUseIt() {
        custom(from, of(IRON_INGOT, 64));
        world.locked.add(from);
        Device d = line();
        tick(d);
        assertEquals(16, count(to, IRON_INGOT));
        world.uses.put(from, false);
        world.now += 1_200;
        tick(d);
        assertEquals(Why.NO_PERMISSION, work.why(d));
        assertEquals(16, count(to, IRON_INGOT));
    }

    @Test void whyItStands() {
        Device d = line();
        assertEquals(Why.NO_CHEST, work.why(d));
        chest(from);
        tick(d);
        assertEquals(Why.EMPTY, work.why(d));
        kinds.put(from, Kind.LOCKED);
        assertEquals(Why.LOCKED, work.why(d));
        kinds.put(from, Kind.LOOT);
        assertEquals(Why.LOCKED, work.why(d));
        kinds.clear();
        chests.onUnload(from.chunk());
        assertEquals(Why.WAITING, work.why(d));
        chests.onChunk(from.chunk(), false);
        world.locked.add(from);
        world.now += 1_200;
        tick(d);
        assertEquals(Why.NO_PERMISSION, work.why(d));
    }

    @Test void aFullChestIsFullForBoth() {
        chest(from, of(IRON_INGOT, 64));
        Device d = line();
        for (int i = 0; i < 27; i++) boxes.get(to)[i] = of(DIRT, 64);
        tick(d);
        assertEquals(64, count(from, IRON_INGOT));
        assertEquals(Why.FULL, work.why(d));
        assertEquals(Why.FULL, work.why(grid.at(at(3, 0, 0))));
        boxes.get(to)[5] = of(IRON_INGOT, 60);
        for (int i = 0; i < 2; i++) tick(d);
        assertEquals(64, count(to, IRON_INGOT));
        assertEquals(60, count(from, IRON_INGOT));
        assertEquals(Why.WORKING, work.why(grid.at(at(3, 0, 0))));
    }

    /** Lo que coge quien tiene el cofre abierto y lo que coge el extractor suman lo que había. */
    @Test void whileSomeoneTakesFromTheSameChest() {
        chest(from, of(IRON_INGOT, 64), of(IRON_INGOT, 64));
        Device d = line();
        int taken = 0;
        for (int i = 0; i < 6; i++) {
            tick(d);
            int slot = i % 2;
            var s = boxes.get(from)[slot];
            int n = STACKS.empty(s) ? 0 : Math.min(7, s.getAmount());
            if (n > 0) boxes.get(from)[slot] = STACKS.withAmount(s, s.getAmount() - n);
            taken += n;
        }
        assertEquals(128, taken + count(from, IRON_INGOT) + count(to, IRON_INGOT));
        assertTrue(taken > 20 && count(to, IRON_INGOT) > 60);
    }

    @Test void bothHalvesAreOneChest() {
        BlockPos other = at(-1, 0, 1);
        chest(from, of(IRON_INGOT, 4));
        chest(other, of(IRON_INGOT, 4));
        pairs.put(from, List.of(other, from));
        pairs.put(other, List.of(other, from));
        Device d = line();
        Device twin = end("inserter", at(-1, 0, 2), 0);  // mete en la otra mitad: no se lo devuelve
        for (int x = -1; x <= 1; x++) grid.activate(device(PIPE, x, 0, 3));
        for (int z = 1; z <= 2; z++) grid.activate(device(PIPE, 1, 0, z));
        assertEquals(1, grid.graph().networksOf(twin.pos).size());
        tick(d);
        assertEquals(8, count(to, IRON_INGOT));
        assertEquals(0, count(from, IRON_INGOT));
    }

    @Test void whatIsChosenInItsMenuGoesRound() {
        Device d = line();
        assertEquals(Priority.NORMAL, EndWork.priority(d));
        EndWork.cyclePriority(d);
        assertEquals(Priority.LOW, EndWork.priority(d));
        EndWork.cyclePriority(d);
        assertEquals(Priority.HIGH, EndWork.priority(d));
        EndWork.cyclePriority(d);
        assertEquals(Priority.NORMAL, EndWork.priority(d));
        assertFalse(EndWork.balanced(d));
        EndWork.toggleBalanced(d);
        assertTrue(EndWork.balanced(d));
        EndWork.toggleBalanced(d);
        assertFalse(EndWork.balanced(d));
    }

    // --- El nodo y la tarjeta ---

    private void card(Device d) {
        assertEquals(1, d.inventory.insert(STACKS.of("filter_advanced", 1), false));
        assertTrue(((EndType) d.type).advanced(d));
    }

    @Test void theNodeTakesAndPutsInTheSameChestWithoutGivingItselfAnything() {
        chest(from, of(IRON_INGOT, 64), of(IRON_INGOT, 64));
        tubes(1, 2);
        Device node = end("transfer_node", 0, WEST);
        tick(node);
        assertEquals(128, count(from, IRON_INGOT));
        assertEquals(Why.FULL, work.why(node));
        chest(to, of(GOLD_INGOT, 64), of(GOLD_INGOT, 64));
        Device other = end("transfer_node", 3, EAST);
        world.now += 100;
        tick(node);
        assertEquals(List.of(64, 64), List.of(count(from, IRON_INGOT), count(to, IRON_INGOT))); // 64 por pasada
        tick(other);
        assertEquals(64, count(from, GOLD_INGOT));
    }

    @Test void onlyTheCardGoesInItsSlot() {
        Device d = line();
        assertEquals(0, d.inventory.insert(of(DIRT, 1), false));
        card(d);
        assertFalse(d.type.accepts(d, 1, STACKS.of("filter_advanced", 1)));
    }

    @Test void theExtractorLeavesThatManyWhereverTheyAre() {
        BlockPos other = at(-1, 0, 1);
        chest(from, of(IRON_INGOT, 10), of(DIRT, 5), of(IRON_INGOT, 10));
        chest(other, of(IRON_INGOT, 20));
        pairs.put(from, List.of(from, other));
        Device d = line();
        mark(d, 0, "IRON_INGOT");
        Filter.amount(d, 0, 13);
        card(d);
        for (int i = 0; i < 12; i++) tick(d);
        assertEquals(27, count(to, IRON_INGOT));
        assertEquals(13, count(from, IRON_INGOT));
        assertEquals(Why.FILTERED, work.why(d));
        Filter.toggle(d);                              // todo, dejando 13 de hierro
        for (int i = 0; i < 8; i++) tick(d);
        assertEquals(List.of(5, 27), List.of(count(to, DIRT), count(to, IRON_INGOT)));
        d.inventory.extract(EndType.CARD, 1, false);   // sin la tarjeta: todo menos hierro
        for (int i = 0; i < 8; i++) tick(d);
        assertEquals(13, count(from, IRON_INGOT));
    }

    @Test void theInserterStopsAtThatMany() {
        chest(from, of(IRON_INGOT, 64), of(DIRT, 64));
        Device d = line();
        chest(to, of(IRON_INGOT, 3), null, of(IRON_INGOT, 4));
        Device in = grid.at(at(3, 0, 0));
        mark(in, 0, "IRON_INGOT");
        Filter.amount(in, 0, 20);
        card(in);
        for (int i = 0; i < 12; i++) tick(d);
        assertEquals(List.of(20, 0), List.of(count(to, IRON_INGOT), count(to, DIRT)));
        assertEquals(51, count(from, IRON_INGOT));
    }

    // --- El permiso ---

    @Test void withoutAnAnswerItDoesNotWorkAndAskingIsEnough() {
        chest(from, of(IRON_INGOT, 64));
        Device d = line();
        world.online = false;
        d.data("chest_ok", null);
        tick(d);
        assertEquals(ChestPermit.Answer.UNKNOWN, permit.of(d));
        assertEquals(Why.NO_PERMISSION, work.why(d));
        assertEquals(0, count(to, IRON_INGOT));
        world.online = true;
        for (int i = 0; i < 3; i++) tick(d);
        assertEquals(ChestPermit.Answer.YES, permit.of(d));
        assertTrue(count(to, IRON_INGOT) > 0);
    }

    @Test void theLastAnswerStaysWhenTheOwnerLeaves() {
        chest(from, of(IRON_INGOT, 64));
        Device d = line();
        world.online = false;
        world.now += 5_000;
        tick(d);
        assertEquals(16, count(to, IRON_INGOT));
        world.online = true;
        world.locked.add(from);
        int asked = world.asked;
        tick(d);
        assertEquals(asked, world.asked);              // aún no toca volver a preguntar
        world.now += 1_200;
        tick(d);
        assertEquals(ChestPermit.Answer.NO, permit.of(d));
        assertEquals(32, count(to, IRON_INGOT));
    }

    @Test void turningItTowardsAnotherChestAsksAgain() {
        BlockPos north = at(0, 0, -1);
        chest(from, of(IRON_INGOT, 64));
        chest(north, of(GOLD_INGOT, 64));
        Device d = line();
        world.online = false;
        Front.set(d, 0);
        assertEquals(ChestPermit.Answer.UNKNOWN, permit.of(d));
        tick(d);
        assertEquals(0, count(to, GOLD_INGOT));
        world.online = true;
        world.locked.add(north);
        tick(d);
        assertEquals(ChestPermit.Answer.NO, permit.of(d));
    }

    @Test void theOtherHalfCountsToo() {
        BlockPos other = at(-1, 0, 1);
        chest(from);
        chest(other);
        pairs.put(from, List.of(from, other));
        world.locked.add(other);
        Device d = end("extractor", 0, WEST);
        assertEquals(ChestPermit.Answer.NO, permit.of(d));
    }

    /** Equilibrado y con un solo destino, también se mira si ese puede recibir. */
    @Test void balancedDoesNotSkipTheChecksOfTheOnlyOne() {
        chest(from, of(STONE, 5));
        Device d = line();
        kinds.put(to, Kind.LOCKED);
        EndWork.toggleBalanced(d);
        tick(d);
        assertEquals(5, count(from, STONE));
        assertEquals(Why.FULL, work.why(d));
    }

    /** Más objetos distintos de los que recuerda a la vez: cada uno se apunta por separado y con lo suyo. */
    @Test void manyKindsAreEachCountedApart() {
        ItemStack[] kinds = new ItemStack[27];
        for (int i = 0; i < 27; i++) kinds[i] = STACKS.of("K" + i, i + 1);
        chest(from, kinds);
        Device d = line();
        for (int i = 0; i < 40; i++) tick(d);
        Map<String, Integer> out = new java.util.HashMap<>();
        for (var row : chests.take()) if (row.pos().equals(from)) row.net().forEach((k, n) -> out.merge(k, n, Integer::sum));
        assertEquals(27, out.size());
        assertEquals(java.util.stream.IntStream.rangeClosed(1, 27).map(n -> -n).boxed().collect(java.util.stream.Collectors.toSet()), new java.util.HashSet<>(out.values()));
    }

    /** Borrado con WorldEdit: el bloque no está y el dispositivo sigue activo hasta que se recargue el chunk. */
    @Test void anErasedOneNeitherTakesNorReceives() {
        chest(from, of(STONE, 40));
        Device d = line();
        erased.add(d);
        tick(d);
        assertEquals(40, count(from, STONE));
        erased.clear();
        erased.add(grid.at(at(3, 0, 0)));
        tick(d);
        assertEquals(40, count(from, STONE));
        erased.clear();
        for (int i = 0; i < 5; i++) tick(d);
        assertEquals(40, count(to, STONE));
    }

    // --- Fase 6A: cajones ---

    @Test void anExtractorEmptiesADrawerAndDoesNotPutItBack() {
        chest(to);
        Device full = drawer(from, IRON_INGOT, 2048);
        tubes(1, 2);
        grid.activate(device(PIPE, -1, 1, 0));                 // la red toca el cajón por arriba
        grid.activate(device(PIPE, 0, 1, 0));
        grid.activate(device(PIPE, 1, 1, 0));
        end("inserter", 3, EAST);
        Device d = end("extractor", 0, WEST);
        for (int i = 0; i < 4; i++) tick(d);
        assertEquals(64, count(to, IRON_INGOT));
        assertEquals(1984, full.bins.amount(0));
        assertEquals(List.of(full, full, full, full), touched);  // se guarda con la cuenta del otro cofre
    }

    @Test void anInserterFillsADrawerWithWhatItHolds() {
        chest(from, of(DIRT, 10), of(IRON_INGOT, 10));
        Device kept = drawer(to, IRON_INGOT, 5);
        tubes(1, 2);
        end("inserter", 3, EAST);
        Device d = end("extractor", 0, WEST);
        tick(d);
        assertEquals(15, kept.bins.amount(0));
        assertEquals(10, count(from, DIRT));
    }

    @Test void aMarkWithAnAmountLeavesThemInTheDrawer() {
        chest(to);
        Device full = drawer(from, IRON_INGOT, 100);
        tubes(1, 2);
        end("inserter", 3, EAST);
        Device d = end("extractor", 0, WEST);
        assertEquals(1, d.inventory.insert(STACKS.of("filter_advanced", 1), false));
        mark(d, 0, "IRON_INGOT");
        Filter.amount(d, 0, 64);
        for (int i = 0; i < 6; i++) tick(d);
        assertEquals(64, full.bins.amount(0));
    }

    /** Nueve pepitas son un lingote: sacar unas baja lo otro, y en la misma pasada no pueden salir las dos cosas. */
    @Test void fromACompactorNothingComesOutTwice() {
        chest(to);
        DrawerType type = new DrawerType(com.sack.rpgroll.utilities.block.TestBlocks.def("c", "{type: drawer, tier: 3, compacting: true, capacity: 1024}"),
                () -> com.sack.rpgroll.utilities.block.BlockLook.of("c"), STACKS, compacting, touched::add);
        Device c = device(type, from, OWNER);
        type.insert(c, of(IRON_INGOT, 11), 0, false);           // 1 bloque, 2 lingotes
        stores.put(from, c);
        grid.activate(c);
        tubes(1, 2);
        end("inserter", 3, EAST);
        Device d = end("extractor", 0, WEST);
        for (int i = 0; i < 4; i++) tick(d);
        assertEquals(99, count(to, IRON_BLOCK) * 81 + count(to, IRON_INGOT) * 9 + count(to, IRON_NUGGET));
        assertTrue(c.bins.free(0));
    }

    /** Fase 6B: vacía una unidad con su filtro, y no le devuelve nada. */
    @Test void anExtractorEmptiesADrive() {
        Device drive = drive(from, "disk_1k", "disk_1k");
        for (Material m : List.of(DIRT, IRON_INGOT, STONE)) disks.type.insert(drive, of(m, 40), false);
        Device d = line();
        mark(d, 0, "DIRT");
        Filter.toggle(d);
        for (int i = 0; i < 6; i++) tick(d);
        assertEquals(List.of(40, 40, 0), List.of(count(to, IRON_INGOT), count(to, STONE), count(to, DIRT)));
        assertEquals(Map.of("DIRT", 40L), disks.all(drive));
        assertTrue(disks.touched.contains(drive));
    }
}
