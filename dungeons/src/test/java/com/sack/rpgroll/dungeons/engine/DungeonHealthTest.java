package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonDifficulty;
import com.sack.rpgroll.dungeons.core.DungeonRoomType;
import com.sack.rpgroll.dungeons.listener.DungeonCombatListener;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.sack.rpgroll.dungeons.engine.EngineFixture.room;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Un jefe al que la dificultad le da más vida de la que el servidor admite. */
class DungeonHealthTest {

    private final EngineFixture fx = new EngineFixture();

    @AfterEach
    void close() {
        fx.close();
    }

    private LivingEntity boss(double health, double multiplier) {
        fx.health = health;
        var dungeon = fx.dungeon(room(DungeonRoomType.BOSS, "boss", List.of()));
        dungeon.difficulty = new DungeonDifficulty("hard", null, multiplier, 1, 1, List.of());
        fx.enter(dungeon.build(), fx.player());
        return fx.spawned.get("boss").getFirst();
    }

    private double hit(LivingEntity boss, DamageCause cause) {
        double[] damage = {100};
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        when(event.getEntity()).thenReturn(boss);
        when(event.getCause()).thenReturn(cause);
        when(event.getDamage()).thenAnswer(call -> damage[0]);
        doAnswer(call -> damage[0] = call.getArgument(0)).when(event).setDamage(anyDouble());
        new DungeonCombatListener(fx.engine, Runnable::run).onToughness(event);
        return damage[0];
    }

    @Test
    void whatDoesNotFitComesOffTheDamage() {
        LivingEntity boss = boss(1000, 2);
        assertEquals(100 / (2000 / 1024.0), hit(boss, DamageCause.ENTITY_ATTACK), 1e-9);
        assertEquals(100, hit(boss, DamageCause.KILL), "/kill lo mata");
        fx.engine.onMobDeath(boss.getUniqueId());
        assertEquals(100, hit(boss, DamageCause.ENTITY_ATTACK));
    }

    @Test
    void untouchedWhenItFits() {
        assertEquals(100, hit(boss(1000, 1), DamageCause.ENTITY_ATTACK));
    }

    @Test
    void untouchedBelowTheCap() {
        assertEquals(100, hit(boss(300, 2), DamageCause.ENTITY_ATTACK));
    }

}
