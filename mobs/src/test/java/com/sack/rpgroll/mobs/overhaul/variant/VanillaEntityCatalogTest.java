package com.sack.rpgroll.mobs.overhaul.variant;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VanillaEntityCatalogTest {

    private static VanillaEntityCatalog catalog() {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString("""
                    creeper: {support: variants}
                    giant: {support: excluded, reason: "No aparece solo"}
                    wither: {support: cosmetic}
                    """);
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
}
