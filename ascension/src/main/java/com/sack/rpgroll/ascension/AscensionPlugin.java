package com.sack.rpgroll.ascension;

import com.sack.rpgroll.ascension.engine.AchievementEngine;
import com.sack.rpgroll.ascension.engine.FactionEngine;
import com.sack.rpgroll.ascension.engine.JobEvolutionEngine;
import com.sack.rpgroll.ascension.engine.ProgressService;
import com.sack.rpgroll.ascension.engine.ProgressTask;
import com.sack.rpgroll.ascension.engine.RewardService;
import com.sack.rpgroll.ascension.engine.SecretEngine;
import com.sack.rpgroll.ascension.engine.TitleEngine;
import com.sack.rpgroll.ascension.listener.MobProgressListener;
import com.sack.rpgroll.ascension.listener.ProgressListener;
import com.sack.rpgroll.ascension.listener.QuestProgressListener;
import com.sack.rpgroll.ascension.listener.SecretSelectionListener;
import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.license.identity.LicenseIdentity;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.resource.DirectoryCreator;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.ascension.command.AscendAdminCommand;
import com.sack.rpgroll.ascension.command.AscendCommand;
import com.sack.rpgroll.ascension.core.AffinityManager;
import com.sack.rpgroll.ascension.core.ClassSpecializationManager;
import com.sack.rpgroll.ascension.core.PrestigeManager;
import com.sack.rpgroll.ascension.core.RaceEvolutionManager;
import com.sack.rpgroll.ascension.deferred.AchievementManager;
import com.sack.rpgroll.ascension.deferred.FactionManager;
import com.sack.rpgroll.ascension.deferred.JobEvolutionManager;
import com.sack.rpgroll.ascension.deferred.LegacyManager;
import com.sack.rpgroll.ascension.deferred.SecretUnlockManager;
import com.sack.rpgroll.ascension.deferred.TitleManager;
import com.sack.rpgroll.ascension.engine.AscensionEngine;
import com.sack.rpgroll.ascension.gui.AscensionMenus;
import com.sack.rpgroll.ascension.gui.MenuPrompts;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ascension.integration.AscensionPlaceholders;
import com.sack.rpgroll.ascension.listener.AffinityCombatListener;
import com.sack.rpgroll.ascension.listener.PlayerSessionListener;
import com.sack.rpgroll.ascension.player.AscensionPlayerStateManager;
import com.sack.rpgroll.ascension.requirement.AscensionRequirementChecker;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class AscensionPlugin extends JavaPlugin {

    private static final String EXP_BONUS_SOURCE = "rpgroll-ascension:prestige";

    private static final List<String> DIRECTORIES = List.of(
            "evolutions", "specializations", "prestige", "affinities",
            "job-evolutions", "secrets", "factions", "achievements", "titles", "legacy");

    private RaceEvolutionManager evolutionManager;
    private ClassSpecializationManager specializationManager;
    private PrestigeManager prestigeManager;
    private AffinityManager affinityManager;
    private JobEvolutionManager jobEvolutionManager;
    private SecretUnlockManager secretUnlockManager;
    private FactionManager factionManager;
    private AchievementManager achievementManager;
    private TitleManager titleManager;
    private LegacyManager legacyManager;
    private AscensionEngine engine;
    private ProgressService progressService;
    private LangManager langManager;
    private boolean menusServed; // SackResourcePack tiene los fondos del jar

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

        langManager = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        langManager.reload(getConfig().getString("language", "es"));

        menusServed = ModuleAssetSync.registerEmbeddedPack(this);
        if (menusServed) {
            getLogger().info("✔ Menús registrados en SackResourcePack (aplica con /srp publish).");
        }
        registerMenus();

        new DirectoryCreator(this).create(DIRECTORIES);
        new ResourceCopier(this).copyDirectories(DIRECTORIES);

        evolutionManager = new RaceEvolutionManager(this);
        specializationManager = new ClassSpecializationManager(this);
        prestigeManager = new PrestigeManager(this);
        affinityManager = new AffinityManager(this);
        jobEvolutionManager = new JobEvolutionManager(this);
        secretUnlockManager = new SecretUnlockManager(this);
        factionManager = new FactionManager(this);
        achievementManager = new AchievementManager(this);
        titleManager = new TitleManager(this);
        legacyManager = new LegacyManager(this);

        evolutionManager.initialize();
        specializationManager.initialize();
        prestigeManager.initialize();
        affinityManager.initialize();
        jobEvolutionManager.initialize();
        secretUnlockManager.initialize();
        factionManager.initialize();
        achievementManager.initialize();
        titleManager.initialize();
        legacyManager.initialize();

        AscensionPlayerStateManager stateManager = new AscensionPlayerStateManager(this);
        AscensionRequirementChecker requirementChecker = new AscensionRequirementChecker(langManager);

        engine = new AscensionEngine(this, stateManager, evolutionManager, specializationManager, prestigeManager,
                legacyManager, requirementChecker, langManager);

        // El bono de prestigio solo se mostraba; así entra en la experiencia que se gana.
        com.sack.rpgroll.api.RPGRollAPI.get().getExperienceBonusService()
                .registerSource(EXP_BONUS_SOURCE, engine::getExperienceBonusPercent);

        RewardService rewardService = new RewardService(this, stateManager, langManager);
        TitleEngine titleEngine = new TitleEngine(titleManager, stateManager, requirementChecker, langManager);
        FactionEngine factionEngine = new FactionEngine(factionManager, stateManager, rewardService, langManager);
        rewardService.wire(titleEngine, factionEngine, engine::reapplyBonuses);
        // La reputación de cada jugador con una facción le mueve los precios en las tiendas de esa facción.
        com.sack.rpgroll.common.price.Prices.register(this, (player, faction) -> faction == null ? 0
                : factionManager.get(faction).flatMap(f -> factionEngine.currentRank(player, f))
                        .map(rank -> rank.priceDiscount() / 100.0).orElse(0.0));
        AchievementEngine achievementEngine = new AchievementEngine(achievementManager, stateManager, rewardService,
                langManager);
        JobEvolutionEngine jobEvolutionEngine = new JobEvolutionEngine(this, jobEvolutionManager, stateManager,
                rewardService, langManager);
        SecretEngine secretEngine = new SecretEngine(secretUnlockManager, stateManager, requirementChecker,
                langManager);
        engine.setSecretEngine(secretEngine);

        progressService = new ProgressService(achievementEngine, factionEngine, titleEngine, jobEvolutionEngine,
                secretEngine);

        ChatPromptManager chatPromptManager = new MenuPrompts(this, langManager);
        getServer().getPluginManager().registerEvents(chatPromptManager, this);

        getServer().getPluginManager().registerEvents(new PlayerSessionListener(engine, langManager,
                getConfig().getInt("talent-points.from-level", 20), getConfig().getInt("talent-points.per-level", 1)), this);
        getServer().getPluginManager().registerEvents(
                new AffinityCombatListener(affinityManager, stateManager), this);
        getServer().getPluginManager().registerEvents(new ProgressListener(this, progressService), this);
        getServer().getPluginManager().registerEvents(new SecretSelectionListener(secretEngine), this);

        // Estos dos referencian clases de otros addons: solo si están
        // habilitados, o Ascension no arrancaría sin ellos.
        if (getServer().getPluginManager().isPluginEnabled("RPGRoll-Quests")) {
            getServer().getPluginManager().registerEvents(new QuestProgressListener(progressService), this);
        }
        if (getServer().getPluginManager().isPluginEnabled("RPGRoll-Mobs")) {
            getServer().getPluginManager().registerEvents(new MobProgressListener(progressService), this);
        }

        getServer().getScheduler().runTaskTimer(this, new ProgressTask(progressService, stateManager),
                ProgressTask.PERIOD, ProgressTask.PERIOD);

        // Tras un /reload hay jugadores dentro que no pasan por el join.
        getServer().getScheduler().runTaskLater(this,
                () -> getServer().getOnlinePlayers().forEach(progressService::refresh), 40L);

        registerCommand("ascend", new AscendCommand(engine, progressService, factionManager, titleManager,
                langManager));
        registerCommand("ascendadmin", new AscendAdminCommand(engine, progressService, achievementManager,
                titleManager, affinityManager, jobEvolutionManager, secretUnlockManager, factionManager,
                chatPromptManager, langManager, this));

        registerPlaceholders();

        getLogger().info("✔ RPGRoll-Ascension habilitado. " + evolutionManager.count() + " evolución(es), "
                + specializationManager.count() + " especialización(es), " + affinityManager.count()
                + " afinidad(es), " + prestigeManager.count() + " rango(s) de prestigio, "
                + achievementManager.count() + " logro(s), " + factionManager.count() + " facción(es), "
                + titleManager.count() + " título(s), " + jobEvolutionManager.count() + " rango(s) de oficio, "
                + secretUnlockManager.count() + " secreto(s).");
    }

    private void registerPlaceholders() {

        if (!getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }

        new AscensionPlaceholders(this, engine, progressService, titleManager, factionManager).register();
        getLogger().info("✔ Placeholders registrados en PlaceholderAPI (%rpgrollascension_...%)");
    }

    @Override
    public void onDisable() {
        if (com.sack.rpgroll.api.RPGRollAPI.isReady()) {
            com.sack.rpgroll.api.RPGRollAPI.get().getExperienceBonusService().unregisterSource(EXP_BONUS_SOURCE);
        }
        if (engine != null) {
            engine.getStateManager().saveAll();
        }
    }

    private void registerCommand(String name, org.bukkit.command.CommandExecutor executor) {

        String[] info = metaFor(name);

        // WorldEdit también registra /ascend: los alias dejan entrar igual sin el prefijo del plugin.
        java.util.List<String> aliases = name.equals("ascend") ? java.util.List.of("ascension", "ascender")
                : java.util.List.of();

        com.sack.rpgroll.common.command.BrigadierCommands.register(this, name, info[0], aliases, executor,
                executor instanceof org.bukkit.command.TabCompleter completer ? completer : null,
                info[1].isEmpty() ? null : info[1]);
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
            case "ascend" -> new String[] { "Comandos de progresión avanzada para jugadores", "" };
            case "ascendadmin" -> new String[] { "Comandos administrativos de Ascension", "rpgrollascension.admin.*" };
            default -> new String[] { "", "" };
        };
    }

    /** Los fondos según {@code menus.pack}; el reload del comando admin los vuelve a leer. */
    public void registerMenus() {
        AscensionMenus.register(getConfig().getString("menus.pack"), menusServed);
    }

    // ============ API pública para otros addons ============

    public AscensionEngine getEngine() {
        return engine;
    }

    /** Logros, facciones, títulos, rangos de oficio y secretos. */
    public ProgressService getProgressService() {
        return progressService;
    }

    public RaceEvolutionManager getEvolutionManager() {
        return evolutionManager;
    }

    public ClassSpecializationManager getSpecializationManager() {
        return specializationManager;
    }

    public PrestigeManager getPrestigeManager() {
        return prestigeManager;
    }

    public AffinityManager getAffinityManager() {
        return affinityManager;
    }

    public JobEvolutionManager getJobEvolutionManager() {
        return jobEvolutionManager;
    }

    public SecretUnlockManager getSecretUnlockManager() {
        return secretUnlockManager;
    }

    public FactionManager getFactionManager() {
        return factionManager;
    }

    public AchievementManager getAchievementManager() {
        return achievementManager;
    }

    public TitleManager getTitleManager() {
        return titleManager;
    }

    public LegacyManager getLegacyManager() {
        return legacyManager;
    }

    public LangManager getLangManager() {
        return langManager;
    }

}
