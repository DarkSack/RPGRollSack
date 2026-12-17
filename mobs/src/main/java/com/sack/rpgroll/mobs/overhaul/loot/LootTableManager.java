package com.sack.rpgroll.mobs.overhaul.loot;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

/** Tablas de botín de {@code loot-tables/**.yml}. */
public class LootTableManager extends ContentManager<LootTable> {

    public LootTableManager(JavaPlugin plugin) {
        super(plugin, new YamlLoader(plugin), "loot-tables", "tabla de botín", new LootTableParser(), true);
    }

    @Override
    protected boolean optionalContent() {
        return true;
    }

}
