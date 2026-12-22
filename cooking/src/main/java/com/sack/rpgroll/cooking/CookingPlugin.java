package com.sack.rpgroll.cooking;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.common.resource.ResourceFile;
import com.sack.rpgroll.common.yaml.YamlLoader;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/** RPGRoll-Cooking: cocina por pasos. Aquí solo se arranca, se recarga y se cierra. */
public final class CookingPlugin extends JavaPlugin {

    private YamlLoader yaml;
    private LangManager lang;

    @Override
    public void onEnable() {
        if (!LicenseGate.verify(this, LicenseIdentity.RESOURCE_ID, LicenseIdentity.PRODUCT_SLUG,
                LicenseIdentity.VERIFY_TOKEN) || !LibVersion.atLeast(this, "1.1.16")) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        new ResourceCopier(this).copyFiles(List.of(new ResourceFile("config.yml", "config.yml", true)));
        yaml = new YamlLoader(this);
        lang = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        lang.reload(yaml.loadConfig("config.yml").getString("language", "es"));
    }
}
