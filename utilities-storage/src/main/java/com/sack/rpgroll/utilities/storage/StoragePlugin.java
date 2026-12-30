package com.sack.rpgroll.utilities.storage;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.utilities.api.ExpansionTexts;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Arrays;
import java.util.List;

/**
 * RPGRoll-Utilities-Storage: los almacenes. Cada pieza es un archivo de {@code blocks/} que lee la base, que es también
 * quien sabe guardarlo y moverlo todo.
 */
public final class StoragePlugin extends JavaPlugin {
    private static final String BASE = "RPGRoll-Utilities";
    private static final String TRANSPORT = "RPGRoll-Utilities-Transport";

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
        if (!enough(getClass().getClassLoader())) {
            getLogger().severe(getName() + " necesita una versión más nueva de " + BASE + " y aquí hay "
                    + base.getPluginMeta().getVersion() + "; se desactiva.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (!drags(InventoryGUI.class)) {
            getLogger().severe(getName() + " necesita RPGRoll-Lib 1.1.20 o posterior; se desactiva.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (!getServer().getPluginManager().isPluginEnabled(TRANSPORT)) {
            getLogger().severe(getName() + " necesita " + TRANSPORT + " activo: sus piezas trabajan con las tuberías. Se desactiva.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (ModuleAssetSync.registerEmbeddedPack(this)) {
            getLogger().info("✔ Modelos registrados en SackResourcePack (aplica con /srp publish).");
        }
        api.registerTexts(this, texts);
        api.registerBlocks(this);
    }

    /** Si esta base ya sabe de pedidos (1.3.0): por lo que trae y no por su número. */
    static boolean enough(ClassLoader base) {
        try {
            Class.forName("com.sack.rpgroll.utilities.order.ProcessorType", false, base);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /** Si esta Lib deja arrastrar dentro de un menú (1.1.20). */
    static boolean drags(Class<?> gui) {
        return Arrays.stream(gui.getMethods()).anyMatch(m -> m.getName().equals("handleDrag"));
    }
}
