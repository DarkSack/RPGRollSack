package com.sack.rpgroll.fishing;

import com.sack.rpgroll.fishing.gui.FishingMenus;
import com.sack.rpgroll.fishing.gui.MenuPrompts;
import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.license.identity.LicenseIdentity;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.resource.DirectoryCreator;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.fishing.api.FishingAPI;
import com.sack.rpgroll.fishing.command.FishingAdminCommand;
import com.sack.rpgroll.fishing.command.FishingCommand;
import com.sack.rpgroll.fishing.core.BaitManager;
import com.sack.rpgroll.fishing.core.FishSpeciesManager;
import com.sack.rpgroll.fishing.core.FishingRegionManager;
import com.sack.rpgroll.fishing.core.FishingRodManager;
import com.sack.rpgroll.fishing.core.JunkManager;
import com.sack.rpgroll.fishing.core.TreasureManager;
import com.sack.rpgroll.fishing.engine.FishingCatchEngine;
import com.sack.rpgroll.fishing.engine.FishingConditionsResolver;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.fishing.listener.FishingCastListener;
import com.sack.rpgroll.fishing.minigame.FishingMinigameManager;
import com.sack.rpgroll.fishing.runtime.FishingProfileManager;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class FishingPlugin extends JavaPlugin {

    private static final List<String> DIRECTORIES = List.of("species", "rods", "baits", "treasures", "junk",
            "regions");
    private static final List<String> MODEL_DIRECTORIES = List.of("bedrock", "blockbench");

    /** Cada 5 minutos. */
    private static final long AUTOSAVE_TICKS = 5 * 60 * 20L;

    private FishSpeciesManager speciesManager;
    private FishingRodManager rodManager;
    private BaitManager baitManager;
    private TreasureManager treasureManager;
    private JunkManager junkManager;
    private FishingRegionManager regionManager;
    private FishingProfileManager profileManager;
    private FishingCatchEngine catchEngine;
    private FishingCastListener castListener;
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

        saveDefaultConfig();

        new DirectoryCreator(this).create(DIRECTORIES);
        new ResourceCopier(this).copyDirectories(DIRECTORIES);

        langManager = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        langManager.reload(getConfig().getString("language", "es"));
        new ModuleAssetSync(this, "fishing").syncAll();

        // Pack de Bedrock y proyectos de Blockbench de los modelos de fábrica, para el dueño.
        new DirectoryCreator(this).create(MODEL_DIRECTORIES);
        new ResourceCopier(this).copyDirectories(MODEL_DIRECTORIES);
        packServed = registerPack();
        FishingMenus.register(getConfig().getString("menus.pack"), packServed);

        speciesManager = new FishSpeciesManager(this);
        speciesManager.initialize();

        rodManager = new FishingRodManager(this);
        rodManager.initialize();

        baitManager = new BaitManager(this);
        baitManager.initialize();

        treasureManager = new TreasureManager(this);
        treasureManager.initialize();

        junkManager = new JunkManager(this);
        junkManager.initialize();

        regionManager = new FishingRegionManager(this);
        regionManager.initialize();

        profileManager = new FishingProfileManager(this);

        FishingConditionsResolver conditionsResolver = new FishingConditionsResolver(regionManager);

        boolean rpgMode = getConfig().getBoolean("rpg-mode", true);

        catchEngine = new FishingCatchEngine(speciesManager, treasureManager, junkManager, conditionsResolver,
                getConfig().getDouble("treasure-chance", 0.05), getConfig().getDouble("junk-chance", 0.10));

        FishingAPI.init(speciesManager, rodManager, baitManager, treasureManager, junkManager, regionManager,
                profileManager, catchEngine);
        // Peces para las máquinas de otros plugins (la Pescadora de RPGRoll-Machines).
        com.sack.rpgroll.common.fishing.CatchSource.register(this,
                new com.sack.rpgroll.fishing.integration.MachineCatchSource(catchEngine, langManager));

        ChatPromptManager chatPromptManager = new MenuPrompts(this, langManager);
        getServer().getPluginManager().registerEvents(chatPromptManager, this);

        FishingMinigameManager minigameManager = new FishingMinigameManager(this, langManager);
        getServer().getPluginManager().registerEvents(minigameManager, this);

        castListener = new FishingCastListener(rodManager, baitManager, catchEngine, minigameManager, profileManager,
                rpgMode, langManager);
        getServer().getPluginManager().registerEvents(castListener, this);

        // Autoguardado: sin él, un cierre inesperado borra todo lo pescado desde que entró cada jugador.
        getServer().getScheduler().runTaskTimer(this, profileManager::saveAll, AUTOSAVE_TICKS, AUTOSAVE_TICKS);

        var fishingAdminCommand = new FishingAdminCommand(speciesManager, rodManager, baitManager,
                    treasureManager, junkManager, regionManager, chatPromptManager, this);

        // Registrado por Brigadier para que `execute as` entregue al jugador real.
        com.sack.rpgroll.common.command.BrigadierCommands.register(this, "fishingadmin",
                "Comandos administrativos de RPGRoll-Fishing (Fishing Studio)", "rpgrollfishing.admin.*", fishingAdminCommand);

        var fishingCommand = new FishingCommand(speciesManager, profileManager, langManager);

        // Registrado por Brigadier para que `execute as` entregue al jugador real.
        com.sack.rpgroll.common.command.BrigadierCommands.register(this, "fishing",
                "Comandos de jugador de RPGRoll-Fishing", "rpgrollfishing.use", fishingCommand);

        getLogger().info("✔ RPGRoll-Fishing habilitado (modo " + (rpgMode ? "RPG" : "vanilla") + "). "
                + speciesManager.count() + " especie(s), " + rodManager.count() + " caña(s), "
                + baitManager.count() + " carnada(s).");
    }

    /** Vuelve a aplicar lo del config.yml que se usa en caliente (tras {@code reloadConfig()}). */
    public void applySettings() {
        FishingMenus.register(getConfig().getString("menus.pack"), packServed);
        catchEngine.setChances(getConfig().getDouble("treasure-chance", 0.05), getConfig().getDouble("junk-chance", 0.10));
        castListener.setRpgMode(getConfig().getBoolean("rpg-mode", true));
    }

    @Override
    public void onDisable() {
        if (profileManager != null) {
            profileManager.saveAll();
        }
    }

    public FishSpeciesManager getSpeciesManager() {
        return speciesManager;
    }

    public FishingRodManager getRodManager() {
        return rodManager;
    }

    public BaitManager getBaitManager() {
        return baitManager;
    }

    public TreasureManager getTreasureManager() {
        return treasureManager;
    }

    public JunkManager getJunkManager() {
        return junkManager;
    }

    public FishingRegionManager getRegionManager() {
        return regionManager;
    }

    public FishingProfileManager getProfileManager() {
        return profileManager;
    }

    public LangManager getLangManager() {
        return langManager;
    }

    /**
     * El pack de Java de los modelos de fábrica y los fondos de los menús viaja dentro del jar
     * ({@code resourcepack/}) y se registra en SackResourcePack si está. Sin él, el dueño lo sirve por su cuenta.
     */
    private boolean registerPack() {

        if (!getServer().getPluginManager().isPluginEnabled("SackResourcePack")
                || !getConfig().getBoolean("resource-pack.register-in-sackresourcepack", true)) {
            return false;
        }
        try {
            if (com.sack.rpgroll.sackresourcepack.api.AssetsAPI.isReady()
                    && com.sack.rpgroll.sackresourcepack.api.AssetsAPI.assets().registerPlugin(this)) {
                getLogger().info("✔ Modelos y menús registrados en SackResourcePack (aplica con /srp publish).");
                return true;
            }
        } catch (LinkageError e) {
            getLogger().warning("✘ No se pudo registrar el pack en SackResourcePack: " + e.getMessage());
        }
        return false;
    }
}
