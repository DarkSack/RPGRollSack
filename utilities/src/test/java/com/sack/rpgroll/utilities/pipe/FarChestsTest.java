package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.FarChests;
import com.sack.rpgroll.utilities.index.FarChests.Far;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.Stock;
import com.sack.rpgroll.utilities.store.MonitorType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lo que se recuerda de los cofres cuyo chunk no está cargado. */
class FarChestsTest extends FarFixture {
    private Map<Far, List<ItemStack>> ask(Device d) {
        var asked = memory.of(d, new HashSet<>(nets.of(d).stream().map(NetChests.Found::chest).toList()));
        db.submit(c -> null).join();
        main.drain();
        return asked.getNow(null);
    }

    private List<String> remembered(Device d) {
        TreeMap<Integer, String> out = new TreeMap<>();
        ask(d).forEach((f, has) -> out.put(f.chest().x(), f.chest().x() + "@" + f.seenAt() + has.stream().map(s -> " " + s.getAmount() + " " + STACKS.kind(s)).sorted()
                .reduce("", String::concat)));
        return List.copyOf(out.values());
    }

    @Test void whatItHadWhenItsChunkWasUnloaded() {
        look(indexer);
        assertEquals(List.of(), remembered(indexer));
        unload(far);
        assertEquals(List.of("20@1005000 1 DIRT 70 IRON_INGOT"), remembered(indexer));
        assertEquals(List.of(new ChunkKey("w", 0, 0), new ChunkKey("w", 1, 0)), ask(indexer).keySet().iterator().next().path());
        start();                                        // y tras reiniciar
        assertEquals(List.of("20@1005000 1 DIRT 70 IRON_INGOT"), remembered(indexer));
    }

    /** Con el indexador lejos alguien lo cambia: al descargarse se apunta lo nuevo, aunque nadie mirara. */
    @Test void whatSomeoneChangedWithTheIndexerAway() {
        look(indexer);
        unload(far);
        load(far);
        grid.deactivate(indexer);
        boxes.get(far)[0] = of(GOLD_INGOT, 2);
        unload(far);
        grid.activate(indexer);
        assertEquals(List.of("20@1005000 1 DIRT 2 GOLD_INGOT 6 IRON_INGOT"), remembered(indexer));
    }

    @Test void oneThatBelongsToNoIndexerIsNotKept() {
        BlockPos loose = at(25, 5, 5);
        chest(loose, of(STONE, 1));
        look(indexer);
        unload(far);
        db.submit(c -> null).join();
        assertEquals(Set.of(far), repo.photos(Set.of(loose, far, near)).join().keySet());
    }

    /** Uno doble con una mitad en cada chunk: se apunta con el primero que se va, aún entero. */
    @Test void aDoubleOneBetweenTwoChunks() {
        BlockPos left = at(15, 1, 0);
        BlockPos right = at(16, 1, 0);
        pairs.put(left, List.of(left, right));
        pairs.put(right, List.of(left, right));
        chest(left, of(SAND, 3));
        chest(right, of(SAND, 4));
        nets.forget();
        look(indexer);
        unload(right);
        assertTrue(remembered(indexer).getFirst().endsWith(" 7 SAND"), remembered(indexer).toString());
    }

    @Test void oneThatIsNoLongerJoinedIsForgottenOnlyIfItIsThereToSee() {
        look(indexer);
        assertEquals(Set.of(near, far), memory.known(indexer));
        unload(far);
        look(indexer);
        look(indexer);
        assertEquals(Set.of(near, far), memory.known(indexer), "sin cargar no se sabe");
        load(far);
        grid.deactivate(grid.at(at(18, 0, 0)));
        look(indexer);
        assertEquals(Set.of(near, far), memory.known(indexer), "recién cargado puede faltarle algo por aparecer");
        look(indexer);
        assertEquals(Set.of(near), memory.known(indexer));
        db.submit(c -> null).join();
        assertEquals(Map.of(), repo.photos(Set.of(far)).join());
        assertEquals(Set.of(near), repo.links().join().get(indexer.id).keySet());
    }

    @Test void breakingTheIndexerForgetsWhatNoOtherSees() {
        Device second = put(INDEXER, at(1, -1, 0));
        row(second.id);
        look(indexer);
        look(second);
        unload(far);
        memory.removed(indexer.id);
        assertEquals(Set.of(), memory.known(indexer));
        assertEquals(1, remembered(second).size());
        memory.removed(second.id);
        db.submit(c -> null).join();
        assertEquals(Map.of(), repo.photos(Set.of(far)).join());
        assertEquals(Map.of(), repo.links().join());
    }

    @Test void stoppingTheServerKeepsTheLoadedOnesToo() {
        look(indexer);
        memory.stop();
        db.submit(c -> null).join();
        assertEquals(Set.of(near, far), repo.photos(Set.of(near, far)).join().keySet());
    }

    /** Los de otros plugins se van por su cuenta, no con su chunk. */
    @Test void aCustomOneIsKeptWhenItSaysItLeaves() {
        customs.put(far, far);
        chests.onBox(far);
        nets.forget();
        look(indexer);
        chests.onBoxUnload(far);
        unload(far);
        customs.remove(far);
        assertEquals(1, remembered(indexer).size());
    }

    /** Con todo quieto no se vuelve a recorrer la red, y no se escribe nada. */
    @Test void withNothingNewItDoesNothing() {
        look(indexer);
        db.submit(c -> null).join();
        db.close();                                     // cualquier escritura fallaría
        for (int i = 0; i < 5; i++) look(indexer);
        assertEquals(Set.of(near, far), memory.known(indexer));
    }

    /** Con partes de la red cargadas por turnos, lo recordado tampoco pasa del máximo. */
    @Test void itRemembersNoMoreThanItCanShow() {
        max = 1;
        look(indexer);
        assertEquals(Set.of(near), memory.known(indexer));
        unload(near);
        max = 1;
        assertEquals(Set.of(near), memory.known(indexer));
    }

    /** Uno por tick y cada uno cada cinco segundos. */
    @Test void theyTakeTurns() {
        Device second = put(INDEXER, at(1, -1, 0));
        row(second.id);
        memory.arrived(indexer);
        memory.arrived(second);
        memory.turn();
        assertEquals(1, memory.known(indexer).size() + memory.known(second).size() >> 1);
        memory.turn();
        assertEquals(memory.known(indexer), memory.known(second));
        box(at(2, 1, 0));
        memory.turn();
        assertEquals(2, memory.known(indexer).size());
        millis += 5_000;
        memory.turn();                                  // de los dos, uno
        assertEquals(5, memory.known(indexer).size() + memory.known(second).size());
        memory.left(indexer);
        memory.left(second);
        memory.turn();
        assertEquals(5, memory.known(indexer).size() + memory.known(second).size());
    }

    private Session session(UUID who) {
        return new Session(who.equals(OWNER), indexer, new Stock(STACKS, STACKS::kind, STACKS::kind), nets, chests, at -> true, STACKS, () -> 0, memory);
    }

    private void read(Session s) {
        assertTrue(s.step(1_000_000));
        db.submit(c -> null).join();
        main.drain();
    }

    private static List<String> lines(Session s) {
        return s.stock().lines("", Stock.Order.AMOUNT).stream().map(l -> l.total() + " " + STACKS.kind(l.item()) + " " + l.far()).toList();
    }

    /** Al dueño se le suman los lejanos; al cargarse uno, cuenta lo que tiene de verdad. */
    @Test void theOwnerSeesTheFarOnesToo() {
        look(indexer);
        unload(far);
        nets.forget();
        Session s = session(OWNER);
        read(s);
        assertTrue(s.arrived());
        assertFalse(s.arrived());
        assertEquals(List.of("70 IRON_INGOT 70", "5 STONE 0", "1 DIRT 1"), lines(s));
        assertEquals(List.of(near, far), s.chests());
        assertEquals(1, s.farChests());
        assertEquals(1_005_000, s.seenAt(far));
        assertEquals(new FarChests.Seen(1, 1), memory.seen(indexer), "lo que dice el medidor");
        assertEquals(1_005_000, s.seenAt(of(DIRT, 1)));
        read(s);
        assertFalse(s.arrived(), "sin cambios no se vuelve a pedir");
        boxes.get(far)[0] = null;
        load(far);
        read(s);
        assertEquals(List.of("6 IRON_INGOT 0", "5 STONE 0", "1 DIRT 0"), lines(s));
        assertEquals(0, s.farChests());
        Session guest = session(UUID.randomUUID());
        unload(far);
        nets.forget();
        read(guest);
        assertEquals(List.of("5 STONE 0"), lines(guest));
    }

    /** Al sacar se vio que ya no estaba unido. */
    @Test void aForgottenOneLeavesTheMenu() {
        look(indexer);
        unload(far);
        nets.forget();
        Session s = session(OWNER);
        read(s);
        memory.forget(indexer, far);
        s.refresh();
        db.submit(c -> null).join();
        main.drain();
        assertEquals(List.of("5 STONE 0"), lines(s));
        assertEquals(List.of(near), s.chests());
    }

    @Test void oneByOne() {
        look(indexer);
        unload(far);
        memory.forget(indexer, far);
        assertEquals(List.of(), remembered(indexer));
        assertEquals(Set.of(near), memory.known(indexer));
    }

    /** Fase 6A: recordado al descargarse, como un cofre, y olvidado al romperlo. */
    @Test void aDrawerIsRememberedUntilItIsBroken() {
        BlockPos p = at(20, 0, 1);
        Device d = drawer(p, IRON_INGOT, 2000);
        look(indexer);
        assertEquals(Set.of(near, far, p), memory.known(indexer));
        unload(far);
        grid.deactivate(d);
        stores.remove(p);
        nets.forget();
        assertTrue(remembered(indexer).contains("20@1005000 2000 IRON_INGOT"));
        load(far);                                      // vuelve sin él: lo rompieron
        look(indexer);
        look(indexer);
        assertEquals(Set.of(near, far), memory.known(indexer));
    }

    /** Fase 6B: sus 504 líneas, también al descargarse, y olvidada al romperla. */
    @Test void aFullDriveIsRememberedUntilItIsBroken() {
        BlockPos p = at(20, 0, 1);
        String[] eight = new String[8];
        java.util.Arrays.fill(eight, "disk_1k");
        Device d = drive(p, eight);
        for (int i = 0; i < 504; i++) assertEquals(2, disks.type.insert(d, STACKS.of("BOOK#" + i, 2), false));
        assertEquals(0, disks.type.insert(d, STACKS.of("BOOK#504", 1), false));
        nets.forget();
        look(indexer);
        unload(far);
        grid.deactivate(d);
        stores.remove(p);
        nets.forget();
        assertEquals(504, String.join(" ", remembered(indexer)).split(" ?2 BOOK#", -1).length - 1);
        load(far);
        look(indexer);
        look(indexer);
        assertEquals(Set.of(near, far), memory.known(indexer));
    }

    private final MonitorType MONITOR = new MonitorType(TestBlocks.def("storage_monitor", "{type: monitor, tier: 2}"), () -> BlockLook.of("storage_monitor"),
            (d, s) -> OptionalLong.empty(), null, () -> null, STACKS, d -> { });

    private Device monitor(int x) {
        Device d = put(MONITOR, at(x, 0, -1));
        row(d.id);
        return d;
    }

    /** Recorrer la red es lo caro: cincuenta monitores en la misma no la recorren cincuenta veces. */
    @Test void monitorsOfTheSameNetworkLookTogether() {
        NetChests spied = org.mockito.Mockito.spy(nets);
        memory = new FarChests(repo, Map.of(), spied, chests, STACKS, STACKS::kind, k -> !unloaded.contains(k), main, () -> millis);
        List<Device> all = java.util.stream.IntStream.rangeClosed(3, 8).mapToObj(this::monitor).toList();
        Device apart = put(MONITOR, at(1, 0, 9)); // en otra red, con su cofre
        row(apart.id);
        put(PIPE, at(1, 0, 10));
        chest(at(1, 1, 10), of(STONE, 1));
        memory.arrived(indexer);
        all.forEach(memory::arrived);
        memory.arrived(apart);
        nets.forget();
        for (int i = 0; i < 8; i++) memory.turn();
        for (Device d : all) assertEquals(Set.of(near, far), memory.known(d));
        assertEquals(Set.of(at(1, 1, 10)), memory.known(apart));
        assertEquals(Set.of(near, far), memory.known(indexer));
        org.mockito.Mockito.verify(spied, org.mockito.Mockito.times(3)).of(org.mockito.ArgumentMatchers.any());

        boxes.remove(near);                             // y sueltan juntos lo que ya no está
        for (int k = 0; k < 2; k++) {
            millis += 5_000;
            nets.forget();
            for (int i = 0; i < 3; i++) memory.turn();
        }
        for (Device d : all) assertEquals(Set.of(far), memory.known(d));
    }
}
