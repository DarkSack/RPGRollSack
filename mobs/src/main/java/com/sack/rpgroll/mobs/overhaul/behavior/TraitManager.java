package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

/** Rasgos pasivos de {@code traits/**.yml}. */
public class TraitManager extends ContentManager<TraitDefinition> {

    public TraitManager(JavaPlugin plugin) {
        super(plugin, new YamlLoader(plugin), "traits", "rasgo", new TraitParser(), true);
    }

    @Override
    protected boolean optionalContent() {
        return true;
    }

}
