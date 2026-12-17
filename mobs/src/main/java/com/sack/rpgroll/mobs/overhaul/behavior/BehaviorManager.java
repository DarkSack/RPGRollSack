package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

/** Habilidades reutilizables de {@code behaviors/**.yml}. */
public class BehaviorManager extends ContentManager<BehaviorDefinition> {

    public BehaviorManager(JavaPlugin plugin) {
        super(plugin, new YamlLoader(plugin), "behaviors", "comportamiento", new BehaviorParser(), true);
    }

    @Override
    protected boolean optionalContent() {
        return true;
    }

}
