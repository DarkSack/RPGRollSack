package com.sack.rpgroll.mobs.ai;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

/** Perfiles de {@code ai/**.yml}. */
public final class AiManager extends ContentManager<AiProfile> {

    public AiManager(JavaPlugin plugin) {
        super(plugin, new YamlLoader(plugin), "ai", "perfil de IA", new AiParser(), true);
    }

    @Override
    protected boolean optionalContent() {
        return true;
    }

}
