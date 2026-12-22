package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sack.rpgroll.traders.model.BodyDef;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.StockScope;
import com.sack.rpgroll.traders.model.TalkDef;
import com.sack.rpgroll.traders.model.TraderDef;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

class TraderParserTest {

    static YamlConfiguration yaml(String text) throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString(text);
        return c;
    }

    @Test
    void parsesCaveGoblin() throws Exception {
        TraderDef t = new TraderParser().parse(
                yaml(Files.readString(Path.of("src/main/resources/traders/cave_goblin.yml"))));
        assertEquals("cave_goblin", t.id());
        assertEquals(StockScope.PLAYER, t.stock().scope());
        assertEquals(Duration.ofMinutes(120), t.stock().restock().every());
        assertEquals(List.of("cave_goblin_iron", "cave_goblin_gems", "cave_goblin_scrap"), t.tradeIds());
    }

    @Test
    void durations() {
        assertEquals(Duration.ofSeconds(30), TraderParser.duration("30s"));
        assertEquals(Duration.ofMinutes(60), TraderParser.duration("60m"));
        assertEquals(Duration.ofHours(2), TraderParser.duration("2h"));
        assertEquals(Duration.ofDays(1), TraderParser.duration("1d"));
        assertThrows(IllegalArgumentException.class, () -> TraderParser.duration("0m"));
        assertThrows(IllegalArgumentException.class, () -> TraderParser.duration("ten"));
    }

    @Test
    void theBoard() throws Exception {
        assertEquals("campo", new TraderParser().parse(yaml("id: x\nboard: Campo\n")).board());
        assertEquals(null, new TraderParser().parse(yaml("id: x\nboard: ''\n")).board());
        assertEquals(null, new TraderParser().parse(yaml("id: x\n")).board());
    }

    @Test
    void theIcon() throws Exception {
        assertEquals(ItemRef.parse("minecraft:anvil"), new TraderParser().parse(yaml("id: x\nicon: Anvil\n")).icon());
        assertEquals(null, new TraderParser().parse(yaml("id: x\n")).icon());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new TraderParser().parse(yaml("id: x\nicon: ''\n")));
        assertTrue(e.getMessage().startsWith("x: icon "), e.getMessage());
    }

    @Test
    void theTalk() throws Exception {
        TraderDef t = new TraderParser().parse(yaml("id: x\ntalk: [{ ask: '¿Qué tal?', say: [Bien, Mal] }, { ask: b, say: c }]\n"));
        assertEquals(List.of(new TalkDef("¿Qué tal?", List.of("Bien", "Mal")), new TalkDef("b", List.of("c"))), t.talk());
        assertEquals(List.of(), new TraderParser().parse(yaml("id: x\n")).talk());
    }

    @Test
    void aBadTalkNamesTheField() {
        for (String talk : List.of("[{ say: [a] }]", "[{ ask: ' ', say: [a] }]", "[{ ask: a }]", "[{ ask: a, say: [] }]", "hola",
                "[hola]", "[" + "{ ask: a, say: [a] }, ".repeat(8) + "]")) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                    () -> new TraderParser().parse(yaml("id: x\ntalk: " + talk + "\n")), talk);
            assertEquals(true, e.getMessage().startsWith("x: talk"), e.getMessage());
        }
    }

    @Test
    void missingIdIsRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new TraderParser().parse(yaml("display-name: x\ntrades: [a]\n")));
        assertEquals(true, e.getMessage().contains("id"));
    }

    @Test
    void bodyByBiome() throws Exception {
        TraderDef t = new TraderParser().parse(yaml("""
                id: x
                body: "mobs:veta"
                body-by-biome:
                  Desert: "mobs:arena"
                  "otro:selva": "villager:mason"
                """));
        assertEquals(new BodyDef(BodyDef.Kind.MOBS, "arena"), t.bodyAt("minecraft:desert"));
        assertEquals(new BodyDef(BodyDef.Kind.VILLAGER, "mason"), t.bodyAt("otro:selva"));
        assertEquals(new BodyDef(BodyDef.Kind.MOBS, "veta"), t.bodyAt("minecraft:plains"));
        for (String bad : List.of("desert: nada", "desert: 'npc:juan'", "'de sierto': 'mobs:x'")) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                    () -> new TraderParser().parse(yaml("id: x\nbody-by-biome: { " + bad + " }\n")), bad);
            assertTrue(e.getMessage().contains("body-by-biome.de"), e.getMessage());
        }
        assertThrows(IllegalArgumentException.class,
                () -> new TraderParser().parse(yaml("id: x\nbody-by-biome: mobs:x\n")));
    }

    @Test
    void enabledUnlessItSaysNo() throws Exception {
        assertTrue(new TraderParser().parse(yaml("id: x\n")).enabled());
        assertFalse(new TraderParser().parse(yaml("id: x\nenabled: false\n")).enabled());
        assertThrows(IllegalArgumentException.class, () -> new TraderParser().parse(yaml("id: x\nenabled: quizás\n")));
    }
}
