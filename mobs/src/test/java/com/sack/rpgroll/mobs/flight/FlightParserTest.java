package com.sack.rpgroll.mobs.flight;

import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobDefinitionWriter;
import com.sack.rpgroll.mobs.core.MobParser;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FlightParserTest {

    private static MobDefinition parse(String flight) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("id: dragon\nbase-entity-type: HUSK\n" + flight);
        return new MobParser().parse(config);
    }

    @Test
    void withoutFlightItIsNull() throws Exception {
        assertNull(parse("").flight());
    }

    @Test
    void readsDefaults() throws Exception {
        assertEquals(new FlightDefinition(7, 0.5, 10_000, 14_000, 6, 4000), parse("flight: {}\n").flight());
    }

    @Test
    void readsEveryKeyAndKeepsItSafe() throws Exception {
        assertEquals(new FlightDefinition(9.5, 0.8, 8000, 20_000, 0, 2500), parse("""
                flight:
                  height: 9.5
                  speed: 0.8
                  air: 8s
                  ground: 20s
                  knock-down: 0
                  stunned: 2500ms
                """).flight());
        FlightDefinition wild = parse("flight: {height: 500, speed: 40, air: 0s, knock-down: -3}\n").flight();
        assertEquals(new FlightDefinition(14, 1.5, 1000, 14_000, 0, 4000), wild);
    }

    @Test
    void theWriterKeepsIt(@TempDir Path folder) throws Exception {
        MobDefinition before = parse("flight: {height: 9.5, air: 8s, stunned: 2500ms}\n");
        File file = folder.resolve("dragon.yml").toFile();
        new MobDefinitionWriter().save(before, file, "es");
        assertEquals(before.flight(), new MobParser().parse(YamlConfiguration.loadConfiguration(file)).flight());
    }

}
