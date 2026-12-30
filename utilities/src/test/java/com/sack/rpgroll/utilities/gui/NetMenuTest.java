package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.pipe.Carry;
import com.sack.rpgroll.utilities.pipe.ConduitType;
import com.sack.rpgroll.utilities.pipe.Crossings;
import com.sack.rpgroll.utilities.pipe.Links;
import com.sack.rpgroll.utilities.pipe.PipeStats;
import com.sack.rpgroll.utilities.index.FarChests.Seen;
import com.sack.rpgroll.utilities.pipe.IndexerType;
import com.sack.rpgroll.utilities.pipe.Pipes;
import com.sack.rpgroll.utilities.pipe.Valves;
import com.sack.rpgroll.utilities.world.FakeWorld;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** El medidor en una red de conductos universales, que son cuatro redes a la vez. */
class NetMenuTest extends CrossingFixture {
    private static final int EAST = 2;
    private static final ConduitType TUBE = new ConduitType(TestBlocks.def("u", "{type: conduit, tier: 3, carries: [item, fluid, experience, energy]}"),
            EnergyConfig.DEFAULTS, () -> BlockLook.of("u"));
    private final Map<Carry, DeviceGrid> grids = new EnumMap<>(Carry.class);

    NetMenuTest() {
        for (Carry c : Carry.values()) grids.put(c, new DeviceGrid(d -> Pipes.part(d, c, () -> fluids), Pipes::closed, Pipes::apart));
    }

    private Device at(DeviceType t, int x) {
        Device d = new Device(UUID.randomUUID(), t, new BlockPos("w", x, 70, 7), device.owner, "TRUSTED", device.state, new HashMap<>(),
                new DeviceInventory(0, stacks));
        if (t == BRIDGE) Front.set(d, EAST);
        index.put(d);
        grids.values().forEach(g -> g.activate(d));
        return d;
    }

    private List<String> see(Device d) {
        new NetMenu(player, d, lang, new NetMenu.Tools(grids.get(Carry.ITEM), null, new PipeStats(() -> 0), List.of(), new Valves(new FakeWorld(), () -> 0),
                id -> stacks.of("PAPER#" + id, 1), fluidIcons, grids.values(), crossings, d1 -> new Seen(31, 4))).open();
        return Arrays.stream(top).limit(45).filter(Objects::nonNull).map(names::get).filter(Objects::nonNull).toList();
    }

    /** Un puente que sale, uno que entra, un transmisor y un receptor: cada uno, una vez. */
    @Test void eachCrossingIsThereOnce() {
        Device in = at(BRIDGE, 9);
        Device tube = at(TUBE, 10);
        Device sender = at(SENDER, 11);
        Device to = at(RECEIVER, 12);
        Device far = at(RECEIVER, 345);
        Links.toggle(sender, far.id);
        crossings.passed(sender, far, Carry.ITEM, 30);
        List<String> seen = see(tube);
        assertEquals(3, seen.size(), seen.toString());
        assertEquals(3, seen.stream().distinct().count());
        List<List<String>> lore = Arrays.stream(top).limit(3).map(lores::get).toList();
        List<String> sends = lore.stream().filter(l -> l.contains("menu.pipe_network.at x 11 y 70 z 7")).findFirst().orElseThrow();
        assertTrue(sends.contains("menu.crossing.why.working"), sends.toString());
        assertTrue(sends.contains("menu.crossing.receivers count 1 max 8"), sends.toString());
        assertTrue(sends.contains("menu.crossing.moved kind pipe.kind.item amount 30"), sends.toString());
        assertTrue(lore.stream().anyMatch(l -> l.contains("menu.receiver.senders count 0")));
        assertTrue(Stream.concat(names.values().stream(), lores.values().stream().flatMap(List::stream)).noneMatch(s -> s.contains("345")));
        assertTrue(lores.get(top[49]).contains("menu.pipe_network.crossings count 3"), lores.get(top[49]).toString());
        assertNotNull(in);
        assertNotNull(to);
    }

    /** Cuántos cofres ve un indexador, sin decir dónde: el medidor lo usa cualquiera. */
    @Test void anIndexerSaysHowManyChestsItSees() {
        Device tube = at(TUBE, 10);
        at(new IndexerType(TestBlocks.def("indexer", "{type: indexer, tier: 4}"), () -> BlockLook.of("indexer")), 11);
        assertEquals(1, see(tube).size());
        assertEquals(List.of("menu.pipe_network.chests count 31", "menu.pipe_network.far_chests count 4", "menu.pipe_network.at x 11 y 70 z 7"), lores.get(top[0]));
        assertTrue(lores.get(top[49]).contains("menu.pipe_network.machines count 0"), "no se cuenta dos veces");
    }

    /** Un puente se ve desde sus dos lados; el de otra red, no. */
    @Test void aBridgeIsSeenFromBehind() {
        Device behind = at(TUBE, 10);
        at(BRIDGE, 11);
        Device front = at(TUBE, 12);
        at(BRIDGE, 20);
        assertEquals(1, see(behind).size());
        assertEquals(1, see(front).size());
    }

    @Test void theReasonIsTheSameAsInItsMenu() {
        Device sender = at(SENDER, 10);
        see(sender);
        assertTrue(lores.get(top[0]).contains("menu.crossing.why.no_receivers"));
    }

    @Test void everyTextExists() {
        for (String l : List.of("es", "en", "pt_BR")) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/" + l + ".yml"));
            for (String k : List.of("menu.pipe_network.crossings", "pipe.crossing", "menu.pipe_network.chests", "menu.pipe_network.far_chests", "pipe.indexer")) assertTrue(y.isString(k), l + " " + k);
        }
    }

    /** Unidades, terminales, transmisores y monitores, cada uno por su nombre y no como máquinas. */
    @Test void whatStorageHangsIsCountedApart() {
        Device tube = at(TUBE, 10);
        for (int x = 11; x < 14; x++) at(TUBE, x);
        at(new com.sack.rpgroll.utilities.disk.DiskFixture(stacks, d -> { }).type, 9);
        put(10, 1, new IndexerType(TestBlocks.def("terminal_storage", "{type: terminal, tier: 3}"), () -> BlockLook.of("terminal_storage")));
        put(11, 1, new com.sack.rpgroll.utilities.store.RangeType(TestBlocks.def("range_transmitter", "{type: range, tier: 3, range: 48}"), () -> BlockLook.of("range_transmitter")));
        put(12, 1, new com.sack.rpgroll.utilities.store.MonitorType(TestBlocks.def("storage_monitor", "{type: monitor, tier: 2}"), () -> BlockLook.of("storage_monitor"),
                null, null, null, stacks, d -> { }));
        var processor = new com.sack.rpgroll.utilities.order.ProcessorType(TestBlocks.def("crafting_processor", "{type: crafting_processor, tier: 4}"), com.sack.rpgroll.utilities.energy.EnergyConfig.DEFAULTS,
                () -> BlockLook.of("crafting_processor"), stacks, stacks::kind, x -> 0, (d, n) -> { });
        put(13, 1, processor);
        put(13, -1, processor).data("order", "{}");
        assertEquals(3, see(tube).size());
        List<String> info = lores.get(top[49]);
        assertTrue(info.contains("menu.pipe_network.processors count 2 working 1"), info.toString());
        assertTrue(info.contains("menu.pipe_network.machines count 0"), info.toString());
        for (String k : List.of("drives", "terminals", "monitors", "ranges")) assertTrue(info.contains("menu.pipe_network." + k + " count 1"), info.toString());
        assertTrue(info.contains("menu.pipe_network.machines count 0") && info.contains("menu.pipe_network.stores count 0"), info.toString());
        assertTrue(Arrays.stream(top).limit(3).anyMatch(i -> lores.get(i).contains("menu.pipe_network.range blocks 48")));
    }

    private Device put(int x, int up, DeviceType t) {
        Device d = new Device(UUID.randomUUID(), t, new BlockPos("w", x, 70 + up, 7), device.owner, "TRUSTED", device.state, new HashMap<>(), new DeviceInventory(0, stacks));
        index.put(d);
        grids.values().forEach(g -> g.activate(d));
        return d;
    }
}
