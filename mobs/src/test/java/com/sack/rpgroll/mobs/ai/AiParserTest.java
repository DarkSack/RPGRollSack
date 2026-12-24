package com.sack.rpgroll.mobs.ai;

import com.sack.rpgroll.mobs.ai.AiRules.Origin;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiParserTest {

    private static final File FOLDER = new File("src/main/resources/ai");

    private static AiProfile parse(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return new AiParser().parse(config);
    }

    private static AiRules rules() {
        return AiRules.from(YamlConfiguration.loadConfiguration(new File(FOLDER, "_rules.yml")));
    }

    @Test
    void onlyIdIsNeeded() throws Exception {
        AiProfile profile = parse("id: Lobo");
        assertEquals("lobo", profile.id());
        assertEquals(AiProfile.Style.CHARGE, profile.style());
        assertEquals(List.of(), profile.warnings());
    }

    @Test
    void wrongStyleIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> parse("id: a\nstyle: BAILAR"));
        assertThrows(IllegalArgumentException.class, () -> parse("style: CHARGE"));
    }

    @Test
    void absurdNumbersAreCutWithAWarning() throws Exception {
        AiProfile profile = parse("id: a\nmove:\n  speed: 50\nsenses:\n  hearing: -4\n  sight: .nan");
        assertEquals(3, profile.move().speed());
        assertEquals(0, profile.senses().hearing());
        assertEquals(0, profile.senses().sight());
        assertEquals(3, profile.warnings().size());
    }

    @Test
    void unknownKeysAreReported() throws Exception {
        assertEquals(List.of("no existe 'move.sped'", "no existe 'volar'"),
                parse("id: a\nmove:\n  sped: 2\nvolar: true").warnings().stream().sorted().toList());
    }

    @Test
    void bundledProfilesAreClean() {
        Set<String> ids = Stream.of(FOLDER.listFiles()).filter(file -> !file.getName().startsWith("_"))
                .map(file -> new AiParser().parse(YamlConfiguration.loadConfiguration(file))).peek(profile ->
                        assertEquals(List.of(), profile.warnings(), profile.id())).map(AiProfile::id)
                .collect(Collectors.toSet());
        assertEquals(Set.of("brute", "archer", "pack", "assassin", "coward", "stalker", "boss", "duelist", "warlord",
                "commander", "skirmisher", "juggernaut", "predator", "beast", "berserk", "bodyguard", "flyer", "slime",
                "dragon"), ids);
        rules().types().values().forEach(profile -> assertTrue(ids.contains(profile), profile));
    }

    @Test
    void byTypeAndOrigin() {
        AiRules rules = rules();
        assertEquals(Optional.of("archer"), rules.profile(EntityType.SKELETON, Origin.OWN));
        assertEquals(Optional.of("archer"), rules.profile(EntityType.SKELETON, Origin.PLUGIN));
        assertEquals(Optional.empty(), rules.profile(EntityType.SKELETON, Origin.NATURAL));
        assertEquals(Optional.empty(), rules.profile(EntityType.SKELETON, Origin.SPAWNER));
        assertEquals(Optional.empty(), rules.profile(EntityType.COW, Origin.OWN));
    }

    @Test
    void typesWithTheirOwnMindStayOut() {
        for (EntityType type : List.of(EntityType.PIGLIN, EntityType.PIGLIN_BRUTE, EntityType.HOGLIN, EntityType.ZOGLIN,
                EntityType.WARDEN, EntityType.BREEZE, EntityType.SHULKER, EntityType.ENDER_DRAGON)) {
            assertEquals(Optional.empty(), rules().profile(type, Origin.OWN), type.name());
            assertFalse(AiRules.steerable(type), type.name());
        }
    }

    @Test
    void howFarEachTypeCanBeLed() {
        assertEquals(AiRules.Control.FULL, AiRules.control(EntityType.ZOMBIE, false));
        assertEquals(AiRules.Control.AIM, AiRules.control(EntityType.SLIME, false));
        assertEquals(AiRules.Control.AIM, AiRules.control(EntityType.BLAZE, true));
        assertEquals(AiRules.Control.WALK, AiRules.control(EntityType.PIGLIN_BRUTE, true));
        assertEquals(AiRules.Control.NONE, AiRules.control(EntityType.PIGLIN_BRUTE, false));
        assertEquals(AiRules.Control.NONE, AiRules.control(EntityType.WARDEN, true));
        assertEquals(Optional.of("flyer"), rules().profile(EntityType.GHAST, Origin.PLUGIN));
    }

    @Test
    void noFileMeansNothing() {
        assertEquals(Optional.empty(), AiRules.from(null).profile(EntityType.ZOMBIE, Origin.PLUGIN));
    }

}
