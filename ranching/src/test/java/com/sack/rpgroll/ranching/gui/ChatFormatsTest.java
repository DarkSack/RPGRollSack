package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.ranching.core.genetics.GeneMutation;
import com.sack.rpgroll.ranching.core.genetics.MutationEffectType;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChatFormatsTest {

    private static void rejects(Function<String, ?> parser, String... lines) {
        for (String line : lines) {
            assertThrows(IllegalArgumentException.class, () -> parser.apply(line), line);
        }
    }

    @Test
    void anIdIsAlsoAFileName() {
        assertEquals("vaca_lechera", ChatFormats.id(" Vaca lechera "));
        rejects(ChatFormats::id, "", "../x", "a.b", "_oculta");
        rejects(ChatFormats::text, "", "  ");
    }

    @Test
    void onlyWhatExists() {
        assertEquals("cow", ChatFormats.known(" Cow ", "cow"::equals));
        assertEquals(Set.of("cow"), ChatFormats.knownList("COW,, cow", "cow"::equals));
        assertEquals(Set.of(), ChatFormats.knownList("", "cow"::equals));
        rejects(line -> ChatFormats.known(line, "cow"::equals), "vaca", "");
        rejects(line -> ChatFormats.knownList(line, "cow"::equals), "cow,vaca");
    }

    @Test
    void aSpeciesIsALivingBeingThatCanAppear() {
        assertEquals("CHICKEN", ChatFormats.entity("chicken"));
        rejects(ChatFormats::entity, "gallina", "ARROW", "PLAYER", "");
        assertEquals("WHEAT", ChatFormats.icon("wheat", material -> true));
        rejects(line -> ChatFormats.icon(line, material -> false), "WATER");
        rejects(line -> ChatFormats.icon(line, material -> true), "trigo");
    }

    @Test
    void theProductionIsReadWholeOrNotAtAll() {
        assertEquals(Map.of("milk", 3.0, "leather", 0.5), ChatFormats.production("Milk=3, leather = 0.5"));
        assertEquals(Map.of(), ChatFormats.production(""));
        rejects(ChatFormats::production, "milk=3,leather", "milk=mucho", "milk=-1", "milk=NaN", "a.b=1", "=2");
    }

    @Test
    void aMutationHasItsFiveParts() {
        assertEquals(new GeneMutation("albino", "Albino", MutationEffectType.MULTIPLY, 1.5, 0.05),
                ChatFormats.mutation("albino; Albino; multiply; 1.5; 0.05"));
        rejects(ChatFormats::mutation, "albino;Albino;MULTIPLY;1.5", "a;A;DOBLE;1;0.1", "a;A;MULTIPLY;x;0.1",
                "a;A;MULTIPLY;1;5", "a;A;MULTIPLY;NaN;0.1", ";A;MULTIPLY;1;0.1");
    }

    @Test
    void numbers() {
        assertEquals(0, ChatFormats.modelData(""));
        assertEquals(200001, ChatFormats.modelData("200001"));
        rejects(ChatFormats::modelData, "-1", "doce");
        assertEquals(0.3, ChatFormats.step(ChatFormats.step(0.1, 0.1), 0.1));
    }
}
