package com.sack.rpgroll.traps.item;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoreLinesTest {

    @Test
    void shortLinesStayAsTheyAre() {
        assertEquals(List.of("&7Muerde a quien lo pisa y lo deja", "&7clavado tres segundos."),
                LoreLines.wrap("&7Muerde a quien lo pisa y lo deja\n&7clavado tres segundos."));
    }

    @Test
    void longLineIsSplitEvenlyAndKeepsItsColor() {
        List<String> lines = LoreLines.wrap(
                "&7Colócala en el suelo para armarla; Mayús + clic derecho con un bloque la camufla.");

        assertEquals(3, lines.size());
        for (String line : lines) {
            assertTrue(line.startsWith("&7"), line);
            assertTrue(LoreLines.visible(line) <= LoreLines.MAX, line);
        }
        assertEquals("Colócala en el suelo para armarla; Mayús + clic derecho con un bloque la camufla.",
                String.join(" ", lines).replace("&7", ""));
    }

    @Test
    void linesComeOutEven() {
        List<String> lines = LoreLines.wrap(
                "&7Colócala en el suelo para armarla; Mayús + clic derecho con un bloque la camufla.");

        int longest = lines.stream().mapToInt(LoreLines::visible).max().orElseThrow();
        int shortest = lines.stream().mapToInt(LoreLines::visible).min().orElseThrow();
        assertTrue(longest - shortest <= 8, lines.toString());
    }

    @Test
    void noOrphanWordAtTheEnd() {
        List<String> lines = LoreLines.wrap("&7Golpean como si fueras tú: experiencia y botín de jugador mientras estés conectado.");

        int shortest = lines.stream().mapToInt(LoreLines::visible).min().orElseThrow();
        assertTrue(shortest >= 20, lines.toString());
    }

    @Test
    void colorCodesDoNotCountAsWidth() {
        assertEquals(1, LoreLines.wrap("&7&lUna línea con códigos &e&lque no ocupan sitio").size());
    }

    @Test
    void textWithoutColorStaysWithoutColor() {
        List<String> lines = LoreLines.wrap("Lanza pociones que no dañan, pero ralentizan y debilitan al objetivo.");

        assertEquals(2, lines.size());
        assertTrue(lines.get(1).startsWith("ralentizan") || !lines.get(1).startsWith("&"), lines.toString());
    }
}
