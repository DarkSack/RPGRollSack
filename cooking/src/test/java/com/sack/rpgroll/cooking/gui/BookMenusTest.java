package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.registry.Problem;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** El menú principal, el libro, una receta y sus pasos. */
class BookMenusTest {

    private static Screen recipe(String id, org.bukkit.inventory.ItemStack... carried) {
        Screen s = new Screen(carried);
        s.open(() -> new RecipeMenu(s.player, s.services, own(id), () -> new HubMenu(s.player, s.services).open()));
        return s;
    }

    @Test
    void hubOpensTheBook() {
        Screen s = new Screen();
        when(s.player.hasPermission("rpgcooking.admin")).thenReturn(false);
        s.open(() -> new HubMenu(s.player, s.services));
        s.click(HubMenu.ADMIN); // quien no administra tiene ahí los platos: sin nada quedaría un botón vacío
        assertInstanceOf(BookMenu.class, s.current());
        String page = s.between(0, 44).toString();
        assertTrue(page.contains("beef_taco") && !page.contains("lemonade") && !page.contains("flour_dough"), "solo la comida");
        s.click(BookMenu.BACK);
        s.click(HubMenu.BOOK);
        assertInstanceOf(BookMenu.class, s.current());
        s.click(BookMenu.BACK);
        assertInstanceOf(HubMenu.class, s.current());
    }

    @Test
    void craftableNow() {
        Screen s = new Screen(Live.stack(own("mc:wheat"), 2));
        s.open(() -> new HubMenu(s.player, s.services));
        s.click(HubMenu.READY);
        assertEquals(1, s.between(0, 44).size(), s.between(0, 44).toString());
        assertTrue(s.at(0).contains("flour"), s.at(0));
        s.click(BookMenu.READY);
        assertEquals(45, s.between(0, 44).size());
        s.click(BookMenu.NEXT);
        s.click(BookMenu.NEXT);
        s.click(BookMenu.NEXT);
        assertEquals(178 - 3 * 45, s.between(0, 44).size());
    }

    /** Lo que solo pide agua o leche también cuenta el cubo que lleva. */
    @Test
    void liquidsCountTheBuckets() {
        Screen s = new Screen(Live.stack(own("mc:water_bucket"), 1));
        s.open(() -> new BookMenu(s.player, s.services, BookMenu.Section.ALL, true));
        assertEquals(1, s.between(0, 44).size(), s.between(0, 44).toString());
        assertTrue(s.at(0).contains("salt"), s.at(0));
    }

    @Test
    void sectionsFilter() {
        Screen s = new Screen();
        s.open(() -> new BookMenu(s.player, s.services, BookMenu.Section.ALL, false));
        s.click(BookMenu.SECTION);
        int foods = s.between(0, 44).size();
        s.click(BookMenu.NEXT);
        foods += s.between(0, 44).size();
        s.click(BookMenu.SECTION);
        int drinks = s.between(0, 44).size();
        assertEquals(69, foods + drinks);
        assertTrue(drinks >= 4 && drinks < 12, "bebidas: " + drinks);
    }

    @Test
    void goesDownAndBack() {
        Screen s = recipe("beef_taco");
        s.click(s.slotOf("corn_tortilla"));
        s.click(s.slotOf("corn_dough"));
        assertTrue(s.at(RecipeMenu.DISH).contains("corn_dough"), s.at(RecipeMenu.DISH));
        s.click(RecipeMenu.BACK);
        assertTrue(s.at(RecipeMenu.DISH).contains("corn_tortilla"), s.at(RecipeMenu.DISH));
        s.click(RecipeMenu.BACK);
        assertTrue(s.at(RecipeMenu.DISH).contains("beef_taco"), s.at(RecipeMenu.DISH));
        s.click(RecipeMenu.BACK);
        assertInstanceOf(HubMenu.class, s.current());
    }

    /** Un ingrediente crudo no tiene receta: pulsarlo no lleva a una página vacía. */
    @Test
    void rawIngredientsStay() {
        Screen s = recipe("flour");
        s.click(s.slotOf("wheat"));
        assertTrue(s.at(RecipeMenu.DISH).contains("flour"), s.at(RecipeMenu.DISH));
        assertTrue(s.at(RecipeMenu.STATION).contains("mill"), s.at(RecipeMenu.STATION));
        assertFalse(s.between(RecipeMenu.USES, RecipeMenu.USES + 8).isEmpty());
        s.click(RecipeMenu.USES);
        assertFalse(s.at(RecipeMenu.DISH).contains(" flour"), s.at(RecipeMenu.DISH));
    }

    @Test
    void waterIsShown() {
        assertTrue(recipe("salt").between(27, 35).getFirst().contains("recipe.water [amount, 3]"));
    }

    @Test
    void alternativesTakeTurns() {
        Screen s = recipe("fruit_jam");
        List<String> before = s.between(27, 35);
        s.withServer(() -> ((RecipeMenu) s.current()).tick());
        assertFalse(before.equals(s.between(27, 35)), before.toString());
    }

    private static Screen steps(String id, org.bukkit.inventory.ItemStack... carried) {
        Screen s = recipe(id, carried);
        s.click(RecipeMenu.STEPS);
        assertInstanceOf(StepsMenu.class, s.current());
        return s;
    }

    @Test
    void colours() {
        Screen s = steps("loaf", Live.stack(own("mc:wheat"), 4));
        assertTrue(s.at(s.slotOf(" flour")).contains("steps.ready"), s.at(s.slotOf(" flour")));
        assertTrue(s.at(s.slotOf(" bread_dough")).contains("steps.waiting"), s.at(s.slotOf(" bread_dough")));
        assertTrue(s.at(StepsMenu.NEXT_STEP).contains("flour"), s.at(StepsMenu.NEXT_STEP));
        Screen half = steps("loaf", Live.stack(own("bread_dough"), 2));
        assertTrue(half.at(half.slotOf(" flour")).contains("steps.done"), half.at(half.slotOf(" flour")));
        half.click(half.slotOf(" flour"));
        assertInstanceOf(RecipeMenu.class, half.current());
        half.click(RecipeMenu.BACK);
        assertInstanceOf(StepsMenu.class, half.current());
    }

    @Test
    void stepsListWhatIsMissing() {
        Screen s = steps("salt");
        assertEquals(1, s.between(0, 44).size());
        Screen flour = steps("flour");
        assertTrue(flour.at(flour.slotOf("wheat")).contains("steps.missing"), flour.at(flour.slotOf("wheat")));
    }

    @Test
    void adminGivesItemsAndShowsProblems() {
        Screen s = new Screen();
        s.open(() -> new AdminMenu(s.player, s.services));
        String first = s.at(0);
        s.click(0);
        assertEquals(1, Live.count(s.bag.getStorageContents()).size(), first);
        when(s.player.hasPermission("rpgcooking.admin")).thenReturn(false);
        s.click(1);
        assertEquals(1, Live.count(s.bag.getStorageContents()).size());

        Screen broken = new Screen();
        var content = mock(com.sack.rpgroll.cooking.registry.ContentRegistry.class);
        when(content.problems()).thenReturn(List.of(Problem.error("sopa", "missing", ItemRef.own("x")), Problem.warning("pan", "orphan")));
        broken.world.content = content;
        broken.open(() -> new AdminMenu(broken.player, broken.services));
        broken.click(AdminMenu.PROBLEMS);
        assertTrue(broken.at(0).contains("problem.missing [0, rpgcooking:x]"), broken.at(0));
        assertTrue(broken.at(1).contains("problem.orphan"), broken.at(1));
        broken.click(ProblemsMenu.VALIDATE);
        assertEquals(1, broken.reloads);
        broken.click(ProblemsMenu.BACK);
        assertInstanceOf(AdminMenu.class, broken.current());
    }
}
