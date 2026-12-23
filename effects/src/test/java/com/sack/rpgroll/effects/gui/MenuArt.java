package com.sack.rpgroll.effects.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.Arrays;

/** Lee los fondos del jar (tools/effects/menus.py) para compararlos con las casillas de cada menú. */
final class MenuArt {

    static final String BASE = "/resourcepack/assets/rpgroll_effects/";
    private static final int COPPER = 0xFFD6804C;
    private static final int HOLE = 0xFF2E1E30;

    private MenuArt() {
    }

    /** Un alto que no es el del menú descuadra el dibujo con las casillas. */
    static BufferedImage read(String id, int size) throws IOException {
        assertNotNull(MenuArt.class.getResource(BASE + "font/menus/" + id + ".json"), id + ": falta su fuente");
        URL file = MenuArt.class.getResource(BASE + "textures/menus/" + id + ".png");
        assertNotNull(file, id + ": falta su dibujo");
        BufferedImage image = ImageIO.read(file);
        assertEquals(176, image.getWidth());
        assertEquals(114 + size * 2, image.getHeight(), id + ": alto");
        return image;
    }

    /** Las placas de cobre del dibujo están en {@code slots} y en ninguna otra casilla. */
    static void assertPlates(String id, int size, int... slots) throws IOException {
        BufferedImage image = read(id, size);
        for (int slot = 0; slot < size; slot++) {
            int current = slot;
            boolean expected = Arrays.stream(slots).anyMatch(s -> s == current);
            assertEquals(expected, plate(image, x(slot), y(slot)), id + ", placa en la casilla " + slot);
        }
    }

    /** El marco mide dos píxeles; la placa de al lado puede tapar uno, así que vale verlo entero por un lado. */
    private static boolean plate(BufferedImage image, int x, int y) {
        return copper(image, x, y + 9) && copper(image, x + 1, y + 9)
                || copper(image, x + 17, y + 9) && copper(image, x + 18, y + 9)
                || copper(image, x + 3, y + 1) && copper(image, x + 14, y + 1);
    }

    private static boolean copper(BufferedImage image, int x, int y) {
        return image.getRGB(x, y) == COPPER;
    }

    /** Las casillas {@code first} a {@code last} tienen hueco para un ítem. */
    static void assertHoles(String id, int size, int first, int last) throws IOException {
        BufferedImage image = read(id, size);
        for (int slot = first; slot <= last; slot++) {
            assertEquals(HOLE, image.getRGB(x(slot) + 5, y(slot) + 12), id + ", hueco en la casilla " + slot);
        }
    }

    private static int x(int slot) {
        return 7 + slot % 9 * 18;
    }

    private static int y(int slot) {
        return 17 + slot / 9 * 18;
    }
}
