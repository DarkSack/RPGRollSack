package com.sack.rpgroll.cooking.crop;

import com.sack.rpgroll.cooking.crop.Climate.Damp;
import com.sack.rpgroll.cooking.crop.Climate.Heat;
import com.sack.rpgroll.cooking.plan.Bundled;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeedFinderTest {

    private int found;

    private Set<String> from(Material block, Climate climate, String biome) {
        Set<String> out = new TreeSet<>();
        Random random = new Random(1);
        found = 0;
        for (int i = 0; i < 20_000; i++) {
            SeedFinder.find(Bundled.get().crops(), block, climate, biome, random).ifPresent(crop -> {
                out.add(crop.id());
                found++;
            });
        }
        return out;
    }

    @Test
    void eachClimateHasItsSeeds() {
        Climate plains = new Climate(Heat.TEMPERATE, Damp.NORMAL);
        Climate savanna = new Climate(Heat.WARM, Damp.DRY);
        assertEquals(Set.of("tomato", "onion", "corn", "bean", "cilantro"), from(Material.SHORT_GRASS, plains, "plains"));
        assertEquals(0.1, found / 20_000.0, 0.01);
        assertTrue(from(Material.FERN, plains, "birch_forest").containsAll(Set.of("garlic", "strawberry")));
        assertEquals(Set.of("chili", "basil", "oregano"), from(Material.SHORT_GRASS, savanna, "savanna"));
        assertEquals(Set.of("peppercorn", "cinnamon"), from(Material.JUNGLE_LEAVES, new Climate(Heat.WARM, Damp.HUMID), "jungle"));
        assertEquals(Set.of("lemon"), from(Material.ACACIA_LEAVES, savanna, "savanna"));
        assertEquals(Set.of("olive"), from(Material.DARK_OAK_LEAVES, plains, "dark_forest"));
        assertEquals(Set.of(), from(Material.STONE, plains, "plains"));
    }
}
