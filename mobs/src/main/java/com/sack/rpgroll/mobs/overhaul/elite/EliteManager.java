package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

/** Modificadores de élite de {@code elites/**.yml}. */
public class EliteManager extends ContentManager<EliteDefinition> {

    public EliteManager(JavaPlugin plugin) {
        super(plugin, new YamlLoader(plugin), "elites", "modificador de élite", new EliteParser(), true);
    }

    @Override
    protected boolean optionalContent() {
        return true;
    }

}
