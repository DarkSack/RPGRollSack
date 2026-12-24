package com.sack.rpgroll.magic.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.List;
import java.util.Map;

class ChatFormatsTest {

    @Test
    void whatIsNotUnderstoodIsRejected() {
        for (String id : List.of("../oro", "_oro", "a.b", "", " ")) {
            assertThrows(IllegalArgumentException.class, () -> ChatFormats.id(id), id);
        }
        for (Executable wrong : List.<Executable>of(
                () -> ChatFormats.material("no existe"), () -> ChatFormats.color("turquesa"),
                () -> ChatFormats.reagent("BONE,mucho"), () -> ChatFormats.reagent("BONE,0"),
                () -> ChatFormats.params("speed 1.2"), () -> ChatFormats.params("speed=1,=2"),
                () -> ChatFormats.fractions("elf=mucho"), () -> ChatFormats.fractions("elf=NaN"),
                () -> ChatFormats.idOrNone("fireball"::equals).apply("no_existe"))) {
            assertThrows(IllegalArgumentException.class, wrong);
        }
    }

    @Test
    void valuesComeOutAsTheFilesWriteThem() {
        assertEquals("rayo_de_luna", ChatFormats.id(" Rayo de luna "));
        assertEquals("BLAZE_ROD", ChatFormats.material("blaze rod"));
        assertEquals("LIGHT_PURPLE", ChatFormats.color("light purple"));
        assertEquals(Map.entry("BONE", 3), ChatFormats.reagent("bone, 3"));
        assertEquals(Map.entry("BONE", 1), ChatFormats.reagent("bone"));
        assertEquals(Map.of("speed", "1.2", "max-distance", "25"), ChatFormats.params("speed=1.2, max-distance=25"));
        assertEquals(Map.of("elf", 0.25, "demon", -0.2), ChatFormats.fractions("Elf=0.25,demon=-0.2"));
        assertEquals("fireball", ChatFormats.idOrNone("fireball"::equals).apply(" Fireball "));
    }

    /** Los textos de antes pedían escribir «ninguno»; un lang/ viejo lo sigue pidiendo. */
    @Test
    void optionalFieldsCanBeEmptied() {
        for (String none : List.of("", "ninguno", "Ninguna")) {
            assertNull(ChatFormats.orNone(none), none);
            assertNull(ChatFormats.idOrNone(id -> false).apply(none), none);
        }
        assertEquals(Map.of(), ChatFormats.params(""));
        assertEquals(Map.of(), ChatFormats.fractions(""));
    }

    @Test
    void stepsDoNotDriftOrGoBelowTheMinimum() {
        double value = 0;
        for (int i = 0; i < 3; i++) {
            value = ChatFormats.step(value, 0.1, 0);
        }
        assertEquals(0.3, value);
        assertEquals(0.1, ChatFormats.step(0.1, -0.1, 0.1));
    }
}
