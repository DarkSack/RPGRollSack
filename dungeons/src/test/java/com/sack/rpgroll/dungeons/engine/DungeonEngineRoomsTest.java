package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.CheckpointMode;
import com.sack.rpgroll.dungeons.core.DungeonAction;
import com.sack.rpgroll.dungeons.core.DungeonBounds;
import com.sack.rpgroll.dungeons.core.DungeonCheckpointPolicy;
import com.sack.rpgroll.dungeons.core.DungeonInstanceSpec;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonLootEntry;
import com.sack.rpgroll.dungeons.core.DungeonDifficulty;
import com.sack.rpgroll.dungeons.core.DungeonModifierType;
import com.sack.rpgroll.dungeons.core.DungeonObjective;
import com.sack.rpgroll.dungeons.core.DungeonObjectiveType;
import com.sack.rpgroll.dungeons.core.DungeonRoomType;
import com.sack.rpgroll.dungeons.core.LootScope;
import com.sack.rpgroll.dungeons.core.LootType;
import com.sack.rpgroll.dungeons.engine.DungeonEngine.EnterResult;
import com.sack.rpgroll.dungeons.registry.DungeonActionContext;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.sack.rpgroll.dungeons.engine.EngineFixture.room;
import static com.sack.rpgroll.dungeons.engine.EngineFixture.wave;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Salas, oleadas, jefes y objetivos sobre el motor real. */
class DungeonEngineRoomsTest {

    private final EngineFixture fx = new EngineFixture();
    private final Player player = fx.player();

    @AfterEach
    void close() {
        fx.close();
    }

    @Test
    void aMissingBossNeverPaysTheLoot() {
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.BOSS, "typo", List.of())).build();

        EnterResult result = fx.enter(def, player);

        verify(player, never()).giveExp(anyInt());
        assertEquals("NOT_READY", result.name());
        assertNull(fx.session(def));
    }

    @Test
    void aBossThatCannotAppearEndsTheRunWithoutLoot() {
        fx.blockedMobs.add("boss");
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.BOSS, "boss", List.of())).build();

        fx.enter(def, player);

        verify(player, never()).giveExp(anyInt());
        assertNull(fx.session(def));
        assertFalse(fx.fired.contains("ROOM_CLEAR"));
    }

    @Test
    void aWaveOfUnknownMobsDoesNotLockTheGroupInside() {
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(),
                wave("typo", 3, 0, 0))).build();

        assertEquals("NOT_READY", fx.enter(def, player).name());
        assertNull(fx.session(def));
    }

    @Test
    void aWaveThatCannotAppearEndsTheRunWithoutLoot() {
        fx.blockedMobs.add("goblin");
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(),
                wave("goblin", 3, 0, 0))).build();

        fx.enter(def, player);

        assertNull(fx.session(def));
        verify(player, never()).giveExp(anyInt());
    }

    @Test
    void aDungeonWithoutRoomsNeverPaysTheLoot() {
        DungeonDefinition def = fx.dungeon().build();

        assertEquals("NOT_READY", fx.enter(def, player).name());
        verify(player, never()).giveExp(anyInt());
    }

    @Test
    void aWaveWaitsItsDelayBeforeAppearing() {
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(),
                wave("goblin", 1, 0, 0), wave("goblin", 2, 0, 5000))).build();
        fx.enter(def, player);

        fx.kill("goblin", 0);
        assertEquals(1, fx.count("goblin"));

        fx.seconds(4);
        assertEquals(1, fx.count("goblin"));

        fx.seconds(1);
        assertEquals(3, fx.count("goblin"));
    }

    @Test
    void anObjectiveDoneWhileTheWaveIsPendingDoesNotClearTheRoom() {
        DungeonObjective lever = new DungeonObjective(DungeonObjectiveType.SOLVE_PUZZLE, "", 1, Map.of());
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(lever),
                wave("goblin", 1, 0, 5000))).build();
        fx.enter(def, player);

        fx.engine.progressObjective(fx.session(def), def, DungeonObjectiveType.SOLVE_PUZZLE, Map.of(), 1);

        assertNotNull(fx.session(def));
        fx.seconds(5);
        fx.kill("goblin", 0);
        assertNull(fx.session(def));
    }

    @Test
    void theTimeLimitOfAClearedWaveNoLongerCounts() {
        DungeonObjective lever = new DungeonObjective(DungeonObjectiveType.SOLVE_PUZZLE, "", 1, Map.of());
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(lever),
                wave("goblin", 1, 3000, 0))).build();
        fx.enter(def, player);
        fx.kill("goblin", 0);

        fx.seconds(10);

        assertEquals(0, fx.session(def).retriesUsed());
        assertEquals(1, fx.count("goblin"));
    }

    @Test
    void killingTheBossDoesNotCountAsAWaveKill() {
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.BOSS, "boss", List.of(),
                wave("goblin", 2, 0, 0), wave("goblin", 1, 0, 0))).build();
        fx.enter(def, player);

        fx.kill("boss", 0);

        assertTrue(fx.fired.contains("BOSS_DEFEATED"));
        assertEquals(2, fx.session(def).waveMobsRemaining());
        fx.kill("goblin", 0);
        assertFalse(fx.fired.contains("WAVE_CLEAR"));
        fx.kill("goblin", 1);
        fx.kill("goblin", 2);
        assertNull(fx.session(def));
        verify(player).giveExp(100);
    }

    @Test
    void aRestRoomLastsLongEnoughToRest() {
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.REST, null, List.of()),
                room(DungeonRoomType.COMBAT, null, List.of(), wave("goblin", 1, 0, 0))).build();
        fx.enter(def, player);

        assertEquals(0, fx.session(def).currentRoomIndex());
        fx.seconds(19);
        assertEquals(0, fx.session(def).currentRoomIndex());
        fx.seconds(1);
        assertEquals(1, fx.session(def).currentRoomIndex());
    }

    @Test
    void anEmptyCombatRoomIsStillSkipped() {
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of()),
                room(DungeonRoomType.COMBAT, null, List.of(), wave("goblin", 1, 0, 0))).build();
        fx.enter(def, player);

        assertEquals(1, fx.session(def).currentRoomIndex());
    }

    @Test
    void mobsFromTheSpawnMobActionAreRemovedWithTheRun() {
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(),
                wave("goblin", 1, 0, 0))).build();
        fx.enter(def, player);
        DungeonSession session = fx.session(def);

        fx.actions.execute(new DungeonAction("SPAWN_MOB", Map.of("mob", "boss", "amount", "2")),
                new DungeonActionContext(def, session.id(), List.of(player), null, def.rooms().get(0)));
        assertEquals(2, fx.count("boss"));

        fx.engine.abandon(session, def);

        verify(fx.spawned.get("boss").get(0)).remove();
        verify(fx.spawned.get("boss").get(1)).remove();
    }

    @Test
    void extraMobsDoNotHaveToDieToClearTheRoom() {
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(),
                wave("goblin", 1, 0, 0))).build();
        fx.enter(def, player);
        fx.actions.execute(new DungeonAction("SPAWN_MOB", Map.of("mob", "boss")), new DungeonActionContext(def,
                fx.session(def).id(), List.of(player), null, def.rooms().get(0)));

        fx.kill("goblin", 0);

        assertNull(fx.session(def));
    }

    // ============ Objetivos ============

    private boolean clickCompletes(Map<String, String> objectiveParams, Map<String, String> click) {
        DungeonObjective mechanism = new DungeonObjective(DungeonObjectiveType.ACTIVATE_MECHANISM, "", 1,
                objectiveParams);
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.PUZZLE, null, List.of(mechanism))).build();
        fx.enter(def, player);
        fx.engine.progressObjective(fx.session(def), def, DungeonObjectiveType.ACTIVATE_MECHANISM, click, 1);
        return fx.session(def) == null;
    }

    @Test
    void aWallIsNotAMechanism() {
        assertFalse(clickCompletes(Map.of("mechanism-id", "gear"),
                Map.of("x", "1", "y", "2", "z", "3", "interactable", "false")));
    }

    @Test
    void withoutCoordinatesALeverStillCounts() {
        assertTrue(clickCompletes(Map.of("mechanism-id", "gear"),
                Map.of("x", "1", "y", "2", "z", "3", "interactable", "true")));
    }

    @Test
    void withCoordinatesAnyBlockThereCounts() {
        assertTrue(clickCompletes(Map.of("x", "1", "y", "2", "z", "3"),
                Map.of("x", "1", "y", "2", "z", "3", "interactable", "false")));
    }

    // ============ Dificultad ============

    @Test
    void reducedTimeLimitHalvesTheWaveLimit() {
        EngineFixture.Dungeon dungeon = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(),
                wave("goblin", 1, 10_000, 0)));
        dungeon.difficulty = new DungeonDifficulty("hard", "", 1, 1, 1,
                List.of(DungeonModifierType.REDUCED_TIME_LIMIT));
        DungeonDefinition def = dungeon.build();
        fx.enter(def, player);
        DungeonSession session = fx.session(def);
        // Todos fuera: así el reintento no toca atributos, que sin servidor no existen.
        session.partyMemberIds().clear();

        fx.seconds(5);
        assertEquals(0, session.retriesUsed());
        fx.seconds(1);
        assertEquals(1, session.retriesUsed());
    }

    @Test
    void theDifficultyMultipliesTheExperience() {
        EngineFixture.Dungeon dungeon = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(),
                wave("goblin", 1, 0, 0)));
        dungeon.difficulty = new DungeonDifficulty("hard", "", 1, 1, 1.5, List.of());
        DungeonDefinition def = dungeon.build();
        fx.enter(def, player);

        fx.kill("goblin", 0);

        verify(player).giveExp(150);
    }

    /**
     * En el banco, sin Vault, el dinero lanzaba NoClassDefFoundError: la corrida no se cerraba y el grupo quedaba
     * encerrado en la sala del jefe. Aquí falla el ítem (no hay servidor), pero el resultado tiene que ser el mismo.
     */
    @Test
    void aRewardThatFailsDoesNotTrapTheGroup() {
        EngineFixture.Dungeon dungeon = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(),
                wave("goblin", 1, 0, 0)));
        dungeon.loot = List.of(new DungeonLootEntry(LootType.ITEM, "IRON_INGOT", 1, 1, 100, LootScope.PER_PLAYER),
                EngineFixture.PRIZE);
        DungeonDefinition def = dungeon.build();
        fx.enter(def, player);

        fx.kill("goblin", 0);

        assertNull(fx.session(def));
        assertEquals(500, player.getLocation().getX());
        verify(player).giveExp(100);
    }

    // ============ Instancias ============

    private DungeonDefinition instancedDungeon(DungeonObjective... objectives) {
        EngineFixture.Dungeon dungeon = fx.dungeon(room(DungeonRoomType.PUZZLE, null, List.of(objectives)));
        dungeon.bounds = new DungeonBounds("world", -10, 60, -10, 10, 80, 10);
        dungeon.instance = new DungeonInstanceSpec("instanced", "crypt.nbt", 0, 0);
        return dungeon.build();
    }

    private DungeonSession startInPlot(DungeonDefinition def, int originX, Player... members) {
        fx.engine.startInstanced(def, def.difficulties().get(0),
                java.util.Arrays.stream(members).map(Player::getUniqueId).toList(),
                InstancePlacement.of(fx.instanceWorld, def.bounds(), originX, 0), 0);
        return fx.engine.findSessionByPlayer(members[0].getUniqueId()).orElseThrow();
    }

    private List<String> problemKeys(DungeonDefinition def) {
        return fx.engine.getValidator().validate(def).stream().map(p -> p.key()).toList();
    }

    @Test
    void templateSizeComesFromTheTemplates() {
        DungeonDefinition def = instancedDungeon(new DungeonObjective(DungeonObjectiveType.ACTIVATE_MECHANISM, "",
                1, Map.of("x", "1", "y", "2", "z", "3")));
        assertTrue(problemKeys(def).contains("instanced-no-template"));

        fx.engine.useTemplates(name -> "crypt.nbt".equals(name) ? java.util.Optional.of(new int[] { 21, 21, 21 })
                : java.util.Optional.empty(), 1024);

        assertFalse(problemKeys(def).stream().anyMatch(k -> k.startsWith("instanced")));
    }

    @Test
    void instancedSessionTeleportsIntoPlot() {
        DungeonDefinition def = instancedDungeon(new DungeonObjective(DungeonObjectiveType.ACTIVATE_MECHANISM, "",
                1, Map.of("x", "1", "y", "2", "z", "3")));

        startInPlot(def, 2048, player);

        assertSame(fx.instanceWorld, player.getLocation().getWorld());
        assertEquals(2058, player.getLocation().getX());
        assertEquals(64, player.getLocation().getY());
        assertEquals(10, player.getLocation().getZ());
    }

    @Test
    void twoRunsOfTheSameDungeonCanPlayAtOnce() {
        DungeonDefinition def = instancedDungeon(new DungeonObjective(DungeonObjectiveType.ACTIVATE_MECHANISM, "",
                1, Map.of("x", "1", "y", "2", "z", "3")));
        Player other = fx.player();

        DungeonSession first = startInPlot(def, 0, player);
        DungeonSession second = startInPlot(def, 1024, other);

        assertEquals(2, fx.engine.sessionsOf("crypt").size());
        assertEquals(first, fx.engine.session(first.id()).orElseThrow());
        assertEquals(1034, other.getLocation().getX());
        assertEquals(second, fx.engine.findSessionByPlayer(other.getUniqueId()).orElseThrow());
    }

    @Test
    void mechanismCoordinatesAreTranslated() {
        DungeonDefinition def = instancedDungeon(new DungeonObjective(DungeonObjectiveType.ACTIVATE_MECHANISM, "",
                1, Map.of("x", "1", "y", "2", "z", "3")));
        DungeonSession session = startInPlot(def, 2048, player);

        fx.engine.progressObjective(session, def, DungeonObjectiveType.ACTIVATE_MECHANISM,
                Map.of("x", "1", "y", "2", "z", "3", "interactable", "true"), 1);
        assertEquals(1, fx.engine.sessionsOf("crypt").size());

        fx.engine.progressObjective(session, def, DungeonObjectiveType.ACTIVATE_MECHANISM,
                Map.of("x", "2059", "y", "2", "z", "13", "interactable", "true"), 1);
        assertTrue(fx.engine.sessionsOf("crypt").isEmpty());
    }

    @Test
    void aFixedDungeonStillPlaysOneGroupAtATime() {
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(), wave("goblin", 1, 0, 0)))
                .build();

        assertEquals(EnterResult.OK_STARTED, fx.enter(def, player));
        assertEquals(EnterResult.OK_QUEUED, fx.enter(def, fx.player()));
        assertEquals(1, fx.engine.sessionsOf("crypt").size());
    }

    // ============ Respiro tras caer el grupo ============

    @Test
    void afterAWipeTheRoomWaitsBeforeItsCreaturesComeBack() {
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.BOSS, "boss", List.of(),
                wave("goblin", 1, 0, 0))).build();
        Player leo = fx.player();
        fx.enter(def, leo);
        fx.fired.clear();

        fx.engine.onPlayerDeath(leo, fx.session(def), def);

        assertEquals(0, leo.getLocation().getX(), 1, "vuelve a la entrada en el momento");
        fx.seconds(4);
        assertEquals(1, fx.count("goblin"));
        assertEquals(1, fx.count("boss"));
        assertFalse(fx.fired.contains("ROOM_ENTER"));

        fx.seconds(1);
        assertEquals(2, fx.count("goblin"));
        assertEquals(2, fx.count("boss"));
        assertTrue(fx.fired.contains("ROOM_ENTER"));

        fx.seconds(10);
        assertEquals(2, fx.count("goblin"), "la sala empieza una sola vez");
    }

    @Test
    void theRoomCannotBeClearedDuringTheRespite() {
        DungeonObjective mechanism = new DungeonObjective(DungeonObjectiveType.ACTIVATE_MECHANISM, "", 1, Map.of());
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.PUZZLE, null, List.of(mechanism))).build();
        Player leo = fx.player();
        fx.enter(def, leo);
        DungeonSession session = fx.session(def);
        fx.engine.onPlayerDeath(leo, session, def);

        fx.engine.progressObjective(session, def, DungeonObjectiveType.ACTIVATE_MECHANISM, Map.of(), 1);

        assertEquals(DungeonSessionState.RUNNING, session.state());
        fx.seconds(5);
        assertEquals(DungeonSessionState.COMPLETED, session.state());
    }

    @Test
    void timeObjectivesDoNotCountDuringTheRespite() {
        DungeonObjective survive = new DungeonObjective(DungeonObjectiveType.SURVIVE_TIME, "", 3, Map.of());
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.EVENT, null, List.of(survive))).build();
        Player leo = fx.player();
        fx.enter(def, leo);
        DungeonSession session = fx.session(def);
        fx.engine.onPlayerDeath(leo, session, def);

        fx.seconds(4);

        assertEquals(0, session.getObjectiveProgress(0));
    }

    @Test
    void withZeroDelayTheRoomStartsAtOnce() {
        EngineFixture.Dungeon dungeon = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(), wave("goblin", 1, 0, 0)));
        dungeon.policy = new DungeonCheckpointPolicy(CheckpointMode.RESTART_ROOM, false, -1, 0);
        DungeonDefinition def = dungeon.build();
        fx.enter(def, player);

        fx.engine.onPlayerDeath(player, fx.session(def), def);

        assertEquals(2, fx.count("goblin"));
    }

    @Test
    void dyingAgainDuringTheRespiteStartsItOver() {
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.COMBAT, null, List.of(), wave("goblin", 1, 0, 0))).build();
        fx.enter(def, player);
        fx.engine.onPlayerDeath(player, fx.session(def), def);
        fx.seconds(3);

        fx.engine.onPlayerDeath(player, fx.session(def), def);

        fx.seconds(4);
        assertEquals(1, fx.count("goblin"));
        fx.seconds(1);
        assertEquals(2, fx.count("goblin"));
    }

    @Test
    void theStayOfARestRoomCountsFromTheEndOfTheRespite() {
        DungeonDefinition def = fx.dungeon(room(DungeonRoomType.REST, null, List.of())).build();
        fx.enter(def, player);
        DungeonSession session = fx.session(def);
        fx.engine.onPlayerDeath(player, session, def);

        fx.seconds(24);
        assertEquals(DungeonSessionState.RUNNING, session.state());
        fx.seconds(1);
        assertEquals(DungeonSessionState.COMPLETED, session.state());
    }
}
