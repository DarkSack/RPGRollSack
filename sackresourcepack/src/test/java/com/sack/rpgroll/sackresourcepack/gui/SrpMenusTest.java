package com.sack.rpgroll.sackresourcepack.gui;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class SrpMenusTest {

    private static final Component TITLE = Component.text("Explorador");

    /** Quien no tiene el paquete vería cuadros en vez del fondo: para él, menús de cofre. */
    @Test
    void autoDrawsOnlyForWhoHasThePack() {
        assertEquals("sackresourcepack:menus", SrpMenus.of("auto", true).pack());
        assertSame(TITLE, SrpMenus.of("auto", false).title("assets", TITLE));
    }

    @Test
    void theConfigCanTurnItOffOrPointElsewhere() {
        for (String off : new String[] { null, "", "  ", "no vale" }) {
            assertSame(TITLE, SrpMenus.of(off, true).title("assets", TITLE), String.valueOf(off));
        }
        assertEquals("miserver:menus", SrpMenus.of(" MiServer:menus ", false).pack());
    }

    @Test
    void theBackgroundGoesBehindTheTitle() {
        Component title = SrpMenus.of("auto", true).title("assets", TITLE);

        assertEquals(Key.key("sackresourcepack:menus/assets"), title.children().get(0).font());
        assertEquals(NamedTextColor.GOLD, title.children().get(1).color());
        Component green = TITLE.color(NamedTextColor.GREEN);
        assertEquals(green, SrpMenus.of("auto", true).title("assets", green).children().get(1));
    }
}
