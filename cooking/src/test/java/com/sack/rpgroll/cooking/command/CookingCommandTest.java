package com.sack.rpgroll.cooking.command;

import com.sack.rpgroll.cooking.gui.AdminMenu;
import com.sack.rpgroll.cooking.gui.HubMenu;
import com.sack.rpgroll.cooking.gui.RecipeMenu;
import com.sack.rpgroll.cooking.gui.Screen;
import com.sack.rpgroll.cooking.item.Live;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CookingCommandTest {

    private final Screen screen = new Screen();
    private final CookingCommand command = new CookingCommand(screen.services, name -> name.equals("Ana") ? screen.player : null,
            () -> List.of("Ana"));

    private void run(String... args) {
        screen.withServer(() -> command.onCommand(screen.player, null, "rpgcooking", args));
    }

    private List<String> complete(String... args) {
        return command.onTabComplete(screen.player, null, "rpgcooking", args);
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin", "give", "validate", "reload", "resetnutrition"})
    void adminNeedsPermission(String sub) {
        when(screen.player.hasPermission("rpgcooking.admin")).thenReturn(false);
        run(sub, "flour");
        verify(screen.lang).send(screen.player, "command.no_permission");
        assertNull(screen.current());
        assertEquals(0, screen.reloads);
        assertEquals(Map.of(), Live.count(screen.bag.getStorageContents()));
        assertEquals(List.of("menu", "recipes", "recipe", "nutrition", "profile", "kitchen"), complete(""));
        assertEquals(List.of(), complete("give", "flo"));
    }

    @Test
    void opensMenus() {
        run();
        assertInstanceOf(HubMenu.class, screen.current());
        run("recipe", "loaf");
        assertInstanceOf(RecipeMenu.class, screen.current());
        run("profile");
        assertInstanceOf(com.sack.rpgroll.cooking.gui.ProfileMenu.class, screen.current());
        run("nutrition");
        assertInstanceOf(com.sack.rpgroll.cooking.gui.NutritionMenu.class, screen.current());
        run("admin");
        assertInstanceOf(AdminMenu.class, screen.current());
    }

    @Test
    void givesItems() {
        run("give", "flour", "12", "Ana");
        assertEquals(Map.of(own("flour"), 12), Live.count(screen.bag.getStorageContents()));
        assertEquals(List.of("flour", "flour_dough", "flour_tortilla"), complete("give", "flour"));
        assertEquals(List.of("Ana"), complete("give", "flour", "1", "a"));
    }

    @Test
    void badIdSuggests() {
        run("give", "flor");
        verify(screen.lang).send(any(), eq("command.unknown_item"), eq("id"), eq("flor"), eq("ideas"), eq("flour, flour_dough, flour_tortilla"));
        run("give", "flour", "muchos");
        verify(screen.lang).send(any(), eq("command.bad_amount"), any(), any());
        run("give", "flour", "1", "Nadie");
        verify(screen.lang).send(any(), eq("command.no_player"), any(), any());
        assertEquals(Map.of(), Live.count(screen.bag.getStorageContents()));
    }

    @Test
    void resetClearsAPlayer() {
        screen.nutrition.eat(screen.player, Live.stack(own("beef_taco"), 1));
        run("resetnutrition", "Nadie");
        verify(screen.lang).send(any(), eq("command.no_player"), any(), eq("Nadie"));
        run("resetnutrition");
        assertEquals(1, screen.nutrition.view(screen.player).profile().tried.size(), "sin nombre no toca a nadie");
        run("resetnutrition", "Ana");
        assertEquals(0, screen.nutrition.view(screen.player).profile().tried.size());
        verify(screen.lang).send(any(), eq("command.nutrition_reset"), any(), any());
        assertEquals(List.of("Ana"), complete("resetnutrition", "a"));
    }

    @Test
    void reloads() {
        run("reload");
        assertEquals(1, screen.reloads);
        run("validate");
        assertEquals(1, screen.reloads, "validar solo mira");
        screen.problems = List.of(com.sack.rpgroll.cooking.registry.Problem.error("foods/x.yml", "yaml", "línea 3"));
        run("reload");
        verify(screen.lang).send(any(), eq("command.kept"));
    }
}
