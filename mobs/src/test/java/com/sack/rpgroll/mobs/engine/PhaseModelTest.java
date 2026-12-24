package com.sack.rpgroll.mobs.engine;

import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobDefinitionWriter;
import com.sack.rpgroll.mobs.core.MobParser;
import com.sack.rpgroll.mobs.core.MobPhase;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Cada fase puede traer otro cuerpo. */
class PhaseModelTest {

    private static final String DRAGON = """
            id: dragon
            base-entity-type: HUSK
            phases:
              - {id: storm, health-threshold-percent: 33, model: dragon_storm}
              - {id: rage, health-threshold-percent: 50}
              - {id: ice, health-threshold-percent: 66, model: dragon_ice, drop-parts: [crystals]}
            """;

    private static MobDefinition dragon() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(DRAGON);
        return new MobParser().parse(config);
    }

    private static String model(int phase, Set<String> known) throws Exception {
        return PhaseEffects.model("dragon", dragon().phases(), phase, known::contains);
    }

    @Test
    void eachPhaseItsModel() throws Exception {
        Set<String> all = Set.of("dragon_ice", "dragon_storm");
        assertEquals("dragon", model(-1, all));
        assertEquals("dragon_ice", model(2, all));
        assertEquals("dragon_ice", model(1, all), "sin modelo propio, sigue con el de antes");
        assertEquals("dragon_storm", model(0, all));
    }

    @Test
    void aMissingModelKeepsTheOneItHad() throws Exception {
        assertEquals("dragon_ice", model(0, Set.of("dragon_ice")));
        assertEquals("dragon", model(0, Set.of()));
    }

    @Test
    void theFilesKeepThem(@TempDir Path folder) throws Exception {
        File file = folder.resolve("dragon.yml").toFile();
        new MobDefinitionWriter().save(dragon(), file, "es");
        List<MobPhase> phases = new MobParser().parse(YamlConfiguration.loadConfiguration(file)).phases();
        assertEquals("dragon_ice", phases.get(2).model());
        assertEquals(List.of("crystals"), phases.get(2).dropParts());
        assertNull(phases.get(1).model());
    }

    /** El editor no los enseña: al guardar otra cosa no se pueden perder. */
    @Test
    void theEditorKeepsThem() throws Exception {
        MobPhase ice = dragon().phases().get(2);
        MobPhase edited = new MobPhase("ice", 60, null, null, null, null, null, null).withAttacksOf(ice);
        assertEquals("dragon_ice", edited.model());
        assertEquals(List.of("crystals"), edited.dropParts());
    }

}
