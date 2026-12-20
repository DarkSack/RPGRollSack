package com.sack.rpgroll.mobs.overhaul.behavior;

import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.MobGoals;
import com.destroystokyo.paper.entity.ai.VanillaGoal;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Quita de la IA lo que su base haría y una original no ({@code remove-goals:}): seguir al trigo, poner huevos… */
public final class Goals {

    private Goals() {
    }

    /** El juego no lo guarda: hay que repetirlo cada vez que la criatura entra al mundo. */
    public static void strip(LivingEntity entity, VariantDefinition variant) {
        if (variant.original() && !variant.rules().removeGoals().isEmpty() && entity instanceof Mob mob) {
            strip(Bukkit.getMobGoals(), mob, variant.rules().removeGoals());
        }
    }

    private static void strip(MobGoals goals, Mob mob, Set<String> names) {
        for (Goal<Mob> goal : List.copyOf(goals.getAllGoals(mob))) {
            if (names.contains(goal.getKey().getNamespacedKey().getKey())) {
                goals.removeGoal(mob, goal);
            }
        }
    }

    /** Los nombres que valen en {@code remove-goals:}: los de {@code VanillaGoal} de Paper. */
    public static Set<String> known() {
        Set<String> names = new HashSet<>();
        for (Field field : VanillaGoal.class.getFields()) {
            try {
                if (field.get(null) instanceof GoalKey<?> key) {
                    names.add(key.getNamespacedKey().getKey());
                }
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        return names;
    }
}
