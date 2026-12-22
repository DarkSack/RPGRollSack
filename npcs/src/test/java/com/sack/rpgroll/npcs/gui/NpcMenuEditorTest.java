package com.sack.rpgroll.npcs.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.common.menu.MenuAction;
import com.sack.rpgroll.common.menu.MenuDefinition;
import com.sack.rpgroll.common.menu.MenuItem;

import org.junit.jupiter.api.Test;

import java.util.List;

/** El editor solo cambia lo que enseña: el resto del menú pasa intacto. */
class NpcMenuEditorTest {

    private static final MenuAction HELLO = new MenuAction(MenuAction.ActionType.MESSAGE, "Hola");
    private static final MenuItem SWORD = new MenuItem(10, "IRON_SWORD", "Espada", List.of("Afilada"), List.of(),
            "tienda.vip", "invisible");

    @Test
    void changingTheMenuKeepsItsFillerAndBackground() {
        MenuDefinition shop = new MenuDefinition("tienda", "Tienda", 3, List.of(SWORD), "STONE", "servidor:menus/tienda");

        assertEquals(new MenuDefinition("tienda", "Bazar", 4, List.of(), "STONE", "servidor:menus/tienda"),
                NpcMenuEditorGUI.with(shop, "Bazar", 4, List.of()));
    }

    @Test
    void addingAnActionKeepsThePermissionAndTheModel() {
        assertEquals(new MenuItem(10, "IRON_SWORD", "Espada", List.of("Afilada"), List.of(HELLO), "tienda.vip", "invisible"),
                NpcMenuEditorGUI.withAction(SWORD, HELLO));
    }
}
