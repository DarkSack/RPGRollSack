package com.sack.rpgroll.mobs.ai;

import java.util.List;
import java.util.UUID;

/**
 * Qué hace hasta la próxima decisión.
 *
 * @param target      a quién ataca, o {@code null}
 * @param goals       a dónde va, por orden de preferencia: vale el primero al que se pueda ir
 * @param holdsTarget que el juego no elija objetivo por su cuenta
 */
public record Decision(Act act, UUID target, List<Vec> goals, double speed, boolean holdsTarget) {

    public enum Act {
        /** La IA del juego, sin tocar nada. */
        NONE,
        /** Atacar a {@code target} como lo haga su tipo: andar y morder, disparar, encenderse. */
        ATTACK,
        /** Ir a uno de {@code goals}. */
        MOVE,
        /** Quieta. */
        STAY,
        /** Saltar hacia {@code target}. */
        LEAP,
        /** Saltar a uno de {@code goals} para que no le den. */
        DODGE,
        /** Ir a donde {@code target} no la vea, o quedarse si ya no la ve. */
        COVER
    }

    static final Decision NONE = new Decision(Act.NONE, null, List.of(), 1, false);

    static Decision on(Act act, UUID target) {
        return new Decision(act, target, List.of(), 1, true);
    }

    static Decision move(UUID target, List<Vec> goals, double speed) {
        return new Decision(Act.MOVE, target, goals, speed, true);
    }

    static Decision dodge(UUID target, List<Vec> sides) {
        return new Decision(Act.DODGE, target, sides, 1, true);
    }

    /** Hacia un sitio, sin atacar a nadie; el juego puede volver a ver a alguien por el camino. */
    static Decision look(Vec goal, double speed) {
        return new Decision(Act.MOVE, null, List.of(goal), speed, false);
    }

}
