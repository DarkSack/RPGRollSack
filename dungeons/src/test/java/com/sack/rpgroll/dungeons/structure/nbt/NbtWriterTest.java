package com.sack.rpgroll.dungeons.structure.nbt;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NbtWriterTest {

    @Test
    void roundTripsNestedCompound() throws Exception {
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put("d", List.of(1, 2));
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("a", 1);
        root.put("b", "x");
        root.put("c", inner);

        assertEquals(root, NbtTestReader.read(NbtWriter.gzip(root)));
    }

    @Test
    void emptyListIsWritten() throws Exception {
        Map<String, Object> root = Map.of("l", List.of());

        assertEquals(List.of(), NbtTestReader.read(NbtWriter.gzip(root)).get("l"));
    }

    @Test
    void rejectsUnsupportedType() {
        assertThrows(IllegalArgumentException.class, () -> NbtWriter.gzip(Map.of("f", 1.5)));
    }
}
