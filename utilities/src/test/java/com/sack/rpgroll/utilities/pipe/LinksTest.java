package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.pipe.Crossings.Why;
import com.sack.rpgroll.utilities.world.FakeWorld;
import com.sack.rpgroll.utilities.world.Redstone;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class LinksTest {
    final ChunkIndex index = new ChunkIndex();
    Links.Rules rules = new Links.Rules(512, Set.of("w", "w_nether"));
    final Links links = new Links(index, () -> rules, (a, b) -> a.owner.equals(b.owner));
    final FakeWorld world = new FakeWorld();
    final Set<Device> looping = new HashSet<>();
    final Crossings crossings = new Crossings(world, () -> world.now, () -> ITEMS, STACKS, links, index::all, looping::contains);

    private Device put(DeviceType t, String w, int x) {
        Device d = device(t, new BlockPos(w, x, 0, 0), OWNER);
        index.put(d);
        return d;
    }

    @Test void theWirelessOneReachesTheSameWorldAndNoFurther() {
        Device s = put(SENDER, "w", 0);
        assertEquals(Why.WORKING, links.why(s, put(RECEIVER, "w", 512).id));
        Device far = put(RECEIVER, "w", 513);
        assertEquals(Why.FAR, links.why(s, far.id));
        assertEquals(Why.FAR, links.why(s, far.pos));
        assertEquals(Why.WORLD, links.why(s, put(RECEIVER, "w_nether", 0).id));
        assertEquals(Why.WORLD, links.why(s, new BlockPos("w_nether", 0, 0, 0)));
        assertEquals(Why.WORKING, links.why(s, new BlockPos("w", 0, 0, 512)));
        rules = new Links.Rules(-1, Set.of());
        assertEquals(Why.WORKING, links.why(s, far.id));
    }

    @Test void theDimensionalOneJoinsTheWorldsOfTheList() {
        Device s = put(PORTAL, "w", 0);
        Device nether = put(PORTAL, "w_nether", 9_000_000);
        Device same = put(PORTAL, "w", 5_000);
        Device other = put(PORTAL, "arena", 0);
        for (Device d : List.of(nether, same, other)) LinkType.flip(d);
        assertEquals(List.of(Why.WORKING, Why.WORKING, Why.WORLD), List.of(links.why(s, nether.id), links.why(s, same.id), links.why(s, other.id)));
        rules = new Links.Rules(512, Set.of("w_nether"));      // el suyo ya no está
        assertEquals(Why.WORLD, links.why(s, nether.id));
    }

    @Test void whatDoesNotReceiveIsNotAReceiver() {
        Device s = put(SENDER, "w", 0);
        Device portal = put(PORTAL, "w", 3);
        assertEquals(Why.NOT_RECEIVING, links.why(put(PORTAL, "w", 1), portal.id)); // está en enviar
        LinkType.flip(portal);
        assertEquals(Why.NOT_RECEIVING, links.why(s, portal.id));                    // de otro alcance
        for (DeviceType t : List.of(SENDER, BRIDGE, PIPE)) assertEquals(Why.NOT_RECEIVING, links.why(s, put(t, "w", 5).id));
    }

    @Test void strangersAndTheOnesThatAreNotHere() {
        Device s = put(SENDER, "w", 0);
        Device foreign = device(RECEIVER, at(2, 0, 0), new UUID(0, 2));
        index.put(foreign);
        assertEquals(Why.NO_PERMISSION, links.why(s, foreign.id));
        assertEquals(Why.UNLOADED, links.why(s, UUID.randomUUID()));
        Device pending = put(RECEIVER, "w", 4);
        pending.state = DeviceState.PENDING;
        assertEquals(Why.UNLOADED, links.why(s, pending.id));
    }

    @Test void upToEight() {
        Device s = put(SENDER, "w", 0);
        assertEquals(List.of(), Links.of(s));
        for (int i = 1; i <= 8; i++) assertTrue(Links.toggle(s, put(RECEIVER, "w", i).id));
        UUID ninth = put(RECEIVER, "w", 9).id;
        assertFalse(Links.toggle(s, ninth));
        assertEquals(8, links.receivers(s).size());
        assertTrue(Links.toggle(s, Links.of(s).getFirst()));   // soltar
        assertTrue(Links.toggle(s, ninth));
        assertEquals(ninth, Links.of(s).getLast());
        for (UUID id : Links.of(s)) Links.toggle(s, id);
        assertNull(s.data("links"));
    }

    @Test void brokenDataIsNoLink() {
        Device s = put(SENDER, "w", 0);
        UUID good = new UUID(3, 4);
        for (String bad : List.of("", ",", "hola", "1-2,,x")) {
            s.data("links", bad);
            assertTrue(Links.of(s).stream().noneMatch(good::equals), bad);
        }
        s.data("links", "hola," + good + "," + good + ",");
        assertEquals(List.of(good), Links.of(s));
    }

    @Test void itSaysWhyItIsStopped() {
        Device s = put(SENDER, "w", 0);
        assertEquals(Why.NO_RECEIVERS, crossings.why(s));
        UUID gone = UUID.randomUUID();
        Links.toggle(s, gone);
        assertEquals(Why.UNLOADED, crossings.why(s));
        assertFalse(crossings.works(s));
        Device r = put(RECEIVER, "w", 5);
        assertFalse(crossings.works(r));
        Links.toggle(s, r.id);                                 // con uno que vale, funciona
        world.now += 10;
        assertEquals(Why.WORKING, crossings.why(s));
        assertTrue(crossings.works(s) && crossings.works(r));
        assertEquals(List.of(s), crossings.senders(r));
        looping.add(s);
        assertEquals(Why.LOOP, crossings.why(s));
        assertTrue(crossings.works(s));                        // lo demás pasa
        for (Carry c : List.of(Carry.ITEM, Carry.FLUID, Carry.EXPERIENCE)) Crossing.toggle(s, c);
        assertFalse(crossings.works(s));
        Crossing.toggle(s, Carry.ITEM);
        Crossing.toggle(s, Carry.ENERGY);
        assertEquals(Why.WORKING, crossings.why(s));           // sin energía no hay círculo
        Redstone.cycle(s);
        assertEquals(Why.NO_SIGNAL, crossings.why(s));
        world.now += 10;
        assertFalse(crossings.works(r));
    }
}
