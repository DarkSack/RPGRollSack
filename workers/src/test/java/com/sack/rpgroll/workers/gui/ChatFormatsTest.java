package com.sack.rpgroll.workers.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

class ChatFormatsTest {

    @Test
    void whatIsNotUnderstoodIsRejected() {
        for (String id : List.of("../oro", "_oro", "a.b", "", " ")) {
            assertThrows(IllegalArgumentException.class, () -> ChatFormats.id(id), id);
        }
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.material("no existe"));
        for (String entity : List.of("DRAGONCITO", "ITEM", "PLAYER")) {
            assertThrows(IllegalArgumentException.class, () -> ChatFormats.entity(entity), entity);
        }
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.integer("1.5"));
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.text("  "));
    }

    @Test
    void valuesComeOutAsTheFilesWriteThem() {
        assertEquals("polvo_de_estrella", ChatFormats.id(" Polvo de estrella "));
        assertEquals("GOLD_INGOT", ChatFormats.material("gold ingot"));
        assertEquals("IRON_GOLEM", ChatFormats.entity("iron golem"));
        assertEquals(-3, ChatFormats.integer(" -3 "));
        assertEquals(Set.of("mining_speed", "otra"), ChatFormats.ids("Mining_Speed, ,otra"));
        assertEquals(Set.of(), ChatFormats.ids(""));
    }

    @Test
    void stepsDoNotDriftOrGoBelowTheMinimum() {
        double value = 0;
        for (int i = 0; i < 3; i++) {
            value = ChatFormats.step(value, 0.1, 0);
        }
        assertEquals(0.3, value);
        assertEquals(0.1, ChatFormats.step(0.1, -0.1, 0.1));
        assertEquals(0, ChatFormats.step(0.5, -1, 0));
    }
}
