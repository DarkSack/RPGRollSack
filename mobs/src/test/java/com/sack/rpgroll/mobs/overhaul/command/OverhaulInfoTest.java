package com.sack.rpgroll.mobs.overhaul.command;

import com.sack.rpgroll.mobs.overhaul.spawn.ExtraSpawnRule;
import com.sack.rpgroll.mobs.overhaul.variant.VariantConditions;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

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

    /** Sin FreeMinecraftModels no sale, y lo que falta no es su entity. */
    @Test
    void saysThatAnOriginalNeedsItsModel() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", "deer");
        yaml.set("entity", "COW");
        yaml.set("model.id", "rpgroll_deer");
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
            assertEquals("command.spawn_failed", OverhaulCommand.whyNot(new VariantParser().parse(yaml)));
            yaml.set("original", true);
            assertEquals("overhaul.cmd.spawn_needs_model", OverhaulCommand.whyNot(new VariantParser().parse(yaml)));
        }
    }

    /** Los ids van separados por espacios o comas; repetido cuenta una vez. */
    @Test
    void readsTheIdsOfTheEliteCommand() {
        assertEquals(List.of("giant", "vampiric"),
                OverhaulCommand.eliteIds(new String[] {"overhaul", "elite", "Giant,vampiric", "giant"}));
        assertEquals(List.of(), OverhaulCommand.eliteIds(new String[] {"overhaul", "elite", "none"}));
    }

    @Test
    void everyCommandKeyIsInTheThreeLanguages() throws Exception {
        String source = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/com/sack/rpgroll/mobs/overhaul/command/OverhaulCommand.java"));
        List<String> keys = java.util.regex.Pattern.compile("\"(overhaul\\.cmd\\.\\w+)\"").matcher(source).results()
                .map(found -> found.group(1)).distinct().toList();
        for (String locale : List.of("es", "en", "pt_BR")) {
            YamlConfiguration lang = YamlConfiguration.loadConfiguration(
                    new java.io.File("src/main/resources/lang/" + locale + ".yml"));
            assertEquals(List.of(), keys.stream().filter(key -> !lang.isString(key)).toList(), locale);
        }
    }
}
