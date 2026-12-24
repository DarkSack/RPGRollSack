package com.sack.rpgroll.guilds;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.guilds.gui.GuildMenus;
import com.sack.rpgroll.guilds.gui.MenuPrompts;
import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.license.identity.LicenseIdentity;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.resource.DirectoryCreator;
import com.sack.rpgroll.common.resource.ResourceCopier;

import com.sack.rpgroll.guilds.buff.BuffCalculator;
import com.sack.rpgroll.guilds.buff.BuffCombatListener;
import com.sack.rpgroll.guilds.buff.BuffTickTask;
import com.sack.rpgroll.guilds.command.GuildAdminCommand;
import com.sack.rpgroll.guilds.command.GuildCommand;
import com.sack.rpgroll.guilds.command.TeamCommand;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.guilds.guild.GuildCreationRequirements;
import com.sack.rpgroll.guilds.guild.GuildManager;
import com.sack.rpgroll.guilds.guild.achievement.GuildAchievementChecker;
import com.sack.rpgroll.guilds.guild.chat.GuildChatListener;
import com.sack.rpgroll.guilds.guild.diplomacy.GuildDiplomacyManager;
import com.sack.rpgroll.guilds.guild.event.GuildEventReminderTask;
import com.sack.rpgroll.guilds.guild.quest.GuildQuestManager;
import com.sack.rpgroll.guilds.guild.quest.GuildQuestService;
import com.sack.rpgroll.guilds.guild.quest.GuildResourceGatherListener;
import com.sack.rpgroll.guilds.guild.ranking.GuildRankingManager;
import com.sack.rpgroll.guilds.guild.territory.GuildTerritoryProtectionListener;
import com.sack.rpgroll.guilds.integration.GuildsPlaceholders;
import com.sack.rpgroll.guilds.listener.PlayerQuitCleanupListener;
import com.sack.rpgroll.guilds.team.TeamManager;
import com.sack.rpgroll.guilds.team.chat.TeamChatListener;
import com.sack.rpgroll.guilds.team.hud.TeamHudTask;
import com.sack.rpgroll.guilds.team.matchmaking.TeamMatchmakingQueue;
import com.sack.rpgroll.guilds.team.ping.TeamPingManager;

import org.bukkit.command.CommandExecutor;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class GuildsPlugin extends JavaPlugin {

    private static final List<String> DIRECTORIES = List.of("quests", "guilds");

    private TeamManager teamManager;
    private TeamMatchmakingQueue matchmakingQueue;
    private TeamPingManager pingManager;
    private TeamChatListener teamChatListener;

    private GuildManager guildManager;
    private GuildQuestManager questManager;
    private GuildQuestService questService;
    private GuildDiplomacyManager diplomacyManager;
    private GuildChatListener guildChatListener;
    private GuildRankingManager rankingManager;

    private BuffCalculator buffCalculator;
    private ChatPromptManager chatPromptManager;
    private GuildServices services;
    private LangManager langManager;
    private boolean packServed; // SackResourcePack tiene los fondos del jar

    @Override
    public void onEnable() {
        if (!LicenseGate.verify(this, LicenseIdentity.RESOURCE_ID, LicenseIdentity.PRODUCT_SLUG,
                LicenseIdentity.VERIFY_TOKEN)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (!LibVersion.atLeast(this, "1.1.16")) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        GuildsAPI.init(this);

        saveDefaultConfig();

        new DirectoryCreator(this).create(DIRECTORIES);
        new ResourceCopier(this).copyDirectories(DIRECTORIES);

        // LangManager - Mensajes por idioma (lang/es.yml, en.yml, pt_BR.yml)
        langManager = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        langManager.reload(getConfig().getString("language", "es"));
        packServed = ModuleAssetSync.registerEmbeddedPack(this);
        if (packServed) {
            getLogger().info("✔ Menús registrados en SackResourcePack (aplica con /srp publish).");
        }
        registerMenus();

        teamManager = new TeamManager();
        matchmakingQueue = new TeamMatchmakingQueue(teamManager);
        pingManager = new TeamPingManager(teamManager);
        teamChatListener = new TeamChatListener(teamManager);
        getServer().getPluginManager().registerEvents(teamChatListener, this);

        guildManager = new GuildManager(this);
        guildManager.initialize();

        questManager = new GuildQuestManager(this);
        questManager.initialize();
        questService = new GuildQuestService(guildManager, questManager);

        diplomacyManager = new GuildDiplomacyManager(this);
        guildChatListener = new GuildChatListener(guildManager, diplomacyManager);
        getServer().getPluginManager().registerEvents(guildChatListener, this);

        rankingManager = new GuildRankingManager(guildManager);
        buffCalculator = new BuffCalculator(teamManager, guildManager);

        chatPromptManager = new MenuPrompts(this, langManager);
        getServer().getPluginManager().registerEvents(chatPromptManager, this);

        services = new GuildServices(teamManager, matchmakingQueue, pingManager, teamChatListener, guildManager,
                questManager, questService, diplomacyManager, guildChatListener, rankingManager, buffCalculator,
                chatPromptManager, langManager);

        getServer().getPluginManager().registerEvents(
                new GuildResourceGatherListener(guildManager, questService), this);
        getServer().getPluginManager().registerEvents(new GuildTerritoryProtectionListener(guildManager), this);
        getServer().getPluginManager().registerEvents(new BuffCombatListener(buffCalculator), this);
        getServer().getPluginManager().registerEvents(
                new PlayerQuitCleanupListener(teamManager, teamChatListener, guildChatListener), this);

        getServer().getScheduler().runTaskTimer(this, new TeamHudTask(teamManager), 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, pingManager::tick, 10L, 10L);
        getServer().getScheduler().runTaskTimer(this, new BuffTickTask(buffCalculator), 40L, 40L);
        getServer().getScheduler().runTaskTimer(this, new GuildEventReminderTask(guildManager), 200L, 200L);
        getServer().getScheduler().runTaskTimer(this, this::checkAchievements, 600L, 600L);

        GuildCreationRequirements requirements = GuildCreationRequirements.fromConfig(
                getConfig().getConfigurationSection("guild-creation"));

        registerCommand("team", new TeamCommand(teamManager, matchmakingQueue, pingManager, teamChatListener,
                chatPromptManager));
        registerCommand("guild", new GuildCommand(guildManager, services, requirements));
        registerCommand("guildadmin", new GuildAdminCommand(guildManager, questManager, services));

        registerPlaceholders();

        getLogger().info("✔ RPGRoll-Guilds habilitado. " + guildManager.count() + " guild(s) cargadas, "
                + questManager.count() + " quest(s) de guild.");
    }

    private void checkAchievements() {
        GuildAchievementChecker checker = new GuildAchievementChecker();
        guildManager.getAll().forEach(checker::check);
    }

    @Override
    public void onDisable() {
        if (guildManager != null) {
            guildManager.saveAll();
        }
    }

    private void registerCommand(String name, CommandExecutor executor) {

        String[] info = metaFor(name);

        com.sack.rpgroll.common.command.BrigadierCommands.register(this, name, info[0],
                info[1].isEmpty() ? null : info[1], executor);
    }

    /**
     * Descripción y permiso de cada comando.
     * <p>
     * Vivían en {@code plugin.yml}, pero los comandos se registran por
     * Brigadier (ver {@code BrigadierCommands}) para que {@code execute as}
     * entregue al jugador real, y ahí ya no hay YAML de donde leerlos.
     */
    private String[] metaFor(String name) {

        return switch (name) {
            case "team" -> new String[] { "Comandos de equipo temporal", "" };
            case "guild" -> new String[] { "Comandos de guild", "" };
            case "guildadmin" -> new String[] { "Comandos administrativos de guilds", "rpgrollguilds.admin.*" };
            default -> new String[] { "", "" };
        };
    }

    private void registerPlaceholders() {

        if (!getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }

        new GuildsPlaceholders(this, teamManager, guildManager, role -> langManager.name(role)).register();
        getLogger().info("✔ Placeholders registrados en PlaceholderAPI (%rpgrollguilds_...%)");
    }

    // ============ API pública para otros addons (ej. RPGRoll-Dungeons) ============

    public TeamManager getTeamManager() {
        return teamManager;
    }

    public TeamMatchmakingQueue getMatchmakingQueue() {
        return matchmakingQueue;
    }

    public GuildManager getGuildManager() {
        return guildManager;
    }

    public GuildQuestService getQuestService() {
        return questService;
    }

    public BuffCalculator getBuffCalculator() {
        return buffCalculator;
    }

    public GuildServices getServices() {
        return services;
    }

    public LangManager getLangManager() {
        return langManager;
    }

    /** Relee "language" de config.yml y recarga el idioma activo — llamado desde /guildadmin reload. */
    public void reloadLangManager() {
        reloadConfig();
        langManager.reload(getConfig().getString("language", "es"));
        registerMenus();
    }

    /** Los fondos según {@code menus.pack}. */
    private void registerMenus() {
        GuildMenus.register(getConfig().getString("menus.pack"), packServed);
    }

}
