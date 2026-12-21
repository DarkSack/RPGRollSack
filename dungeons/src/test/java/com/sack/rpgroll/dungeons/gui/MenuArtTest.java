package com.sack.rpgroll.dungeons.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** Los fondos viajan en el jar y solo se usan si SackResourcePack los sirve; sus botones, donde los pone cada menú. */
class MenuArtTest {

    @AfterEach
    void plainMenus() {
        DungeonsMenus.register("", false);
    }

    @Test
    void theButtonsAreDrawnWhereTheMenusPutThem() throws IOException {
        MenuArt.assertPlates(DungeonBrowserGUI.ID, DungeonBrowserGUI.SIZE, DungeonBrowserGUI.SEARCH_SLOT,
                DungeonBrowserGUI.ALL_CATEGORIES_SLOT, DungeonBrowserGUI.CLEAR_SEARCH_SLOT);
        MenuArt.assertPlates(DungeonEntryGUI.ID, DungeonEntryGUI.SIZE, DungeonEntryGUI.INFO_SLOT);
        MenuArt.assertPlates(StructureLibraryGUI.ID, StructureLibraryGUI.SIZE, StructureLibraryGUI.BACK_SLOT);
        MenuArt.assertPlates(StructurePasteConfirmGUI.ID, StructurePasteConfirmGUI.SIZE,
                StructurePasteConfirmGUI.INFO_SLOT, StructurePasteConfirmGUI.ROTATION_SLOT,
                StructurePasteConfirmGUI.MIRROR_SLOT, StructurePasteConfirmGUI.CONFIRM_SLOT,
                StructurePasteConfirmGUI.BACK_SLOT);
    }

    @Test
    void theContentHasItsHoles() throws IOException {
        MenuArt.assertHoles(DungeonBrowserGUI.ID, DungeonBrowserGUI.SIZE, 0, DungeonBrowserGUI.CONTENT_SLOTS - 1);
        MenuArt.assertHoles(DungeonEntryGUI.ID, DungeonEntryGUI.SIZE, DungeonEntryGUI.FIRST_DIFFICULTY_SLOT,
                DungeonEntryGUI.FIRST_DIFFICULTY_SLOT + DungeonEntryGUI.MAX_DIFFICULTIES - 1);
        MenuArt.assertHoles(StructureLibraryGUI.ID, StructureLibraryGUI.SIZE, 0, StructureLibraryGUI.CONTENT_SLOTS - 1);
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/dungeons"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith(".java")).filter(f -> {
                String code = read(f);
                return code.contains(" extends InventoryGUI") || code.contains(" extends PaginatedGUI");
            }).filter(f -> !read(f).contains("abstract class")).toList();
            assertEquals(18, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("DungeonsMenus.title(ID, "), menu + ": sin fondo dibujado");
                assertFalse(read(menu).contains("ItemBuilder.createFiller()"), menu + ": el cristal gris taparía el fondo");
            }
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @Test
    void theButtonModelsAndThePackDescriptorAreInTheJar() {
        for (String model : List.of("invisible", DungeonsMenus.PREVIOUS, DungeonsMenus.NEXT)) {
            assertNotNull(getClass().getResource(MenuArt.BASE + "items/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(MenuArt.BASE + "models/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(MenuArt.BASE + "textures/item/menus/" + model + ".png"), model);
        }
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }

    @Test
    void theArrowsUseTheirOwnModelOnlyWithDrawnMenus() {
        ItemStack item = mock(ItemStack.class);
        ItemMeta meta = mock(ItemMeta.class);
        when(item.getItemMeta()).thenReturn(meta);

        DungeonsMenus.register("", true);
        assertSame(item, DungeonsMenus.arrow(item, DungeonsMenus.NEXT));
        verify(meta, never()).setItemModel(any());

        DungeonsMenus.register("auto", true);
        DungeonsMenus.arrow(item, DungeonsMenus.NEXT);
        verify(meta).setItemModel(new NamespacedKey("rpgroll_dungeons", "menus/next"));
        verify(item).setItemMeta(meta);
    }

    /** Sin el paquete el jugador vería «▯» y botones invisibles: auto se apaga solo. */
    @Test
    void autoUsesTheJarPackOnlyWhenItIsServed() {
        assertEquals("rpgroll_dungeons:menus", DungeonsMenus.pack("auto", true));
        assertEquals("", DungeonsMenus.pack("auto", false));
        assertEquals("", DungeonsMenus.pack("", true));
        assertEquals("", DungeonsMenus.pack(null, true));
        assertEquals("sackito:menus", DungeonsMenus.pack(" sackito:menus ", false));
    }

    /** La placa del título es oscura: un nombre en verde o morado oscuro no se leería. */
    @Test
    void theEntryTitleIsGoldOnlyOverTheDrawnPlate() {
        Component name = ComponentUtils.parse("&5&lMazmorra de Referencia");

        assertSame(name, DungeonEntryGUI.readable(name));

        DungeonsMenus.register("auto", true);
        Component title = DungeonEntryGUI.readable(name);
        assertEquals("Mazmorra de Referencia", PlainTextComponentSerializer.plainText().serialize(title));
        assertEquals(NamedTextColor.GOLD, title.color());
    }
}
