package com.sack.rpgroll.cooking.chef;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.Specialty;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlocksTest {

    private final ContentRegistry content = Bundled.get();
    private final Unlocks unlocks = new Unlocks(content, ChefRulesTest.RULES);
    private final Chef chef = new Chef();

    private Recipe recipe(String id) {
        return content.recipe(id).orElseThrow();
    }

    private boolean open(String id) {
        return unlocks.open(recipe(id), chef, false);
    }

    private void cook(String id, int quality) {
        chef.cooked(id, quality, 0, 20);
    }

    private boolean edible(Recipe r) {
        return content.item(r.output()).map(CookItem::kind).filter(k -> k.edible()).isPresent();
    }

    @Test
    void aBeginnerKnowsEveryPreparationAndFortyDishes() {
        Set<Boolean> preparations = content.recipes().stream().filter(r -> !edible(r)).map(r -> unlocks.open(r, chef, false)).collect(Collectors.toSet());
        assertEquals(Set.of(true), preparations);
        assertEquals(40, content.recipes().stream().filter(r -> edible(r) && r.unlock() == null
                && !r.id().equals("garden_salad") && !r.id().equals("golden_cider")).count(), 2);
    }

    @Test
    void levelDishAndChallenge() {
        assertFalse(open("ribs"));
        chef.xp = ChefRulesTest.RULES.total(5);
        assertTrue(open("ribs"));
        assertFalse(open("burger"));
        cook("grilled_steak", 0);
        assertTrue(open("burger"));
        assertFalse(open("adventurer_feast"));
        List.of("toast", "coffee", "tea", "cookies").forEach(id -> cook(id, 0));
        assertTrue(open("adventurer_feast"));
        assertFalse(open("seafood_feast"));
    }

    @Test
    void preparationsDoNotCountAsDishes() {
        List.of("flour", "salt", "butter", "cream", "caramel", "nori").forEach(id -> cook(id, 4));
        assertEquals(0, unlocks.progress(content.challenge("first_menu").orElseThrow(), chef));
        assertEquals(0, unlocks.progress(content.challenge("legend").orElseThrow(), chef));
    }

    @Test
    void tastingReadingOrHavingCookedItOpensIt() {
        assertTrue(unlocks.open(recipe("ramen"), chef, true));
        chef.learned.add("sushi");
        assertTrue(open("sushi"));
        cook("tempura", 0);
        assertTrue(open("tempura"));
        assertFalse(open("ramen"));
    }

    @Test
    void theOwnerCanOpenEverything() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("locks", false);
        Unlocks free = new Unlocks(content, ChefRules.read(config));
        assertTrue(content.recipes().stream().allMatch(r -> free.open(r, chef, false)));
    }

    /** Empezando de cero y cocinando solo lo que ya se sabe se acaba sabiendo todo. */
    @Test
    void nothingStaysOutOfReach() {
        chef.xp = ChefRulesTest.RULES.total(50);
        for (int round = 0; round < 12; round++) {
            for (Recipe r : content.recipes()) {
                for (int i = 0; open(r.id()) && i < 3; i++) {
                    cook(r.id(), 2);
                }
            }
        }
        assertEquals(List.of(), content.recipes().stream().map(Recipe::id).filter(id -> !open(id)).toList());
    }

    @Test
    void everySpecialtyHasSomethingToCook() {
        assertEquals(EnumSet.complementOf(EnumSet.of(Specialty.FIELD)), content.recipes().stream().map(Recipe::specialty)
                .filter(java.util.Objects::nonNull).collect(Collectors.toCollection(() -> EnumSet.noneOf(Specialty.class))));
        assertEquals(List.of(), content.recipes().stream().filter(r -> edible(r) && r.specialty() == null).map(Recipe::id)
                .filter(id -> !id.endsWith("_feast") && !id.endsWith("_ration")).toList());
    }

    /** Cada plato cerrado se puede enseñar con su página. */
    @Test
    void everyLockedDishHasItsPage() {
        for (Recipe r : content.recipes()) {
            assertEquals(r.unlock() != null, content.item("page_" + r.id()).flatMap(content::taughtBy).filter(r::equals).isPresent(), r.id());
        }
    }
}
