package com.sack.rpgroll.worldforge.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.imageio.ImageIO;

/** Every menu asks for a background that is in the jar, and its slots are where the drawing puts them. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_worldforge/";
    private static final int CONSOLE = 0xFF182028;
    private static final int HOLE = 0xFF28282E;

    /** One {@code gui.menu(p, <id or a ? "id" : "id">, <title>, <rows>)} and the slots filled until the next one. */
    private record Drawn(List<String> ids, int rows, Set<Integer> slots) {
    }

    private static List<Drawn> menus() throws IOException {
        String code = Files.readString(Path.of("src/main/java/com/sack/rpgroll/worldforge/gui/Screens.java"));
        List<Drawn> all = new ArrayList<>();
        for (String part : code.split("gui\\.menu\\(p, ", -1)) {
            if (all.isEmpty() && part.startsWith("package")) {
                continue;
            }
            List<String> ids = find("\"([a-z_]+)\"", part.substring(0, part.indexOf(','))).toList();
            int rows = Integer.parseInt(find(", ([36])\\)", part).findFirst().orElseThrow());
            Set<Integer> slots = new TreeSet<>(find("(?:item|button)\\((\\d+),", part).map(Integer::valueOf).toList());
            if (part.contains("m.item(i, ")) {
                slots.addAll(IntStream.range(0, 45).boxed().toList());
            }
            if (part.contains("m.button(11 + i, ")) {
                slots.addAll(List.of(11, 12, 13, 14, 15));
            }
            if (part.contains("back(m, ")) {
                slots.add(49);
            }
            all.add(new Drawn(ids, rows, slots));
        }
        return all;
    }

    private static java.util.stream.Stream<String> find(String regex, String text) {
        return Pattern.compile(regex).matcher(text).results().map((MatchResult r) -> r.group(1));
    }

    @Test
    void everyMenuHasItsBackgroundWithItsSlotsInPlace() throws IOException {
        List<Drawn> menus = menus();
        assertEquals(13, menus.size());
        for (Drawn menu : menus) {
            assertTrue(!menu.ids().isEmpty(), "un menú no pide su fondo: " + menu);
            Set<Integer> drawn = new TreeSet<>();
            for (String id : menu.ids()) {
                assertNotNull(getClass().getResource(BASE + "font/menus/" + id + ".json"), id + ": falta su fuente");
                BufferedImage image = ImageIO.read(getClass().getResource(BASE + "textures/menus/" + id + ".png"));
                assertEquals(176, image.getWidth(), id);
                assertEquals(114 + menu.rows() * 18, image.getHeight(), id + ": alto");
                for (int slot = 0; slot < menu.rows() * 9; slot++) {
                    int color = image.getRGB(7 + slot % 9 * 18 + 9, 17 + slot / 9 * 18 + 9);
                    if (color == CONSOLE || color == HOLE) {
                        drawn.add(slot);
                    }
                }
            }
            // Los menús con dos fondos (mundo cargado o no, preset o borrador) reparten sus casillas entre los dos.
            assertEquals(menu.slots(), drawn, menu.ids() + ": casillas");
        }
    }

    @Test
    void everyIconIsInTheJar() throws IOException {
        String code = Files.readString(Path.of("src/main/java/com/sack/rpgroll/worldforge/gui/Screens.java"));
        Set<String> icons = find("button\\([\\w +]+, \"([a-z_0-9]+)\", ", code).collect(Collectors.toCollection(TreeSet::new));
        assertTrue(icons.size() > 20, icons.toString());
        Arrays.stream(Screens.RADII).forEach(r -> icons.add("radio_" + r));
        for (String icon : icons) {
            for (String file : List.of("items/menus/" + icon + ".json", "models/menus/" + icon + ".json", "textures/item/menus/" + icon + ".png")) {
                assertNotNull(getClass().getResource(BASE + file), file);
            }
        }
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }

    @Test
    void autoDrawsOnlyForWhoSeesThePack() {
        assertEquals(MenuArt.JAR_PACK, MenuArt.of("auto", true).pack());
        assertEquals("", MenuArt.of("auto", false).pack());
        assertEquals("", MenuArt.of("", true).pack());
        assertEquals("", MenuArt.of(null, true).pack());
        assertEquals("", MenuArt.of("no vale", true).pack());
        assertEquals("sackito:menus", MenuArt.of(" sackito:menus ", false).pack());
    }

    @Test
    void thePackIsSeenOnceItIsBuiltAndAccepted(@TempDir Path data) throws IOException {
        Plugin srp = mock(Plugin.class);
        Player player = mock(Player.class);
        when(srp.isEnabled()).thenReturn(true);
        when(srp.getDataFolder()).thenReturn(data.toFile());
        when(player.hasResourcePack()).thenReturn(true);
        assertFalse(MenuArt.seenBy(player, srp, "mundos"), "instalado, sin /srp publish");

        Path merged = data.resolve("build/merged/assets/rpgroll_worldforge/font/menus/mundos.json");
        Files.createDirectories(merged.getParent());
        Files.createFile(merged);
        assertFalse(MenuArt.seenBy(player, srp, "mundos"), "construyendo: el zip va al final");

        try (var zip = new ZipOutputStream(Files.newOutputStream(data.resolve("build/resourcepack.zip")))) {
            zip.putNextEntry(new ZipEntry("assets/rpgroll_worldforge/font/menus/mundos.json"));
        }
        assertTrue(MenuArt.seenBy(player, srp, "mundos"));

        when(player.hasResourcePack()).thenReturn(false);
        assertFalse(MenuArt.seenBy(player, srp, "mundos"), "rechazó el paquete");
        assertFalse(MenuArt.seenBy(player, null, "mundos"), "sin SackResourcePack");
    }

    @Test
    void theBackgroundGoesInFrontOfTheTitle() {
        Component title = Component.text("Mundos");
        assertSame(title, MenuArt.of("", true).title("mundos", title));

        Component drawn = MenuArt.of("auto", true).title("mundos", title);
        assertEquals("\uF801\uE000\uF802Mundos", PlainTextComponentSerializer.plainText().serialize(drawn));
        assertEquals("rpgroll_worldforge:menus/mundos", drawn.children().getFirst().font().asString());
        assertEquals(NamedTextColor.AQUA, drawn.children().getLast().color());
    }
}
