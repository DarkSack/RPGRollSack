package com.sack.rpgroll.mobs.overhaul.variant;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanillaEntityCatalogTest {

    private static VanillaEntityCatalog catalog() {
        return parse("""
                creeper: {support: variants}
                giant: {support: excluded, reason: "No aparece solo"}
                wither: {support: cosmetic}
                """);
    }

    private static VanillaEntityCatalog parse(String text) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(text);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return VanillaEntityCatalog.parse(config);
    }

    @Test
    void unknownIsExcluded() {
        assertEquals(EntitySupport.EXCLUDED, catalog().support("NEW_MOB"));
        assertEquals(EntitySupport.VARIANTS, catalog().support("CREEPER"));
        assertEquals(EntitySupport.COSMETIC, catalog().support("wither"));
    }

    @Test
    void unclassifiedListsMissing() {
        assertEquals(List.of("NEW_MOB"), catalog().unclassified(List.of("CREEPER", "NEW_MOB")));
    }

    @Test
    void readsReason() {
        assertEquals("No aparece solo", catalog().reason("GIANT"));
    }

    @Test
    void protectDefaultsToTamedAndNamed() {
        assertTrue(catalog().protects("TAMED"));
        assertTrue(catalog().protects("NAMED"));
        assertTrue(VanillaEntityCatalog.empty().protects("TAMED"));
    }

    @Test
    void protectCanBeChanged() {
        assertFalse(parse("protect: []").protects("TAMED"));
        assertTrue(parse("protect: [named]").protects("NAMED"));
        assertFalse(parse("protect: [named]").protects("TAMED"));
    }

    @Test
    void ranchingIsProtectedUnlessTheFileSaysOtherwise() {
        assertTrue(catalog().protectRanching());
        assertTrue(VanillaEntityCatalog.empty().protectRanching());
        assertFalse(parse("protect-ranching: false").protectRanching());
        assertEquals(1, parse("protect-ranching: true\ncow: {support: variants}").size());
    }

    @Test
    void protectIsNotAnEntityType() {
        assertEquals(1, parse("protect: [TAMED]\ncow: {support: variants}").size());
    }
}
