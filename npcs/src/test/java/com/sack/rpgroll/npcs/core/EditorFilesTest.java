package com.sack.rpgroll.npcs.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.menu.MenuAction;
import com.sack.rpgroll.common.menu.MenuDefinition;
import com.sack.rpgroll.common.menu.MenuParser;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

/** Guardar desde el juego no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final String SHOP = """
            id: tienda
            title: "&6Tienda"
            rows: 3
            filler: GRAY_STAINED_GLASS_PANE
            background: "servidor:menus/tienda"
            items:
              - slot: 10
                material: IRON_SWORD
                name: "Espada"
                lore: ["Afilada"]
                permission: tienda.vip
                model: invisible
                actions:
                  - type: MESSAGE
                    value: "Hola"
            translations:
              en:
                title: "&6Shop"
            """;

    @TempDir
    Path data;
    private final Plugin plugin = mock(Plugin.class);

    @BeforeEach
    void folders() throws IOException {
        when(plugin.getDataFolder()).thenReturn(data.toFile());
        when(plugin.getLogger()).thenReturn(Logger.getLogger("prueba"));
        Files.createDirectory(data.resolve("menus"));
        Files.createDirectory(data.resolve("npcs"));
    }

    @Test
    void savingAMenuKeepsEverythingItHad() throws IOException {
        write("menus/tienda.yml", SHOP);
        MenuDefinition menu = menu("tienda.yml");

        new NpcMenuWriter(plugin).save(menu);

        assertEquals(menu, menu("tienda.yml"));
        assertEquals("servidor:menus/tienda", menu.background());
        assertEquals("tienda.vip", menu.items().getFirst().permission());
        assertEquals("&6Shop", read("menus/tienda.yml").getString("translations.en.title"));
    }

    @Test
    void savingAMenuWritesOverTheFileItCameFrom() throws IOException {
        write("menus/01-tienda.yml", SHOP);

        new NpcMenuWriter(plugin).save(menu("01-tienda.yml"));

        assertArrayEquals(new String[] { "01-tienda.yml" }, data.resolve("menus").toFile().list());
    }

    @Test
    void savingAnNpcWritesOverTheFileItCameFrom() throws IOException {
        write("npcs/01-guardia.yml", npc("guardia", "Guardia")
                + "translations:\n  en:\n    display-name: Guard\n");

        NpcEditSession session = NpcEditSession.fromDefinition(new NpcParser().parse(read("npcs/01-guardia.yml")));
        session.setDisplayName("Capitán");
        session.addAction(new MenuAction(MenuAction.ActionType.MESSAGE, "Alto"));

        assertTrue(new NpcWriter(plugin).save(session));
        assertArrayEquals(new String[] { "01-guardia.yml" }, data.resolve("npcs").toFile().list());
        YamlConfiguration saved = read("npcs/01-guardia.yml");
        assertEquals("Capitán", saved.getString("display-name"));
        assertEquals("Alto", saved.getMapList("actions").getFirst().get("value"));
        assertEquals("Guard", saved.getString("translations.en.display-name"));
    }

    /** Los archivos con «_» no se cargan: uno con el mismo id es un ejemplo, no el NPC. */
    @Test
    void theExampleFileIsNeitherOverwrittenNorDeleted() throws IOException {
        write("npcs/_guardia.yml", npc("guardia", "Ejemplo"));
        write("npcs/99-guardia.yml", npc("guardia", "Guardia"));
        NpcWriter writer = new NpcWriter(plugin);

        assertTrue(writer.save(NpcEditSession.fromDefinition(new NpcParser().parse(read("npcs/99-guardia.yml")))));
        assertTrue(writer.delete("guardia"));

        assertArrayEquals(new String[] { "_guardia.yml" }, data.resolve("npcs").toFile().list());
        assertEquals("Ejemplo", read("npcs/_guardia.yml").getString("display-name"));
    }

    private static String npc(String id, String name) {
        return "id: " + id + "\ndisplay-name: " + name + "\nlocation:\n  world: world\n";
    }

    private void write(String file, String yaml) throws IOException {
        Files.writeString(data.resolve(file), yaml);
    }

    private MenuDefinition menu(String file) {
        return new MenuParser().parse(read("menus/" + file));
    }

    private YamlConfiguration read(String file) {
        return YamlConfiguration.loadConfiguration(new File(data.toFile(), file));
    }
}
