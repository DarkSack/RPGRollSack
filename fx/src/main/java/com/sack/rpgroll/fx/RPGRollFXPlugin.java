package com.sack.rpgroll.fx;

import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.license.identity.LicenseIdentity;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.resource.DirectoryCreator;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.fx.api.RPGRollFXAPI;
import com.sack.rpgroll.fx.command.FXAdminCommand;
import com.sack.rpgroll.fx.core.EffectManager;
import com.sack.rpgroll.fx.engine.EffectEngine;
import com.sack.rpgroll.fx.gui.FxMenus;
import com.sack.rpgroll.fx.gui.MenuPrompts;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class RPGRollFXPlugin extends JavaPlugin {

    private static final List<String> DIRECTORIES = List.of("effects");

    private LangManager langManager;
    private EffectManager effectManager;
    private EffectEngine engine;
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
        menusServed = ModuleAssetSync.registerEmbeddedPack(this);
        if (menusServed) {
            getLogger().info("✔ Menús registrados en SackResourcePack (aplica con /srp publish).");
        }
        registerMenus();

        new DirectoryCreator(this).create(DIRECTORIES);
        new ResourceCopier(this).copyDirectories(DIRECTORIES);

        // LangManager - Mensajes por idioma (lang/es.yml, en.yml, pt_BR.yml)
        langManager = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        String configuredLocale = getConfig().getString("language", "es");
        langManager.reload(configuredLocale);

        effectManager = new EffectManager(this);
        effectManager.initialize();

        engine = new EffectEngine(this);
        getServer().getPluginManager().registerEvents(new com.sack.rpgroll.fx.engine.FireworkDamageListener(this), this);

        RPGRollFXAPI.init(effectManager, engine);

        ChatPromptManager chatPromptManager = new MenuPrompts(this, langManager);
        getServer().getPluginManager().registerEvents(chatPromptManager, this);

        var fxAdminCommand = new FXAdminCommand(
                    this, effectManager, engine, chatPromptManager, langManager);

        // Registrado por Brigadier para que `execute as` entregue al jugador real.
        com.sack.rpgroll.common.command.BrigadierCommands.register(this, "rpgfx",
                "Comandos administrativos de RPGRoll-FX", "rpgrollfx.admin.*", fxAdminCommand);

        getLogger().info("✔ RPGRoll-FX habilitado. " + effectManager.count() + " efecto(s) cargado(s).");
    }

    /** Los fondos según {@code menus.pack}; el reload del comando admin los vuelve a leer. */
    public void registerMenus() {
        FxMenus.register(getConfig().getString("menus.pack"), menusServed);
    }

    public LangManager getLangManager() {
        return langManager;
    }

    public EffectManager getEffectManager() {
        return effectManager;
    }

    public EffectEngine getEngine() {
        return engine;
    }

}
