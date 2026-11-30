package com.sack.rpgroll.structures.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoreLinesTest {

    private static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    @Test
    void shortLineStaysTheSameComponent() {
        Component line = Component.text("Deja en la mesa todo", NamedTextColor.GRAY);
        assertSame(line, LoreLines.wrap(line).get(0));
    }

    @Test
    void longLineIsSplitEvenlyAndKeepsItsColor() {
        Component line = Component.text("Clic izquierdo: deposita uno. Clic derecho: todo lo que lleves",
                NamedTextColor.GRAY);

        List<Component> lines = LoreLines.wrap(line);

        assertEquals(2, lines.size());
        int longest = lines.stream().mapToInt(l -> plain(l).length()).max().orElseThrow();
        int shortest = lines.stream().mapToInt(l -> plain(l).length()).min().orElseThrow();
        assertTrue(longest <= LoreLines.MAX && longest - shortest <= 8, lines.toString());
        for (Component l : lines) {
            assertEquals(NamedTextColor.GRAY, l.children().isEmpty() ? l.color() : l.children().get(0).color(),
                    l.toString());
        }
        assertEquals("Clic izquierdo: deposita uno. Clic derecho: todo lo que lleves",
                String.join(" ", lines.stream().map(LoreLinesTest::plain).toList()));
    }

    @Test
    void secondColorCarriesToTheNextLine() {
        Component line = Component.text("Se devuelve al dueño de la obra el ", NamedTextColor.GRAY)
                .append(Component.text("50% de lo que no se gastó en la obra", NamedTextColor.YELLOW));

        List<Component> lines = LoreLines.wrap(line);

        Component last = lines.get(lines.size() - 1);
        Component first = last.children().isEmpty() ? last : last.children().get(0);
        assertEquals(NamedTextColor.YELLOW, first.color(), lines.toString());
    }
}
