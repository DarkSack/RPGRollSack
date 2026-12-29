package com.sack.rpgroll.cooking.industrial;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.api.CookingAPI;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.utilities.api.ExpansionTexts;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import io.papermc.paper.plugin.configuration.PluginMeta;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.List;

/** RPGRoll-Cooking-Industrial: cuatro máquinas de RPGRoll-Utilities que hacen las recetas de RPGRoll-Cooking. */
public final class IndustrialPlugin extends JavaPlugin {

    private static final String BASE = "RPGRoll-Utilities";
    private static final String BASE_FROM = "1.2.1";
    private static final String COOKING = "RPGRoll-Cooking";
    private static final String COOKING_FROM = "0.9.0";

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
        UtilitiesApi api = getServer().getServicesManager().load(UtilitiesApi.class);
        if (api == null || !has(BASE, BASE_FROM) || !has(COOKING, COOKING_FROM)) {
            getLogger().severe(getName() + " necesita " + BASE + " " + BASE_FROM + " y " + COOKING + " " + COOKING_FROM
                    + ", o posteriores, activos; se desactiva.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (ModuleAssetSync.registerEmbeddedPack(this)) {
            getLogger().info("✔ Modelos y menús registrados en SackResourcePack (aplica con /srp publish).");
        }
        saveDefaultConfig();
        api.registerTexts(this, new Texts(this));
        CookingMachine.Base base = new CookingMachine.Base(item -> api.recipeItems().keyOf(item), api::fluidIn, () -> new ItemStack(Material.BUCKET), api::push);
        for (MachineDef def : MachineDef.STOCK) {
            api.registerDevice(this, new CookingMachine(def.with(getConfig().getConfigurationSection("machines." + def.id())), CookingAPI::kitchen,
                    CookingAPI::automated, base));
        }
        api.registerRecipes(this, new File(getDataFolder(), "recipes.yml")); // lo copia si falta y lo pone al día
    }

    private boolean has(String plugin, String from) {
        Plugin found = getServer().getPluginManager().getPlugin(plugin);
        return found != null && found.isEnabled() && enough(found.getPluginMeta(), from);
    }

    private static boolean enough(PluginMeta meta, String from) {
        return enough(meta.getVersion(), from);
    }

    /** Si {@code version} es {@code from} o posterior, número a número. */
    static boolean enough(String version, String from) {
        String[] a = version.split("[^0-9]+");
        String[] b = from.split("\\.");
        for (int i = 0; i < b.length; i++) {
            int x = i < a.length && !a[i].isEmpty() ? Integer.parseInt(a[i]) : 0;
            int y = Integer.parseInt(b[i]);
            if (x != y) {
                return x > y;
            }
        }
        return true;
    }
}
