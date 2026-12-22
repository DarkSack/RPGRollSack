package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.StationKind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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
        state.running(new Running<>("cake", List.of("egg", "milk"), List.of("sponge"), 800, 421, Heat.MEDIUM));
        state.add(new Order<>("cake", friend, List.of(List.of("a", "b"), List.of("c"))));
        state.add(new Order<>(Order.REFUND, owner, List.of(List.of("d"))));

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
        bytes[0] = 2;
        assertNull(codec.read(bytes).state());
        assertNull(codec.read(new byte[0]).state());
    }
}
