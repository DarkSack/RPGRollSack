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

/**
 * Quita de la IA lo que su base haría y una original no ({@code remove-goals:}): seguir al trigo, poner huevos… Lo de
 * {@code last-goals:} lo deja para cuando no tenga otra cosa que hacer.
 */
public final class Goals {

    /** Detrás de cualquier objetivo vanilla: el número más alto es el que menos prisa tiene. */
    static final int LAST = 20;

    private Goals() {
    }

    /** El juego no lo guarda: hay que repetirlo cada vez que la criatura entra al mundo. */
    public static void strip(LivingEntity entity, VariantDefinition variant) {
        Set<String> none = variant.rules().removeGoals();
        Set<String> last = variant.rules().lastGoals();
        if (variant.original() && !(none.isEmpty() && last.isEmpty()) && entity instanceof Mob mob) {
            strip(Bukkit.getMobGoals(), mob, none, last);
        }
    }

    private static void strip(MobGoals goals, Mob mob, Set<String> none, Set<String> last) {
        for (Goal<Mob> goal : List.copyOf(goals.getAllGoals(mob))) {
            String name = goal.getKey().getNamespacedKey().getKey();
            if (none.contains(name)) {
                goals.removeGoal(mob, goal);
            } else if (last.contains(name)) {
                goals.removeGoal(mob, goal);
                goals.addGoal(mob, LAST, goal);
            }
        }
    }

    /** Los nombres que valen en {@code remove-goals:} y {@code last-goals:}: los de {@code VanillaGoal} de Paper. */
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
