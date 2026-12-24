package com.sack.rpgroll.mobs.parts;

import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobDefinitionWriter;
import com.sack.rpgroll.mobs.core.MobParser;
import com.sack.rpgroll.mobs.parts.PartDefinition.Follow;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PartsParserTest {

    private static MobDefinition parse(String parts) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("id: serpent\nbase-entity-type: HUSK\n" + parts);
        return new MobParser().parse(config);
    }

    private static final String BOTH = """
            parts:
              body: {model: snake_body, count: 6, spacing: 1.6, damage: 0.7, scale: 1.5}
              crystals:
                model: crystal
                follow: FIXED
                at: [[0.9, 2.2, 0], [-0.9, 2.2, 0]]
                health: 60
                armor: true
                respawn: 40s
            """;

    @Test
    void withoutPartsThereAreNone() throws Exception {
        assertEquals(List.of(), parse("").parts());
    }

    @Test
    void readsBothKinds() throws Exception {
        assertEquals(List.of(
                new PartDefinition("body", "snake_body", 6, Follow.CHAIN, 1.6, List.of(), 0.7, 0, false, 40_000, 1.5),
                new PartDefinition("crystals", "crystal", 2, Follow.FIXED, 1.5,
                        List.of(new Vector(0.9, 2.2, 0), new Vector(-0.9, 2.2, 0)), 1, 60, true, 40_000, 1)),
                parse(BOTH).parts());
    }

    @Test
    void theWriterKeepsThem(@TempDir Path folder) throws Exception {
        MobDefinition before = parse(BOTH);
        File file = folder.resolve("serpent.yml").toFile();
        new MobDefinitionWriter().save(before, file);
        assertEquals(before.parts(), new MobParser().parse(YamlConfiguration.loadConfiguration(file)).parts());
    }

    @Test
    void neverMoreThanTwelve() throws Exception {
        List<PartDefinition> parts = parse("parts:\n  a: {count: 9}\n  b: {count: 9}\n  c: {count: 2}\n").parts();
        assertEquals(List.of(9, 3), parts.stream().map(PartDefinition::count).toList());
        assertEquals(12, parse("parts:\n  a: {count: 500}\n").parts().getFirst().count());
    }

    @Test
    void saysWhatIsWrong() {
        assertThrows(IllegalArgumentException.class, () -> parse("parts: {a: {follow: ORBIT}}\n"));
        assertThrows(IllegalArgumentException.class, () -> parse("parts: {a: {follow: FIXED, at: [[1, 2]]}}\n"));
    }

}
