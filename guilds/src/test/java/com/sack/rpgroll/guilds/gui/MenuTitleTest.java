package com.sack.rpgroll.guilds.gui;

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
        GuildMenus.register("rpgroll_guilds:menus", true);
    }

    @AfterEach
    void off() {
        GuildMenus.register("", false);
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
        return GuildMenus.title("fondo", title).children().get(1).color();
    }
}
