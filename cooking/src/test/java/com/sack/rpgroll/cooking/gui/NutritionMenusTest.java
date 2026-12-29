package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.nutrition.Nutrient;
import com.sack.rpgroll.cooking.nutrition.Nutrients;
import com.sack.rpgroll.cooking.nutrition.Profile;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NutritionMenusTest {

    private final Screen s = new Screen();

    private Profile profile() {
        return s.nutrition.view(s.player).profile();
    }

    private void eat(String... ids) {
        for (String id : ids) {
            s.nutrition.eat(s.player, com.sack.rpgroll.cooking.item.Live.stack(own(id), 1));
        }
    }

    private void open() {
        s.open(() -> new NutritionMenu(s.player, s.services));
    }

    @Test
    void barMatchesTheNumber() {
        assertEquals(List.of(0, 1, 12, 23, 24), List.of(0.0, 1.0, 50.0, 99.0, 100.0).stream().map(NutritionMenu::steps).toList());
        profile().bars = Nutrients.all(50).with(Nutrient.FAT, 0).with(Nutrient.FRUIT, 100).with(Nutrient.PROTEIN, 30);
        open();
        // 30 son 7 pasos: una pieza llena, otra a tres cuartos y cuatro vacías.
        assertEquals(List.of(4, 3, 0, 0, 0, 0), java.util.stream.IntStream.range(0, 6).mapToObj(i -> NutritionMenu.piece(7, i)).toList());
        assertEquals(2, s.between(1, 6).stream().filter(t -> t.contains("RED_STAINED")).count());
        assertEquals(6, s.between(19, 24).stream().filter(t -> t.contains("GRAY_STAINED")).count());
        assertEquals(6, s.between(28, 33).stream().filter(t -> t.contains("PINK_STAINED")).count());
        assertTrue(s.at(1).contains("nutrition.amount [nutrient, PROTEIN, amount, 30]"), s.at(1));
    }

    @Test
    void saysWhatIsMissing() {
        eat("beef_taco");
        profile().bars = Nutrients.all(60).with(Nutrient.PROTEIN, 20);
        s.nutrition.tick();
        open();
        String status = s.at(NutritionMenu.STATUS);
        assertTrue(status.contains("nutrition.missing [level, BALANCED, list, enum.Nutrient.PROTEIN]"), status);
        assertTrue(status.contains("nutrition.given_by"), status);
        profile().bars = Nutrients.all(90);
        s.nutrition.tick();
        s.withServer(() -> ((NutritionMenu) s.current()).tick());
        assertFalse(s.at(NutritionMenu.STATUS).contains("nutrition.missing"), s.at(NutritionMenu.STATUS));
        assertTrue(s.at(NutritionMenu.STATUS).contains("nutrition.bonus_speed [percent, 5]"), s.at(NutritionMenu.STATUS));
    }

    @Test
    void showsTheEffects() {
        eat("beef_taco");
        open();
        assertTrue(s.at(NutritionMenu.FOOD).contains("time, 0:45"), s.at(NutritionMenu.FOOD));
        assertTrue(s.at(NutritionMenu.DRINK).contains("nutrition.no_drink"), s.at(NutritionMenu.DRINK));
    }

    @Test
    void goesAround() {
        eat("beef_taco", "lemonade");
        s.open(() -> new HubMenu(s.player, s.services));
        s.click(HubMenu.NUTRITION);
        s.click(NutritionMenu.HISTORY);
        assertInstanceOf(HistoryMenu.class, s.current());
        assertTrue(s.at(0).contains("lemonade") && s.at(1).contains("beef_taco"), "el más nuevo, primero");
        s.click(1);
        assertInstanceOf(RecipeMenu.class, s.current());
        s.click(RecipeMenu.BACK);
        s.click(HistoryMenu.BACK);
        s.click(NutritionMenu.COLLECTION);
        assertInstanceOf(CollectionMenu.class, s.current());
        int edible = (int) s.services.content().items().stream().filter(i -> i.kind().edible()).count();
        assertEquals(Math.min(45, edible), s.between(0, 44).size());
        assertEquals(2, java.util.stream.IntStream.range(0, 45).filter(i -> !s.at(i).isEmpty() && !s.at(i).contains("nutrition.untried")).count());
        assertTrue(s.at(CollectionMenu.HEARTS).contains("nutrition.next_heart [count, 10]"), s.at(CollectionMenu.HEARTS));
        s.click(PagedMenu.BACK);
        s.click(NutritionMenu.BACK);
        assertInstanceOf(HubMenu.class, s.current());
    }

    /** El último corazón pide 70: si el dueño del servidor deja 60 platos, sería una meta imposible. */
    @Test
    void doesNotPromiseUnreachableHearts() {
        List<CookItem> dishes = s.services.content().items().stream().filter(i -> i.kind().edible()).limit(60).toList();
        dishes.stream().limit(45).forEach(i -> eat(i.id()));
        s.open(() -> new CollectionMenu(s.player, s.services));
        assertTrue(s.at(CollectionMenu.HEARTS).contains("nutrition.next_heart [count, 70]"), s.at(CollectionMenu.HEARTS));
        ContentRegistry fewer = spy(s.services.content());
        doReturn(dishes).when(fewer).items();
        CookingServices services = spy(s.services);
        doReturn(fewer).when(services).content();
        s.open(() -> new CollectionMenu(s.player, services));
        assertTrue(s.at(CollectionMenu.HEARTS).contains("nutrition.all_hearts"), s.at(CollectionMenu.HEARTS));
    }

    /** Un plato borrado de los YAML sigue en el perfil de quien lo comió. */
    @Test
    void removedDishIsSkipped() {
        eat("beef_taco");
        profile().eat("gone", Nutrients.ZERO);
        open();
        s.open(() -> new HistoryMenu(s.player, s.services));
        assertEquals(1, s.between(0, 26).size());
        s.open(() -> new CollectionMenu(s.player, s.services));
        assertFalse(s.between(0, 53).toString().contains("gone"));
    }

    @Test
    void nothingCanBeTaken() {
        eat("beef_taco");
        for (java.util.function.Supplier<CookingMenu> menu : List.<java.util.function.Supplier<CookingMenu>>of(
                () -> new NutritionMenu(s.player, s.services), () -> new HistoryMenu(s.player, s.services),
                () -> new CollectionMenu(s.player, s.services))) {
            s.open(menu::get);
            for (ClickType type : ClickType.values()) {
                if (type != ClickType.LEFT) {
                    s.click(0, type); // comprueba que se cancela
                }
            }
        }
        assertTrue(java.util.Arrays.stream(s.bag.getStorageContents()).allMatch(java.util.Objects::isNull));
    }

    @Test
    void lockedProfile() {
        s.lockNutrition();
        open();
        assertTrue(s.at(NutritionMenu.STATUS).contains("nutrition.locked"), s.at(NutritionMenu.STATUS));
        assertFalse(s.between(0, 53).toString().contains("nutrition.amount"));
        s.open(() -> new HistoryMenu(s.player, s.services));
        s.open(() -> new CollectionMenu(s.player, s.services));
        assertTrue(s.at(CollectionMenu.HEARTS).contains("nutrition.locked"), s.at(CollectionMenu.HEARTS));
    }

    @Test
    void theRecipeSaysWhatItGives() {
        s.open(() -> new RecipeMenu(s.player, s.services, own("beef_taco"), () -> { }));
        assertTrue(s.at(RecipeMenu.DISH).contains("recipe.gives"), s.at(RecipeMenu.DISH));
        assertTrue(s.at(RecipeMenu.DISH).contains("time, 0:45"), s.at(RecipeMenu.DISH));
        assertTrue(s.at(RecipeMenu.DISH).contains("recipe.serve"), s.at(RecipeMenu.DISH));
        s.serves = false;
        s.open(() -> new RecipeMenu(s.player, s.services, own("beef_taco"), () -> { }));
        assertFalse(s.at(RecipeMenu.DISH).contains("recipe.serve"), s.at(RecipeMenu.DISH));
        s.serves = true;
        s.open(() -> new RecipeMenu(s.player, s.services, own("flour"), () -> { }));
        assertFalse(s.at(RecipeMenu.DISH).contains("recipe.gives"), s.at(RecipeMenu.DISH));
        assertFalse(s.at(RecipeMenu.DISH).contains("recipe.serve"), s.at(RecipeMenu.DISH));
    }
}
