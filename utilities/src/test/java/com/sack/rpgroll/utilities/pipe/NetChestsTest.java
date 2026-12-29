package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.chest.ChestWorld.Kind;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.world.Redstone;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;

class NetChestsTest extends IndexerFixture {
    @Test void theOnesThatTouchWhatCarriesItems() {
        put(PIPE, at(1, 0, 0));
        put(UNIVERSAL, at(2, 0, 0));
        box(at(1, 1, 0));
        box(at(2, -1, 0));
        box(at(0, 1, 0));                          // solo toca el indexador
        assertEquals(List.of(at(1, 1, 0), at(2, -1, 0)), found());
        put(FLUIDS, at(3, 0, 0));
        put(com.sack.rpgroll.utilities.block.TestBlocks.cable(1), at(2, 0, 1));
        box(at(3, 1, 0));
        box(at(2, 1, 1));
        assertEquals(2, found().size(), "un conducto de fluidos y un cable no cuentan");
    }

    @Test void anOpenSwitchCountsAndAClosedOneCuts() {
        put(PIPE, at(1, 0, 0));
        SwitchType type = new SwitchType(com.sack.rpgroll.utilities.block.TestBlocks.def("transport_switch", "{type: switch, tier: 1}"),
                () -> com.sack.rpgroll.utilities.block.BlockLook.of("transport_switch"), world, d -> {
            grid.deactivate(d);
            grid.activate(d);
        });
        Device s = put(type, at(2, 0, 0));
        put(PIPE, at(3, 0, 0));
        box(at(2, 1, 0));
        box(at(3, 1, 0));
        assertEquals(List.of(at(2, 1, 0), at(3, 1, 0)), found());
        type.toggle(s);
        assertEquals(List.of(), found());
    }

    @Test void theOnesInFrontOfAnEnd() {
        put(PIPE, at(1, 0, 0));
        put(PIPE, at(2, 0, 0));
        put(PIPE, at(3, 0, 0));
        int up = 4;
        for (int x = 1; x <= 3; x++) {
            put(PipeFixture.end(List.of("extractor", "inserter", "transfer_node").get(x - 1), work::tick), at(x, 1, 0), up);
            box(at(x, 2, 0));
        }
        assertEquals(List.of(at(1, 2, 0), at(2, 2, 0), at(3, 2, 0)), found());
        box(at(1, 1, 1));                          // al lado de un extremo, no de su frente
        assertEquals(3, found().size());
    }

    @Test void aDoubleOneCountsOnceAndWaitsForItsOtherHalf() {
        put(PIPE, at(1, 0, 0));
        put(PIPE, at(2, 0, 0));
        BlockPos a = at(1, 1, 0);
        BlockPos b = at(2, 1, 0);
        pairs.put(a, List.of(b, a));
        pairs.put(b, List.of(b, a));
        box(a);
        box(b);
        assertEquals(List.of(b), found());
        assertEquals(List.of(b, a), nets.of(indexer).getFirst().cells());
        BlockPos edge = at(15, 0, -1);
        for (int x = 3; x <= 15; x++) put(PIPE, at(x, 0, 0));
        BlockPos beyond = at(16, 0, -1);
        pairs.put(edge, List.of(edge, beyond));
        pairs.put(beyond, List.of(edge, beyond));
        box(edge);
        box(beyond);
        assertEquals(List.of(b, edge), found());
        chests.onUnload(beyond.chunk());
        nets.forget();
        assertEquals(List.of(b), found());
        chests.onChunk(beyond.chunk(), false);     // sin avisar: lo que esperaba se vuelve a mirar
        assertEquals(List.of(b, edge), found());
    }

    /** Con cientos de cofres, mirar cada uno por cada tubería que lo toca se nota en el tick. */
    @Test void eachOneIsLookedAtOnce() {
        for (int x = 1; x <= 4; x++) put(PIPE, at(x, 0, 0));
        put(PIPE, at(1, 0, 1));
        put(PIPE, at(1, 1, 1));
        box(at(1, 1, 0));                          // lo tocan dos tuberías
        found();
        nets.forget();
        halvesAsked = 0;
        assertEquals(List.of(at(1, 1, 0)), found());
        assertEquals(2, halvesAsked, "una para saber si está listo y otra para sus mitades");
    }

    @Test void theLockedOnesDoNotCount() {
        put(PIPE, at(1, 0, 0));
        box(at(1, 1, 0));
        box(at(1, -1, 0));
        kinds.put(at(1, 1, 0), Kind.LOCKED);
        kinds.put(at(1, -1, 0), Kind.LOOT);
        assertEquals(List.of(), found());
    }

    /** Uno de otro plugin, por cualquiera de sus bloques. */
    @Test void theOnesOfOtherPlugins() {
        put(PIPE, at(1, 0, 0));
        BlockPos anchor = at(1, 2, 0);
        customs.put(anchor, anchor);
        customs.put(at(1, 1, 0), anchor);
        box(anchor);
        NetChests.Found f = nets.of(indexer).getFirst();
        assertEquals(anchor, f.chest());
        assertEquals(List.of(anchor, at(1, 1, 0)), f.cells());
    }

    @Test void throughABridgeOnlyIfItPointsHere() {
        put(PIPE, at(1, 0, 0));
        put(BRIDGE, at(2, 0, 0), WEST);
        put(PIPE, at(3, 0, 0));
        box(at(3, 1, 0));
        box(at(2, 1, 0));                          // al puente no se le pega nada
        assertEquals(List.of(at(3, 1, 0)), found());
        Device b = grid.at(at(2, 0, 0));
        grid.deactivate(b);
        Front.set(b, EAST);
        grid.activate(b);
        assertEquals(List.of(), found());
    }

    @Test void throughALinkOnlyIfItSendsHere() {
        put(PIPE, at(1, 0, 0));
        Device r = put(RECEIVER, at(2, 0, 0));
        Device s = put(SENDER, at(10, 0, -8));
        put(PIPE, at(11, 0, -8));
        box(at(11, 1, -8));
        assertEquals(List.of(), found());
        Links.toggle(s, r.id);
        grid.refresh(s);
        assertEquals(List.of(at(11, 1, -8)), found());
        Crossing.toggle(s, Carry.ITEM);
        assertEquals(List.of(), found(), "con los objetos apagados no llegan");
        Crossing.toggle(s, Carry.ITEM);
        Redstone.cycle(s);
        assertEquals(List.of(), found());
        world.powered = true;
        assertEquals(1, found().size());
        // al revés: el emisor está en la red del indexador
        Device out = put(SENDER, at(1, 0, 1));
        Device far = put(RECEIVER, at(20, 0, -8));
        put(PIPE, at(21, 0, -8));
        box(at(21, 1, -8));
        Links.toggle(out, far.id);
        grid.refresh(out);
        assertEquals(1, found().size());
    }

    @Test void whatArrivesFollowsTheMarksOfEachWay() {
        put(PIPE, at(1, 0, 0));
        Device r = put(RECEIVER, at(2, 0, 0));
        Device iron = put(SENDER, at(10, 0, -8));
        put(PIPE, at(11, 0, -8));
        box(at(11, 1, -8));
        box(at(1, 1, 0));
        Links.toggle(iron, r.id);
        Filter.mark(iron, 0, of(IRON_INGOT, 1), ITEMS, STACKS);
        grid.refresh(iron);
        NetChests.Found near = nets.of(indexer).getFirst();
        NetChests.Found far = nets.of(indexer).getLast();
        assertTrue(arrives(near, GOLD_INGOT));
        assertTrue(arrives(far, IRON_INGOT));
        assertFalse(arrives(far, GOLD_INGOT));
        Device gold = put(SENDER, at(12, 0, -8));  // la misma red, otras marcas
        Links.toggle(gold, r.id);
        Filter.mark(gold, 0, of(GOLD_INGOT, 1), ITEMS, STACKS);
        grid.refresh(gold);
        far = nets.of(indexer).getLast();
        assertTrue(arrives(far, IRON_INGOT) && arrives(far, GOLD_INGOT));
        assertFalse(arrives(far, STONE));
    }

    private boolean arrives(NetChests.Found f, Material m) { return nets.arrives(indexer, f, of(m, 1)); }

    /** Entre dos redes del camino: si por una no llega, puede llegar por la otra. */
    @Test void aChestBetweenTwoNetworks() {
        put(PIPE, at(1, 0, 0));
        Device r = put(RECEIVER, at(2, 0, 0));
        for (int i = 0; i < 2; i++) {
            Device s = put(SENDER, at(10, 0, -8 + 2 * i));
            put(PIPE, at(11, 0, -8 + 2 * i));
            Links.toggle(s, r.id);
            Filter.mark(s, 0, of(i == 0 ? IRON_INGOT : GOLD_INGOT, 1), ITEMS, STACKS);
            grid.refresh(s);
        }
        box(at(11, 0, -7));
        NetChests.Found f = nets.of(indexer).getFirst();
        assertEquals(1, nets.of(indexer).size());
        assertTrue(arrives(f, IRON_INGOT) && arrives(f, GOLD_INGOT));
        assertFalse(arrives(f, STONE));
    }

    @Test void theWayThereByItsChunks() {
        for (int x = 1; x <= 35; x++) put(PIPE, at(x, 0, 0));
        box(at(35, 1, 0));
        assertEquals(List.of(new ChunkKey("w", 0, 0), new ChunkKey("w", 1, 0), new ChunkKey("w", 2, 0)), nets.of(indexer).getFirst().chunks());
        BlockPos there = new BlockPos("w_nether", 100, 0, 0);
        chests.onChunk(there.chunk(), false);
        Device mine = put(PORTAL, at(1, 1, 0));
        LinkType.flip(mine);
        grid.refresh(mine);
        Device s = put(PORTAL, there);
        put(PIPE, new BlockPos("w_nether", 101, 0, 0));
        Links.toggle(s, mine.id);
        grid.refresh(s);
        box(new BlockPos("w_nether", 101, 1, 0));
        assertEquals(List.of(new ChunkKey("w", 0, 0), new ChunkKey("w_nether", 6, 0)), nets.of(indexer).getFirst().chunks());
    }

    @Test void theNearestIfThereAreTooMany() {
        for (int x = 1; x <= 5; x++) {
            put(PIPE, at(x, 0, 0));
            box(at(x, 1, 0));
        }
        assertEquals(0, nets.left(indexer));
        max = 3;
        assertEquals(List.of(at(1, 1, 0), at(2, 1, 0), at(3, 1, 0)), found());
        assertEquals(2, nets.left(indexer));
    }

    /** Lo que nadie avisa (un cofre puesto por un comando) se ve a los pocos segundos. */
    @Test void itLooksAgainNowAndThen() {
        put(PIPE, at(1, 0, 0));
        assertEquals(List.of(), found());
        chest(at(1, 1, 0));
        assertEquals(List.of(), found());
        world.now += 100;
        assertEquals(1, found().size());
    }

    @Test void theIndexerIsNoOnesDestination() {
        put(PIPE, at(1, 0, 0));
        BlockPos from = at(1, 2, 0);
        chest(from, of(IRON_INGOT, 64));
        Device out = put(PipeFixture.end("extractor", work::tick), at(1, 1, 0), 4);
        permit.ask(out);
        tick(out);
        assertEquals(64, count(from, IRON_INGOT));
        assertEquals(List.of(), moved);
    }

    /** Fase 6A: como un cofre, tocando la tubería o delante de un extremo, y una sola vez. */
    @Test void aDrawerCountsOnceWithAllItHas() {
        put(PIPE, at(1, 0, 0));
        put(PIPE, at(2, 0, 0));
        Device d = drawer(at(2, 0, 1), IRON_INGOT, 2000);
        put(PipeFixture.end("extractor", work::tick), at(1, 0, 1), EAST);
        assertEquals(List.of(d.pos), found());
        assertEquals(2000, count(d.pos, IRON_INGOT));
        grid.deactivate(d);
        stores.remove(d.pos);
        assertEquals(List.of(), found());
    }

    @Test void aDrawerThatOnlyTouchesTheIndexerDoesNotCount() {
        drawer(at(0, 1, 0), IRON_INGOT, 5);
        assertEquals(List.of(), found());
    }

    @Test void aControllerBringsItsWholeWallOnce() {
        put(PIPE, at(1, 0, 0));
        put(PIPE, at(2, 0, 0));
        put(PIPE, at(3, 0, 0));
        Device c = put(CONTROLLER, at(1, 0, 1));
        Device a = piece(at(2, 0, 1), IRON_INGOT, 5);   // también toca una tubería
        Device b = piece(at(1, 0, 2), IRON_INGOT, 7);
        assertEquals(java.util.Set.of(a.pos, b.pos), java.util.Set.copyOf(found()));
        assertEquals(2, found().size());
        assertTrue(nets.arrives(indexer, nets.of(indexer).getFirst(), of(IRON_INGOT, 1)));
        assertEquals(java.util.Set.of(a.pos, b.pos), new java.util.HashSet<>(nets.of(c).stream().map(NetChests.Found::chest).toList()));
        grid.deactivate(b);
        index.remove(b.id);
        wall.changed();
        nets.forget();
        assertEquals(List.of(a.pos), found());
    }

    @Test void anEndInFrontOfAControllerBringsItToo() {
        put(PIPE, at(1, 0, 0));
        put(CONTROLLER, at(3, 0, 0));
        Device a = piece(at(4, 0, 0), IRON_INGOT, 5);
        put(PipeFixture.end("extractor", work::tick), at(2, 0, 0), EAST);
        assertEquals(List.of(a.pos), found());
    }

    /** Uno de sus cajones también toca la red: lo que sale de la pared no puede volver a ella. */
    @Test void whatAnExtractorTakesFromAControllerDoesNotComeBack() {
        Device c = put(CONTROLLER, at(1, 0, 0));
        stores.put(c.pos, c);
        Device a = piece(at(1, 0, 1), IRON_INGOT, 200);
        Device b = piece(at(1, 1, 0), IRON_INGOT, 5);
        put(PIPE, at(3, 0, 0));
        put(PIPE, at(3, 0, 1));
        put(PIPE, at(2, 0, 1));                         // toca a «a»
        Device e = end("extractor", 2, WEST);
        for (int i = 0; i < 4; i++) tick(e);
        assertEquals(List.of(200L, 5L), List.of(a.bins.amount(0), b.bins.amount(0)));
        assertTrue(touched.isEmpty(), "ni una vuelta en balde");
        chest(at(4, 0, 0));
        end("inserter", 4, EAST);
        chest(at(5, 0, 0));
        for (int i = 0; i < 4; i++) tick(e);
        assertTrue(count(at(5, 0, 0), IRON_INGOT) > 0);
        assertEquals(205, a.bins.amount(0) + b.bins.amount(0) + count(at(5, 0, 0), IRON_INGOT));
    }
}
