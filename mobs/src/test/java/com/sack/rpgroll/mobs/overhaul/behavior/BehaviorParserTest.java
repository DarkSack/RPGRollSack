package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.core.MobTrigger;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BehaviorParserTest {

    @Test
    void poisonCloudParsed() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("""
                id: poison_cloud
                skills:
                  - id: poison_cloud
                    trigger: EXPLODE
                    actions:
                      - type: EFFECT_CLOUD
                        effect: POISON
                        duration: 120
                """);

        BehaviorDefinition behavior = new BehaviorParser().parse(config);

        assertEquals("poison_cloud", behavior.id());
        assertEquals(1, behavior.skills().size());
        assertEquals(MobTrigger.EXPLODE, behavior.skills().get(0).trigger());
        assertEquals(1, behavior.skills().get(0).actions().size());
        assertEquals("EFFECT_CLOUD", behavior.skills().get(0).actions().get(0).type());
    }

    @Test
    void missingIdThrows() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("skills: []");
        assertThrows(IllegalArgumentException.class, () -> new BehaviorParser().parse(config));
    }
}
