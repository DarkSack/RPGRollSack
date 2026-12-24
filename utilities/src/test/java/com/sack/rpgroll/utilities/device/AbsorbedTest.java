package com.sack.rpgroll.utilities.device;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AbsorbedTest {
    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();

    @Test void whatWasSwallowedIsPassedOn() {
        byte[] inB = Absorbed.swallow(null, null, a); // a se funde en b
        assertEquals(List.of(a), Absorbed.decode(inB));
        byte[] inC = Absorbed.swallow(null, inB, b); // y b en c
        assertEquals(List.of(a, b), Absorbed.decode(inC));
        assertEquals(List.of(), Absorbed.decode(null));
        assertEquals(List.of(), Absorbed.decode(new byte[]{1, 2, 3})); // dato roto
    }

    @Test void theListHasALimitAndKeepsTheNewest() {
        List<UUID> many = Stream.generate(UUID::randomUUID).limit(Absorbed.MAX + 5).toList();
        byte[] all = null;
        for (UUID id : many) all = Absorbed.swallow(all, null, id);
        assertEquals(many.subList(5, many.size()), Absorbed.decode(all));
    }
}
