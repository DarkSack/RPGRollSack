package com.sack.rpgroll.combat.model;

/**
 * Qué clase de ataque es, según cómo se mueve el jugador al hacer clic. {@code COUNTER}: el primero tras un parry
 * o una esquiva perfecta.
 */
public enum AttackKind {
    LIGHT, HEAVY, SPRINT, JUMP, PLUNGE, COUNTER
}
