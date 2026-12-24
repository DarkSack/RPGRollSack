package com.sack.rpgroll.traps;

import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.license.identity.LicenseIdentity;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.resource.DirectoryCreator;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.traps.command.TrapAdminCommand;
import com.sack.rpgroll.traps.condition.TrapConditionEvaluator;
import com.sack.rpgroll.traps.condition.TrapConditionRegistry;
import com.sack.rpgroll.traps.core.TrapDefinition;
import com.sack.rpgroll.traps.core.TrapManager;
import com.sack.rpgroll.traps.engine.TrapEngine;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.traps.gui.MenuPrompts;
import com.sack.rpgroll.traps.gui.TrapMenus;
import com.sack.rpgroll.traps.listener.TrapBlockProtectionListener;
import com.sack.rpgroll.traps.listener.TrapKillListener;
import com.sack.rpgroll.traps.listener.TrapPlacementListener;
import com.sack.rpgroll.traps.listener.TurretPlacementListener;
import com.sack.rpgroll.traps.listener.TrapTriggerListener;
import com.sack.rpgroll.traps.location.PlacedTrapManager;
import com.sack.rpgroll.traps.registry.BuiltinTrapActions;
import com.sack.rpgroll.traps.registry.TrapActionRegistry;
import com.sack.rpgroll.traps.turret.PlacedTurretManager;
import com.sack.rpgroll.traps.turret.TurretEngine;
import com.sack.rpgroll.traps.turret.TurretManager;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class TrapsPlugin extends JavaPlugin {

    private static final List<String> DIRECTORIES = List.of("traps", "turrets", "ammo");
    private static final long DEFAULT_TICK_INTERVAL = 20L;
    private static final long DEFAULT_TURRET_TICK_INTERVAL = 5L;

    private com.sack.rpgroll.traps.turret.CameraView cameraView;
    private TrapManager trapManager;
    private PlacedTrapManager placedTrapManager;
    private TrapEngine engine;
    private TurretManager turretManager;
    private com.sack.rpgroll.traps.ammo.AmmoManager ammoManager;
    private PlacedTurretManager placedTurretManager;
    private TurretEngine turretEngine;
    private LangManager langManager;
    private boolean packServed; // SackResourcePack tiene los modelos y fondos del jar
    private com.sack.rpgroll.traps.item.TrapRecipes trapRecipes;
    private com.sack.rpgroll.traps.display.TrapDetailDisplays detailDisplays;

    @Override
    public void onDisable() {
        if (detailDisplays != null) {
            detailDisplays.removeAll();
        }
        if (trapRecipes != null) {
            trapRecipes.unregisterAll();
        }
        // Cargas y cooldowns diferidos: se escriben ya, en síncrono, antes de salir.
        if (placedTrapManager != null) {
            placedTrapManager.saveNow();
        }
        // Lo que haya en un cofre de munición abierto se guarda antes de que se cierre solo.
        com.sack.rpgroll.traps.gui.turret.TurretAmmoGUI.closeAll();
        // Y quien esté mirando por una cámara vuelve a su sitio: no se queda en espectador.
        if (cameraView != null) {
            cameraView.restoreAll();
        }
    }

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

        new DirectoryCreator(this).create(DIRECTORIES);
        new ResourceCopier(this).copyDirectories(DIRECTORIES);

        langManager = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        langManager.reload(getConfig().getString("language", "es"));

        // Los modelos de fábrica: el pack de Java va en el jar y se registra en SackResourcePack si está;
        // el de Bedrock y los proyectos de Blockbench se copian para el dueño.
        new DirectoryCreator(this).create(List.of("bedrock", "blockbench"));
        new ResourceCopier(this).copyDirectories(List.of("bedrock", "blockbench"));
        packServed = com.sack.rpgroll.common.assets.ModuleAssetSync.registerEmbeddedPack(this);
        if (packServed) {
            getLogger().info("✔ Modelos y menús registrados en SackResourcePack (aplica con /srp publish).");
        }
        registerMenus();

        trapManager = new TrapManager(this);
        trapManager.initialize();

        placedTrapManager = new PlacedTrapManager(this);
        placedTrapManager.setRadiusLookup(id -> trapManager.get(id).map(TrapDefinition::radius).orElse(0.0));
        placedTrapManager.load();

        // Guardado agrupado de los cambios de estado; altas y bajas ya escriben al momento.
        long saveTicks = Math.max(1, getConfig().getLong("storage.save-delay-seconds", 5)) * 20L;
        getServer().getScheduler().runTaskTimerAsynchronously(this, placedTrapManager::flushIfDirty, saveTicks, saveTicks);

        TrapActionRegistry actionRegistry = new TrapActionRegistry(this);
        BuiltinTrapActions.registerAll(actionRegistry, this);

        TrapConditionRegistry conditionRegistry = new TrapConditionRegistry();
        TrapConditionEvaluator conditionEvaluator = new TrapConditionEvaluator(conditionRegistry);

        engine = new TrapEngine(this, trapManager, placedTrapManager, actionRegistry, conditionEvaluator);

        long tickInterval = getConfig().getLong("engine.tick-interval-ticks", DEFAULT_TICK_INTERVAL);
        engine.start(tickInterval);

        turretManager = new TurretManager(this);
        ammoManager = new com.sack.rpgroll.traps.ammo.AmmoManager(this);
        ammoManager.initialize();
        turretManager.initialize();

        placedTurretManager = new PlacedTurretManager(this);
        placedTurretManager.load();

        turretEngine = new TurretEngine(this, turretManager, placedTurretManager, conditionEvaluator, actionRegistry, ammoManager, langManager);

        long turretTickInterval = getConfig().getLong("engine.turret-tick-interval-ticks",
                DEFAULT_TURRET_TICK_INTERVAL);
        turretEngine.start(turretTickInterval);

        getServer().getPluginManager().registerEvents(
                new TrapTriggerListener(trapManager, placedTrapManager, engine), this);
        getServer().getPluginManager().registerEvents(
                new TrapBlockProtectionListener(this, trapManager, placedTrapManager, langManager), this);
        // Trampas de jugador: colocar, camuflar y recoger.
        getServer().getPluginManager().registerEvents(
                new TrapPlacementListener(this, trapManager, placedTrapManager, engine, langManager), this);
        // Experiencia de credit: xp y colmillos de trampas con dueño que no muerden por su cuenta.
        getServer().getPluginManager().registerEvents(new TrapKillListener(placedTrapManager, engine), this);

        // Modelo 3D visible sobre las trampas colocadas: se crea al cargar el chunk y se revela al disparar.
        detailDisplays = new com.sack.rpgroll.traps.display.TrapDetailDisplays(this, placedTrapManager);
        placedTrapManager.setListener(detailDisplays);
        getServer().getPluginManager().registerEvents(detailDisplays, this);
        detailDisplays.spawnLoaded();

        trapRecipes = new com.sack.rpgroll.traps.item.TrapRecipes(this, trapManager, langManager);
        trapRecipes.registerAll();
        getServer().getPluginManager().registerEvents(trapRecipes, this);

        ChatPromptManager chatPromptManager = new MenuPrompts(this, langManager);
        getServer().getPluginManager().registerEvents(chatPromptManager, this);

        // Coloca/retira torretas como bloques; solo el dueño puede sacarlas.
        cameraView = new com.sack.rpgroll.traps.turret.CameraView(this, turretEngine, langManager);
        getServer().getPluginManager().registerEvents(cameraView, this);
        getServer().getPluginManager().registerEvents(
                new TurretPlacementListener(this, turretManager, placedTurretManager, turretEngine, ammoManager, langManager,
                        cameraView, chatPromptManager),
                this);

        var executor = new TrapAdminCommand(this, trapManager, placedTrapManager, engine, turretManager,
                placedTurretManager, turretEngine, chatPromptManager, langManager, ammoManager);

        // Registrado por Brigadier, no por plugin.yml, para que `execute as`
        // entregue al jugador real (ver BrigadierCommands).
        com.sack.rpgroll.common.command.BrigadierCommands.register(this, "trapadmin",
                "Gestiona trampas/mecanismos", java.util.List.of(),
                executor, executor, "rpgrolltraps.admin.*");

        getLogger().info("✔ RPGRoll-Traps habilitado. " + trapManager.count() + " tipo(s) de trampa cargados, "
                + placedTrapManager.getAll().size() + " instancia(s) colocada(s), " + turretManager.count()
                + " tipo(s) de torreta cargados, " + placedTurretManager.getAll().size() + " colocada(s).");
    }

    public TrapManager getTrapManager() {
        return trapManager;
    }

    public PlacedTrapManager getPlacedTrapManager() {
        return placedTrapManager;
    }

    public TrapEngine getEngine() {
        return engine;
    }

    public com.sack.rpgroll.traps.item.TrapRecipes getTrapRecipes() {
        return trapRecipes;
    }

    public LangManager getLangManager() {
        return langManager;
    }

    public TurretManager getTurretManager() {
        return turretManager;
    }

    public PlacedTurretManager getPlacedTurretManager() {
        return placedTurretManager;
    }

    public TurretEngine getTurretEngine() {
        return turretEngine;
    }

    /** Los fondos según {@code menus.pack}; /trapadmin reload los vuelve a leer. */
    public void registerMenus() {
        TrapMenus.register(getConfig().getString("menus.pack"), packServed);
    }

}
