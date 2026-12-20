package com.sack.rpgroll.traders.fakes;

import com.sack.rpgroll.traders.registry.ContractSettings;
import com.sack.rpgroll.traders.registry.OwnItemSettings;
import com.sack.rpgroll.traders.registry.ReputationSettings;
import com.sack.rpgroll.traders.registry.EconomySettings;
import org.bukkit.configuration.file.YamlConfiguration;

/** economy.yml o reputation.yml escritos en la prueba; lo que falte, de fábrica. */
public final class Settings {

    private Settings() {
    }

    public static EconomySettings economy(String yaml) {
        return EconomySettings.parse(yaml(yaml));
    }

    /** Con los niveles de fábrica. */
    public static ReputationSettings reputation(String yaml) {
        YamlConfiguration c = yaml(yaml);
        c.set("levels", YamlConfiguration.loadConfiguration(new java.io.File("src/main/resources/reputation.yml"))
                .getConfigurationSection("levels"));
        return ReputationSettings.parse(c);
    }

    /** contracts.yml; algo roto hace fallar la prueba. */
    public static ContractSettings contracts(String yaml) {
        return ContractSettings.parse(yaml(yaml), problem -> {
            throw new IllegalArgumentException(problem);
        });
    }

    /** items.yml; algo roto hace fallar la prueba. */
    public static OwnItemSettings items(String yaml) {
        return OwnItemSettings.parse(yaml(yaml), m -> true, m -> true, problem -> {
            throw new IllegalArgumentException(problem);
        });
    }

    private static YamlConfiguration yaml(String yaml) {
        YamlConfiguration c = new YamlConfiguration();
        try {
            c.loadFromString(yaml);
        } catch (org.bukkit.configuration.InvalidConfigurationException e) {
            throw new IllegalArgumentException(e);
        }
        return c;
    }
}
