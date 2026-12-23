package com.sack.rpgroll.mobs.ai;

import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.GoalType;

import com.sack.rpgroll.mobs.ai.AiRules.Control;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;

import java.util.EnumSet;

/**
 * Los dos objetivos que se añaden a la IA del juego. Solo están activos mientras el cerebro quiere algo distinto de lo que
 * haría la criatura sola; entonces el juego aparta los suyos que muevan, miren o elijan objetivo, y al soltarlos vuelven.
 * A quien no hace caso de esos objetivos ({@link Control#WALK}) se le pide el camino directamente en cada decisión, y a quien
 * solo se le puede decir a quién atacar ({@link Control#AIM}) no se le mueve.
 */
final class AiGoals {

    private static final GoalKey<Mob> MOVE = GoalKey.of(Mob.class, new NamespacedKey("rpgroll-mobs", "ai_move"));
    private static final GoalKey<Mob> AIM = GoalKey.of(Mob.class, new NamespacedKey("rpgroll-mobs", "ai_target"));

    private static final int RETRY = 3;

    private final Mob mob;
    private final Control control;
    /** A dónde ir ({@code null}, quieta), si {@link #steering}. */
    private Location goal;
    private double speed = 1;
    private boolean steering;
    private boolean moved;
    private int wait;
    /** A quién mira por el camino. */
    private LivingEntity watched;
    private boolean holding;

    AiGoals(Mob mob, Control control) {
        this.mob = mob;
        this.control = control;
        if (control != Control.FULL) {
            return;
        }
        Bukkit.getMobGoals().addGoal(mob, 1, new Steer());
        Bukkit.getMobGoals().addGoal(mob, 0, new Hold());
    }

    void remove() {
        release();
        holding = false;
        if (control != Control.FULL) {
            return;
        }
        Bukkit.getMobGoals().removeGoal(mob, MOVE);
        Bukkit.getMobGoals().removeGoal(mob, AIM);
    }

    /** La IA del juego vuelve a moverla. */
    void release() {
        steering = false;
        goal = null;
        watched = null;
    }

    void stay(LivingEntity look) {
        if (control == Control.AIM) {
            return;
        }
        steering = true;
        goal = null;
        watched = look;
        mob.getPathfinder().stopPathfinding();
        if (control == Control.WALK && look != null) {
            mob.lookAt(look);
        }
    }

    void go(Location to, double pace, LivingEntity look) {
        if (control == Control.AIM) {
            return;
        }
        // Pedir otra ruta cuesta: si va casi al mismo sitio y sigue en camino, vale la que tiene.
        moved = steering && goal != null && goal.distanceSquared(to) < 0.6 && pace == speed && mob.getPathfinder().hasPath();
        steering = true;
        goal = moved ? goal : to;
        wait = 0;
        speed = pace;
        watched = look;
        if (control == Control.WALK && !moved) {
            mob.getPathfinder().moveTo(goal, speed);
        }
    }

    void hold(boolean hold) {
        holding = hold;
    }

    boolean steering() {
        return steering;
    }

    private final class Steer implements Goal<Mob> {

        @Override
        public boolean shouldActivate() {
            return steering;
        }

        @Override
        public void start() {
            moved = false;
            wait = 0;
        }

        @Override
        public void tick() {
            // En el aire (le acaban de pegar) el juego no traza rutas: se vuelve a pedir al poco.
            if (goal != null && !moved && --wait <= 0) {
                moved = mob.getPathfinder().moveTo(goal, speed);
                wait = RETRY;
            }
            if (watched != null && watched.isValid()) {
                mob.lookAt(watched);
            }
        }

        @Override
        public GoalKey<Mob> getKey() {
            return MOVE;
        }

        @Override
        public EnumSet<GoalType> getTypes() {
            return EnumSet.of(GoalType.MOVE, GoalType.LOOK);
        }
    }

    private final class Hold implements Goal<Mob> {

        @Override
        public boolean shouldActivate() {
            return holding;
        }

        @Override
        public GoalKey<Mob> getKey() {
            return AIM;
        }

        @Override
        public EnumSet<GoalType> getTypes() {
            return EnumSet.of(GoalType.TARGET);
        }
    }

}
