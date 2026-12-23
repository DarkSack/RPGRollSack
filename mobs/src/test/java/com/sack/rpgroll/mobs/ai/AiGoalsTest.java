package com.sack.rpgroll.mobs.ai;

import com.destroystokyo.paper.entity.Pathfinder;
import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalType;
import com.destroystokyo.paper.entity.ai.MobGoals;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Mob;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiGoalsTest {

    /** En el aire el juego no traza rutas: a quien le acaban de pegar hay que volver a mandarlo al caer. */
    @Test
    void insistsWhenTheGameRefusesTheRoute() {
        Mob mob = mock(Mob.class);
        Pathfinder path = mock(Pathfinder.class);
        when(mob.getPathfinder()).thenReturn(path);
        MobGoals goals = mock(MobGoals.class);
        List<Goal<?>> added = new ArrayList<>();
        doAnswer(call -> added.add(call.getArgument(2))).when(goals).addGoal(any(), anyInt(), any());
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getMobGoals).thenReturn(goals);
            AiGoals ai = new AiGoals(mob, AiRules.Control.FULL);
            Goal<?> steer = added.stream().filter(goal -> goal.getTypes().contains(GoalType.MOVE)).findFirst().orElseThrow();
            when(path.moveTo(any(Location.class), anyDouble())).thenReturn(false, true);
            ai.go(new Location(null, 5, 64, 0), 1, null);
            steer.start();
            for (int i = 0; i < 20; i++) {
                steer.tick();
            }
            verify(path, times(2)).moveTo(any(Location.class), anyDouble());
        }
    }

}
