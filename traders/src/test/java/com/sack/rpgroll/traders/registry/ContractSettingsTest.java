package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.contract.ContractDef;
import com.sack.rpgroll.traders.contract.ContractType;
import com.sack.rpgroll.traders.contract.Goal;
import com.sack.rpgroll.traders.contract.Slot;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

class ContractSettingsTest {

    final List<String> problems = new ArrayList<>();

    ContractSettings parse(String yaml) throws Exception {
        return ContractSettings.parse(TraderParserTest.yaml(yaml), problems::add);
    }

    /** Una plantilla con esas claves y una variante {@code v}; siempre hay otra buena al lado. */
    static String template(String keys, String variant) {
        return """
                weights: { common: 60, rare: 10 }
                boards: { b: { templates: [buena, t] } }
                templates:
                  buena: { type: DELIVERY, duration: 1h, variants: { v: { name: n, item: wheat, amount: 1, reward: { money: 1 } } } }
                  t: { %s, variants: { v: { %s } } }
                """.formatted(keys, variant);
    }

    ContractDef one(String keys, String variant) throws Exception {
        ContractDef c = parse(template(keys, variant)).contract("t_v").orElse(null);
        assertEquals(List.of(), problems);
        return c;
    }

    @Test
    void theBundledFileLoadsCleanly() throws Exception {
        ContractSettings s = parse(Files.readString(Path.of("src/main/resources/contracts.yml")));
        assertEquals(List.of(), problems);
        assertEquals(3, s.maxActive());
        assertEquals(0.5, s.failureShare());
        assertEquals(50, s.rerollPrice());
        assertEquals(2, s.rerollsPerDay());
        assertNull(s.rerollCurrency());
        assertEquals(60, s.weights().get("common"));
        assertEquals(List.of("campo", "mina", "cocina", "caza"), List.copyOf(s.boards().keySet()));
        ContractDef wheat = s.contract("cosecha_trigo_32").orElseThrow();
        assertEquals("traders_cosecha_trigo_32", wheat.questId());
        assertEquals(new Goal("HARVEST_CROP", Map.of("crop", "WHEAT"), null, 32), wheat.goal());
        assertEquals(30, wheat.reward().money());
        assertEquals(Map.of("farmer", 8.0), wheat.reward().reputation());
        assertEquals(Duration.ofHours(24), wheat.duration());
        assertEquals(Slot.DAILY, wheat.slot());
    }

    @Test
    void aFullTemplate() throws Exception {
        ContractDef c = one("type: delivery, title: '&aSaco', icon: bread, slot: weekly, rarity: Rare, duration: 2d,"
                        + " cooldown: 3d, requires: { reputation: { Gremio: Neutral }, permission: a.b }",
                "name: Trigo, item: wheat, amount: 32, reward: { money: 5, currency: gemas,"
                        + " items: [{ item: 'item:gema', amount: 2 }], reputation: { Farmer: 8, otro: -1 } }");
        assertEquals(ContractType.DELIVERY, c.type());
        assertEquals(new Goal(null, Map.of(), ItemRef.parse("minecraft:wheat"), 32), c.goal());
        assertEquals("&aSaco", c.title());
        assertEquals("Trigo", c.name());
        assertEquals(Material.BREAD, c.icon());
        assertEquals(Slot.WEEKLY, c.slot());
        assertEquals("rare", c.rarity());
        assertEquals(Duration.ofDays(3), c.cooldown());
        assertEquals(Map.of("gremio", "neutral"), c.levels());
        assertEquals("a.b", c.permission());
        assertEquals("gemas", c.reward().currency());
        assertEquals(List.of(new ItemStackDef(ItemRef.parse("item:gema"), 2)), c.reward().items());
        assertEquals(Map.of("farmer", 8.0, "otro", -1.0), c.reward().reputation());
    }

    @Test
    void theTemplateRewardIsForTheVariantsWithoutTheirOwn() throws Exception {
        ContractSettings s = parse("""
                templates:
                  t:
                    type: DELIVERY
                    duration: 1h
                    reward: { money: 7 }
                    variants:
                      a: { name: a, item: wheat, amount: 1 }
                      b: { name: b, item: wheat, amount: 2, reward: { money: 9 } }
                """);
        assertEquals(7, s.contract("t_a").orElseThrow().reward().money());
        assertEquals(9, s.contract("t_b").orElseThrow().reward().money());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "HUNT    | entity: zombie                             | KILL_ENTITY     | {entity=ZOMBIE}",
            "HUNT    | mob: Rata                                  | KILL_RPG_MOB    | {mob=rata}",
            "CRAFT   | item: bread                                | CRAFT_ITEM      | {item=minecraft:bread}",
            "COOK    | item: 'item:guiso'                         | COOK_ITEM       | {item=item:guiso}",
            "FARM    | crop: carrots                              | HARVEST_CROP    | {crop=CARROTS}",
            "FARM    | crop: 'rpgcooking:Tomato'                  | HARVEST_CROP    | {crop=rpgcooking:tomato}",
            "GATHER  | item: raw_iron                             | COLLECT_ITEM    | {material=RAW_IRON}",
            "DUNGEON | dungeon: Cripta                            | CLEAR_DUNGEON   | {dungeon=cripta}",
            "DUNGEON | dungeon: any                               | CLEAR_DUNGEON   | {}",
            "EXPLORE | region: ruinas                             | DISCOVER_REGION | {region=ruinas}"})
    void goals(String type, String keys, String objective, String params) throws Exception {
        Goal g = one("type: " + type + ", duration: 1h", "name: n, amount: 4, reward: { money: 1 }, " + keys).goal();
        assertEquals(objective, g.objective());
        assertEquals(params, g.params().toString());
        assertEquals(type.equals("EXPLORE") ? 1 : 4, g.amount());
        assertNull(g.item());
    }

    @Test
    void exploringAPlace() throws Exception {
        Goal g = one("type: EXPLORE, duration: 1h",
                "name: n, reward: { money: 1 }, world: world, x: 10, y: 64, z: -3.5, radius: 8").goal();
        assertEquals("REACH_LOCATION", g.objective());
        assertEquals(Map.of("world", "world", "x", "10.0", "y", "64.0", "z", "-3.5", "radius", "8.0"), g.params());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "type: NADA, duration: 1h         | name: n, amount: 1, reward: {money: 1}                            | templates.t.type",
            "duration: 1h                     | name: n, amount: 1, item: wheat, reward: {money: 1}               | templates.t.type",
            "type: DELIVERY                   | name: n, amount: 1, item: wheat, reward: {money: 1}               | templates.t.duration",
            "type: DELIVERY, duration: 59s    | name: n, amount: 1, item: wheat, reward: {money: 1}               | templates.t.duration",
            "type: DELIVERY, duration: 1h, cooldown: x | name: n, amount: 1, item: wheat, reward: {money: 1}      | templates.t.cooldown",
            "type: DELIVERY, duration: 1h, slot: x     | name: n, amount: 1, item: wheat, reward: {money: 1}      | templates.t.slot",
            "type: DELIVERY, duration: 1h, icon: nope  | name: n, amount: 1, item: wheat, reward: {money: 1}      | templates.t.icon",
            "type: DELIVERY, duration: 1h, requires: {nivel: x} | name: n, amount: 1, item: wheat, reward: {money: 1} | templates.t.requires.nivel",
            "type: DELIVERY, duration: 1h, requires: {reputation: neutral} | name: n, amount: 1, item: wheat, reward: {money: 1} | templates.t.requires.reputation",
            "type: DELIVERY, duration: 1h     | amount: 1, item: wheat, reward: {money: 1}                        | templates.t.variants.v.name",
            "type: DELIVERY, duration: 1h     | name: n, amount: 0, item: wheat, reward: {money: 1}               | templates.t.variants.v.amount",
            "type: DELIVERY, duration: 1h     | name: n, amount: 1, reward: {money: 1}                            | templates.t.variants.v.item",
            "type: DELIVERY, duration: 1h     | name: n, amount: 1, item: whaet, reward: {money: 1}               | templates.t.variants.v.item",
            "type: HUNT, duration: 1h         | name: n, amount: 1, entity: zombie, mob: x, reward: {money: 1}    | templates.t.variants.v",
            "type: HUNT, duration: 1h         | name: n, amount: 1, reward: {money: 1}                            | templates.t.variants.v",
            "type: HUNT, duration: 1h         | name: n, amount: 1, entity: zombi, reward: {money: 1}             | templates.t.variants.v.entity",
            "type: FARM, duration: 1h         | name: n, amount: 1, crop: trigo, reward: {money: 1}               | templates.t.variants.v.crop",
            "type: DUNGEON, duration: 1h      | name: n, amount: 1, reward: {money: 1}                            | templates.t.variants.v.dungeon",
            "type: GATHER, duration: 1h       | name: n, amount: 1, item: 'item:gema', reward: {money: 1}         | templates.t.variants.v.item",
            "type: EXPLORE, duration: 1h      | name: n, reward: {money: 1}, world: w, x: 1, y: 2, z: 3           | templates.t.variants.v.radius",
            "type: EXPLORE, duration: 1h      | name: n, reward: {money: 1}, region: r, world: w                  | templates.t.variants.v",
            "type: DELIVERY, duration: 1h     | name: n, amount: 1, item: wheat                                   | templates.t.variants.v.reward",
            "type: DELIVERY, duration: 1h     | name: n, amount: 1, item: wheat, reward: {money: 0}               | templates.t.variants.v.reward",
            "type: DELIVERY, duration: 1h     | name: n, amount: 1, item: wheat, reward: {money: -1}              | templates.t.variants.v.reward.money",
            "type: DELIVERY, duration: 1h     | name: n, amount: 1, item: wheat, reward: {money: .inf}            | templates.t.variants.v.reward.money",
            "type: DELIVERY, duration: 1h     | name: n, amount: 1, item: wheat, reward: {items: [{amount: 1}]}   | templates.t.variants.v.reward",
            "type: DELIVERY, duration: 1h     | name: n, amount: 1, item: wheat, reward: {reputation: {a: x}}     | templates.t.variants.v.reward"})
    void skipsWhatIsBrokenAndLoadsTheRest(String keys, String variant, String path) throws Exception {
        ContractSettings s = parse(template(keys, variant));
        assertTrue(s.contract("buena_v").isPresent());
        assertTrue(s.contract("t_v").isEmpty());
        assertTrue(problems.getFirst().startsWith("contracts.yml: " + path), problems.toString());
    }

    @Test
    void aTemplateWithoutVariants() throws Exception {
        parse("templates: { t: { type: DELIVERY, duration: 1h } }");
        assertTrue(problems.getFirst().startsWith("contracts.yml: templates.t.variants"), problems.toString());
    }

    /** Quests usa el id de ruta en su YAML: ni puntos ni espacios ni mayúsculas. */
    @Test
    void ids() throws Exception {
        String v = "{ name: n, item: wheat, amount: 1, reward: { money: 1 } }";
        ContractSettings s = parse("""
                templates:
                  "a b": { type: DELIVERY, duration: 1h, variants: { v: %1$s } }
                  a: { type: DELIVERY, duration: 1h, variants: { b_c: %1$s, "ñ": %1$s } }
                  a_b: { type: DELIVERY, duration: 1h, variants: { c: %1$s, d: %1$s } }
                """.formatted(v));
        assertEquals(List.of("a_b_c", "a_b_d"), s.contracts().stream().map(ContractDef::id).toList());
        assertEquals("a", s.contract("a_b_c").orElseThrow().template());
        assertEquals(3, problems.size(), problems.toString());
    }

    @Test
    void boards() throws Exception {
        ContractSettings s = parse("""
                boards:
                  campo: { name: "&6Campo", daily: 9, weekly: 2, special-chance: 0.5, templates: [T, no_hay] }
                  malo: { daily: -1, templates: [t] }
                  raro: { special-chance: 2, templates: [t] }
                templates:
                  t: { type: DELIVERY, duration: 1h, variants: { v: { name: n, item: wheat, amount: 1, reward: { money: 1 } } } }
                """);
        // Caben siete por fila en el menú.
        assertEquals(Map.of("campo", new BoardDef("campo", "&6Campo", 7, 2, 0.5, List.of("t"))), s.boards());
        assertEquals(3, problems.size(), problems.toString());
    }

    @Test
    void aRarityWithoutWeightIsTold() throws Exception {
        ContractSettings s = parse(template("type: DELIVERY, duration: 1h, rarity: mitica",
                "name: n, amount: 1, item: wheat, reward: {money: 1}"));
        assertTrue(s.contract("t_v").isPresent());
        assertTrue(problems.getFirst().contains("mitica"), problems.toString());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"max-active: 0 | max-active", "max-active: 8 | max-active",
            "failure-share: 1.1 | failure-share", "failure-share: -1 | failure-share",
            "reroll: {price: -1} | reroll.price", "reroll: {price: .nan} | reroll.price",
            "reroll: {per-day: -1} | reroll.per-day", "weights: {common: -1} | weights.common"})
    void aBrokenGeneralSettingRejectsTheFile(String yaml, String path) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> parse(yaml));
        assertTrue(e.getMessage().startsWith("contracts.yml: " + path), e.getMessage());
    }

    @Test
    void anEmptyFileHasNoBoards() throws Exception {
        ContractSettings s = parse("");
        assertEquals(Map.of(), s.boards());
        assertEquals(3, s.maxActive());
    }
}
