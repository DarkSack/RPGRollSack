package com.sack.rpgroll.mobs.core;

public enum MobTrigger {
    SPAWN,
    DEATH,
    DAMAGED,
    ATTACK,
    PHASE_CHANGE,
    LOSE_TARGET,
    HEAL,
    SUMMON_ALLIES,
    PLAYER_ENTER_RANGE,
    BLOCK_BREAK,
    PERIODIC,
    HEALTH_THRESHOLD,
    /** La criatura explota (creepers con variante). */
    EXPLODE,
    /** La criatura dispara un proyectil (arco, ballesta, bola de fuego, tridente, poción…). */
    SHOOT,
    /** Lanza un hechizo (invocador). */
    CAST,
    /** Sale de su escondite ({@code hide.reveal}). */
    REVEAL,
    /** Se esconde. */
    HIDE,
    /** Echa a volar ({@code flight}). */
    TAKE_OFF,
    /** Le han quitado bastante vida en el aire y cae aturdida. */
    KNOCKED_DOWN,
    /** Se le rompe una de sus {@code parts}. */
    PART_BROKEN,
    /** Se le ha roto la última que la protegía. */
    EXPOSED
}
