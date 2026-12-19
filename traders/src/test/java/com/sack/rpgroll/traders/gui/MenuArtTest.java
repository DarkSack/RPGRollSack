package com.sack.rpgroll.traders.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** Los fondos dibujados viajan en el jar (tools/traders/menus.py) y solo se usan si SackResourcePack los sirve. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_traders/";

    /** Un alto que no es el del menú descuadra el dibujo con las casillas. */
    @ParameterizedTest
    @CsvSource({ShopMenu.ID + ",6", ConfirmMenu.ID + ",3", HubMenu.ID + ",3", MailboxMenu.ID + ",6"})
    void everyMenuIsDrawnAtItsSize(String id, int rows) throws IOException {
        assertNotNull(getClass().getResource(BASE + "font/menus/" + id + ".json"), id + ": falta su fuente");
        assertNotNull(getClass().getResource(BASE + "textures/menus/" + id + ".png"), id + ": falta su dibujo");
        BufferedImage image = ImageIO.read(getClass().getResource(BASE + "textures/menus/" + id + ".png"));
        assertEquals(176, image.getWidth());
        assertEquals(114 + rows * 18, image.getHeight());
    }

    /** Si una casilla cambia en el menú y no en el dibujo, el jugador pulsaría al lado del botón. */
    @Test
    void theButtonsAreDrawnWhereTheMenusPutThem() throws IOException {
        assertDrawn(ShopMenu.ID, ShopMenu.PREVIOUS, ShopMenu.CLOSE, ShopMenu.NEXT);
        assertDrawn(ConfirmMenu.ID, ConfirmMenu.OFFER, ConfirmMenu.ONE, ConfirmMenu.EIGHT, ConfirmMenu.SIXTY_FOUR,
                ConfirmMenu.MAX, ConfirmMenu.CONFIRM, ConfirmMenu.CANCEL);
        assertDrawn(HubMenu.ID, HubMenu.MAILBOX, HubMenu.HISTORY);
        assertDrawn(MailboxMenu.ID, MailboxMenu.BACK, MailboxMenu.COLLECT);
    }

    /** El marco de latón de cada placa, a media altura de su borde izquierdo. */
    private static void assertDrawn(String id, int... slots) throws IOException {
        BufferedImage image = ImageIO.read(MenuArtTest.class.getResource(BASE + "textures/menus/" + id + ".png"));
        for (int slot : slots) {
            assertEquals(0xFFDEAC4A, image.getRGB(7 + slot % 9 * 18, 17 + slot / 9 * 18 + 9), id + ", casilla " + slot);
        }
    }

    @Test
    void theInvisibleButtonAndThePackDescriptorAreInTheJar() {
        assertNotNull(getClass().getResource(BASE + "items/menus/invisible.json"));
        assertNotNull(getClass().getResource(BASE + "models/menus/invisible.json"));
        assertNotNull(getClass().getResource(BASE + "textures/item/menus/invisible.png"));
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }

    /** Sin el paquete el jugador vería «▯» y botones invisibles: auto se apaga solo. */
    @Test
    void autoUsesTheJarPackOnlyWhenItIsServed() {
        assertEquals("rpgroll_traders:menus", TradersMenus.pack("auto", true));
        assertEquals("", TradersMenus.pack("auto", false));
        assertEquals("", TradersMenus.pack("", true));
        assertEquals("", TradersMenus.pack(null, true));
        assertEquals("sackito:menus", TradersMenus.pack(" sackito:menus ", false));
    }
}
