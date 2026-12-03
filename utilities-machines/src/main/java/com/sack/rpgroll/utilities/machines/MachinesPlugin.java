package com.sack.rpgroll.utilities.machines;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.utilities.api.ExpansionTexts;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.List;

/**
 * RPGRoll-Utilities-Machines: las máquinas de procesado. Cada máquina es un archivo de {@code blocks/} que lee la base;
 * aquí solo quedan las mejoras ({@code recipes.yml}) y los multiplicadores de {@code config.yml}.
 */
public final class MachinesPlugin extends JavaPlugin {
    private static final String RECIPES = "recipes.yml";

    private static final class Texts extends LangManager implements ExpansionTexts {
        private Texts(Plugin plugin) {
            super(plugin, List.of("es", "en", "pt_BR"), "es");
        }
    }

    @Override
    public void onEnable() {
        if (!LicenseGate.verify(this, LicenseIdentity.RESOURCE_ID, LicenseIdentity.PRODUCT_SLUG, LicenseIdentity.VERIFY_TOKEN)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        Texts texts = new Texts(this);
        UtilitiesApi api = getServer().getServicesManager().load(UtilitiesApi.class);
        if (api == null) {
            getLogger().severe("RPGRoll-Utilities no está activo (mira su error más arriba); RPGRoll-Utilities-Machines se desactiva.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (ModuleAssetSync.registerEmbeddedPack(this)) {
            getLogger().info("✔ Modelos registrados en SackResourcePack (aplica con /srp publish).");
        }
        saveDefaultConfig();
        api.registerTexts(this, texts);
        api.registerBlocks(this);
        File recipes = new File(getDataFolder(), RECIPES);
        if (!recipes.exists()) {
            saveResource(RECIPES, false);
        }
        api.registerRecipes(this, recipes);
    }
}
