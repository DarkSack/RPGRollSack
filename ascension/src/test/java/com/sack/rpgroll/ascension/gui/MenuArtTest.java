package com.sack.rpgroll.ascension.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** Los fondos viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    @Test
    void theListsDrawTheirButtonsAndHoles() throws IOException {
        MenuArt.assertPlates(AchievementBrowserGUI.ID, AchievementBrowserGUI.SIZE, AchievementBrowserGUI.NEW_SLOT,
                AchievementBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(AffinityBrowserGUI.ID, AffinityBrowserGUI.SIZE, AffinityBrowserGUI.NEW_SLOT,
                AffinityBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(ClassSpecializationBrowserGUI.ID, ClassSpecializationBrowserGUI.SIZE,
                ClassSpecializationBrowserGUI.NEW_SLOT, ClassSpecializationBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(FactionBrowserGUI.ID, FactionBrowserGUI.SIZE, FactionBrowserGUI.NEW_SLOT,
                FactionBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(JobEvolutionBrowserGUI.ID, JobEvolutionBrowserGUI.SIZE, JobEvolutionBrowserGUI.NEW_SLOT,
                JobEvolutionBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(LegacyBrowserGUI.ID, LegacyBrowserGUI.SIZE, LegacyBrowserGUI.NEW_SLOT,
                LegacyBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(PrestigeBrowserGUI.ID, PrestigeBrowserGUI.SIZE, PrestigeBrowserGUI.NEW_SLOT,
                PrestigeBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(RaceEvolutionBrowserGUI.ID, RaceEvolutionBrowserGUI.SIZE,
                RaceEvolutionBrowserGUI.NEW_SLOT, RaceEvolutionBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(SecretUnlockBrowserGUI.ID, SecretUnlockBrowserGUI.SIZE, SecretUnlockBrowserGUI.NEW_SLOT,
                SecretUnlockBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(TitleBrowserGUI.ID, TitleBrowserGUI.SIZE, TitleBrowserGUI.NEW_SLOT,
                TitleBrowserGUI.BACK_SLOT);
        MenuArt.assertHoles(AchievementBrowserGUI.ID, AchievementBrowserGUI.SIZE, 0, AchievementBrowserGUI.LIST_SLOTS - 1);
        MenuArt.assertHoles(AffinityBrowserGUI.ID, AffinityBrowserGUI.SIZE, 0, AffinityBrowserGUI.LIST_SLOTS - 1);
        MenuArt.assertHoles(ClassSpecializationBrowserGUI.ID, ClassSpecializationBrowserGUI.SIZE, 0, ClassSpecializationBrowserGUI.LIST_SLOTS - 1);
        MenuArt.assertHoles(FactionBrowserGUI.ID, FactionBrowserGUI.SIZE, 0, FactionBrowserGUI.LIST_SLOTS - 1);
        MenuArt.assertHoles(JobEvolutionBrowserGUI.ID, JobEvolutionBrowserGUI.SIZE, 0, JobEvolutionBrowserGUI.LIST_SLOTS - 1);
        MenuArt.assertHoles(LegacyBrowserGUI.ID, LegacyBrowserGUI.SIZE, 0, LegacyBrowserGUI.LIST_SLOTS - 1);
        MenuArt.assertHoles(PrestigeBrowserGUI.ID, PrestigeBrowserGUI.SIZE, 0, PrestigeBrowserGUI.LIST_SLOTS - 1);
        MenuArt.assertHoles(RaceEvolutionBrowserGUI.ID, RaceEvolutionBrowserGUI.SIZE, 0, RaceEvolutionBrowserGUI.LIST_SLOTS - 1);
        MenuArt.assertHoles(SecretUnlockBrowserGUI.ID, SecretUnlockBrowserGUI.SIZE, 0, SecretUnlockBrowserGUI.LIST_SLOTS - 1);
        MenuArt.assertHoles(TitleBrowserGUI.ID, TitleBrowserGUI.SIZE, 0, TitleBrowserGUI.LIST_SLOTS - 1);
    }

    @Test
    void theEditorsDrawTheirButtons() throws IOException {
        MenuArt.assertPlates(AchievementEditorGUI.ID, AchievementEditorGUI.SIZE, AchievementEditorGUI.NAME_SLOT,
                AchievementEditorGUI.DESCRIPTION_SLOT, AchievementEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(AffinityEditorGUI.ID, AffinityEditorGUI.SIZE, AffinityEditorGUI.NAME_SLOT,
                AffinityEditorGUI.OPPOSING_SLOT, AffinityEditorGUI.RESIST_SLOT, AffinityEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(ClassSpecializationEditorGUI.ID, ClassSpecializationEditorGUI.SIZE,
                ClassSpecializationEditorGUI.BASE_CLASS_SLOT, ClassSpecializationEditorGUI.NAME_SLOT,
                ClassSpecializationEditorGUI.REQUIREMENTS_SLOT, ClassSpecializationEditorGUI.STATS_SLOT,
                ClassSpecializationEditorGUI.RESTRICTIONS_SLOT, ClassSpecializationEditorGUI.EQUIPMENT_SLOT,
                ClassSpecializationEditorGUI.TALENT_ADD_SLOT, ClassSpecializationEditorGUI.TALENT_REMOVE_SLOT,
                ClassSpecializationEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(FactionEditorGUI.ID, FactionEditorGUI.SIZE, FactionEditorGUI.NAME_SLOT,
                FactionEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(JobEvolutionEditorGUI.ID, JobEvolutionEditorGUI.SIZE,
                JobEvolutionEditorGUI.BASE_JOB_SLOT, JobEvolutionEditorGUI.NAME_SLOT,
                JobEvolutionEditorGUI.LEVEL_SLOT, JobEvolutionEditorGUI.RECIPES_SLOT,
                JobEvolutionEditorGUI.TOOLS_SLOT, JobEvolutionEditorGUI.QUESTS_SLOT, JobEvolutionEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(LegacyEditorGUI.ID, LegacyEditorGUI.SIZE, LegacyEditorGUI.PRESTIGE_SLOT,
                LegacyEditorGUI.BONUS_SLOT, LegacyEditorGUI.STAT_POINTS_SLOT, LegacyEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(PrestigeEditorGUI.ID, PrestigeEditorGUI.SIZE, PrestigeEditorGUI.LEVEL_SLOT,
                PrestigeEditorGUI.BONUS_SLOT, PrestigeEditorGUI.SKILLS_SLOT, PrestigeEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(RaceEvolutionEditorGUI.ID, RaceEvolutionEditorGUI.SIZE,
                RaceEvolutionEditorGUI.BASE_RACE_SLOT, RaceEvolutionEditorGUI.NAME_SLOT,
                RaceEvolutionEditorGUI.REQUIREMENTS_SLOT, RaceEvolutionEditorGUI.STATS_SLOT,
                RaceEvolutionEditorGUI.TRAITS_SLOT, RaceEvolutionEditorGUI.SKILLS_SLOT,
                RaceEvolutionEditorGUI.AFFINITIES_SLOT, RaceEvolutionEditorGUI.RESISTANCES_SLOT,
                RaceEvolutionEditorGUI.WEAKNESSES_SLOT, RaceEvolutionEditorGUI.PROFESSIONS_SLOT,
                RaceEvolutionEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(SecretUnlockEditorGUI.ID, SecretUnlockEditorGUI.SIZE, SecretUnlockEditorGUI.TYPE_SLOT,
                SecretUnlockEditorGUI.TARGET_SLOT, SecretUnlockEditorGUI.REQUIREMENTS_SLOT,
                SecretUnlockEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(TitleEditorGUI.ID, TitleEditorGUI.SIZE, TitleEditorGUI.NAME_SLOT,
                TitleEditorGUI.BACK_SLOT);
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/ascension"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> read(f).contains(" extends InventoryGUI")).toList();
            assertEquals(20, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("AscensionMenus.title(ID, "), menu + ": sin fondo dibujado");
                assertFalse(read(menu).contains("ItemBuilder.createFiller()") || read(menu).contains("GLASS_PANE"),
                        menu + ": el cristal taparía el fondo");
            }
        }
    }

    @Test
    void theInvisibleModelAndThePackDescriptorAreInTheJar() {
        assertNotNull(getClass().getResource(MenuArt.BASE + "items/menus/invisible.json"));
        assertNotNull(getClass().getResource(MenuArt.BASE + "models/menus/invisible.json"));
        assertNotNull(getClass().getResource(MenuArt.BASE + "textures/item/menus/invisible.png"));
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
