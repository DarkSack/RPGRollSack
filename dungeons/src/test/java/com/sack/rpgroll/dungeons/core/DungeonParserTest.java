package com.sack.rpgroll.dungeons.core;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DungeonParserTest {

    private final DungeonParser parser = new DungeonParser();

    private YamlConfiguration load(String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return config;
    }

    @Test
    void missingIdThrows() {
        YamlConfiguration config = load("category: misc");
        assertThrows(IllegalArgumentException.class, () -> parser.parse(config));
    }

    @Test
    void minimalDefinitionFallsBackToDefaults() {
        YamlConfiguration config = load("id: crypt");
        DungeonDefinition def = parser.parse(config);

        assertEquals("crypt", def.id());
        assertEquals("misc", def.category());
        assertEquals("crypt", def.displayName());
        assertEquals(1, def.recommendedLevel());
        assertEquals(1, def.difficulties().size());
        assertEquals("normal", def.difficulties().get(0).id());
        assertTrue(def.rooms().isEmpty());
    }

    @Test
    void parsesRoomsWithWavesAndObjectives() {
        YamlConfiguration config = load("""
                id: crypt
                rooms:
                  - id: room1
                    type: COMBAT
                    boss: skeleton-king
                    objectives:
                      - type: KILL_ENTITY
                        amount: 5
                    waves:
                      - id: wave1
                        time-limit: 30s
                        mobs:
                          - id: zombie
                            amount: 3
                """);

        DungeonDefinition def = parser.parse(config);

        assertEquals(1, def.rooms().size());
        DungeonRoom room = def.rooms().get(0);
        assertEquals(DungeonRoomType.COMBAT, room.type());
        assertTrue(room.hasBoss());
        assertEquals(1, room.objectives().size());
        assertEquals(5, room.objectives().get(0).amount());
        assertEquals(1, room.waves().size());
        DungeonWave wave = room.waves().get(0);
        assertEquals(30_000L, wave.timeLimitMillis());
        assertEquals(3, wave.totalMobCount());
    }

    @Test
    void unknownRoomTypeFallsBackToCombat() {
        YamlConfiguration config = load("""
                id: crypt
                rooms:
                  - id: room1
                    type: NOT_A_TYPE
                """);

        assertEquals(DungeonRoomType.COMBAT, parser.parse(config).rooms().get(0).type());
    }

    @Test
    void roomWithoutBossHasNoBoss() {
        YamlConfiguration config = load("""
                id: crypt
                rooms:
                  - id: room1
                """);

        assertFalseHasBoss(parser.parse(config).rooms().get(0));
    }

    private void assertFalseHasBoss(DungeonRoom room) {
        assertEquals(false, room.hasBoss());
    }

    @Test
    void parsesDifficultiesWithModifiers() {
        YamlConfiguration config = load("""
                id: crypt
                difficulties:
                  - id: hard
                    health-multiplier: 2.0
                    modifiers:
                      - NO_HEALING
                      - NOT_A_MODIFIER
                """);

        DungeonDifficulty difficulty = parser.parse(config).difficulties().get(0);

        assertEquals("hard", difficulty.id());
        assertEquals(2.0, difficulty.healthMultiplier());
        assertEquals(1, difficulty.modifiers().size());
        assertTrue(difficulty.hasModifier(DungeonModifierType.NO_HEALING));
    }

    @Test
    void parsesCheckpointPolicyAndRevive() {
        YamlConfiguration config = load("""
                id: crypt
                checkpoints:
                  mode: RESTART_ROOM
                  shared-lives: true
                  max-retries: 3
                revive:
                  mode: WITH_ITEM
                  timer: 10s
                  item: TOTEM_OF_UNDYING
                """);

        DungeonDefinition def = parser.parse(config);

        assertEquals(CheckpointMode.RESTART_ROOM, def.checkpointPolicy().mode());
        assertTrue(def.checkpointPolicy().sharedLives());
        assertEquals(3, def.checkpointPolicy().maxRetries());
        assertEquals(ReviveMode.WITH_ITEM, def.reviveConfig().mode());
        assertEquals(10_000L, def.reviveConfig().reviveTimerMillis());
    }

    @Test
    void retryDelayIsFiveSecondsUnlessTheYamlSaysOtherwise(@TempDir Path dir) throws Exception {
        assertEquals(5_000, retryDelay("id: a\n"));
        assertEquals(5_000, retryDelay("id: a\ncheckpoints:\n  max-retries: 3\n"));
        assertEquals(0, retryDelay("id: a\ncheckpoints:\n  retry-delay: 0s\n"));

        DungeonDefinition def = parser.parse(load("id: a\ncheckpoints:\n  retry-delay: 1500ms\n"));
        File file = dir.resolve("a.yml").toFile();
        new DungeonDefinitionWriter().save(def, file);
        assertEquals(1_500, parser.parse(YamlConfiguration.loadConfiguration(file)).checkpointPolicy().retryDelayMillis());
    }

    private long retryDelay(String yaml) {
        return parser.parse(load(yaml)).checkpointPolicy().retryDelayMillis();
    }

    @Test
    void parsesLootDefaultingAmountMaxAndSkippingInvalidType() {
        YamlConfiguration config = load("""
                id: crypt
                loot:
                  - type: ITEM
                    reference: gold-coin
                    amount-min: 2
                  - type: NOT_A_TYPE
                    reference: bad
                """);

        assertEquals(1, parser.parse(config).loot().size());
        DungeonLootEntry entry = parser.parse(config).loot().get(0);
        assertEquals(2, entry.amountMin());
        assertEquals(2, entry.amountMax());
    }

    @Test
    void timeObjectivesCountTheirSeconds() {
        DungeonObjective objective = parser.parse(load("""
                id: d
                rooms:
                  - id: r
                    type: EVENT
                    entry: {world: world, x: 0, y: 64, z: 0}
                    objectives:
                      - {type: SURVIVE_TIME, amount: 1, seconds: "30"}
                """)).rooms().get(0).objectives().get(0);

        assertEquals(30, objective.amount());
    }

    /** Los tres packs publicados escribieron su botín en "rewards" y no pagaban nada. */
    @Test
    void rewardsIsReadAsLoot() {
        assertEquals(1, parser.parse(load("""
                id: d
                rewards:
                  - {type: MONEY, amount-min: 5, amount-max: 9}
                """)).loot().size());
    }

    @Test
    void parsesInstancedMode() {
        DungeonDefinition def = parser.parse(load("""
                id: ash
                mode: Instanced
                template: a.nbt
                time-limit: 40m
                max-instances: 3
                """));

        assertTrue(def.instanced());
        assertEquals("a.nbt", def.instance().template());
        assertEquals(2_400_000, def.instance().timeLimitMillis());
        assertEquals(3, def.instance().maxInstances());
    }

    @Test
    void instancedWithoutTemplateUsesTheId() {
        assertEquals("ash.nbt", parser.parse(load("id: ash\nmode: instanced")).instance().template());
    }

    @Test
    void missingModeIsFixed() {
        DungeonDefinition def = parser.parse(load("id: ash"));

        assertNull(def.instance());
        assertFalse(def.instanced());
    }

    @Test
    void unknownModeIsKeptForTheValidator() {
        DungeonDefinition def = parser.parse(load("id: ash\nmode: instanciada"));

        assertEquals("instanciada", def.instance().mode());
        assertFalse(def.instanced());
    }

    @Test
    void writerRoundTripsInstance(@TempDir Path dir) throws Exception {
        DungeonDefinition def = parser.parse(load("""
                id: ash
                mode: instanced
                template: a.nbt
                time-limit: 40m
                max-instances: 3
                """));
        File file = dir.resolve("ash.yml").toFile();

        new DungeonDefinitionWriter().save(def, file);

        assertEquals(def.instance(), parser.parse(YamlConfiguration.loadConfiguration(file)).instance());
    }

    @Test
    void writerLeavesFixedDungeonsWithoutMode(@TempDir Path dir) throws Exception {
        File file = dir.resolve("den.yml").toFile();

        new DungeonDefinitionWriter().save(parser.parse(load("id: den")), file);

        assertFalse(YamlConfiguration.loadConfiguration(file).contains("mode"));
    }
}
