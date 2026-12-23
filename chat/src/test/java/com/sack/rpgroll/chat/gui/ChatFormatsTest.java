package com.sack.rpgroll.chat.gui;

import com.sack.rpgroll.common.lang.LangManager;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Lo que se escribe por chat en los editores: se entiende o se avisa, nunca se guarda algo que no vale. */
class ChatFormatsTest {

    @Test
    void aBadValueIsReportedAndChangesNothing() {
        LangManager lang = mock(LangManager.class);
        Player player = mock(Player.class);
        List<String> saved = new ArrayList<>();

        ChatFormats.read(player, lang, "ROJITO", ChatFormats::color, saved::add);
        assertEquals(List.of(), saved);
        verify(lang).send(player, "gui.invalid_value", "value", "ROJITO");

        ChatFormats.read(player, lang, " gold ", ChatFormats::color, saved::add);
        assertEquals(List.of("GOLD"), saved);
    }

    /** _reference_full.yml documenta el color como nombre o hex. */
    @Test
    void aColorIsANameOrACode() {
        assertEquals("DARK_RED", ChatFormats.color("dark_red"));
        assertEquals("#54DAF4", ChatFormats.color("#54daf4"));
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.color("#54daf"));
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.color("54daf4"));
        assertEquals(0x54DAF4, ChatFormats.colorOrNull("#54DAF4").value());
    }

    @Test
    void anIdIsAlsoAFileName() {
        assertEquals("canal_de_élite", ChatFormats.id(" Canal de Élite "));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "  ", "../config", "a/b", "_oculto", "local.yml", "&6vip" })
    void anIdThatWouldNotLoadIsRejected(String id) {
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.id(id));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", " ", "ninguno", "Ninguna", "none", "NENHUM", "nenhuma" })
    void theseWordsLeaveAFieldEmpty(String word) {
        assertEquals("", ChatFormats.optional(word));
        assertEquals(List.of(), ChatFormats.list(word));
        assertEquals("", ChatFormats.sound(word));
    }

    @Test
    void aListIgnoresTheBlanks() {
        assertEquals("rpg.vip", ChatFormats.optional(" rpg.vip "));
        assertEquals(List.of("elfo", "medio elfo"), ChatFormats.list("elfo, medio elfo,,"));
    }

    /** Un formato sin {message} deja el canal mudo. */
    @Test
    void aFormatCarriesTheMessage() {
        assertEquals("&7{player}: {message}", ChatFormats.format("&7{player}: {message}"));
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.format("&7{player}:"));
    }

    @Test
    void theObfuscationIsASingleCharacter() {
        assertEquals('#', ChatFormats.character(" # "));
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.character("🔥"));
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.character("ab"));
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.character(" "));
    }
}
