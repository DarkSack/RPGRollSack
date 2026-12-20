package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
        assertEquals(List.of("cave_goblin_iron", "cave_goblin_gems"), t.tradeIds());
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
}
