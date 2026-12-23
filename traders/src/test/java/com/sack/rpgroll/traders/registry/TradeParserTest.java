package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import com.sack.rpgroll.traders.model.Requirement;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.TradeDef;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

class TradeParserTest {

    static final String OK = """
            id: t
            direction: SELL_TO_PLAYER
            costs:
              - {item: minecraft:iron_ingot, amount: 3}
            result:
              - {item: minecraft:iron_pickaxe, amount: 1}
            price: {base: 120, min: 60, max: 240}
            """;

    @Test
    void parsesCaveGoblinIron() throws Exception {
        TradeDef t = new TradeParser().parse(TraderParserTest.yaml(
                Files.readString(Path.of("src/main/resources/trades/cave_goblin_iron.yml"))));
        assertEquals("cave_goblin_iron", t.id());
        assertEquals(Direction.SELL_TO_PLAYER, t.direction());
        assertEquals(List.of(new ItemStackDef(ItemRef.parse("minecraft:raw_iron"), 8)), t.costs());
        assertEquals(List.of(new ItemStackDef(ItemRef.parse("minecraft:emerald"), 2)), t.result());
        assertEquals(5, t.maxUses());
        assertNull(t.price());
    }

    @Test
    void validBaseParses() throws Exception {
        TradeDef t = new TradeParser().parse(TraderParserTest.yaml(OK));
        assertEquals(120, t.price().base());
        assertNull(t.price().currency());
    }

    @Test
    void seasonsAndEventsChangeThePrice() throws Exception {
        var price = new TradeParser().parse(TraderParserTest.yaml(OK.replace("max: 240",
                "max: 240, seasons: {Winter: 1.4, summer: 0.8}, events: {feria: 2}"))).price();
        assertEquals(Map.of("winter", 1.4, "summer", 0.8), price.seasons());
        assertEquals(Map.of("feria", 2.0), price.events());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "result|result:\\n  - \\{item: minecraft:iron_pickaxe, amount: 1}|result: []",
            "amount|amount: 3|amount: 0",
            "price.base|base: 120|base: .nan",
            "price.base|base: 120|base: -120",
            "price.min|min: 60|min: 300",
            "price.seasons.winter|max: 240|max: 240, seasons: \\{winter: 0}",
            "price.seasons.winter|max: 240|max: 240, seasons: \\{winter: mucho}",
            "price.events.feria|max: 240|max: 240, events: \\{feria: -1}",
            "price.seasons|max: 240|max: 240, seasons: [winter]",
            "direction|SELL_TO_PLAYER|SIDEWAYS",
    })
    void rejects(String field, String from, String to) {
        String broken = OK.replaceFirst(from, to);
        assertTrue(!broken.equals(OK), "la sustitución no cambió nada: " + from);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new TradeParser().parse(TraderParserTest.yaml(broken)));
        assertTrue(e.getMessage().contains(field), e.getMessage());
    }

    @Test
    void itemRefWithoutTypeIsVanilla() {
        assertEquals(new ItemRef("minecraft", "raw_iron"), ItemRef.parse("RAW_IRON"));
        assertEquals("item:gema_roja", ItemRef.parse("item:Gema_Roja").toString());
    }

    @Test
    void requirementsAndReputation() throws Exception {
        TradeDef t = new TradeParser().parse(TraderParserTest.yaml(OK + """
                requires: { reputation: Neutral, faction-reputation: known, permission: Vip.x, item: "traders:Sello" }
                reputation: { Gremio: -3, otro: 1.5 }
                """));
        assertEquals(new Requirement("neutral", "known", "Vip.x", ItemRef.parse("traders:sello")), t.requires());
        assertEquals(Map.of("gremio", -3.0, "otro", 1.5), t.reputation());
        TradeDef plain = new TradeParser().parse(TraderParserTest.yaml(OK));
        assertEquals(Requirement.NONE, plain.requires());
        assertEquals(Map.of(), plain.reputation());
    }

    @Test
    void pluginAndSeasons() throws Exception {
        TradeDef one = new TradeParser().parse(TraderParserTest.yaml(OK + "plugin: RPGRoll-Utilities\nrequires: {season: Winter}\n"));
        assertEquals("RPGRoll-Utilities", one.plugin());
        assertEquals(java.util.Set.of("winter"), one.requires().seasons());
        assertEquals(java.util.Set.of("autumn", "winter"), new TradeParser().parse(TraderParserTest.yaml(OK
                + "requires: {season: [autumn, Winter]}\n")).requires().seasons());
        assertNull(new TradeParser().parse(TraderParserTest.yaml(OK)).plugin());
    }

    /** Antes se aceptaba y no hacía nada: que diga qué usar en su lugar. */
    @Test
    void randomPointsToRotation() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new TradeParser().parse(TraderParserTest.yaml(OK + "kind: random\n")));
        assertTrue(e.getMessage().contains("rotation"), e.getMessage());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "requires: {hour: 3}            | requires.hour",
            "requires: {season: ''}         | requires.season",
            "requires: {season: []}         | requires.season",
            "plugin: ''                     | plugin",
            "kind: RANDOM                   | kind",
            "requires: neutral              | requires",
            "requires: {reputation: ''}     | requires.reputation",
            "reputation: {x: abc}           | reputation.x",
            "reputation: {x: .inf}          | reputation.x",
            "reputation: 5                  | reputation"})
    void rejectsBadReputation(String extra, String field) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new TradeParser().parse(TraderParserTest.yaml(OK + extra + "\n")));
        assertTrue(e.getMessage().startsWith("t: " + field + " "), e.getMessage());
    }

    /** 0 es sin límite: lo mal escrito no puede acabar siéndolo. */
    @Test
    void usesThatAreNotAWholeNumberAreRejected() throws Exception {
        for (String uses : java.util.List.of("tres", ".nan", ".inf", "0.5", "1.0e308", "-1")) {
            org.bukkit.configuration.file.YamlConfiguration c = new org.bukkit.configuration.file.YamlConfiguration();
            c.loadFromString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/trades/farmer_wheat.yml")));
            String text = c.saveToString().replaceAll("(?m)^max-uses:.*$", "");
            for (String[] at : new String[][]{{"max-uses", "\nmax-uses: " + uses},
                    {"stock.per-day", "\nstock: { scope: PLAYER, per-day: " + uses + " }"},
                    {"stock.restock.amount", "\nstock: { scope: PLAYER, restock: { every: 1h, amount: " + uses + " } }"}}) {
                org.bukkit.configuration.file.YamlConfiguration bad = new org.bukkit.configuration.file.YamlConfiguration();
                bad.loadFromString(text + at[1] + "\n");
                IllegalArgumentException e = org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                        () -> new TradeParser().parse(bad), at[0] + " " + uses);
                org.junit.jupiter.api.Assertions.assertTrue(e.getMessage().contains(at[0]), e.getMessage());
            }
        }
    }
}
