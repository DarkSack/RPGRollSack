package com.sack.rpgroll.dungeons;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.license.identity.LicenseIdentity;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.resource.DirectoryCreator;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.common.structure.BlockSources;
import com.sack.rpgroll.dungeons.access.EntryService;
import com.sack.rpgroll.dungeons.access.NpcListener;
import com.sack.rpgroll.dungeons.access.PortalListener;
import com.sack.rpgroll.dungeons.access.PortalStore;
import com.sack.rpgroll.dungeons.access.PortalWand;
import com.sack.rpgroll.dungeons.gui.DungeonEntryGUI;
import com.sack.rpgroll.dungeons.command.DungeonAdminCommand;
import com.sack.rpgroll.dungeons.command.DungeonCommand;
import com.sack.rpgroll.dungeons.core.DungeonManager;
import com.sack.rpgroll.dungeons.engine.DungeonEngine;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.dungeons.integration.DungeonsPlaceholders;
import com.sack.rpgroll.dungeons.integration.MobsIntegration;
import com.sack.rpgroll.dungeons.listener.DungeonCombatListener;
import com.sack.rpgroll.dungeons.natural.NaturalLibrary;
import com.sack.rpgroll.dungeons.natural.NaturalService;
import com.sack.rpgroll.dungeons.natural.NaturalValidator;
import com.sack.rpgroll.dungeons.natural.datapack.DatapackContent;
import com.sack.rpgroll.dungeons.natural.datapack.DatapackInstaller;
import com.sack.rpgroll.dungeons.natural.site.NaturalSiteListener;
import com.sack.rpgroll.dungeons.natural.site.NaturalSites;
import com.sack.rpgroll.dungeons.natural.site.RuinLockListener;
import com.sack.rpgroll.dungeons.natural.site.SiteStore;
import com.sack.rpgroll.dungeons.listener.DungeonMobDeathListener;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.gui.DungeonsMenus;
import com.sack.rpgroll.dungeons.gui.MenuPrompts;
import com.sack.rpgroll.dungeons.instance.InstanceWorld;
import com.sack.rpgroll.dungeons.instance.InstancesConfig;
import com.sack.rpgroll.dungeons.instance.PlotRegistry;
import com.sack.rpgroll.dungeons.instance.InstanceManager;
import com.sack.rpgroll.dungeons.instance.InstanceWorldListener;
import com.sack.rpgroll.dungeons.instance.SessionRecord;
import com.sack.rpgroll.dungeons.instance.SessionRecordStore;
import com.sack.rpgroll.dungeons.instance.TemplatePlotBuilder;
import com.sack.rpgroll.dungeons.instance.TemplateStore;
import com.sack.rpgroll.dungeons.listener.DungeonObjectiveListener;
import com.sack.rpgroll.dungeons.listener.DungeonPlayerSessionListener;
import com.sack.rpgroll.dungeons.listener.DungeonProtectionListener;
import com.sack.rpgroll.dungeons.listener.DungeonSessionTask;
import com.sack.rpgroll.dungeons.player.DungeonPlayerStateManager;
import com.sack.rpgroll.dungeons.ranking.DungeonRankingManager;
import com.sack.rpgroll.dungeons.registry.ActionRegistry;
import com.sack.rpgroll.dungeons.registry.BuiltinDungeonActions;
import com.sack.rpgroll.dungeons.structure.StructureImportService;
import com.sack.rpgroll.dungeons.structure.StructureLibrary;
import com.sack.rpgroll.dungeons.structure.StructurePasteEngine;
import com.sack.rpgroll.guilds.GuildsAPI;
import com.sack.rpgroll.guilds.team.TeamManager;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;

import org.bukkit.entity.Player;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.Registry;
import org.bukkit.entity.EntityType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

public class DungeonsPlugin extends JavaPlugin {

    private static final List<String> DIRECTORIES = List.of("dungeons", "structures", "naturals",
            "instances/templates");
    private static final long TICK_INTERVAL = 20L;

    private DungeonManager dungeonManager;
    private TeamManager teamManager;
    private DungeonPlayerStateManager stateManager;
    private DungeonRankingManager rankingManager;
    private ActionRegistry actionRegistry;
    private DungeonEngine engine;
    private ChatPromptManager chatPromptManager;
    private StructureLibrary structureLibrary;
    private StructurePasteEngine structurePasteEngine;
    private NaturalLibrary naturalLibrary;
    private SiteStore siteStore;
    private NaturalService naturalService;
    private NaturalSites naturalSites;
    private Path datapackDir;
    private StructureImportService structureImportService;
    private LangManager langManager;
    private InstancesConfig instancesConfig;
    private PlotRegistry plotRegistry;
    private TemplateStore templateStore;
    private InstanceManager instanceManager;
    private PortalStore portalStore;
    private PortalWand portalWand;
    private SessionRecordStore sessionRecords;
    private List<SessionRecord> savedRuns = List.of();
    private World instanceWorld;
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
        DungeonsMenus.register(getConfig().getString("menus.pack"), menusServed);

        new DirectoryCreator(this).create(DIRECTORIES);
        new ResourceCopier(this).copyDirectories(DIRECTORIES);

        dungeonManager = new DungeonManager(this);
        dungeonManager.initialize();
        loadInstances();

        structureLibrary = new StructureLibrary(this);
        structureLibrary.initialize();
        structurePasteEngine = new StructurePasteEngine(this, instancesConfig.blocksPerTick());
        structureImportService = new StructureImportService(this, structureLibrary);

        teamManager = GuildsAPI.getTeamManager();
        stateManager = new DungeonPlayerStateManager(this);
        rankingManager = new DungeonRankingManager(this);

        actionRegistry = new ActionRegistry(this);
        BuiltinDungeonActions.registerAll(actionRegistry, this);

        engine = new DungeonEngine(this, dungeonManager, stateManager, rankingManager, actionRegistry, langManager);
        if (!MobsIntegration.rooms(mob -> engine.fightersOf(mob.getUniqueId()))) {
            getLogger().warning("⚠ Este RPGRoll-Mobs es anterior: sus criaturas no sabrán en qué sala pelean. Actualízalo.");
        }
        engine.useTemplates(templateStore::size, instancesConfig.plotSpacing());
        engine.useReconnectSeconds(instancesConfig::reconnectSeconds);
        if (instanceWorld != null) {
            instanceManager = new InstanceManager(this, engine, plotRegistry, new TemplatePlotBuilder(this,
                    templateStore, plotRegistry, instanceWorld, instancesConfig), instancesConfig, instanceWorld,
                    langManager, sessionRecords, System::currentTimeMillis);
            instanceManager.restore(savedRuns);
            if (!savedRuns.isEmpty()) {
                getLogger().info("✔ " + savedRuns.size() + " corrida(s) instanciada(s) esperan a su grupo para"
                        + " retomarse.");
            }
        }

        chatPromptManager = new MenuPrompts(this, langManager);
        getServer().getPluginManager().registerEvents(chatPromptManager, this);

        getServer().getPluginManager().registerEvents(new DungeonMobDeathListener(engine), this);
        getServer().getPluginManager().registerEvents(new DungeonCombatListener(engine,
                task -> getServer().getScheduler().runTask(this, task)), this);
        getServer().getPluginManager().registerEvents(new DungeonObjectiveListener(engine), this);
        getServer().getPluginManager().registerEvents(
                new DungeonProtectionListener(engine, () -> getConfig().getBoolean("protect-blocks", true)), this);
        getServer().getPluginManager().registerEvents(
                new DungeonPlayerSessionListener(engine, teamManager, stateManager, instanceManager), this);

        getServer().getScheduler().runTaskTimer(this, new DungeonSessionTask(engine), TICK_INTERVAL, TICK_INTERVAL);
        if (instanceManager != null) {
            getServer().getScheduler().runTaskTimer(this, instanceManager::tick, 20L, 20L);
            getServer().getPluginManager().registerEvents(new InstanceWorldListener(instancesConfig, engine), this);
        }

        siteStore = new SiteStore(getDataFolder().toPath().resolve("data").resolve("naturals"),
                task -> getServer().getScheduler().runTaskAsynchronously(this, task), getLogger());
        naturalService = createNaturalService();
        installNaturals();
        naturalSites = new NaturalSites(this, naturalService, naturalLibrary, siteStore, langManager,
                System::currentTimeMillis, RandomGenerator.getDefault());
        getServer().getPluginManager().registerEvents(new NaturalSiteListener(naturalSites), this);
        getServer().getPluginManager().registerEvents(new RuinLockListener(naturalSites, langManager), this);
        getServer().getScheduler().runTaskTimer(this, naturalSites::tick, TICK_INTERVAL, TICK_INTERVAL);

        registerAccess();
        DungeonCommand dungeonCommand = new DungeonCommand(dungeonManager, teamManager, engine, langManager);
        dungeonCommand.useInstances(instanceManager);
        registerCommand("dungeon", dungeonCommand);
        DungeonAdminCommand adminCommand = new DungeonAdminCommand(dungeonManager, engine, chatPromptManager, this,
                structureLibrary, structurePasteEngine, structureImportService, naturalService, siteStore,
                this::reloadNaturals);
        adminCommand.useInstances(instanceManager, templateStore);
        adminCommand.useAccess(portalStore, portalWand);
        registerCommand("dungeonadmin", adminCommand);

        registerPlaceholders();

        getLogger().info("✔ RPGRoll-Dungeons habilitado. " + dungeonManager.count() + " mazmorra(s) cargadas.");
    }

    /** Portales, NPC y la vara: abren el menú de entrada; valen para mazmorras fijas e instanciadas. */
    private void registerAccess() {

        portalStore = new PortalStore(getDataFolder().toPath().resolve("instances").resolve("portals.yml"));
        portalWand = new PortalWand(langManager);
        EntryService entry = new EntryService(dungeonManager, teamManager, engine, langManager);
        java.util.function.BiConsumer<Player, String> open = (player, dungeonId) -> {
            if (engine.findSessionByPlayer(player.getUniqueId()).isPresent() || !entry.mayChoose(player)) {
                return;
            }
            dungeonManager.get(dungeonId).ifPresentOrElse(
                    def -> DungeonEntryGUI.open(player, def, entry, langManager),
                    () -> langManager.send(player, "command.dungeon.not_found", "id", dungeonId));
        };
        var plugins = getServer().getPluginManager();
        plugins.registerEvents(new PortalListener(portalStore, (player, portal) -> open.accept(player,
                portal.dungeonId())), this);
        plugins.registerEvents(new NpcListener(open), this);
        plugins.registerEvents(portalWand, this);
    }

    /**
     * Configuración y parcelas de las instancias. El mundo vacío solo se crea si alguna mazmorra está instanciada:
     * un servidor que no las usa no gana un mundo nuevo al actualizar.
     */
    private void loadInstances() {

        File file = new File(getDataFolder(), "instances.yml");
        if (!file.exists()) {
            saveResource("instances.yml", false);
        }
        instancesConfig = InstancesConfig.from(YamlConfiguration.loadConfiguration(file));
        plotRegistry = new PlotRegistry(getDataFolder().toPath().resolve("instances").resolve("plots.yml"),
                instancesConfig);
        sessionRecords = new SessionRecordStore(getDataFolder().toPath().resolve("instances").resolve("sessions"));
        savedRuns = sessionRecords.loadAll();
        plotRegistry.recoverAfterStart(savedRuns.stream().map(SessionRecord::sessionId)
                .collect(java.util.stream.Collectors.toSet()));
        templateStore = new TemplateStore(getDataFolder().toPath().resolve("instances").resolve("templates"),
                BlockSources::read);

        if (dungeonManager.getAll().stream().anyMatch(DungeonDefinition::instanced)) {
            instanceWorld = InstanceWorld.ensure(getServer(), instancesConfig);
            if (instanceWorld == null) {
                getLogger().warning("✘ No se pudo crear el mundo de instancias '" + instancesConfig.world()
                        + "': las mazmorras instanciadas no se podrán jugar.");
            }
        }
    }

    @Override
    public void onDisable() {

        if (engine != null) {
            engine.shutdown();
        }

        if (stateManager != null) {
            stateManager.saveAll();
        }

        if (naturalSites != null) {
            naturalSites.shutdown();
        }
    }

    /** Ruinas naturales: lo que consulta al servidor va aquí, el resto se prueba sin servidor. */
    private NaturalService createNaturalService() {
        naturalLibrary = new NaturalLibrary(this);
        naturalLibrary.initialize();
        Path structuresDir = getDataFolder().toPath().resolve("structures");
        NaturalValidator validator = new NaturalValidator(structureLibrary::get,
                id -> Files.isRegularFile(structuresDir.resolve(id + ".nbt")),
                DungeonsPlugin::biomeOrTagExists,
                state -> {
                    try {
                        Bukkit.createBlockData(state);
                        return true;
                    } catch (IllegalArgumentException e) {
                        return false;
                    }
                },
                mobId -> MobsIntegration.resolveMob(mobId).isPresent(),
                name -> {
                    NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(java.util.Locale.ROOT));
                    EntityType type = key == null ? null : Registry.ENTITY_TYPE.get(key);
                    return type != null && type.isSpawnable() && type.isAlive();
                },
                table -> {
                    NamespacedKey key = NamespacedKey.fromString(table);
                    return key != null && Bukkit.getLootTable(key) != null;
                },
                def -> switch (def.sourceType()) {
                    case CUSTOM -> new int[] { def.width(), def.height(), def.depth() };
                    case NATIVE -> {
                        var size = structurePasteEngine.nativeSize(def.id());
                        yield size == null ? null : new int[] { size.getBlockX(), size.getBlockY(), size.getBlockZ() };
                    }
                    case SCHEMATIC -> null;
                });
        datapackDir = getServer().getWorldContainer().toPath()
                .resolve(getServer().getWorlds().getFirst().getName()).resolve("datapacks").resolve("rpgroll-dungeons");
        return new NaturalService(naturalLibrary, structureLibrary, validator,
                new DatapackInstaller(datapackDir, getLogger()), structuresDir,
                id -> {
                    NamespacedKey key = NamespacedKey.fromString(DatapackContent.NAMESPACE + ":" + id);
                    return key != null && Registry.STRUCTURE.get(key) != null;
                },
                () -> getConfig().getBoolean("naturals.enabled", true), getLogger());
    }

    /** Escribe el datapack y avisa si hace falta reiniciar. */
    private void installNaturals() {
        DatapackInstaller.Result result = naturalService.install();
        if (!result.changed()) {
            return;
        }
        if (result.firstInstall()) {
            getLogger().info("✔ Ruinas naturales escritas en " + datapackDir
                    + ". Reinicia el servidor para que empiecen a salir.");
            getLogger().info("• Si no quieres la Cripta olvidada, pon enabled: false en naturals/forgotten_crypt.yml"
                    + " antes de reiniciar.");
            return;
        }
        getLogger().warning("⚠ Cambiaron las ruinas naturales: reinicia el servidor para aplicarlas.");
        getServer().getOnlinePlayers().stream().filter(p -> p.hasPermission("rpgrolldungeons.admin.*"))
                .forEach(p -> langManager.send(p, "natural.restart_needed"));
    }

    /** {@code /dungeonadmin reload}: relee los menús y las naturales, reescribe el datapack y duerme las que no valen. */
    private int reloadNaturals() {
        DungeonsMenus.register(getConfig().getString("menus.pack"), menusServed);
        naturalLibrary.reload();
        installNaturals();
        naturalSites.refreshLive();
        return naturalLibrary.count();
    }

    /** {@code minecraft:plains} o {@code #minecraft:is_forest}; sin espacio de nombres vale minecraft. */
    private static boolean biomeOrTagExists(String biome) {
        boolean tag = biome.startsWith("#");
        NamespacedKey key = NamespacedKey.fromString(tag ? biome.substring(1) : biome);
        if (key == null) {
            return false;
        }
        var registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME);
        return tag ? registry.hasTag(TagKey.create(RegistryKey.BIOME, key)) : registry.get(key) != null;
    }

    private void registerCommand(String name, org.bukkit.command.CommandExecutor executor) {

        String[] info = metaFor(name);

        // /rpgdungeons por si otro plugin ya ocupa /dungeon.
        List<String> aliases = name.equals("dungeon") ? List.of("rpgdungeons") : List.of();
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
            case "dungeon" -> new String[] { "Comandos de mazmorras para jugadores", "" };
            case "dungeonadmin" -> new String[] { "Comandos administrativos de mazmorras", "rpgrolldungeons.admin.*" };
            default -> new String[] { "", "" };
        };
    }

    private void registerPlaceholders() {

        if (!getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }

        new DungeonsPlaceholders(this, dungeonManager, engine, stateManager).register();
        getLogger().info("✔ Placeholders registrados en PlaceholderAPI (%rpgrolldungeons_...%)");
    }

    // ============ API pública para otros addons ============

    public DungeonManager getDungeonManager() {
        return dungeonManager;
    }

    public TeamManager getTeamManager() {
        return teamManager;
    }

    public DungeonPlayerStateManager getStateManager() {
        return stateManager;
    }

    public DungeonRankingManager getRankingManager() {
        return rankingManager;
    }

    public ActionRegistry getActionRegistry() {
        return actionRegistry;
    }

    public DungeonEngine getEngine() {
        return engine;
    }

    public StructureLibrary getStructureLibrary() {
        return structureLibrary;
    }

    /** Nulo si ninguna mazmorra es instanciada o no se pudo crear el mundo de instancias. */
    public InstanceManager getInstanceManager() {
        return instanceManager;
    }

    public TemplateStore getTemplateStore() {
        return templateStore;
    }

    public StructurePasteEngine getStructurePasteEngine() {
        return structurePasteEngine;
    }

    public LangManager getLangManager() {
        return langManager;
    }

}
