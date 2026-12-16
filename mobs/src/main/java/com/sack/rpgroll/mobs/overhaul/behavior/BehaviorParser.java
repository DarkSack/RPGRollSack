package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.mobs.core.MobParser;

import org.bukkit.configuration.file.YamlConfiguration;

/** Lee un YAML de {@code behaviors/}: {@code id} y {@code skills}. */
public class BehaviorParser implements ContentParser<BehaviorDefinition> {

    private final MobParser mobParser = new MobParser();

    @Override
    public BehaviorDefinition parse(YamlConfiguration config) {

        String id = config.getString("id");
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("comportamiento sin campo obligatorio 'id'");
        }

        return new BehaviorDefinition(id, mobParser.parseSkills(config.getList("skills")));
    }

}
