package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.common.lang.LangManager;

import net.kyori.adventure.text.Component;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Las casillas del menú son las del dibujo (tools/mobs/menus.py), y la ficha dice lo que hace falta. */
class AltarsGUITest {

    private static final String BASE = "/resourcepack/assets/rpgroll_mobs/";
    private static final int HOLE = 0xFF1C2126;
    private static final int GOLD = 0xFFD6AC54;

    @Test
    void theHolesAreWhereTheItemsGo() throws Exception {
        assertNotNull(getClass().getResource(BASE + "font/menus/" + AltarsGUI.BACKGROUND + ".json"));
        BufferedImage image = ImageIO.read(getClass().getResource(BASE + "textures/menus/" + AltarsGUI.BACKGROUND
                + ".png"));
        assertEquals(176, image.getWidth());
        assertEquals(114 + AltarsGUI.SIZE * 2, image.getHeight());
        int[] holes = IntStream.concat(Arrays.stream(AltarsGUI.LIST), Arrays.stream(AltarsGUI.ALTAR)).sorted().toArray();
        assertEquals(Arrays.toString(holes), Arrays.toString(IntStream.range(0, AltarsGUI.SIZE)
                .filter(slot -> image.getRGB(x(slot) + 9, y(slot) + 9) == HOLE).toArray()));
        assertEquals(GOLD, image.getRGB(x(AltarsGUI.OFFERING), y(AltarsGUI.OFFERING) + 9));
    }

    private static int x(int slot) {
        return 7 + slot % 9 * 18;
    }

    private static int y(int slot) {
        return 17 + slot / 9 * 18;
    }

    @Test
    void theButtonModelsAreInTheJar() {
        for (String model : List.of("invisible", "previous", "next")) {
            assertNotNull(getClass().getResource(BASE + "items/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(BASE + "textures/item/menus/" + model + ".png"), model);
        }
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }

    /** Cada línea es su clave y sus valores. */
    private static List<String> lore(String extra, long left) {
        LangManager lang = mock(LangManager.class);
        when(lang.component(anyString(), any(Object[].class))).thenAnswer(call -> Component.text(
                Arrays.stream(call.getArguments()).map(String::valueOf).reduce((a, b) -> a + " " + b).orElse("")));
        return AltarsGUI.lore(lang, EncounterParserTest.parse(EncounterParserTest.MINIMAL + extra), Component.text("x"),
                left).stream().map(line -> ((net.kyori.adventure.text.TextComponent) line).content()).toList();
    }

    @Test
    void showsTheTimeLeft() {
        assertTrue(lore("", 61_000).contains("boss.menu.waiting minutes 2"));
        assertTrue(lore("", 0).contains("boss.menu.ready"));
    }

    @Test
    void showsWhereAndWhen() {
        List<String> lore = lore("biomes: [FOREST]\nmax-y: 0\ntime: NIGHT\n", 0);
        assertTrue(lore.getFirst().contains("biome.minecraft.forest"), lore.getFirst());
        assertTrue(lore.contains("boss.menu.below y 0") && lore.contains("boss.menu.night"), lore.toString());
        assertEquals("boss.menu.anywhere", lore("", 0).getFirst());
    }

}
