package com.sack.rpgroll.dungeons.core;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DungeonValidatorTest {

    private final DungeonValidator validator = new DungeonValidator(Set.of("goblin", "boss")::contains,
            "world"::equals, "BREAD"::equals, "MESSAGE"::equals);

    private DungeonBounds bounds = DungeonBounds.none();
    private DungeonReviveConfig revive = DungeonReviveConfig.none();
    private List<DungeonLootEntry> loot = List.of(
            new DungeonLootEntry(LootType.ITEM, "BREAD", 1, 1, 100, LootScope.SHARED));
    private Map<DungeonTrigger, List<DungeonAction>> triggers = Map.of();

    private DungeonDefinition dungeon(DungeonRoom... rooms) {
        return new DungeonDefinition("crypt", "misc", "Cripta", null, "", 1, 1, 1, 5, 0, true, List.of(),
                new DungeonPoint("world", 0, 64, 0, 0, 0), bounds, List.of(rooms),
                List.of(DungeonDifficulty.defaultNormal()), DungeonCheckpointPolicy.defaultPolicy(), revive, loot,
                triggers);
    }

    private static DungeonRoom room(String world, String boss, List<DungeonObjective> objectives, String... mobs) {
        List<DungeonWaveMob> wave = java.util.Arrays.stream(mobs).map(id -> new DungeonWaveMob(id, 1)).toList();
        return new DungeonRoom("sala", DungeonRoomType.COMBAT, new DungeonPoint(world, 0, 64, 0, 0, 0), objectives,
                mobs.length == 0 ? List.of() : List.of(new DungeonWave("w", wave, 0, 0)), boss, Map.of());
    }

    private void assertProblem(boolean blocking, String key, DungeonDefinition definition) {
        List<DungeonValidator.Problem> problems = validator.validate(definition);
        assertEquals(List.of(key), problems.stream().map(DungeonValidator.Problem::key).toList());
        assertEquals(blocking, problems.get(0).blocking());
        assertEquals(!blocking, validator.playable(definition));
    }

    @Test
    void aGoodDungeonHasNoProblems() {
        DungeonDefinition good = dungeon(room("world", "boss", List.of(), "goblin"));
        assertEquals(List.of(), validator.validate(good));
        assertTrue(validator.playable(good));
    }

    @Test
    void whatCannotBePlayedBlocksTheEntrance() {
        assertProblem(true, "no-rooms", dungeon());
        assertProblem(true, "room-world", dungeon(room("nether", null, List.of(), "goblin")));
        assertProblem(true, "unknown-boss", dungeon(room("world", "dragon", List.of())));
        assertProblem(true, "unknown-mob", dungeon(room("world", null, List.of(), "dragon")));
    }

    @Test
    void aWaveWithSomeKnownMobCanStillBePlayed() {
        assertProblem(false, "unknown-mob", dungeon(room("world", null, List.of(), "goblin", "dragon")));
    }

    @Test
    void theRestIsOnlyAWarning() {
        assertProblem(false, "mechanism-anywhere", dungeon(room("world", null,
                List.of(new DungeonObjective(DungeonObjectiveType.ACTIVATE_MECHANISM, "", 1, Map.of())))));
        assertProblem(false, "duplicate-room", dungeon(room("world", null, List.of(), "goblin"),
                room("world", null, List.of(), "goblin")));

        bounds = new DungeonBounds("world", 10, 0, 10, 20, 100, 20);
        assertProblem(false, "room-outside", dungeon(room("world", null, List.of(), "goblin")));
        bounds = DungeonBounds.none();

        loot = List.of();
        assertProblem(false, "no-loot", dungeon(room("world", null, List.of(), "goblin")));
        loot = List.of(new DungeonLootEntry(LootType.ITEM, "excalibur", 1, 1, 100, LootScope.SHARED));
        assertProblem(false, "unknown-item", dungeon(room("world", null, List.of(), "goblin")));
        loot = List.of(new DungeonLootEntry(LootType.ITEM, "BREAD", 1, 1, 100, LootScope.SHARED));

        revive = new DungeonReviveConfig(ReviveMode.WITH_ITEM, 0, null);
        assertProblem(false, "revive-item", dungeon(room("world", null, List.of(), "goblin")));
        revive = DungeonReviveConfig.none();

        triggers = Map.of(DungeonTrigger.DUNGEON_START, List.of(new DungeonAction("MESAGE", Map.of())));
        assertProblem(false, "unknown-action", dungeon(room("world", null, List.of(), "goblin")));
    }

    // ============ Instanciadas ============

    private static final DungeonBounds BOX = new DungeonBounds("world", 0, 60, 0, 9, 69, 9);
    private int[] templateSize = { 10, 10, 10 };

    private DungeonValidator instancedValidator(int plotSpacing) {
        return new DungeonValidator(Set.of("goblin", "boss")::contains, "world"::equals, "BREAD"::equals,
                "MESSAGE"::equals, def -> java.util.Optional.ofNullable(templateSize), plotSpacing);
    }

    private DungeonDefinition instanced(String mode, DungeonBounds box, double roomX) {
        return new DungeonDefinition("ash", "misc", "Ceniza", null, "", 1, 1, 1, 5, 0, true, List.of(),
                new DungeonPoint("world", 0, 64, 0, 0, 0), box,
                List.of(new DungeonRoom("sala", DungeonRoomType.COMBAT, new DungeonPoint("world", roomX, 64, 5, 0, 0),
                        List.of(), List.of(new DungeonWave("w", List.of(new DungeonWaveMob("goblin", 1)), 0, 0)),
                        "boss", Map.of())),
                List.of(DungeonDifficulty.defaultNormal()), DungeonCheckpointPolicy.defaultPolicy(), revive, loot,
                triggers, new DungeonInstanceSpec(mode, "ash.nbt", 0, 0));
    }

    private void assertInstancedProblem(String key, DungeonDefinition definition, int plotSpacing) {
        DungeonValidator v = instancedValidator(plotSpacing);
        assertEquals(List.of(key), v.validate(definition).stream().map(DungeonValidator.Problem::key).toList());
        assertTrue(v.validate(definition).get(0).blocking());
        assertFalse(v.playable(definition));
    }

    @Test
    void aGoodInstancedDungeonHasNoProblems() {
        DungeonDefinition good = instanced("instanced", BOX, 5);
        assertEquals(List.of(), instancedValidator(1024).validate(good));
        assertTrue(instancedValidator(1024).playable(good));
    }

    @Test
    void instancedNeedsBounds() {
        assertInstancedProblem("instanced-no-bounds", instanced("instanced", DungeonBounds.none(), 5), 1024);
    }

    @Test
    void instancedNeedsATemplate() {
        templateSize = null;
        assertInstancedProblem("instanced-no-template", instanced("instanced", BOX, 5), 1024);
    }

    @Test
    void theTemplateMustMatchTheBounds() {
        templateSize = new int[] { 10, 10, 11 };
        assertInstancedProblem("instanced-template-size", instanced("instanced", BOX, 5), 1024);
    }

    @Test
    void theTemplateMustFitThePlotWithMargin() {
        assertInstancedProblem("instanced-template-too-big", instanced("instanced", BOX, 5), 41);
        assertEquals(List.of(), instancedValidator(42).validate(instanced("instanced", BOX, 5)));
    }

    @Test
    void aRoomOutsideTheBoundsBlocksAnInstancedDungeon() {
        assertInstancedProblem("instanced-point-outside", instanced("instanced", BOX, 20), 1024);
    }

    @Test
    void anUnknownModeBlocks() {
        assertInstancedProblem("unknown-mode", instanced("instanciada", BOX, 5), 1024);
    }

    @Test
    void boundsSizeCountsWholeBlocks() {
        assertEquals(List.of(10, 10, 10), java.util.Arrays.stream(BOX.blockSize()).boxed().toList());
    }

    @Test
    void theCentreOfTheLastBlockIsInside() {
        DungeonBounds box = new DungeonBounds("world", -5, 60, -5, 5, 70, 5);
        assertTrue(box.containsBlock(new DungeonPoint("world", 5.5, 70.9, 5.99, 0, 0)));
        assertFalse(box.containsBlock(new DungeonPoint("world", 6, 64, 0, 0, 0)));
        assertFalse(box.containsBlock(new DungeonPoint("nether", 0, 64, 0, 0, 0)));
    }
}
