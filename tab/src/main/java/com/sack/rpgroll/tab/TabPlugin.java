package com.sack.rpgroll.tab;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.license.identity.LicenseIdentity;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.resource.DirectoryCreator;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.tab.animation.AnimationEngine;
import com.sack.rpgroll.tab.animation.AnimationManager;
import com.sack.rpgroll.tab.api.TABAPI;
import com.sack.rpgroll.tab.belowname.BelowNameEngine;
import com.sack.rpgroll.tab.belowname.BelowNameManager;
import com.sack.rpgroll.tab.bossbar.BossBarEngine;
import com.sack.rpgroll.tab.bossbar.BossBarManager;
import com.sack.rpgroll.tab.command.TabAdminCommand;
import com.sack.rpgroll.tab.context.ContextManager;
import com.sack.rpgroll.tab.context.ContextResolver;
import com.sack.rpgroll.tab.core.RefreshCoordinator;
import com.sack.rpgroll.tab.integration.ProtocolLibHook;
import com.sack.rpgroll.tab.animation.ProgressBarRenderer;
import com.sack.rpgroll.tab.listener.PlayerLifecycleListener;
import com.sack.rpgroll.tab.options.TabOptionsCommand;
import com.sack.rpgroll.tab.options.TabOptionsStore;
import com.sack.rpgroll.tab.nametag.NametagEngine;
import com.sack.rpgroll.tab.nametag.NametagManager;
import com.sack.rpgroll.tab.placeholder.PlaceholderEngine;
import com.sack.rpgroll.tab.profile.PlayerStateManager;
import com.sack.rpgroll.tab.profile.ProfileManager;
import com.sack.rpgroll.tab.profile.TABProfile;
import com.sack.rpgroll.tab.scoreboard.LineConditionEvaluator;
import com.sack.rpgroll.tab.scoreboard.ScoreboardEngine;
import com.sack.rpgroll.tab.scoreboard.ScoreboardManager;
import com.sack.rpgroll.tab.sorting.SortingEngine;
import com.sack.rpgroll.tab.sorting.SortingManager;
import com.sack.rpgroll.tab.tablist.TabListEngine;
import com.sack.rpgroll.tab.tablist.TablistManager;
import com.sack.rpgroll.tab.teams.PlayerScoreboardService;
import com.sack.rpgroll.tab.teams.TeamsDefinition;
import com.sack.rpgroll.tab.teams.TeamsEngine;
import com.sack.rpgroll.tab.teams.TeamsManager;
import com.sack.rpgroll.tab.visibility.VisibilityEngine;
import com.sack.rpgroll.tab.visibility.WorldVisibilityService;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Optional;

public class TabPlugin extends JavaPlugin {

    private static final List<String> DIRECTORIES = List.of(
            "profiles", "contexts", "animations", "tablists", "sortings", "teams", "nametags", "belownames",
            "scoreboards", "bossbars");

    private static final long ANIMATION_REFRESH_TICKS = 10L;

    private LangManager langManager;

    private PlaceholderEngine placeholderEngine;
    private AnimationEngine animationEngine;
    private AnimationManager animationManager;
    private ContextManager contextManager;
    private ContextResolver contextResolver;
    private ProfileManager profileManager;
    private PlayerStateManager playerStateManager;

    private TablistManager tablistManager;
    private SortingManager sortingManager;
    private SortingEngine sortingEngine;
    private TeamsManager teamsManager;
    private PlayerScoreboardService playerScoreboardService;
    private TeamsEngine teamsEngine;
    private TabListEngine tabListEngine;

    private NametagManager nametagManager;
    private NametagEngine nametagEngine;
    private BelowNameManager belowNameManager;
    private BelowNameEngine belowNameEngine;
    private ScoreboardManager scoreboardManager;
    private ScoreboardEngine scoreboardEngine;
    private BossBarManager bossBarManager;
    private BossBarEngine bossBarEngine;

    private VisibilityEngine visibilityEngine;
    private WorldVisibilityService worldVisibilityService;

    private RefreshCoordinator refreshCoordinator;
    private TabOptionsStore tabOptionsStore;
    private boolean packServed; // SackResourcePack tiene el pack del jar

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

        saveDefaultConfig();
        packServed = ModuleAssetSync.registerEmbeddedPack(this);
        registerMenus();

        new DirectoryCreator(this).create(DIRECTORIES);
        new ResourceCopier(this).copyDirectories(DIRECTORIES);

        langManager = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        langManager.reload(getConfig().getString("language", "es"));

        placeholderEngine = new PlaceholderEngine(this);

        animationManager = new AnimationManager(this);
        animationManager.initialize();
        animationEngine = new AnimationEngine(this);
        animationEngine.start();

        contextManager = new ContextManager(this);
        contextManager.initialize();
        contextResolver = new ContextResolver(contextManager, placeholderEngine);

        profileManager = new ProfileManager(this);
        profileManager.initialize();
        playerStateManager = new PlayerStateManager(contextResolver, profileManager);

        tablistManager = new TablistManager(this);
        tablistManager.initialize();
        sortingManager = new SortingManager(this);
        sortingManager.initialize();
        sortingEngine = new SortingEngine(placeholderEngine);
        teamsManager = new TeamsManager(this);
        teamsManager.initialize();
        registerTeamAffixPlaceholders();
        playerScoreboardService = new PlayerScoreboardService();
        teamsEngine = new TeamsEngine(playerScoreboardService);
        tabOptionsStore = new TabOptionsStore(this);
        registerXpBarPlaceholder();
        tabListEngine = new TabListEngine(tablistManager, sortingManager, sortingEngine, teamsManager, teamsEngine,
                placeholderEngine, animationManager, animationEngine, playerStateManager,
                new LineConditionEvaluator(placeholderEngine), tabOptionsStore);

        nametagManager = new NametagManager(this);
        nametagManager.initialize();
        nametagEngine = new NametagEngine(this, placeholderEngine);
        nametagEngine.start();

        belowNameManager = new BelowNameManager(this);
        belowNameManager.initialize();
        belowNameEngine = new BelowNameEngine(playerScoreboardService, placeholderEngine);

        scoreboardManager = new ScoreboardManager(this);
        scoreboardManager.initializeAndResolve();
        LineConditionEvaluator conditionEvaluator = new LineConditionEvaluator(placeholderEngine);
        scoreboardEngine = new ScoreboardEngine(playerScoreboardService, placeholderEngine, conditionEvaluator,
                animationManager, animationEngine);

        bossBarManager = new BossBarManager(this);
        bossBarManager.initialize();
        bossBarEngine = new BossBarEngine(placeholderEngine);

        visibilityEngine = new VisibilityEngine();
        worldVisibilityService = new WorldVisibilityService(visibilityEngine, playerStateManager, tablistManager);

        refreshCoordinator = new RefreshCoordinator(playerStateManager, tabListEngine, nametagManager, nametagEngine,
                belowNameManager, belowNameEngine, scoreboardManager, scoreboardEngine, bossBarManager, bossBarEngine,
                worldVisibilityService);

        TABAPI.init(refreshCoordinator, playerStateManager, profileManager, contextManager, scoreboardManager,
                tablistManager, bossBarManager, placeholderEngine);

        getServer().getPluginManager().registerEvents(new PlayerLifecycleListener(this, refreshCoordinator), this);

        registerCommand();

        getServer().getScheduler().runTaskTimer(this, refreshCoordinator::tickAnimations,
                ANIMATION_REFRESH_TICKS, ANIMATION_REFRESH_TICKS);

        refreshCoordinator.refreshAll();

        getLogger().info("✔ RPGRoll-TAB habilitado. " + profileManager.count() + " perfil(es), "
                + contextManager.count() + " contexto(s), " + tablistManager.count() + " tablist(s), "
                + scoreboardManager.count() + " scoreboard(s)."
                + (ProtocolLibHook.isPresent() ? "" : " (ProtocolLib no detectado — visibilidad por-viewer deshabilitada)"));
    }

    /** Los fondos según {@code menus.pack} de config.yml. */
    public void registerMenus() {
        MenuSkin.register("tab", MenuSkin.of(getConfig().getString("menus.pack"), "rpgroll_tab:menus", packServed));
    }

    @Override
    public void onDisable() {

        if (animationEngine != null) {
            animationEngine.stop();
        }

        if (nametagEngine != null) {
            nametagEngine.stop();
        }
    }

    /**
     * Registra {@code {prefix}}/{@code {suffix}} a partir del Team activo del
     * jugador (ver teams/). Van aquí, como placeholders del motor, y no como
     * una sustitución especial del tablist, porque —a diferencia de
     * {@code {ping_formatted}}/{@code {gamemode_formatted}}— no dependen de la
     * configuración del elemento que los use: así quedan disponibles por igual
     * en tablist, scoreboard, nametag, belowname y bossbar.
     * <p>
     * Hacen falta explícitamente para el tablist: el cliente solo pinta el
     * prefix/suffix del Team cuando la entrada NO trae un display name propio,
     * y {@link TabListEngine} siempre fija {@code playerListName}, así que sin
     * esto el prefix/suffix del Team nunca se vería en la lista.
     */
    private void registerTeamAffixPlaceholders() {

        placeholderEngine.register("prefix", player -> activeTeams(player).map(TeamsDefinition::prefix).orElse(""));
        placeholderEngine.register("suffix", player -> activeTeams(player).map(TeamsDefinition::suffix).orElse(""));
    }

    /**
     * {@code {xp_bar}}: barra de 20 casillas con el avance de nivel de RPGRoll ({@code %rpgroll_xp_percent%}).
     * Vacía si RPGRoll o PlaceholderAPI no están.
     */
    private void registerXpBarPlaceholder() {

        placeholderEngine.register("xp_bar", player -> {
            String raw = placeholderEngine.resolve("%rpgroll_xp_percent%", player);
            double percent;
            try {
                percent = Double.parseDouble(raw.trim());
            } catch (NumberFormatException e) {
                return "";
            }
            String bar = ProgressBarRenderer.render(percent, 20, '#', '-');
            int filled = (int) bar.chars().filter(c -> c == '#').count();
            return "&a" + "▮".repeat(filled) + "&7" + "▮".repeat(bar.length() - filled);
        });
    }

    private Optional<TeamsDefinition> activeTeams(Player player) {

        return playerStateManager.activeProfile(player)
                .map(TABProfile::teamsId)
                .flatMap(teamsManager::get);
    }

    private void registerCommand() {

        var executor = new TabAdminCommand(profileManager, contextManager, tablistManager, scoreboardManager,
                nametagManager, belowNameManager, bossBarManager, sortingManager, teamsManager, animationManager,
                playerStateManager, refreshCoordinator, langManager);

        // Registrado por Brigadier para que `execute as` entregue al jugador real.
        com.sack.rpgroll.common.command.BrigadierCommands.register(this, "tabadmin",
                "Gestiona perfiles, scoreboards, tablist, nametags y bossbars de RPGRoll-TAB", "rpgrolltab.admin.*", executor);

        com.sack.rpgroll.common.command.BrigadierCommands.register(this, "tab",
                "Elige qué ver en la cabecera y el pie de tu TAB", "rpgrolltab.options",
                new TabOptionsCommand(tabListEngine, tabOptionsStore, langManager));
    }

}
