package com.sack.rpgroll.economy.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import java.util.List;

class ChatFormatsTest {

    @Test
    void whatIsNotUnderstoodIsRejected() {
        for (String id : List.of("../oro", "_oro", "a.b", "", " ")) {
            assertThrows(IllegalArgumentException.class, () -> ChatFormats.id(id), id);
        }
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.material("no existe"));
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.color("dorado"));
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.color("#12"));
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.text("  "));
    }

    @Test
    void valuesComeOutAsTheFilesWriteThem() {
        assertEquals("polvo_de_estrella", ChatFormats.id(" Polvo de estrella "));
        assertEquals("IRON_INGOT", ChatFormats.productId("iron ingot"));
        assertEquals("GOLD_INGOT", ChatFormats.material("gold ingot"));
        assertEquals("DARK_RED", ChatFormats.color("dark red"));
        assertEquals("#ffaa00", ChatFormats.color("#ffaa00"));
        assertEquals(List.of("farming", "WHEAT"), ChatFormats.list("farming, ,WHEAT"));
        assertNull(ChatFormats.optional("ninguno"));
        assertNull(ChatFormats.optional("default"));
        assertNull(ChatFormats.optional(""));
        assertEquals("economy.vip", ChatFormats.optional("economy.vip"));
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
