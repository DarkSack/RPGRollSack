package com.sack.rpgroll.combat.model;

/**
 * Qué clase de ataque es, según cómo se mueve el jugador al hacer clic. {@code COUNTER}: el primero tras un parry
 * o una esquiva perfecta. {@code THROW}: el arma lanzada que vuelve (clic derecho). {@code TECHNIQUE}: la habilidad
 * activa de la familia (tecla F).
 */
public enum AttackKind {
    LIGHT, HEAVY, SPRINT, JUMP, PLUNGE, COUNTER, THROW, TECHNIQUE
}
