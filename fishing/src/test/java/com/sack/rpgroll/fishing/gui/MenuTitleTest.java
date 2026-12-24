package com.sack.rpgroll.fishing.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** La barra del título de los fondos es oscura: el gris de fábrica de Minecraft no se lee encima. */
class MenuTitleTest {

    @BeforeEach
    void drawn() {
        FishingMenus.register("rpgroll_fishing:menus", true);
    }

    @AfterEach
    void off() {
        FishingMenus.register("", false);
    }

    @Test
    void titleWithoutColorIsGold() {
        assertEquals(NamedTextColor.GOLD, titleColor(Component.text("Menú")));
    }

    @Test
    void ownColorIsKept() {
        assertEquals(NamedTextColor.AQUA, titleColor(Component.text("Menú", NamedTextColor.AQUA)));
    }

    private static Object titleColor(Component title) {
        return FishingMenus.title("fondo", title).children().get(1).color();
    }
}
