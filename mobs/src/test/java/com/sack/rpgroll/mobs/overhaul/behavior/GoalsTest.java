package com.sack.rpgroll.mobs.overhaul.behavior;

import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.MobGoals;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Cow;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** {@code remove-goals:}: lo que su base haría y ella no. */
class GoalsTest {

    private final MobGoals goals = mock(MobGoals.class);
    private final Cow cow = mock(Cow.class);

    @SuppressWarnings("unchecked")
    private static Goal<Cow> goal(String name) {
        Goal<Cow> goal = mock(Goal.class);
        when(goal.getKey()).thenReturn(GoalKey.of(Cow.class, NamespacedKey.minecraft(name)));
        return goal;
    }

    private static VariantDefinition variant(String text) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        return new VariantParser().parse(yaml);
    }

    @Test
    void removesOnlyTheNamedGoals() throws Exception {
        Goal<Cow> tempt = goal("tempt");
        Goal<Cow> panic = goal("panic");
        when(goals.getAllGoals(cow)).thenReturn(List.of(tempt, panic));
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getMobGoals).thenReturn(goals);
            Goals.strip(cow, variant("{id: d, entity: COW, original: true, remove-goals: [TEMPT, breed]}"));
        }
        verify(goals).removeGoal(cow, tempt);
        verify(goals, never()).removeGoal(cow, panic);
    }

    /** El delfín pasea antes que atacar: al tiburón se le deja para lo último y así persigue. */
    @Test
    void lastGoalsGoBehindTheRest() throws Exception {
        Goal<Cow> stroll = goal("random_swimming");
        Goal<Cow> bite = goal("melee_attack");
        when(goals.getAllGoals(cow)).thenReturn(List.of(stroll, bite));
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getMobGoals).thenReturn(goals);
            Goals.strip(cow, variant("{id: d, entity: COW, original: true, last-goals: [random_swimming]}"));
        }
        InOrder order = inOrder(goals);
        order.verify(goals).removeGoal(cow, stroll);
        order.verify(goals).addGoal(cow, Goals.LAST, stroll);
        verify(goals, never()).removeGoal(cow, bite);
    }

    /** Una vaca que deja de ser variante tiene que volver a seguir al trigo. */
    @Test
    void goalsAreIgnoredOutsideOriginals() throws Exception {
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            Goals.strip(cow, variant("{id: d, entity: COW, remove-goals: [tempt]}"));
            bukkit.verify(Bukkit::getMobGoals, never());
        }
    }

    @Test
    void knowsTheNamesOfTheGame() {
        assertTrue(Goals.known().containsAll(List.of("tempt", "breed", "follow_mob", "drowned_go_to_beach",
                "silverfish_merge_with_stone", "dolphin_swim_with_player")), "" + Goals.known());
    }
}
