package com.sack.rpgroll.fishing.gui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sack.rpgroll.fishing.core.WaterType;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.List;
import java.util.Map;
import java.util.Set;

class ChatFormatsTest {

    @Test
    void whatIsNotUnderstoodIsRejected() {
        for (String id : List.of("../oro", "_oro", "a.b", "", " ")) {
            assertThrows(IllegalArgumentException.class, () -> ChatFormats.id(id), id);
        }
        for (Executable wrong : List.<Executable>of(
                () -> ChatFormats.material("no existe"), () -> ChatFormats.reward("BONE,mucho"),
                () -> ChatFormats.reward("BONE,0"), () -> ChatFormats.enums(WaterType.class).apply("river,charco"),
                () -> ChatFormats.range("3"), () -> ChatFormats.range("5 2"), () -> ChatFormats.range("-1 2"),
                () -> ChatFormats.range("1 NaN"), () -> ChatFormats.range("uno dos"),
                () -> ChatFormats.idOrNone("golden_lure"::equals).apply("no_existe"))) {
            assertThrows(IllegalArgumentException.class, wrong);
        }
    }

    @Test
    void valuesComeOutAsTheFilesWriteThem() {
        assertEquals("rayo_de_luna", ChatFormats.id(" Rayo de luna "));
        assertEquals("BLAZE_ROD", ChatFormats.material("blaze rod"));
        assertEquals(Map.entry("BONE", 3), ChatFormats.reward("bone, 3"));
        assertEquals(Map.entry("BONE", 1), ChatFormats.reward("bone"));
        assertEquals(Set.of("river", "frozen_ocean"), ChatFormats.biomes("minecraft:river, Frozen ocean,"));
        assertEquals(Set.of(WaterType.RIVER, WaterType.DEEP_OCEAN),
                ChatFormats.enums(WaterType.class).apply("river, deep ocean"));
        assertArrayEquals(new double[] { 0.5, 2 }, ChatFormats.range(" 0.5  2 "));
        assertEquals("golden_lure", ChatFormats.idOrNone("golden_lure"::equals).apply(" Golden_Lure "));
    }

    /** Los textos de antes pedían escribir «ninguno», «none» o «nenhum»; un lang/ viejo lo sigue pidiendo. */
    @Test
    void optionalFieldsCanBeEmptied() {
        for (String none : List.of("", "ninguno", "Ninguna", "none", "nenhum")) {
            assertNull(ChatFormats.orNone(none), none);
            assertNull(ChatFormats.idOrNone(id -> false).apply(none), none);
        }
        assertEquals(Set.of(), ChatFormats.words(""));
        assertEquals(Set.of(), ChatFormats.enums(WaterType.class).apply(""));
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
