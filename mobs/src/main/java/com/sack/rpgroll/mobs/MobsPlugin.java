package com.sack.rpgroll.mobs;

import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.license.identity.LicenseIdentity;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.resource.DirectoryCreator;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.mobs.command.MobAdminCommand;
import com.sack.rpgroll.mobs.condition.MobConditionEvaluator;
import com.sack.rpgroll.mobs.core.MobManager;
import com.sack.rpgroll.mobs.engine.MobEngine;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.integration.MobsPlaceholders;
import com.sack.rpgroll.mobs.listener.MobAITask;
import com.sack.rpgroll.mobs.listener.MobCombatListener;
import com.sack.rpgroll.mobs.listener.MobReloadListener;
import com.sack.rpgroll.mobs.listener.OwnMobTransformListener;
import com.sack.rpgroll.mobs.listener.NaturalSpawnListener;
import com.sack.rpgroll.mobs.rarity.MobRarityResolver;
import com.sack.rpgroll.mobs.region.MobRegionManager;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.registry.BuiltinMobActions;
import com.sack.rpgroll.mobs.registry.ConditionRegistry;
import com.sack.rpgroll.mobs.registry.MobStatRegistry;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class MobsPlugin extends JavaPlugin {

    private static final long OVERHAUL_TICK_INTERVAL = 10L;
    private static final long ANIMATION_TICK_INTERVAL = 2L;
    private static final long AI_TICK_INTERVAL = 10L;

    private MobManager mobManager;
    private MobRegionManager regionManager;
    private MobInstanceService instanceService;
    private MobStatRegistry statRegistry;
    private ActionRegistry actionRegistry;
    private ConditionRegistry conditionRegistry;
    private MobConditionEvaluator conditionEvaluator;
    private MobRarityResolver rarityResolver;
    private MobEngine engine;
    private com.sack.rpgroll.mobs.healthbar.HealthBars healthBars;
    private com.sack.rpgroll.mobs.rarity.MobRarities rarities;
    private ChatPromptManager chatPromptManager;
    private LangManager langManager;
    private com.sack.rpgroll.mobs.overhaul.Overhaul overhaul;
    private com.sack.rpgroll.mobs.overhaul.action.TempBlocks tempBlocks;
    private com.sack.rpgroll.mobs.overhaul.action.ProtectedLand protectedLand;
    private volatile com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog vanillaCatalog =
            com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog.empty();
    private volatile boolean replaceVanilla;
    private volatile boolean originals;
    private volatile com.sack.rpgroll.mobs.overhaul.variant.FaunaSettings fauna =
            com.sack.rpgroll.mobs.overhaul.variant.FaunaSettings.OFF;
    private com.sack.rpgroll.mobs.overhaul.difficulty.DifficultySettings difficultySettings;
    private com.sack.rpgroll.mobs.overhaul.elite.EliteRules eliteRules;
    private com.sack.rpgroll.mobs.ai.AiManager aiProfiles;
    private com.sack.rpgroll.mobs.ai.AiRules aiRules;
    private com.sack.rpgroll.mobs.ai.AiService ai;
    private com.sack.rpgroll.mobs.encounter.EncounterService encounters;
    private com.sack.rpgroll.mobs.flight.FlightService flights;
    private com.sack.rpgroll.mobs.parts.PartsService parts;
    private com.sack.rpgroll.mobs.overhaul.action.GrabAction grabs;
    private com.sack.rpgroll.mobs.integration.MagicBridge magic;
    private com.sack.rpgroll.mobs.encounter.EncounterManager altars;
    private com.sack.rpgroll.mobs.encounter.EncounterLimits encounterLimits;
    private volatile com.sack.rpgroll.mobs.size.RandomSizeSettings randomSize =
            com.sack.rpgroll.mobs.size.RandomSizeSettings.disabled();

    /** Los modelos, antes de que FreeMinecraftModels (que se habilita en STARTUP) lea su carpeta. */
    @Override
    public void onLoad() {
        new ResourceCopier(this).copyDirectories(List.of("models"));
        syncModels();
    }

    /** Lo nuevo de {@code models/} pasa a FreeMinecraftModels; tras un reload falta {@code /fmm reload}. */
    private void syncModels() {
        try {
            java.nio.file.Path data = getDataFolder().toPath();
            int copied = com.sack.rpgroll.mobs.integration.ModelFolder.sync(data.resolve("models"), data.getParent());
            if (copied > 0) {
                getLogger().info("✔ " + copied + " modelo(s) copiados a FreeMinecraftModels/models.");
            }
        } catch (java.io.IOException e) {
            getLogger().warning("✘ No se pudieron copiar los modelos a FreeMinecraftModels: " + e.getMessage());
        }
    }

    @Override
    public void onEnable() {
        if (!LicenseGate.verify(this, LicenseIdentity.RESOURCE_ID, LicenseIdentity.PRODUCT_SLUG,
                LicenseIdentity.VERIFY_TOKEN)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }


        if (!com.sack.rpgroll.licensing.LibVersion.atLeast(this, "1.1.16")) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        boolean configExisted = new java.io.File(getDataFolder(), "config.yml").exists();
        saveDefaultConfig();
        // Actualizar no cambia de golpe un servidor en marcha: sin la clave, false.
        for (String key : com.sack.rpgroll.mobs.overhaul.OverhaulConfig.SWITCHES) {
            if (!getConfig().isSet(key)) {
                getConfig().set(key, com.sack.rpgroll.mobs.overhaul.OverhaulConfig.firstInstall(configExisted, null));
                saveConfig();
            }
        }

        for (String key : com.sack.rpgroll.mobs.overhaul.OverhaulConfig.OFF_AT_FIRST) {
            if (!getConfig().isSet(key)) {
                getConfig().set(key, false);
                saveConfig();
            }
        }

        langManager = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        langManager.reload(getConfig().getString("language", "es"));
        com.sack.rpgroll.gui.MenuSkin.register(com.sack.rpgroll.mobs.gui.MobMenus.MODULE,
                com.sack.rpgroll.gui.MenuSkin.from(getConfig().getConfigurationSection("menus")));
        com.sack.rpgroll.mobs.gui.MobMenus.registerAltars(getConfig().getString("menus.altars-pack", "auto"),
                ModuleAssetSync.registerEmbeddedPack(this));

        // Lo que traiga el jar a cada carpeta de contenido; models/ ya se copió en onLoad.
        List<String> folders = com.sack.rpgroll.mobs.overhaul.ContentPack.FOLDERS.stream()
                .filter(folder -> !folder.equals("models")).toList();
        new DirectoryCreator(this).create(folders);
        new ResourceCopier(this).copyDirectories(folders);

        mobManager = new MobManager(this);
        regionManager = new MobRegionManager(this);

        mobManager.initialize();
        regionManager.initialize();

        instanceService = new MobInstanceService(this);
        statRegistry = new MobStatRegistry();
        conditionRegistry = new ConditionRegistry();
        conditionEvaluator = new MobConditionEvaluator(conditionRegistry);
        rarityResolver = new MobRarityResolver();

        actionRegistry = new ActionRegistry(this);
        var minions = new com.sack.rpgroll.mobs.overhaul.action.Minions(this);
        getServer().getPluginManager().registerEvents(minions, this);
        BuiltinMobActions.registerAll(actionRegistry, this, minions);

        engine = new MobEngine(this, mobManager, instanceService, actionRegistry, conditionEvaluator, rarityResolver);
        engine.lang(langManager);

        new ModuleAssetSync(this, "mobs").syncAll();

        chatPromptManager = new ChatPromptManager(this, langManager);
        getServer().getPluginManager().registerEvents(chatPromptManager, this);

        MobCombatListener combatListener = new MobCombatListener(engine, instanceService, mobManager, this);
        getServer().getPluginManager().registerEvents(combatListener, this);
        getServer().getPluginManager().registerEvents(new com.sack.rpgroll.mobs.listener.ModeledHitListener(), this);
        var modeledArrows = new com.sack.rpgroll.mobs.listener.ModeledArrowListener();
        getServer().getPluginManager().registerEvents(modeledArrows, this);
        com.sack.rpgroll.mobs.integration.ModelsIntegration.onArrow(this, modeledArrows, modeledArrows::hit);

        NaturalSpawnListener spawnListener = new NaturalSpawnListener(mobManager, engine, regionManager);
        getServer().getPluginManager().registerEvents(spawnListener, this);

        // Sin esto, un mob del plugin que sobrevive a la descarga de su chunk
        // vuelve sin estado de runtime: deja de cambiar de fase y de repartir
        // loot por contribución.
        getServer().getPluginManager().registerEvents(new MobReloadListener(engine), this);
        getServer().getPluginManager().registerEvents(new OwnMobTransformListener(instanceService, mobManager), this);

        healthBars = new com.sack.rpgroll.mobs.healthbar.HealthBars(this);
        rarities = new com.sack.rpgroll.mobs.rarity.MobRarities(this, langManager, this::keepsSize);
        // Mobs de mobs/ adoptados sin nombre (M03): la barra muestra el de su definición.
        healthBars.baseName(mob -> instanceService.getDefinitionId(mob).flatMap(mobManager::get)
                .map(def -> (net.kyori.adventure.text.Component) com.sack.rpgroll.util.ComponentUtils.parse(def.displayName()))
                .orElse(null));
        healthBars.prefix(mob -> {
            var tier = rarities.tierOf(mob);
            return tier == null ? null : tier.name();
        });
        getServer().getPluginManager().registerEvents(rarities, this);
        var bestiary = new com.sack.rpgroll.mobs.bestiary.Bestiary(this, mobManager, rarities);
        getServer().getPluginManager().registerEvents(bestiary, this);
        com.sack.rpgroll.common.command.BrigadierCommands.register(this, "bestiario",
                "Tu bestiario: los mobs que has matado y de qué rareza", List.of("bestiary", "pokedex"),
                new com.sack.rpgroll.mobs.bestiary.BestiaryCommand(bestiary, langManager), null, null);
        reloadRandomSize();
        getServer().getPluginManager().registerEvents(healthBars, this);
        getServer().getPluginManager().registerEvents(
                new com.sack.rpgroll.mobs.size.RandomSizeListener(this, () -> randomSize, this::keepsSize), this);

        magic = new com.sack.rpgroll.mobs.integration.MagicBridge(this);
        magic.spells(); // si ese Magic es antiguo, avisa ya y no a media pelea
        com.sack.rpgroll.mobs.overhaul.action.SpellAction.register(actionRegistry, magic::spells, engine::arenaPlayers);

        var sky = new com.sack.rpgroll.mobs.flight.Sky();
        MobAITask aiTask = new MobAITask(engine, instanceService, regionManager, mobManager,
                new com.sack.rpgroll.mobs.attack.AttackRunner(actionRegistry,
                        (task, delay) -> getServer().getScheduler().runTaskLater(this, task, delay),
                        System::currentTimeMillis, Math::random,
                        com.sack.rpgroll.mobs.overhaul.action.SpellAction.usable(magic::spells), sky::floor));
        getServer().getScheduler().runTaskTimer(this, aiTask, AI_TICK_INTERVAL, AI_TICK_INTERVAL);

        flights = new com.sack.rpgroll.mobs.flight.FlightService(() -> engine.getActiveMobs().values(),
                getServer()::getEntity, mob -> encounters == null ? null : encounters.arenaOf(mob),
                sky, System::currentTimeMillis, engine::fire);
        getServer().getPluginManager().registerEvents(flights, this);
        getServer().getScheduler().runTaskTimer(this, flights, com.sack.rpgroll.mobs.flight.FlightService.INTERVAL,
                com.sack.rpgroll.mobs.flight.FlightService.INTERVAL);

        // Después de los que devuelven la carga y la flecha a los golpes contra modelos: usa lo que dejen.
        parts = new com.sack.rpgroll.mobs.parts.PartsService(() -> engine.getActiveMobs().values(),
                getServer()::getEntity, task -> getServer().getScheduler().runTask(this, task),
                System::currentTimeMillis, getServer()::getCurrentTick, engine::fire);
        getServer().getPluginManager().registerEvents(parts, this);
        getServer().getScheduler().runTaskTimer(this, parts, com.sack.rpgroll.mobs.parts.PartsService.INTERVAL,
                com.sack.rpgroll.mobs.parts.PartsService.INTERVAL);

        java.util.function.BiConsumer<Runnable, Long> later =
                (task, delay) -> getServer().getScheduler().runTaskLater(this, task, delay);
        var burrow = new com.sack.rpgroll.mobs.overhaul.action.BurrowAction(engine::getState, sky, later, parts::hide,
                mob -> instanceService.getDefinitionId(mob).flatMap(mobManager::get)
                        .ifPresent(definition -> engine.ensureReskinAttached(mob, definition)));
        actionRegistry.register("BURROW", burrow::run);
        grabs = new com.sack.rpgroll.mobs.overhaul.action.GrabAction(engine::getState, later,
                System::currentTimeMillis);
        getServer().getPluginManager().registerEvents(grabs, this);
        actionRegistry.register("GRAB", grabs::run);
        actionRegistry.register("FLY", (action, ctx) -> engine.getState(ctx.mob().getUniqueId())
                .filter(state -> state.flight() != null).ifPresent(state -> state.flight().rise()));
        actionRegistry.register("DIVE", (action, ctx) -> {
            var to = !ctx.marks().isEmpty() ? ctx.marks().getFirst()
                    : ctx.target() != null ? ctx.target().getLocation() : ctx.mob().getLocation();
            flights.dive(ctx.mob(), to, com.sack.rpgroll.mobs.attack.AttackParser.millis(action.param("in", "1s"), 1000));
        });

        MobAdminCommand adminCommand = new MobAdminCommand(mobManager, engine, statRegistry, chatPromptManager, this);
        registerCommand("mobadmin", adminCommand);

        if (getConfig().getBoolean("overhaul.enabled", true)) {
            enableOverhaul(bestiary, adminCommand, aiTask);
        }

        registerPlaceholders();

        // /invocar mob:<id> (comando de la Lib).
        com.sack.rpgroll.common.quick.Things.summon(this, "mob", () -> mobManager.getAll().stream().map(d -> d.id()).toList(),
                (id, at) -> mobManager.get(id).flatMap(d -> engine.spawnMob(d, at)).isPresent());

        getLogger().info("✔ RPGRoll-Mobs habilitado. " + mobManager.count() + " mob(s), "
                + regionManager.count() + " región(es) cargadas.");
    }

    // ============ Vanilla Overhaul ============

    /** Monta variantes, habilidades, botín, reglas extra, rasgos y ticker. Con overhaul.enabled: false no se llama. */
    private void enableOverhaul(com.sack.rpgroll.mobs.bestiary.Bestiary bestiary, MobAdminCommand adminCommand,
            MobAITask aiTask) {

        // saveResource(…, false) avisa con WARN si ya existe: solo la primera vez.
        for (String file : List.of("vanilla-entities.yml", "performance.yml", "difficulty.yml")) {
            if (!new java.io.File(getDataFolder(), file).exists()) {
                saveResource(file, false);
            }
        }

        var variants = new com.sack.rpgroll.mobs.overhaul.variant.VariantManager(this);
        var behaviors = new com.sack.rpgroll.mobs.overhaul.behavior.BehaviorManager(this);
        var lootTables = new com.sack.rpgroll.mobs.overhaul.loot.LootTableManager(this);
        var extraSpawns = new com.sack.rpgroll.mobs.overhaul.spawn.ExtraSpawnManager(this);
        variants.initialize();
        behaviors.initialize();
        lootTables.initialize();
        extraSpawns.initialize();

        var caps = new com.sack.rpgroll.mobs.overhaul.spawn.SpawnCaps(
                com.sack.rpgroll.mobs.overhaul.spawn.PerformanceSettings.DEFAULTS);
        var applier = new com.sack.rpgroll.mobs.overhaul.variant.VariantApplier(this);
        var runtime = new com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime(variants, applier, caps);
        var contextTags = new com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags(regionManager);
        var contexts = new com.sack.rpgroll.mobs.overhaul.spawn.SpawnContextFactory(contextTags);
        var spawns = new com.sack.rpgroll.mobs.overhaul.spawn.SpawnRuleEngine(variants, () -> vanillaCatalog, applier,
                runtime, caps, extraSpawns, contexts, instanceService, this::replaces);
        var hooks = new com.sack.rpgroll.mobs.overhaul.behavior.VariantHooks(runtime, behaviors, lootTables,
                actionRegistry, conditionEvaluator, langManager);
        var traits = new com.sack.rpgroll.mobs.overhaul.behavior.TraitEngine(runtime, contextTags,
                new com.sack.rpgroll.mobs.overhaul.behavior.TraitManager(this));
        traits.reload();
        var ticker = new com.sack.rpgroll.mobs.overhaul.behavior.VariantTicker(runtime, hooks, caps);

        protectedLand = new com.sack.rpgroll.mobs.overhaul.action.ProtectedLand(getLogger()::warning);
        tempBlocks = new com.sack.rpgroll.mobs.overhaul.action.TempBlocks(this, protectedLand);
        com.sack.rpgroll.mobs.overhaul.action.OverhaulActions.registerAll(actionRegistry, tempBlocks);
        runtime.protectRanching(() -> vanillaCatalog.protectRanching());
        applier.traitHook(traits::onApply);
        applier.stripHook(traits::onStrip);
        applier.modelHook(runtime::attachModel);
        runtime.trackHook(entity -> {
            traits.hiding().enter(entity);
            runtime.variantOf(entity).ifPresent(variant ->
                    com.sack.rpgroll.mobs.overhaul.behavior.Goals.strip(entity, variant));
        });
        var hiddenEquipment = new com.sack.rpgroll.mobs.overhaul.variant.HiddenEquipment(runtime,
                task -> getServer().getScheduler().runTask(this, task));
        runtime.modelHook(hiddenEquipment::onModel);
        traits.hiding().triggers(hooks::run);
        traits.hiding().tempBlocks(tempBlocks);
        java.util.function.BiPredicate<org.bukkit.entity.LivingEntity,
                com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition> fits = (entity, variant) ->
                        com.sack.rpgroll.mobs.overhaul.behavior.Restrictions.fits(entity, traits.forbidden(variant));
        spawns.filter(fits);
        spawns.originals(() -> originals);
        runtime.originals(() -> originals);
        hooks.traits(traits);
        ticker.traits(traits, traits::periodic);

        var difficulty = new com.sack.rpgroll.mobs.overhaul.difficulty.DifficultyService(
                () -> getConfig().getBoolean("overhaul.difficulty", false), () -> difficultySettings,
                () -> eliteRules.limits(), rarities, contextTags::regionIds, MobsPlugin::characterLevel);

        var elites = new com.sack.rpgroll.mobs.overhaul.elite.EliteManager(this);
        elites.initialize();
        java.util.function.BooleanSupplier elitesOn = () -> getConfig().getBoolean("overhaul.elites", false);
        var eliteCaps = new com.sack.rpgroll.mobs.overhaul.spawn.SpawnCaps(
                com.sack.rpgroll.mobs.overhaul.spawn.PerformanceSettings.DEFAULTS);
        var eliteApplier = new com.sack.rpgroll.mobs.overhaul.elite.EliteApplier(traits, runtime);
        var eliteRuntime = new com.sack.rpgroll.mobs.overhaul.elite.EliteRuntime(elites, eliteApplier, eliteCaps, elitesOn);
        var eliteSpawner = new com.sack.rpgroll.mobs.overhaul.elite.EliteSpawner(elitesOn, () -> eliteRules, rarities,
                elites, eliteApplier, eliteCaps, mob -> runtime.variantOf(mob)
                        .filter(variant -> variant.model().modelEngineId() != null).isPresent(),
                () -> java.util.concurrent.ThreadLocalRandom.current().nextDouble());
        var eliteCombat = new com.sack.rpgroll.mobs.overhaul.elite.EliteCombat(eliteRuntime, hooks, traits, difficulty,
                () -> eliteRules.limits());
        ticker.elites(eliteCombat);

        var altars = new com.sack.rpgroll.mobs.encounter.EncounterManager(this);
        altars.initialize();
        var offerings = new com.sack.rpgroll.mobs.encounter.Offerings();
        encounters = new com.sack.rpgroll.mobs.encounter.EncounterService(altars, engine, mobManager::get,
                new com.sack.rpgroll.mobs.encounter.ArenaGround(protectedLand, actionRegistry), offerings,
                new com.sack.rpgroll.mobs.encounter.BossCooldowns(System::currentTimeMillis), contextTags::regionIds,
                at -> difficulty.enabled() ? difficulty.at(at).factor() : 1,
                factor -> difficultySettings.damage(factor), () -> encounterLimits,
                () -> getConfig().getBoolean("overhaul.bosses", false), () -> getServer().getOnlinePlayers(),
                langManager, System::currentTimeMillis);
        this.altars = altars;
        engine.arena(encounters::playersOf);

        aiProfiles = new com.sack.rpgroll.mobs.ai.AiManager(this);
        aiProfiles.initialize();
        ai = new com.sack.rpgroll.mobs.ai.AiService(aiProfiles, () -> aiRules,
                () -> getConfig().getBoolean("overhaul.ai", false),
                new com.sack.rpgroll.mobs.ai.AiService.Links(
                        mob -> instanceService.getDefinitionId(mob).flatMap(mobManager::get),
                        mob -> eliteRuntime.of(mob).stream().map(com.sack.rpgroll.mobs.overhaul.elite.EliteDefinition::aiProfile)
                                .filter(profile -> profile != null
                                        && com.sack.rpgroll.mobs.ai.AiService.followsElite(mob)).findFirst()
                                .or(() -> runtime.variantOf(mob).map(variant -> variant.rules().aiProfile())),
                        mob -> runtime.variantOf(mob).isPresent() || !eliteRuntime.of(mob).isEmpty(),
                        traits.hiding()::hidden,
                        mob -> engine.getState(mob.getUniqueId())
                                .filter(com.sack.rpgroll.mobs.engine.ActiveMobState::attacking).isPresent(),
                        engine::arenaPlayers,
                        mob -> encounters.playersOf(mob) == null,
                        mob -> engine.getState(mob.getUniqueId())
                                .filter(state -> state.airborne() || state.buried()).isPresent()),
                System::currentTimeMillis, Math::random);
        aiTask.ai(ai);
        eliteRuntime.onChange(ai::reconsider);

        overhaul = new com.sack.rpgroll.mobs.overhaul.Overhaul(this, variants, behaviors, lootTables, extraSpawns,
                () -> vanillaCatalog, applier, runtime, caps, contexts, contextTags, spawns, hooks, ticker, traits,
                actionRegistry, difficulty, elites, eliteApplier, eliteRuntime, eliteCaps, () -> eliteRules,
                rarities);
        reloadOverhaulSettings();

        var events = getServer().getPluginManager();
        events.registerEvents(runtime, this);
        events.registerEvents(spawns, this);
        events.registerEvents(new com.sack.rpgroll.mobs.overhaul.spawn.GeneratedMobs(spawns,
                task -> getServer().getScheduler().runTask(this, task)), this);
        events.registerEvents(hooks, this);
        events.registerEvents(traits, this);
        events.registerEvents(traits.hiding(), this);
        events.registerEvents(hiddenEquipment, this);
        events.registerEvents(new com.sack.rpgroll.mobs.overhaul.behavior.Restrictions(runtime, traits::forbidden,
                traits.hiding()::aligning), this);
        events.registerEvents(new com.sack.rpgroll.mobs.overhaul.behavior.OwnSounds(runtime), this);
        events.registerEvents(new com.sack.rpgroll.mobs.overhaul.behavior.OriginalCare(runtime), this);
        events.registerEvents(tempBlocks, this);
        events.registerEvents(new com.sack.rpgroll.mobs.encounter.AltarListener(encounters, altars, offerings,
                langManager), this);
        events.registerEvents(new com.sack.rpgroll.mobs.encounter.EncounterListener(encounters), this);
        getServer().getScheduler().runTaskTimer(this, encounters::tick, AI_TICK_INTERVAL, AI_TICK_INTERVAL);
        events.registerEvents(ai, this);
        getServer().getScheduler().runTaskTimer(this, ai, com.sack.rpgroll.mobs.ai.AiService.INTERVAL,
                com.sack.rpgroll.mobs.ai.AiService.INTERVAL);
        // Después de las rarezas, que se registraron antes con la misma prioridad.
        events.registerEvents(difficulty, this);
        events.registerEvents(eliteSpawner, this);
        events.registerEvents(eliteRuntime, this);
        events.registerEvents(eliteCombat, this);
        events.registerEvents(new com.sack.rpgroll.mobs.overhaul.elite.EliteLoot(eliteRuntime, () -> eliteRules,
                lootTables, hooks::grant), this);
        events.registerEvents(new com.sack.rpgroll.mobs.overhaul.behavior.Offspring(runtime, applier, fits,
                () -> java.util.concurrent.ThreadLocalRandom.current().nextBoolean()), this);
        events.registerEvents(new com.sack.rpgroll.mobs.overhaul.behavior.ModelClicks(runtime,
                org.bukkit.inventory.ItemStack::of, flower -> org.bukkit.Bukkit.craftItem(
                        new org.bukkit.inventory.ItemStack[] {
                                org.bukkit.inventory.ItemStack.of(org.bukkit.Material.BOWL),
                                org.bukkit.inventory.ItemStack.of(org.bukkit.Material.BROWN_MUSHROOM),
                                org.bukkit.inventory.ItemStack.of(org.bukkit.Material.RED_MUSHROOM),
                                flower.asOne(), null, null, null, null, null},
                        getServer().getWorlds().getFirst())), this);
        getServer().getScheduler().runTaskTimer(this, ticker, OVERHAUL_TICK_INTERVAL, OVERHAUL_TICK_INTERVAL);
        getServer().getScheduler().runTaskTimer(this,
                new com.sack.rpgroll.mobs.overhaul.behavior.VariantAnimator(runtime, traits),
                ANIMATION_TICK_INTERVAL, ANIMATION_TICK_INTERVAL);
        getServer().getScheduler().runTaskTimer(this, traits.hiding(), ANIMATION_TICK_INTERVAL,
                ANIMATION_TICK_INTERVAL);
        getServer().getScheduler().runTaskTimer(this, hiddenEquipment, 1L, 1L);

        // Barra de vida y bestiario: nombre de la variante desde lang (sin customName).
        var definitionName = healthBars.baseNameResolver();
        healthBars.baseName(mob -> runtime.variantOf(mob)
                .map(v -> (net.kyori.adventure.text.Component) com.sack.rpgroll.util.ComponentUtils.parse(
                        hooks.displayName(v)))
                .orElseGet(() -> definitionName.apply(mob)));
        var eliteNames = new com.sack.rpgroll.mobs.overhaul.elite.EliteNames(langManager);
        healthBars.prefix(mob -> {
            var tier = rarities.tierOf(mob);
            return eliteNames.prefix(tier == null ? null : tier.name(), eliteRuntime.of(mob));
        });
        bestiary.variants(variants::getAll, v -> com.sack.rpgroll.util.ComponentUtils.parse(hooks.displayName(v)));

        var altarsCommand = new com.sack.rpgroll.mobs.encounter.AltarsCommand(encounters, altars, offerings, langManager);
        com.sack.rpgroll.common.command.BrigadierCommands.register(this, "altares",
                "Los jefes que puedes llamar y cómo se hace su altar", List.of("altars"), altarsCommand, null, null);
        adminCommand.encounters(altarsCommand);
        adminCommand.ai(new com.sack.rpgroll.mobs.ai.AiCommand(ai, langManager));
        adminCommand.overhaul(new com.sack.rpgroll.mobs.overhaul.command.OverhaulCommand(overhaul, langManager,
                () -> java.util.stream.Stream.of(bossProblems(), aiProblems()).flatMap(List::stream).toList(),
                () -> com.sack.rpgroll.mobs.overhaul.command.BossValidator.waitingForMagic(mobManager.getAll(),
                        magic.spells())));
        com.sack.rpgroll.mobs.overhaul.MobsOverhaul.install(overhaul);

        // Criaturas que ya estaban cargadas antes de registrar los oyentes (recarga en caliente).
        runtime.rescan();
        eliteRuntime.rescan();
        ai.reload();

        getLogger().info("✔ Overhaul: " + variants.count() + " variante(s), " + behaviors.count()
                + " comportamiento(s), " + lootTables.count() + " tabla(s) de botín, " + extraSpawns.count()
                + " regla(s) extra; sustituir vanilla: " + replaceVanilla + " (animales: " + replaces("COW") + "); originales: " + originals + ".");
    }

    /** Relee catálogo, performance.yml y replace-vanilla, y las etiquetas de bioma que piden las variantes. */
    private void reloadOverhaulSettings() {

        vanillaCatalog = com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog.parse(
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                        new java.io.File(getDataFolder(), "vanilla-entities.yml")));
        var performance = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                new java.io.File(getDataFolder(), "performance.yml"));
        overhaul.caps().settings(com.sack.rpgroll.mobs.overhaul.spawn.PerformanceSettings.from(performance));
        encounterLimits = com.sack.rpgroll.mobs.encounter.EncounterLimits.from(performance);
        overhaul.eliteCaps().settings(overhaul.caps().settings());
        if (getConfig().getBoolean("overhaul.elites", false) && !rarities.active()) {
            getLogger().warning("⚠ overhaul.elites está encendido, pero las rarezas (rarities) están apagadas: no saldrá ninguna élite.");
        }
        difficultySettings = com.sack.rpgroll.mobs.overhaul.difficulty.DifficultySettings.from(
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                        new java.io.File(getDataFolder(), "difficulty.yml")));
        aiRules = com.sack.rpgroll.mobs.ai.AiRules.from(
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                        new java.io.File(getDataFolder(), "ai/_rules.yml")));
        eliteRules = com.sack.rpgroll.mobs.overhaul.elite.EliteRules.from(
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                        new java.io.File(getDataFolder(), "elites/_rules.yml")));
        overhaul.contexts().playerLevelRange(overhaul.caps().settings().playerLevelRange());
        protectedLand.respect(overhaul.caps().settings().respectLand());
        overhaul.traits().maxExplosionRadius(overhaul.caps().settings().maxExplosionRadius());
        replaceVanilla = getConfig().getBoolean("overhaul.replace-vanilla", false);
        originals = getConfig().getBoolean("overhaul.originals", false);
        if (originals && !com.sack.rpgroll.mobs.integration.ModelsIntegration.isAvailable()) {
            getLogger().warning("⚠ overhaul.originals está encendido, pero falta FreeMinecraftModels: no aparecerá ninguna original.");
        }
        fauna = com.sack.rpgroll.mobs.overhaul.variant.FaunaSettings.from(
                getConfig().getConfigurationSection("overhaul.fauna"));
        overhaul.variants().fauna(fauna);
        overhaul.traits().clearCache();

        java.util.Set<String> biomeTags = new java.util.HashSet<>();
        for (var variant : overhaul.variants().getAll()) {
            for (String biome : variant.conditions().biomes()) {
                if (biome.startsWith("#")) {
                    biomeTags.add(biome.substring(1));
                }
            }
        }
        overhaul.contexts().wantedBiomeTags(biomeTags);
    }

    /** Nivel de personaje; sin el core, vacío: el de experiencia vanilla no mide lo mismo. */
    private static java.util.OptionalInt characterLevel(org.bukkit.entity.Player player) {
        return com.sack.rpgroll.common.character.Characters.get()
                .map(characters -> java.util.OptionalInt.of(characters.hasCharacter(player.getUniqueId())
                        ? characters.level(player.getUniqueId()) : 1))
                .orElseGet(java.util.OptionalInt::empty);
    }

    /** {@code /mobadmin reload}: variantes, comportamientos, botín, reglas extra y ajustes del overhaul. */
    public void reloadOverhaul() {

        if (overhaul == null) {
            return;
        }

        syncModels();
        overhaul.variants().reload();
        overhaul.behaviors().reload();
        overhaul.lootTables().reload();
        overhaul.extraSpawns().reload();
        overhaul.traits().reload();
        overhaul.elites().reload();
        reloadOverhaulSettings();
        overhaul.runtime().rescan();
        overhaul.eliteRuntime().rescan();
    }

    private List<String> aiProblems() {
        java.util.Map<String, com.sack.rpgroll.mobs.ai.AiValidator.Use> uses = new java.util.LinkedHashMap<>();
        mobManager.getAll().forEach(mob -> uses.put("mob " + mob.id(), new com.sack.rpgroll.mobs.ai.AiValidator.Use(
                mob.ai().profile(), mob.model().baseEntityType())));
        overhaul.variants().written().forEach(variant -> uses.put("variante " + variant.id(),
                new com.sack.rpgroll.mobs.ai.AiValidator.Use(variant.rules().aiProfile(), variant.entityType())));
        overhaul.elites().getAll().forEach(elite -> uses.put("élite " + elite.id(),
                new com.sack.rpgroll.mobs.ai.AiValidator.Use(elite.aiProfile(), "ZOMBIE")));
        return com.sack.rpgroll.mobs.ai.AiValidator.validate(aiProfiles.getAll(), aiRules, uses);
    }

    private List<String> bossProblems() {
        return com.sack.rpgroll.mobs.overhaul.command.BossValidator.validate(mobManager.getAll(), altars.getAll(),
                new com.sack.rpgroll.mobs.overhaul.command.BossValidator.Known(actionRegistry.types(),
                        model -> com.sack.rpgroll.mobs.integration.ModelFolder.animations(
                                getDataFolder().toPath().resolve("models"), model),
                        com.sack.rpgroll.mobs.overhaul.spawn.SpawnContextFactory::biomeExists,
                        block -> org.bukkit.Material.matchMaterial(block) instanceof org.bukkit.Material material
                                && material.isBlock(),
                        item -> com.sack.rpgroll.mobs.integration.ItemsIntegration.resolveItemStack(item) != null,
                        overhaul.contextTags().allRegionIds(), magic.spells()));
    }

    /** Altares y peleas en marcha: después de los mobs, porque una pelea mira si su jefe aún existe. */
    public void reloadEncounters() {
        if (ai != null) {
            // Después de los mobs: su perfil está en su archivo.
            aiProfiles.reload();
            ai.reload();
        }
        if (encounters != null) {
            altars.reload();
            encounters.reload();
        }
    }

    /** Los hostiles, con replace-vanilla; los animales, además con fauna.replace. */
    private boolean replaces(String entityType) {
        return replaceVanilla
                && (fauna.replace() || !com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition.fauna(entityType));
    }

    /** Una variante con modelo conserva su tamaño, salvo {@code random-size.rpgroll-modeled}. */
    private boolean keepsSize(org.bukkit.entity.LivingEntity entity) {
        return overhaul != null && !randomSize.rpgrollModeled() && overhaul.runtime().variantOf(entity)
                .filter(variant -> variant.model().modelEngineId() != null).isPresent();
    }

    /** Relee {@code random-size} del config.yml (también desde /mobadmin reload). */
    public void reloadRandomSize() {
        randomSize = com.sack.rpgroll.mobs.size.RandomSizeSettings.from(getConfig().getConfigurationSection("random-size"));
        if (healthBars != null) {
            healthBars.configure(getConfig().getConfigurationSection("health-bar"));
        }
        if (rarities != null) {
            rarities.configure(getConfig().getConfigurationSection("rarities"));
        }
    }

    @Override
    public void onDisable() {
        com.sack.rpgroll.mobs.overhaul.MobsOverhaul.install(null);
        if (ai != null) {
            ai.stop();
        }
        if (encounters != null) {
            encounters.stopAll();
        }
        if (grabs != null) {
            grabs.stop();
        }
        if (parts != null) {
            parts.stop();
        }
        if (overhaul != null) {
            overhaul.traits().hiding().recoverAll();
        }
        if (tempBlocks != null) {
            tempBlocks.restoreAll();
        }
        if (healthBars != null) {
            healthBars.restoreAll();
        }
    }

    private void registerPlaceholders() {

        if (!getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }

        new MobsPlaceholders(this, mobManager, engine).register();
        getLogger().info("✔ Placeholders registrados en PlaceholderAPI (%rpgrollmobs_...%)");
    }

    private void registerCommand(String name, org.bukkit.command.CommandExecutor executor) {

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
            case "mobadmin" -> new String[] { "Gestiona definiciones de mobs (spawnear, editar, recargar)", "rpgrollmobs.admin.*" };
            default -> new String[] { "", "" };
        };
    }

    // ============ API pública para otros addons ============

    public MobManager getMobManager() {
        return mobManager;
    }

    public MobRegionManager getRegionManager() {
        return regionManager;
    }

    public MobInstanceService getInstanceService() {
        return instanceService;
    }

    public MobStatRegistry getStatRegistry() {
        return statRegistry;
    }

    public ActionRegistry getActionRegistry() {
        return actionRegistry;
    }

    public ConditionRegistry getConditionRegistry() {
        return conditionRegistry;
    }

    public MobEngine getEngine() {
        return engine;
    }

    public LangManager getLangManager() {
        return langManager;
    }

}
