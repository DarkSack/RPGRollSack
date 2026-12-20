package com.sack.rpgroll.traders.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.model.ItemRef;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.Optional;

class ItemMatcherTest {

    final ItemMatcher matcher = new ItemMatcher(new ItemFactory((ref, amount) -> Optional.empty()));

    @Test
    void plainEmeraldMatches() {
        assertTrue(matcher.matches(Stacks.plain(Material.EMERALD, 3), ItemRef.parse("minecraft:emerald")));
        assertFalse(matcher.matches(Stacks.plain(Material.DIAMOND, 3), ItemRef.parse("minecraft:emerald")));
    }

    @Test
    void renamedEmeraldDoesNotMatch() {
        assertFalse(matcher.matches(Stacks.renamed(Material.EMERALD, 1), ItemRef.parse("emerald")));
    }

    @Test
    void itemsGemOnEmeraldDoesNotMatchVanilla() {
        assertFalse(matcher.matches(Stacks.rpgItem(Material.EMERALD, "gema_verde", 1), ItemRef.parse("emerald")));
    }

    @Test
    void itemsIdMatchesByPdc() {
        assertTrue(matcher.matches(Stacks.rpgItem(Material.EMERALD, "gema_verde", 1), ItemRef.parse("item:gema_verde")));
        assertFalse(matcher.matches(Stacks.rpgItem(Material.EMERALD, "gema_roja", 1), ItemRef.parse("item:gema_verde")));
        assertFalse(matcher.matches(Stacks.plain(Material.EMERALD, 1), ItemRef.parse("item:gema_verde")));
    }

    /** La marca manda: cambiar su nombre, su material o su dibujo en items.yml no deja sin valor los ya repartidos. */
    @Test
    void ownItemsMatchByTheirMark() {
        ItemRef gold = ItemRef.parse("traders:moneda_oro");
        assertTrue(matcher.matches(Stacks.own(Material.GOLD_NUGGET, "moneda_oro", 1), gold));
        assertTrue(matcher.matches(Stacks.own(Material.SUNFLOWER, "moneda_oro", 1), gold));
        assertFalse(matcher.matches(Stacks.own(Material.GOLD_NUGGET, "moneda_cobre", 1), gold));
        assertFalse(matcher.matches(Stacks.plain(Material.GOLD_NUGGET, 1), gold));
        assertFalse(matcher.matches(Stacks.own(Material.GOLD_NUGGET, "moneda_oro", 1), ItemRef.parse("gold_nugget")));
        assertEquals(Optional.of(gold), ItemMatcher.ref(Stacks.own(Material.GOLD_NUGGET, "moneda_oro", 1)));
    }

    @Test
    void otherTypesCompareWithASample() {
        ItemMatcher withSample = new ItemMatcher(new ItemFactory((ref, amount) ->
                Optional.of(Stacks.rpgItem(Material.PAPER, "x", amount))));
        assertTrue(withSample.matches(Stacks.rpgItem(Material.PAPER, "x", 5), ItemRef.parse("mueble:silla")));
        assertFalse(withSample.matches(Stacks.plain(Material.PAPER, 5), ItemRef.parse("mueble:silla")));
        assertFalse(matcher.matches(Stacks.plain(Material.PAPER, 5), ItemRef.parse("mueble:silla")));
    }

    @Test
    void nullAndAirNeverMatch() {
        assertFalse(matcher.matches(null, ItemRef.parse("emerald")));
        assertFalse(matcher.matches(Stacks.plain(Material.AIR, 0), ItemRef.parse("air")));
    }
}
