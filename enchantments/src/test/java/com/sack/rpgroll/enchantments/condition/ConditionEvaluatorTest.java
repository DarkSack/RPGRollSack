package com.sack.rpgroll.enchantments.condition;

import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConditionEvaluatorTest {

    private Player player;
    private World world;
    private ConditionEvaluator evaluator;
    private ConditionContext context;

    // Los operadores se prueban sobre player.xplevel (el nivel vanilla, que
    // sale del mock de getLevel()). player.level es el nivel de RPGRoll y
    // necesita el core, que no está en el classpath de estos tests.

    @BeforeEach
    void setUp() {
        player = mock(Player.class);
        world = mock(World.class);
        when(player.getWorld()).thenReturn(world);

        evaluator = new ConditionEvaluator();
        context = new ConditionContext(player, null);
    }

    @Test
    void evaluateAllReturnsTrueForEmptyConditionList() {
        assertTrue(evaluator.evaluateAll(List.of(), context));
    }

    @Test
    void numericComparisonSupportsAllOperators() {
        when(player.getLevel()).thenReturn(20);

        assertTrue(evaluator.evaluateAll(List.of("player.xplevel == 20"), context));
        assertTrue(evaluator.evaluateAll(List.of("player.xplevel >= 20"), context));
        assertTrue(evaluator.evaluateAll(List.of("player.xplevel <= 20"), context));
        assertTrue(evaluator.evaluateAll(List.of("player.xplevel > 10"), context));
        assertTrue(evaluator.evaluateAll(List.of("player.xplevel < 30"), context));
        assertTrue(evaluator.evaluateAll(List.of("player.xplevel != 5"), context));
        assertFalse(evaluator.evaluateAll(List.of("player.xplevel < 20"), context));
    }

    @Test
    void healthComparisonUsesRawValueNotPercentage() {
        when(player.getHealth()).thenReturn(8.0);

        assertTrue(evaluator.evaluateAll(List.of("player.health < 10"), context));
        assertFalse(evaluator.evaluateAll(List.of("player.health > 10"), context));
    }

    @Test
    void evaluateAllShortCircuitsOnFirstFailingCondition() {
        when(player.getLevel()).thenReturn(5);

        assertFalse(evaluator.evaluateAll(List.of("player.xplevel >= 20", "player.xplevel >= 1"), context));
    }

    @Test
    void worldAndWeatherResolveFromPlayerWorld() {
        when(world.getName()).thenReturn("world_nether");
        when(world.isThundering()).thenReturn(true);

        assertTrue(evaluator.evaluateAll(List.of("world == world_nether"), context));
        assertTrue(evaluator.evaluateAll(List.of("weather == STORM"), context));
    }

    @Test
    void weatherResolvesRainWhenStormingWithoutThunder() {
        when(world.isThundering()).thenReturn(false);
        when(world.hasStorm()).thenReturn(true);

        assertTrue(evaluator.evaluateAll(List.of("weather == RAIN"), context));
    }

    @Test
    void weatherResolvesClearWhenNoStormOrThunder() {
        when(world.isThundering()).thenReturn(false);
        when(world.hasStorm()).thenReturn(false);

        assertTrue(evaluator.evaluateAll(List.of("weather == CLEAR"), context));
    }

    @Test
    void targetPathsResolveNullWhenTargetAbsent() {
        assertFalse(evaluator.evaluateAll(List.of("target.type == ZOMBIE"), context));
    }

    @Test
    void targetPathsResolveWhenTargetPresent() {
        LivingEntity target = mock(LivingEntity.class);
        when(target.getType()).thenReturn(EntityType.ZOMBIE);
        ConditionContext withTarget = new ConditionContext(player, target);

        assertTrue(evaluator.evaluateAll(List.of("target.type == zombie"), withTarget));
    }

    @Test
    void functionCallHasPermissionDelegatesToPlayer() {
        when(player.hasPermission("rpg.vip")).thenReturn(true);

        assertTrue(evaluator.evaluateAll(List.of("player.hasPermission(rpg.vip)"), context));
        assertFalse(evaluator.evaluateAll(List.of("player.hasPermission(rpg.other)"), context));
    }

    @Test
    void unknownPathAndMalformedConditionEvaluateToFalse() {
        assertFalse(evaluator.evaluateAll(List.of("player.unknownstat >= 1"), context));
        assertFalse(evaluator.evaluateAll(List.of("garbage condition"), context));
    }

    @Test
    void supportsAndOrListsAndFormulas() {
        when(player.getLevel()).thenReturn(20);
        when(player.getHealth()).thenReturn(4.0);
        LivingEntity target = mock(LivingEntity.class);
        when(target.getType()).thenReturn(EntityType.HUSK);
        ConditionContext full = new ConditionContext(player, target, 3, java.util.Map.of("limit", 5.0), null, null);

        assertTrue(evaluator.evaluate("target.type in ZOMBIE, HUSK", full));
        assertFalse(evaluator.evaluate("target.type not in ZOMBIE, HUSK", full));
        assertTrue(evaluator.evaluate("player.xplevel < 5 || player.health < {limit}", full));
        assertFalse(evaluator.evaluate("player.xplevel > 5 && player.health > {limit}", full));
        assertTrue(evaluator.evaluate("player.health <= player.xplevel * 0.2", full));
        assertTrue(evaluator.evaluate("{level} * 2 == 6", full));
    }
}
