package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.item.OwnItemDef;
import com.sack.rpgroll.traders.item.OwnItemDef.Loot;
import com.sack.rpgroll.traders.item.OwnItemDef.RecipeDef;
import com.sack.rpgroll.traders.item.OwnKind;
import com.sack.rpgroll.traders.model.ItemRef;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

class OwnItemSettingsTest {

    final List<String> problems = new ArrayList<>();

    Map<String, OwnItemDef> parse(String yaml) throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString(yaml);
        return OwnItemSettings.parse(c, m -> m != Material.WATER, m -> m != Material.PAPER, problems::add).items();
    }

    @Test
    void theBundledOneLoads() {
        Map<String, OwnItemDef> items = OwnItemSettings.parse(YamlConfiguration.loadConfiguration(
                new File("src/main/resources/items.yml")), m -> true, m -> true, problems::add).items();
        assertEquals(List.of(), problems);
        assertTrue(items.keySet().containsAll(Set.of("moneda_cobre", "moneda_plata", "moneda_oro", "sello_gremio", "cupon",
                "mapa", "bolsa", "catalogo")), items.keySet().toString());
        assertEquals(0.20, items.get("cupon").discount());
        assertEquals(Set.of("uncommon", "rare", "epic", "legendary"), items.get("mapa").rarities());
        OwnItemDef bag = items.get("bolsa");
        assertEquals(2, bag.rolls());
        assertEquals(new Loot(ItemRef.parse("experience_bottle"), 2, 4, 40), bag.loot().getFirst());
        assertEquals(new RecipeDef(List.of("TP", "PB"),
                Map.of('T', Material.INK_SAC, 'P', Material.PAPER, 'B', Material.BOOK), 1), items.get("catalogo").recipe());
        Set<String> boards = YamlConfiguration.loadConfiguration(new File("src/main/resources/contracts.yml"))
                .getConfigurationSection("boards").getKeys(false);
        assertEquals(boards, items.values().stream().filter(d -> d.kind() == OwnKind.BOARD).map(OwnItemDef::board)
                .collect(java.util.stream.Collectors.toSet()));
        assertEquals(Material.CAMPFIRE, items.get("campamento").material());
        assertEquals(OwnKind.PLAIN, items.get("moneda_oro").kind());
        assertNull(items.get("moneda_oro").recipe());
    }

    @Test
    void withoutItemsThereIsNothing() throws Exception {
        assertEquals(Map.of(), parse(""));
        assertEquals(List.of(), problems);
    }

    /** Lo roto se salta diciendo dónde, y lo demás sigue. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "x: { kind: OTRO, material: PAPER } | items.x.kind",
            "x: { kind: PLAIN, material: NADA } | items.x.material",
            "x: { kind: PLAIN } | items.x.material",
            "x: { kind: PLAIN, material: WATER } | items.x.material",
            "Equis: { kind: PLAIN, material: PAPER } | items.Equis",
            "contrato: { kind: PLAIN, material: PAPER } | items.contrato",
            "x: { kind: COUPON, material: PAPER } | items.x.discount",
            "x: { kind: COUPON, material: PAPER, discount: 1 } | items.x.discount",
            "x: { kind: COUPON, material: PAPER, discount: .nan } | items.x.discount",
            "x: { kind: BAG, material: PAPER } | items.x.loot",
            "x: { kind: BAG, material: PAPER, rolls: 10, loot: [{ item: bread }] } | items.x.rolls",
            "x: { kind: BAG, material: PAPER, rolls: 0, loot: [{ item: bread }] } | items.x.rolls",
            "x: { kind: BAG, material: PAPER, loot: [{ item: bread, min: 3, max: 2 }] } | items.x.loot[1]",
            "x: { kind: BAG, material: PAPER, loot: [{ item: bread, min: 0 }] } | items.x.loot[1]",
            "x: { kind: BAG, material: PAPER, loot: [{ item: bread, weight: 0 }] } | items.x.loot[1]",
            "x: { kind: BAG, material: PAPER, loot: [{ item: bread }, { min: 1 }] } | items.x.loot[2]",
            "x: { kind: BAG, material: PAPER, loot: [{ item: 'a:' }] } | items.x.loot[1]",
            "x: { kind: BOARD, material: LECTERN } | items.x.board",
            "x: { kind: BOARD, material: PAPER, board: campo } | items.x.material",
            "x: { kind: POST, material: PAPER } | items.x.material",
            "x: { kind: CHEST, material: CHEST } | items.x.material",
            "x: { kind: CAMP, material: PAPER } | items.x.material",
            "x: { kind: COMPASS, material: PAPER } | items.x.material",
            "x: { kind: PLAIN, material: PAPER, recipe: { shape: [AB], keys: { A: PAPER } } } | items.x.recipe",
            "x: { kind: PLAIN, material: PAPER, recipe: { shape: [AA, A], keys: { A: PAPER } } } | items.x.recipe",
            "x: { kind: PLAIN, material: PAPER, recipe: { shape: [AAAA], keys: { A: PAPER } } } | items.x.recipe",
            "x: { kind: PLAIN, material: PAPER, recipe: { shape: [A, A, A, A], keys: { A: PAPER } } } | items.x.recipe",
            "x: { kind: PLAIN, material: PAPER, recipe: { shape: ['  '], keys: { A: PAPER } } } | items.x.recipe",
            "x: { kind: PLAIN, material: PAPER, recipe: { shape: [A], keys: { A: NADA } } } | items.x.recipe",
            "x: { kind: PLAIN, material: PAPER, recipe: { shape: [A], keys: { A: PAPER }, amount: 65 } } | items.x.recipe"})
    void theBrokenOneIsSkippedSayingWhere(String item, String where) throws Exception {
        assertEquals(Set.of("bueno"), parse("items:\n  " + item + "\n  bueno: { kind: PLAIN, material: PAPER }\n").keySet());
        assertEquals(1, problems.size(), problems.toString());
        assertTrue(problems.getFirst().startsWith("items.yml: " + where + " "), problems.getFirst());
    }

    @Test
    void theDefaults() throws Exception {
        OwnItemDef bag = parse("items: { x: { kind: BAG, material: paper, loot: [{ item: bread }] } }").get("x");
        assertEquals(new Loot(ItemRef.parse("bread"), 1, 1, 1), bag.loot().getFirst());
        assertEquals(1, bag.rolls());
        assertEquals("x", bag.name());
    }
}
