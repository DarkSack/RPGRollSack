package com.sack.rpgroll.items.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.items.accessory.AccessoryGUI;
import com.sack.rpgroll.items.gui.editor.AbilitiesEditorGUI;
import com.sack.rpgroll.items.gui.editor.AbilityEditGUI;
import com.sack.rpgroll.items.gui.editor.ActionListEditorGUI;
import com.sack.rpgroll.items.gui.editor.CustomDataEditorGUI;
import com.sack.rpgroll.items.gui.editor.DisplayEditorGUI;
import com.sack.rpgroll.items.gui.editor.EffectsEditorGUI;
import com.sack.rpgroll.items.gui.editor.EnchantmentsEditorGUI;
import com.sack.rpgroll.items.gui.editor.ItemEditorHubGUI;
import com.sack.rpgroll.items.gui.editor.MaterialExtrasEditorGUI;
import com.sack.rpgroll.items.gui.editor.RecipesEditorGUI;
import com.sack.rpgroll.items.gui.editor.RulesEditorGUI;
import com.sack.rpgroll.items.gui.editor.SkinsEditorGUI;
import com.sack.rpgroll.items.gui.editor.SocketsEditorGUI;
import com.sack.rpgroll.items.gui.editor.StatsEditorGUI;
import com.sack.rpgroll.items.gui.editor.TriggersEditorGUI;
import com.sack.rpgroll.items.gui.editor.UpgradesEditorGUI;
import com.sack.rpgroll.items.pack.PackSelectorGUI;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

/** Los fondos (tools/items/menus.py) viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_items/";
    private static final int RIM = 0xFFFF9E7A;

    @Test
    void thePlayerMenuDrawsItsHoles() throws IOException {
        assertMenu(AccessoryGUI.BACKGROUND, AccessoryGUI.SIZE, 0, AccessoryGUI.SLOT_POSITIONS);
    }

    @Test
    void theEditorsDrawTheirButtons() throws IOException {
        assertMenu(ItemEditorHubGUI.BACKGROUND, ItemEditorHubGUI.SIZE, 0, ItemEditorHubGUI.PREVIEW_SLOT,
                ItemEditorHubGUI.DISPLAY_SLOT, ItemEditorHubGUI.STATS_SLOT, ItemEditorHubGUI.RULES_SLOT,
                ItemEditorHubGUI.ENCHANTMENTS_SLOT, ItemEditorHubGUI.EFFECTS_SLOT, ItemEditorHubGUI.SOCKETS_SLOT,
                ItemEditorHubGUI.SKINS_SLOT, ItemEditorHubGUI.UPGRADES_SLOT, ItemEditorHubGUI.TRIGGERS_SLOT,
                ItemEditorHubGUI.ABILITIES_SLOT, ItemEditorHubGUI.RECIPES_SLOT, ItemEditorHubGUI.CUSTOM_DATA_SLOT,
                ItemEditorHubGUI.SAVE_SLOT, ItemEditorHubGUI.CANCEL_SLOT);
        assertMenu(DisplayEditorGUI.BACKGROUND, DisplayEditorGUI.SIZE, 0, DisplayEditorGUI.PREVIEW_SLOT,
                DisplayEditorGUI.MATERIAL_SLOT, DisplayEditorGUI.RENAME_SLOT, DisplayEditorGUI.LORE_SLOT,
                DisplayEditorGUI.CMD_SLOT, DisplayEditorGUI.RARITY_SLOT, DisplayEditorGUI.GLOW_SLOT,
                DisplayEditorGUI.UNBREAKABLE_SLOT, DisplayEditorGUI.MATERIAL_EXTRAS_SLOT,
                DisplayEditorGUI.BACK_SLOT);
        // Los extras los pone un ítem: no todos los materiales los admiten.
        assertMenu(MaterialExtrasEditorGUI.BACKGROUND, MaterialExtrasEditorGUI.SIZE, 0,
                MaterialExtrasEditorGUI.PREVIEW_SLOT, MaterialExtrasEditorGUI.BACK_SLOT);
        assertMenu(RulesEditorGUI.BACKGROUND, RulesEditorGUI.SIZE, 0, RulesEditorGUI.LEVEL_SLOT,
                RulesEditorGUI.RACE_SLOT, RulesEditorGUI.CLASS_SLOT, RulesEditorGUI.PROFESSION_SLOT,
                RulesEditorGUI.SKILL_SLOT, RulesEditorGUI.TRAIT_SLOT, RulesEditorGUI.PERMISSION_SLOT,
                RulesEditorGUI.MONEY_REQ_SLOT, RulesEditorGUI.QUESTS_SLOT, RulesEditorGUI.DURABILITY_TOGGLE_SLOT,
                RulesEditorGUI.DURABILITY_MAX_SLOT, RulesEditorGUI.REPAIRABLE_SLOT, RulesEditorGUI.DEGRADE_SLOT,
                RulesEditorGUI.AUTO_REPAIR_SLOT, RulesEditorGUI.SELL_SLOT, RulesEditorGUI.BUY_SLOT,
                RulesEditorGUI.BACK_SLOT);
        assertMenu(AbilityEditGUI.BACKGROUND, AbilityEditGUI.SIZE, 0, AbilityEditGUI.RENAME_SLOT,
                AbilityEditGUI.PASSIVE_SLOT, AbilityEditGUI.TRIGGER_SLOT, AbilityEditGUI.COOLDOWN_SLOT,
                AbilityEditGUI.CONDITIONS_SLOT, AbilityEditGUI.ACTIONS_SLOT, AbilityEditGUI.BACK_SLOT);
    }

    @Test
    void theListsDrawTheirButtonsAndHoles() throws IOException {
        // Las flechas son ítems: no siempre hay más páginas.
        assertMenu(ItemBrowserGUI.BACKGROUND, ItemBrowserGUI.SIZE, 44, ItemBrowserGUI.NEW_SLOT,
                ItemBrowserGUI.SEARCH_SLOT, ItemBrowserGUI.ALL_CATEGORIES_SLOT, ItemBrowserGUI.CLEAR_SEARCH_SLOT);
        assertMenu(MaterialPickerGUI.BACKGROUND, MaterialPickerGUI.SIZE, 45, MaterialPickerGUI.SEARCH_SLOT,
                MaterialPickerGUI.BACK_SLOT, MaterialPickerGUI.CLEAR_FILTER_SLOT);
        assertMenu(RarityPickerGUI.BACKGROUND, RarityPickerGUI.SIZE, 45, RarityPickerGUI.BACK_SLOT);
        assertMenu(PackSelectorGUI.BACKGROUND, PackSelectorGUI.SIZE, 36, PackSelectorGUI.NEW_SLOT,
                PackSelectorGUI.CANCEL_SLOT);
        assertMenu(StatsEditorGUI.BACKGROUND, StatsEditorGUI.SIZE, 27, StatsEditorGUI.ADD_CUSTOM_STAT_SLOT,
                StatsEditorGUI.ADD_CUSTOM_ATTRIBUTE_SLOT, StatsEditorGUI.BACK_SLOT);
        assertMenu(EnchantmentsEditorGUI.BACKGROUND, EnchantmentsEditorGUI.SIZE, 18,
                EnchantmentsEditorGUI.ADD_VANILLA_SLOT, EnchantmentsEditorGUI.ADD_CUSTOM_SLOT,
                EnchantmentsEditorGUI.BACK_SLOT);
        assertMenu(EffectsEditorGUI.BACKGROUND, EffectsEditorGUI.SIZE, 36, EffectsEditorGUI.ADD_SLOT,
                EffectsEditorGUI.BACK_SLOT);
        assertMenu(SocketsEditorGUI.BACKGROUND, SocketsEditorGUI.SIZE, 36, SocketsEditorGUI.ADD_SLOT,
                SocketsEditorGUI.BACK_SLOT);
        assertMenu(SkinsEditorGUI.BACKGROUND, SkinsEditorGUI.SIZE, 36, SkinsEditorGUI.ADD_SLOT,
                SkinsEditorGUI.BACK_SLOT);
        assertMenu(UpgradesEditorGUI.BACKGROUND, UpgradesEditorGUI.SIZE, 36, UpgradesEditorGUI.ADD_SLOT,
                UpgradesEditorGUI.BACK_SLOT);
        assertMenu(AbilitiesEditorGUI.BACKGROUND, AbilitiesEditorGUI.SIZE, 36, AbilitiesEditorGUI.ADD_SLOT,
                AbilitiesEditorGUI.BACK_SLOT);
        assertMenu(ActionListEditorGUI.BACKGROUND, ActionListEditorGUI.SIZE, 36, ActionListEditorGUI.ADD_SLOT,
                ActionListEditorGUI.BACK_SLOT);
        assertMenu(CustomDataEditorGUI.BACKGROUND, CustomDataEditorGUI.SIZE, 36, CustomDataEditorGUI.ADD_SLOT,
                CustomDataEditorGUI.BACK_SLOT);
        assertMenu(TriggersEditorGUI.BACKGROUND, TriggersEditorGUI.SIZE, 36, TriggersEditorGUI.BACK_SLOT);
        assertMenu(RecipesEditorGUI.BACKGROUND, RecipesEditorGUI.SIZE, 36, RecipesEditorGUI.ADD_SHAPELESS_SLOT,
                RecipesEditorGUI.ADD_SHAPED_SLOT, RecipesEditorGUI.ADD_FURNACE_SLOT,
                RecipesEditorGUI.ADD_STONECUTTER_SLOT, RecipesEditorGUI.BACK_SLOT);
    }

    /** Las placas están en {@code plates} y en ninguna otra casilla, y las {@code holes} primeras tienen hueco. */
    private static void assertMenu(String id, int size, int holes, int... plates) throws IOException {
        assertNotNull(MenuArtTest.class.getResource(BASE + "font/menus/" + id + ".json"), id + ": falta su fuente");
        URL file = MenuArtTest.class.getResource(BASE + "textures/menus/" + id + ".png");
        assertNotNull(file, id + ": falta su dibujo");
        BufferedImage image = ImageIO.read(file);
        assertEquals(176, image.getWidth());
        assertEquals(114 + size * 2, image.getHeight(), id + ": un alto que no es el del menú descuadra el dibujo");
        int hole = image.getRGB(12, 30 + size * 2 + 12); // una casilla del inventario: todas son del mismo color
        for (int slot = 0; slot < size; slot++) {
            int current = slot;
            int x = 7 + slot % 9 * 18;
            int y = 17 + slot / 9 * 18;
            assertEquals(Arrays.stream(plates).anyMatch(s -> s == current), plate(image, x, y),
                    id + ", placa en la casilla " + slot);
            if (slot < holes) {
                assertEquals(hole, image.getRGB(x + 5, y + 12), id + ", hueco en la casilla " + slot);
            }
        }
    }

    /** El marco mide dos píxeles; la placa de al lado puede tapar uno, así que vale verlo entero por un lado. */
    private static boolean plate(BufferedImage image, int x, int y) {
        return rim(image, x, y + 9) && rim(image, x + 1, y + 9)
                || rim(image, x + 17, y + 9) && rim(image, x + 18, y + 9)
                || rim(image, x + 3, y + 1) && rim(image, x + 14, y + 1);
    }

    private static boolean rim(BufferedImage image, int x, int y) {
        return image.getRGB(x, y) == RIM;
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/items"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith("GUI.java"))
                    .filter(f -> !f.endsWith("PaginatedGUI.java"))
                    .toList();
            assertEquals(21, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("ItemMenus.title("), menu + ": sin fondo dibujado");
            }
        }
    }

    @Test
    void everythingElseThePackNeedsIsInTheJar() {
        for (String item : List.of("invisible", "previous", "next", "on", "off", "color", "cabeza", "adorno")) {
            assertNotNull(getClass().getResource(BASE + "items/menus/" + item + ".json"), item);
            assertNotNull(getClass().getResource(BASE + "models/menus/" + item + ".json"), item);
            assertNotNull(getClass().getResource(BASE + "textures/item/menus/" + item + ".png"), item);
        }
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
