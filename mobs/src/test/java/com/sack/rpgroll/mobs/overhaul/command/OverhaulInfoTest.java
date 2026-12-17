package com.sack.rpgroll.mobs.overhaul.command;

import com.sack.rpgroll.mobs.overhaul.variant.VariantConditions;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OverhaulInfoTest {

    @Test
    void showsOnlyTheConditionsThatFilter() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", "v");
        yaml.set("entity", "CREEPER");
        yaml.set("conditions.max-y", -1);
        assertEquals(Map.of("maxY", "-1"), OverhaulCommand.describe(new VariantParser().parse(yaml).conditions()));
        assertEquals(Map.of(), OverhaulCommand.describe(VariantConditions.none()));
    }
}
