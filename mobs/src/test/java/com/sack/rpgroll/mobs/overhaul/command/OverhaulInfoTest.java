package com.sack.rpgroll.mobs.overhaul.command;

import com.sack.rpgroll.mobs.overhaul.spawn.ExtraSpawnRule;
import com.sack.rpgroll.mobs.overhaul.variant.VariantConditions;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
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

    /** Una original siempre saldría con «0 %»: no sustituye a nadie. */
    @Test
    void anOriginalShowsTheChanceOfItsRules() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", "deer");
        yaml.set("entity", "COW");
        yaml.set("spawn.replacement_chance", 0.4);
        var rule = new ExtraSpawnRule("deer", null, null, List.of(), 0.03, "deer", 16, true);
        assertEquals(0.4, OverhaulCommand.chance(new VariantParser().parse(yaml), List.of(rule)));
        yaml.set("original", true);
        assertEquals(0.03, OverhaulCommand.chance(new VariantParser().parse(yaml), List.of(rule)));
        assertEquals(0, OverhaulCommand.chance(new VariantParser().parse(yaml), List.of()));
    }
}
