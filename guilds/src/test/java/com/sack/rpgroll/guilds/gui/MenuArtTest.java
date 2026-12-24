package com.sack.rpgroll.guilds.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;


import com.sack.rpgroll.guilds.gui.guild.GuildAchievementsGUI;
import com.sack.rpgroll.guilds.gui.guild.GuildBrowserGUI;
import com.sack.rpgroll.guilds.gui.guild.GuildCalendarGUI;
import com.sack.rpgroll.guilds.gui.guild.GuildCustomizationGUI;
import com.sack.rpgroll.guilds.gui.guild.GuildDiplomacyGUI;
import com.sack.rpgroll.guilds.gui.guild.GuildHubGUI;
import com.sack.rpgroll.guilds.gui.guild.GuildMembersGUI;
import com.sack.rpgroll.guilds.gui.guild.GuildQuestAdminBrowserGUI;
import com.sack.rpgroll.guilds.gui.guild.GuildQuestAdminEditorGUI;
import com.sack.rpgroll.guilds.gui.guild.GuildQuestsGUI;
import com.sack.rpgroll.guilds.gui.guild.GuildTerritoryGUI;
import com.sack.rpgroll.guilds.gui.guild.GuildUpgradeTreeGUI;
import com.sack.rpgroll.guilds.gui.guild.GuildVaultGUI;
import com.sack.rpgroll.guilds.gui.team.TeamHubGUI;
import com.sack.rpgroll.guilds.guild.upgrade.GuildUpgradeBranch;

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

/** Los fondos (tools/guilds/menus.py) viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_guilds/";
    private static final int RIM = 0xFFFFCE6E;

    @Test
    void theGuildMenusDrawTheirButtons() throws IOException {
        assertMenu(GuildHubGUI.BACKGROUND, GuildHubGUI.SIZE, 0, GuildHubGUI.ICON_SLOT, GuildHubGUI.MEMBERS_SLOT,
                GuildHubGUI.VAULT_SLOT, GuildHubGUI.TERRITORY_SLOT, GuildHubGUI.UPGRADES_SLOT,
                GuildHubGUI.DIPLOMACY_SLOT, GuildHubGUI.QUESTS_SLOT, GuildHubGUI.ACHIEVEMENTS_SLOT,
                GuildHubGUI.CALENDAR_SLOT, GuildHubGUI.CUSTOMIZATION_SLOT, GuildHubGUI.DISBAND_SLOT,
                GuildHubGUI.CLOSE_SLOT);
        assertMenu(GuildCustomizationGUI.BACKGROUND, GuildCustomizationGUI.SIZE, 0, GuildCustomizationGUI.COLOR_SLOT,
                GuildCustomizationGUI.ICON_SLOT, GuildCustomizationGUI.MOTTO_SLOT,
                GuildCustomizationGUI.DESCRIPTION_SLOT, GuildCustomizationGUI.NAME_SLOT,
                GuildCustomizationGUI.BACK_SLOT);
        assertMenu(GuildAchievementsGUI.BACKGROUND, GuildAchievementsGUI.SIZE, 18, GuildAchievementsGUI.BACK_SLOT);
        assertMenu(GuildQuestsGUI.BACKGROUND, GuildQuestsGUI.SIZE, 36, GuildQuestsGUI.BACK_SLOT);
        assertMenu(GuildQuestAdminEditorGUI.BACKGROUND, GuildQuestAdminEditorGUI.SIZE, 0,
                GuildQuestAdminEditorGUI.NAME_SLOT, GuildQuestAdminEditorGUI.TYPE_SLOT,
                GuildQuestAdminEditorGUI.TARGET_REF_SLOT, GuildQuestAdminEditorGUI.TARGET_AMOUNT_SLOT,
                GuildQuestAdminEditorGUI.REWARD_MONEY_SLOT, GuildQuestAdminEditorGUI.REWARD_XP_SLOT,
                GuildQuestAdminEditorGUI.MIN_LEVEL_SLOT, GuildQuestAdminEditorGUI.DESCRIPTION_SLOT,
                GuildQuestAdminEditorGUI.BACK_SLOT);
    }

    @Test
    void theBranchesAndTheTeamAreDrawnToo() throws IOException {
        assertEquals(6, GuildUpgradeBranch.values().length, "una rama más necesita otro botón dibujado");
        assertMenu(GuildUpgradeTreeGUI.BACKGROUND, GuildUpgradeTreeGUI.SIZE, 0, 0, 1, 2, 3, 4, 5,
                GuildUpgradeTreeGUI.BACK_SLOT);
        assertMenu(TeamHubGUI.BACKGROUND, TeamHubGUI.SIZE, 9, TeamHubGUI.INVITE_SLOT, TeamHubGUI.NAME_SLOT,
                TeamHubGUI.COLOR_SLOT, TeamHubGUI.MAX_PLAYERS_SLOT, TeamHubGUI.MIN_LEVEL_SLOT,
                TeamHubGUI.SHARE_XP_SLOT, TeamHubGUI.SHARE_LOOT_SLOT, TeamHubGUI.SHARE_GOLD_SLOT,
                TeamHubGUI.BUFF_XP_SLOT, TeamHubGUI.BUFF_DAMAGE_SLOT, TeamHubGUI.BUFF_REGEN_SLOT,
                TeamHubGUI.BUFF_SPEED_SLOT, TeamHubGUI.LEAVE_SLOT, TeamHubGUI.CLOSE_SLOT);
        assertMenu(TeamHubGUI.NO_TEAM_BACKGROUND, TeamHubGUI.SIZE, 0, TeamHubGUI.NO_TEAM_SLOT,
                TeamHubGUI.CLOSE_SLOT);
    }

    @Test
    void theListsDrawTheirButtonsAndHoles() throws IOException {
        assertMenu(GuildBrowserGUI.BACKGROUND, GuildBrowserGUI.SIZE, 45, GuildBrowserGUI.CLOSE_SLOT);
        assertMenu(GuildMembersGUI.BACKGROUND, GuildMembersGUI.SIZE, 45, GuildMembersGUI.INVITE_SLOT,
                GuildMembersGUI.BACK_SLOT);
        assertMenu(GuildVaultGUI.BACKGROUND, GuildVaultGUI.SIZE, 45, GuildVaultGUI.DEPOSIT_MONEY_SLOT,
                GuildVaultGUI.WITHDRAW_MONEY_SLOT, GuildVaultGUI.LOG_SLOT, GuildVaultGUI.BALANCE_SLOT,
                GuildVaultGUI.BACK_SLOT);
        assertMenu(GuildDiplomacyGUI.BACKGROUND, GuildDiplomacyGUI.SIZE, 45, GuildDiplomacyGUI.BACK_SLOT);
        assertMenu(GuildTerritoryGUI.BACKGROUND, GuildTerritoryGUI.SIZE, 36, GuildTerritoryGUI.CLAIM_SLOT,
                GuildTerritoryGUI.BACK_SLOT);
        assertMenu(GuildCalendarGUI.BACKGROUND, GuildCalendarGUI.SIZE, 36, GuildCalendarGUI.ADD_SLOT,
                GuildCalendarGUI.BACK_SLOT);
        assertMenu(GuildQuestAdminBrowserGUI.BACKGROUND, GuildQuestAdminBrowserGUI.SIZE, 36,
                GuildQuestAdminBrowserGUI.NEW_SLOT, GuildQuestAdminBrowserGUI.BACK_SLOT);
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
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/guilds"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith("GUI.java")
                    && !f.endsWith("PaginatedGUI.java"))
                    .toList();
            assertEquals(14, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("GuildMenus.title("), menu + ": sin fondo dibujado");
            }
        }
    }

    @Test
    void everythingElseThePackNeedsIsInTheJar() {
        for (String item : List.of("invisible", "previous", "next", "candado", "comparte_xp_on", "comparte_xp_off",
                "comparte_loot_on", "comparte_loot_off", "comparte_oro_on", "comparte_oro_off", "buff_xp_on",
                "buff_xp_off", "buff_damage_on", "buff_damage_off", "buff_regen_on", "buff_regen_off",
                "buff_speed_on", "buff_speed_off")) {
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
