package com.sack.rpgroll.utilities.transport;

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
 * RPGRoll-Utilities-Transport: las tuberías. Cada pieza es un archivo de {@code blocks/} que lee la base, que es también
 * quien sabe moverlo todo.
 */
public final class TransportPlugin extends JavaPlugin {
    private static final String BASE = "RPGRoll-Utilities";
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
        Plugin base = getServer().getPluginManager().getPlugin(BASE);
        if (api == null || base == null) {
            getLogger().severe(BASE + " no está activo (mira su error más arriba); " + getName() + " se desactiva.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        String version = base.getPluginMeta().getVersion();
        if (!enough(version)) {
            getLogger().severe(getName() + " necesita " + BASE + " 1.1.0 o posterior y aquí hay " + version + "; se desactiva.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (ModuleAssetSync.registerEmbeddedPack(this)) {
            getLogger().info("✔ Modelos registrados en SackResourcePack (aplica con /srp publish).");
        }
        api.registerTexts(this, texts);
        api.registerBlocks(this);
        api.registerRecipes(this, new File(getDataFolder(), RECIPES)); // lo copia si falta y lo pone al día
    }

    /** Si esa versión de la base ya mueve objetos: 1.1 o más. */
    static boolean enough(String version) {
        String[] n = version.split("[.-]");
        try {
            int major = Integer.parseInt(n[0]);
            return major > 1 || major == 1 && n.length > 1 && Integer.parseInt(n[1]) >= 1;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
