package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.machine.Turn.Held;
import com.sack.rpgroll.utilities.machine.Turn.Mode;
import com.sack.rpgroll.utilities.machine.Turn.Phase;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class TurnTest {
    private final Map<String, String> data = new HashMap<>();
    private final DeviceView d = mock(DeviceView.class);

    TurnTest() {
        when(d.data(anyString())).thenAnswer(i -> data.get(i.<String>getArgument(0)));
        doAnswer(i -> i.getArgument(1) == null ? data.remove(i.<String>getArgument(0)) : data.put(i.getArgument(0), i.getArgument(1))).when(d).data(anyString(), any());
    }

    @Test void itIsWrittenAndReadBack() {
        Held h = new Held(UUID.randomUUID(), UUID.randomUUID(), Phase.HELD, "crusher/raw|iron", 3, 2, 99);
        Turn.set(d, h);
        assertEquals(Optional.of(h), Turn.of(d));
        assertEquals(h, Turn.held(d));
        assertFalse(Turn.open(d));
        Held asked = new Held(h.processor(), h.order(), Phase.ASKED, "", 0, 0, 1);
        Turn.set(d, asked);
        assertEquals(Optional.of(asked), Turn.of(d));
        assertNull(Turn.held(d));
        Turn.set(d, null);
        assertTrue(Turn.open(d) && data.isEmpty());
    }

    @Test void whatMakesNoSenseIsNoTurn() {
        for (String raw : new String[] {"", "HELD", "HELD|a|b|1|2|3|x", "NADA|" + UUID.randomUUID() + "|" + UUID.randomUUID() + "|1|2|3|x"}) {
            data.put("order", raw);
            assertTrue(Turn.open(d), raw);
            assertNull(Turn.held(d));
        }
    }

    @Test void itsOwnerChooses() {
        assertEquals(Mode.SHARE, Turn.mode(d));
        Turn.cycle(d, 1);
        assertEquals(Mode.FREE_ONLY, Turn.mode(d));
        Turn.cycle(d, 1);
        assertEquals(Mode.NO, Turn.mode(d));
        Turn.cycle(d, 1);
        assertTrue(data.isEmpty(), "de fábrica no ocupa nada");
        Turn.cycle(d, -1);
        assertEquals(Mode.NO, Turn.mode(d));
        data.put("orders", "otra");
        assertEquals(Mode.SHARE, Turn.mode(d));
    }
}
