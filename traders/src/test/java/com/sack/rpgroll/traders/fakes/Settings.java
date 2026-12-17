package com.sack.rpgroll.traders.fakes;

import com.sack.rpgroll.traders.registry.EconomySettings;
import org.bukkit.configuration.file.YamlConfiguration;

/** economy.yml escrito en la prueba; lo que falte, de fábrica. */
public final class Settings {

    private Settings() {
    }

    public static EconomySettings economy(String yaml) {
        YamlConfiguration c = new YamlConfiguration();
        try {
            c.loadFromString(yaml);
        } catch (org.bukkit.configuration.InvalidConfigurationException e) {
            throw new IllegalArgumentException(e);
        }
        return EconomySettings.parse(c);
    }
}
