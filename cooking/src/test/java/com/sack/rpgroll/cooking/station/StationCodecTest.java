package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.StationKind;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StationCodecTest {

    private final StationCodec<String> codec = new StationCodec<>(
            items -> String.join(",", items.stream().map(i -> i == null ? "" : i).toList()).getBytes(),
            bytes -> {
                List<String> out = new ArrayList<>();
                for (String item : new String(bytes).split(",", -1)) {
                    out.add(item.isEmpty() ? null : item);
                }
                return out;
            });

    @Test
    void roundTrip() {
        UUID owner = UUID.randomUUID();
        UUID friend = UUID.randomUUID();
        StationState<String> state = new StationState<>(StationKind.OVEN, owner);
        state.water(7);
        state.milk(3);
        state.fuel(812);
        state.lastTick(123_456_789_012L);
        state.utensil("tray worn");
        state.output(0, "bran");
        state.output(8, "loaf");
        state.running(new Running<>("cake", friend, new Hand(31.5, 1.25, 1.15), List.of("egg", "milk"), List.of("sponge"), 800, 421, Heat.MEDIUM));
        state.add(new Order<>("cake", friend, new Hand(-4, 1, 1), List.of(List.of("a", "b"), List.of("c"))));
        state.add(new Order<>(Order.REFUND, owner, Hand.NONE, List.of(List.of("d"))));

        StationCodec.Saved<String> back = codec.read(codec.write(state, 3));
        StationState<String> read = back.state();
        assertEquals(3, back.facing());
        assertEquals(StationKind.OVEN, read.kind());
        assertEquals(owner, read.owner());
        assertEquals(List.of(7, 3, 812), List.of(read.water(), read.milk(), read.fuel()));
        assertEquals(state.lastTick(), read.lastTick());
        assertEquals("tray worn", read.utensil());
        assertEquals(state.outputs(), read.outputs());
        assertEquals(state.running(), read.running());
        assertEquals(state.queue(), read.queue());
        assertArrayEquals(codec.write(state, 3), codec.write(read, 3));
    }

    /** Una despensa con su gente y un pedido a medias. */
    @Test
    void remembersThePantryAndItsOrders() {
        StationState<String> state = new StationState<>(StationKind.PANTRY, new UUID(1, 2));
        state.access(StationState.Access.PUBLIC);
        state.trust(new UUID(3, 4), "Leo");
        Chain<String> chain = new Chain<>(new UUID(5, 6), new UUID(1, 2), "loaf", 2, List.of(
                new Chain.Step("flour", Hand.NONE, 3, List.of(java.util.Map.of(ItemRef.parse("minecraft:wheat"), 2))),
                new Chain.Step("loaf", new Hand(9, 1.5, 1), 2, List.of())), List.of(new Chain.Spot(-1, 60, 9)), List.of("bran"), true);
        state.add(chain);
        state.output(26, "salt");
        StationState<String> read = codec.read(codec.write(state, 1)).state();
        assertEquals(StationState.Access.PUBLIC, read.access());
        assertEquals(java.util.Map.of(new UUID(3, 4), "Leo"), read.trusted());
        assertEquals("salt", read.outputs().get(26));
        assertArrayEquals(codec.write(state, 1), codec.write(read, 1));
        assertEquals(List.of("bran"), read.chains().getFirst().pool());
        assertTrue(read.chains().getFirst().closing());
        assertEquals(java.util.Map.of(ItemRef.parse("minecraft:wheat"), 2), read.chains().getFirst().steps().getFirst().left().getFirst());
    }

    @Test
    void batchesRememberWhoseTheyAre() {
        Ticket ticket = new Ticket(new UUID(5, 6), -3, 64, 12);
        StationState<String> state = new StationState<>(StationKind.OVEN, new UUID(1, 2));
        state.running(new Running<>("cake", null, Hand.NONE, List.of("egg"), List.of("sponge"), 800, 1, Heat.LOW, ticket));
        state.add(new Order<>("cake", new UUID(1, 2), Hand.NONE, List.of(List.of("egg")), ticket));
        StationState<String> read = codec.read(codec.write(state, 1)).state();
        assertEquals(ticket, read.running().ticket());
        assertEquals(ticket, read.queue().getFirst().ticket());
    }

    /** Una estación de la 0.5.0, con una tanda en marcha y otra en la cola. */
    @Test
    void readsTheOnesFromBeforeTheCooks() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeByte(1);
        out.writeByte(2);
        out.writeUTF("oven");
        out.writeLong(0);
        out.writeLong(7);
        for (int number : new int[]{1, 2, 3}) {
            out.writeInt(number);
        }
        out.writeLong(99);
        out.writeBoolean(true);
        out.writeUTF("cake");
        out.writeInt(800);
        out.writeInt(421);
        out.writeUTF("MEDIUM");
        out.writeInt(1);
        out.writeInt(1);
        out.writeInt(1);
        out.writeUTF("loaf");
        out.writeLong(0);
        out.writeLong(8);
        out.writeInt(1);
        out.writeInt(2);
        byte[] items = ("bran" + ",".repeat(StationState.OUTPUTS) + "tray,egg,sponge,flour,salt").getBytes();
        out.writeInt(items.length);
        out.write(items);

        StationState<String> state = codec.read(bytes.toByteArray()).state();
        assertEquals(new Running<>("cake", null, Hand.NONE, List.of("egg"), List.of("sponge"), 800, 421, Heat.MEDIUM), state.running());
        assertEquals(List.of(new Order<>("loaf", new UUID(0, 8), Hand.NONE, List.of(List.of("flour", "salt")))), state.queue());
        assertEquals("tray", state.utensil());
        assertEquals("bran", state.outputs().getFirst());
        assertEquals(state.running(), codec.read(codec.write(state, 2)).state().running());
    }

    @Test
    void emptyStation() {
        StationState<String> read = codec.read(codec.write(new StationState<>(StationKind.POT, new UUID(1, 2)), 0)).state();
        assertNull(read.running());
        assertNull(read.utensil());
        assertEquals(0, read.queue().size());
    }

    @Test
    void unknownVersionOrStationIsNotRead() {
        byte[] bytes = codec.write(new StationState<>(StationKind.POT, new UUID(1, 2)), 0);
        bytes[4] = 'x'; // «pot» pasa a «xot»
        assertNull(codec.read(bytes).state());
        bytes[0] = StationCodec.VERSION + 1;
        assertNull(codec.read(bytes).state());
        assertNull(codec.read(new byte[0]).state());
    }
}
