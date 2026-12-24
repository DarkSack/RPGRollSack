package com.sack.rpgroll.items.gui;

import com.sack.rpgroll.items.core.ArmorTrimDef;
import com.sack.rpgroll.items.core.ItemAction;
import com.sack.rpgroll.items.core.ItemEffectDef;
import com.sack.rpgroll.items.core.SocketDefinition;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChatFormatsTest {

    private static final Predicate<String> ANY = id -> true;

    private static void rejects(Function<String, ?> parser, String... lines) {
        for (String line : lines) {
            assertThrows(IllegalArgumentException.class, () -> parser.apply(line), line);
        }
    }

    @Test
    void theShapeSurvivesTheChat() {
        assertEquals(List.of(" I ", " I ", " S "), ChatFormats.shape("_I_|_I_|_S_"));
        // Lo que llega de « I | I | S », como lo pedía antes: una columna, que es la misma receta.
        assertEquals(List.of("I", "I", "S"), ChatFormats.shape("I | I | S"));
        rejects(ChatFormats::shape, "II|I", "IIII", "_|_", "", "I|I|I|I", "I||I");
    }

    @Test
    void everyLetterOfTheShapeNeedsItsIngredient() {
        List<String> shape = List.of(" I ", " S ");
        assertEquals(Map.of("I", "IRON_INGOT", "S", "item:Vara"),
                ChatFormats.shapeKey("I=iron_ingot, S=item:Vara", shape, "Vara"::equals));
        rejects(line -> ChatFormats.shapeKey(line, shape, "Vara"::equals), "I=IRON_INGOT", "I=IRON_INGOT,S",
                "I=IRON_INGOT,S=STICK,X=STICK", "I=IRON_INGOT,S=palito", "I=IRON_INGOT,S=item:otra");
    }

    @Test
    void ingredientsAreFromOneToNine() {
        assertEquals(List.of("STICK", "item:gema"), ChatFormats.ingredients("stick, item:gema", ANY));
        rejects(line -> ChatFormats.ingredients(line, ANY), "", "STICK,nada", "STICK,".repeat(10));
    }

    @Test
    void aMessageKeepsAllItsWords() {
        assertEquals(new ItemAction("MESSAGE", Map.of("value", "&aHola a todos", "x", "1")),
                ChatFormats.action("message value=&aHola a todos x=1", "MESSAGE"::equals));
        rejects(line -> ChatFormats.action(line, "MESSAGE"::equals), "MENSAJE value=x", "MESSAGE hola", "");
    }

    @Test
    void numbersHaveLimits() {
        assertEquals(Map.entry("damage", -2.5), ChatFormats.stat("Damage -2.5"));
        rejects(ChatFormats::stat, "damage", "damage NaN", "damage mucho", "a.b 1", "damage 1 2");
        assertEquals(Map.entry(2, 100.0), ChatFormats.upgrade("2 100"));
        assertEquals(Map.entry(1, 0.0), ChatFormats.upgrade("1"));
        rejects(ChatFormats::upgrade, "0 5", "1 -5", "1 NaN", "uno", "1 2 3", "");
        assertEquals(Map.entry("SHARPNESS", 3), ChatFormats.enchantment("sharpness 3", ANY));
        rejects(line -> ChatFormats.enchantment(line, "sharpness"::equals), "filo 3", "sharpness 0", "sharpness 300",
                "sharpness");
        assertEquals(500, ChatFormats.cooldown("500ms"));
        assertEquals(10_000, ChatFormats.cooldown("10"));
        rejects(ChatFormats::cooldown, "mucho", "-5s", "", "99999999999999999999s");
        assertEquals(0.3, ChatFormats.step(ChatFormats.step(0.1, 0.1), 0.1));
    }

    @Test
    void effectsSayYesInTheThreeLanguages() {
        for (String yes : List.of("si", "SÍ", "yes", "sim")) {
            assertEquals(new ItemEffectDef("SPEED", 1, true), ChatFormats.effect("speed 1 " + yes, ANY));
        }
        assertEquals(new ItemEffectDef("SPEED", 0, false), ChatFormats.effect("SPEED 0 no", ANY));
        rejects(line -> ChatFormats.effect(line, "speed"::equals), "speed 1 quizá", "veloz 1 si", "speed -1 si",
                "speed 1");
    }

    @Test
    void socketsAndData() {
        assertEquals(new SocketDefinition("s1", List.of("FIRE", "GENERIC")), ChatFormats.socket("s1 FIRE, GENERIC"));
        for (String any : List.of("s1", "s1 cualquiera", "s1 any", "s1 qualquer")) {
            assertEquals(new SocketDefinition("s1", List.of()), ChatFormats.socket(any));
        }
        assertEquals(Map.entry("clave", "un valor"), ChatFormats.data("clave un valor"));
        rejects(ChatFormats::data, "clave", "a.b valor", "");
        assertEquals("Hoja Dorada", ChatFormats.skin("oro Hoja Dorada golden_sword", m -> true).displayName());
        rejects(line -> ChatFormats.skin(line, m -> true), "oro golden_sword", "oro Hoja espada");
        rejects(line -> ChatFormats.skin(line, m -> false), "oro Hoja WATER");
    }

    @Test
    void whatCanBeCleared() {
        for (String line : List.of("", " ", "borrar")) {
            assertNull(ChatFormats.color(line));
            assertNull(ChatFormats.texture(line));
            assertNull(ChatFormats.trim(line, ANY, ANY));
        }
        assertEquals("#FF0000", ChatFormats.color("#FF0000"));
        rejects(ChatFormats::color, "rojo", "FFFFFFF", "-1");
        assertEquals(new ArmorTrimDef("REDSTONE", "COAST"), ChatFormats.trim("redstone coast", ANY, ANY));
        rejects(line -> ChatFormats.trim(line, id -> false, ANY), "queso coast", "coast");
        String texture = Base64.getEncoder().encodeToString(
                "{\"url\":\"http://textures.minecraft.net/texture/a\"}".getBytes(StandardCharsets.UTF_8));
        assertEquals(texture, ChatFormats.texture(texture));
        rejects(ChatFormats::texture, "Notch", "aG9sYQ==");
    }
}
