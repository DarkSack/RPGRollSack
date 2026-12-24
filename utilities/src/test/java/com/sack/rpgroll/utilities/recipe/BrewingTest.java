package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.bukkit.potion.PotionType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class BrewingTest {
    private static final List<String> TYPES = Arrays.stream(PotionType.values()).map(t -> t.name().toLowerCase(Locale.ROOT)).toList();

    private final List<String> unknown = new ArrayList<>();
    private final List<UtilRecipe> all = Brewing.read(TYPES, unknown::add);
    private final Map<String, UtilRecipe> byOutput = all.stream().collect(Collectors.toMap(r -> r.output().key(), r -> r));

    @Test void everyPotionOfThisVersionIsMade() {
        assertEquals(List.of(), unknown);
        Set<String> types = new HashSet<>(TYPES);
        types.removeAll(Set.of("water", "mundane", "thick", "awkward", "luck"));
        assertEquals(types.size() * 3, all.size());
        for (String bottle : List.of("POTION", "SPLASH_POTION", "LINGERING_POTION")) {
            for (String t : types) assertTrue(byOutput.containsKey(bottle + "/" + t), bottle + "/" + t);
        }
    }

    @Test void aNewPotionIsSkippedAndTold() {
        assertEquals(3, Brewing.read(List.of("healing", "teleport", "long_teleport", "water"), unknown::add).size());
        assertEquals(List.of("teleport", "long_teleport"), unknown);
    }

    @Test void allGiveThreeAndFitInSixInputs() {
        for (UtilRecipe r : all) {
            boolean lingering = r.output().key().startsWith("LINGERING");
            assertEquals(3, r.output().amount(), r.id());
            assertTrue(r.inputs().size() <= 6, r.id());
            assertEquals(lingering ? Map.of() : Map.of("water", 1000L), r.fluidInputs(), r.id());
            assertEquals(lingering ? 1 : r.inputs().size() - 1, r.ticks(), r.id()); // un paso por ingrediente
            for (Part p : r.inputs()) if (!PotionKeys.is(p.key())) assertNotNull(Material.getMaterial(p.key()), p.key());
        }
        // Ninguna gasta lo mismo que otra: en automático no habría forma de saber cuál se quiere
        assertEquals(all.size(), all.stream().map(RecipesConfig::keys).distinct().count());
    }

    @Test void someByHand() {
        assertEquals(List.of(new Part("GLASS_BOTTLE", 3), new Part("NETHER_WART", 1), new Part("GOLDEN_CARROT", 1),
                new Part("FERMENTED_SPIDER_EYE", 1), new Part("REDSTONE", 1), new Part("GUNPOWDER", 1)),
                byOutput.get("SPLASH_POTION/long_invisibility").inputs());
        assertEquals(List.of(new Part("GLASS_BOTTLE", 3), new Part("FERMENTED_SPIDER_EYE", 1)), byOutput.get("POTION/weakness").inputs());
        assertEquals(List.of(new Part("GLASS_BOTTLE", 3), new Part("NETHER_WART", 1), new Part("GLISTERING_MELON_SLICE", 1),
                new Part("FERMENTED_SPIDER_EYE", 1), new Part("GLOWSTONE_DUST", 1)), byOutput.get("POTION/strong_harming").inputs());
        assertEquals(List.of(new Part("SPLASH_POTION/healing", 3), new Part("DRAGON_BREATH", 1)),
                byOutput.get("LINGERING_POTION/healing").inputs());
    }
}
