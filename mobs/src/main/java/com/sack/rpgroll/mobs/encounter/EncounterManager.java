package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

/** Altares de {@code encounters/**.yml}. */
public class EncounterManager extends ContentManager<EncounterDefinition> {

    public EncounterManager(JavaPlugin plugin) {
        super(plugin, new YamlLoader(plugin), "encounters", "altar de jefe", new EncounterParser(), true);
    }

    @Override
    protected boolean optionalContent() {
        return true;
    }

}
