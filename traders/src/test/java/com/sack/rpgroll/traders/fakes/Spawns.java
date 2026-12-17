package com.sack.rpgroll.traders.fakes;

import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.SpawnSettings;
import com.sack.rpgroll.traders.registry.TraderParser;
import org.bukkit.configuration.file.YamlConfiguration;

/** Comerciantes y ajustes de aparición a partir de YAML en línea. */
public final class Spawns {

    private Spawns() {
    }

    private static YamlConfiguration yaml(String text) {
        try {
            YamlConfiguration c = new YamlConfiguration();
            c.loadFromString(text);
            return c;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** @param spawn el interior de {@code spawn: {…}}; null = sin bloque */
    public static TraderDef trader(String id, String spawn) {
        return new TraderParser().parse(yaml("id: " + id + "\ndisplay-name: " + id + "\ntrades: []\n"
                + (spawn == null ? "" : "spawn: {" + spawn + "}\n")));
    }

    public static SpawnSettings settings(String text) {
        return SpawnSettings.parse(yaml(text));
    }
}
