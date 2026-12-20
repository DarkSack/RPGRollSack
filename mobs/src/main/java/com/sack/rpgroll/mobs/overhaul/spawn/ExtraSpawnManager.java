package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.DoubleSupplier;

/** Reglas de {@code spawn-rules/} y la elección de cuáles tocan en un spawn natural. */
public class ExtraSpawnManager extends ContentManager<ExtraSpawnRule> {

    public ExtraSpawnManager(JavaPlugin plugin) {
        super(plugin, new YamlLoader(plugin), "spawn-rules", "regla de aparición", new ExtraSpawnRuleParser(), true);
    }

    @Override
    protected boolean optionalContent() {
        return true;
    }

    /** Reglas que pueden colgar de un spawn de ese sitio y superan su probabilidad. */
    public List<ExtraSpawnRule> onNaturalSpawn(String world, String environment, String biome, DoubleSupplier rng) {
        return select(getAll(), world, environment, biome, rng);
    }

    static List<ExtraSpawnRule> select(Collection<ExtraSpawnRule> rules, String world, String environment,
            String biome, DoubleSupplier rng) {

        List<ExtraSpawnRule> result = new ArrayList<>();

        for (ExtraSpawnRule rule : rules) {
            if (rule.hangsFrom(world, environment, biome) && rng.getAsDouble() < rule.chance()) {
                result.add(rule);
            }
        }

        return result;
    }

}
