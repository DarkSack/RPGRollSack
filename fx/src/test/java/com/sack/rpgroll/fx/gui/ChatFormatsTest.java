package com.sack.rpgroll.fx.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.fx.core.EffectStep;
import com.sack.rpgroll.fx.core.EffectStepType;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ChatFormatsTest {

    @Test
    void aStepKeepsItsParams() {
        assertEquals(new EffectStep(EffectStepType.PARTICLE, 5, Map.of("particle", "FLAME", "radius", "1.5")),
                ChatFormats.step(" particle 5  particle=flame, radius=1.5 "));
        assertEquals(new EffectStep(EffectStepType.LIGHTNING, 0, Map.of()), ChatFormats.step("LIGHTNING 0"));
    }

    /** Antes la segunda parte se perdía: un degradado se quedaba en un color y un texto, a medias. */
    @Test
    void aCommaCanBePartOfTheValue() {
        assertEquals(Map.of("particle", "DUST", "color", "#FFD27A,#FF5A1F", "size", "1.0"),
                ChatFormats.step("PARTICLE 0 particle=DUST,color=#FFD27A,#FF5A1F,size=1.0").params());
        assertEquals(Map.of("title", "&cCorre, que viene", "subtitle", "x = 3"),
                ChatFormats.step("TITLE 0 title=&cCorre, que viene,subtitle=x = 3").params());
    }

    @ParameterizedTest
    @CsvSource({ "'', editor.add_step_invalid_format", "SOUND, editor.add_step_invalid_format",
            "HUMO 0, editor.add_step_invalid_type", "SOUND x, editor.add_step_invalid_delay",
            "SOUND -5, editor.add_step_invalid_delay", "SOUND 99999999999, editor.add_step_invalid_delay",
            "PARTICLE 0 FLAME, browser.invalid_value", "PARTICLE 0 particle=LLAMAS, browser.invalid_value",
            "PARTICLE 0 delay=3, browser.invalid_value" })
    void whatDoesNotMakeSenseIsRejected(String line, String key) {
        assertEquals(key, assertThrows(ChatFormats.Invalid.class, () -> ChatFormats.step(line)).getMessage());
    }

    @Test
    void anIdIsAFileName() {
        assertEquals("mi_efecto", ChatFormats.id(" Mi Efecto "));
        assertEquals("año_nuevo-2", ChatFormats.id("Año nuevo-2"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "../fuera", "a/b", "a\\b", "_ejemplo", "fin.yml" })
    void anIdThatWouldNotLoadIsRejected(String line) {
        assertThrows(ChatFormats.Invalid.class, () -> ChatFormats.id(line));
    }

    @Test
    void aBadValueIsExplainedAndChangesNothing() {
        LangManager lang = mock(LangManager.class);
        Player player = mock(Player.class);
        List<String> created = new ArrayList<>();

        ChatFormats.read(player, lang, "../fuera", ChatFormats::id, created::add);
        verify(lang).send(player, "browser.invalid_value", "value", "../fuera");
        assertEquals(List.of(), created);

        ChatFormats.read(player, lang, "chispas", ChatFormats::id, created::add);
        assertEquals(List.of("chispas"), created);
    }

    @Test
    void theTitleNameHasNoColors() {
        assertEquals("Aura: Quemadura", ChatFormats.plain("&6Aura: Quemadura"));
    }
}
