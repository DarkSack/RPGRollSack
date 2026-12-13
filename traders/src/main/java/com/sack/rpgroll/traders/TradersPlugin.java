package com.sack.rpgroll.traders;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.common.resource.ResourceFile;
import com.sack.rpgroll.common.yaml.YamlLoader;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.licensing.LicenseGate;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class TradersPlugin extends JavaPlugin {

    private YamlLoader yaml;
    private LangManager lang;

    @Override
    public void onEnable() {
        if (!LicenseGate.verify(this, LicenseIdentity.RESOURCE_ID, LicenseIdentity.PRODUCT_SLUG,
                LicenseIdentity.VERIFY_TOKEN)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        new ResourceCopier(this).copyFiles(List.of(new ResourceFile("config.yml", "config.yml", true)));
        yaml = new YamlLoader(this);
        lang = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        lang.reload(yaml.loadConfig("config.yml").getString("language", "es"));

        getLogger().info("✔ RPGRoll-Traders habilitado.");
    }
}
