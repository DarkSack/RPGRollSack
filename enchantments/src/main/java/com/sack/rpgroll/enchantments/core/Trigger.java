package com.sack.rpgroll.enchantments.core;

/**
 * Evento del juego que puede disparar la evaluación de un encantamiento.
 */
public enum Trigger {
    PLAYER_ATTACK,
    ENTITY_DAMAGE,
    BLOCK_BREAK,
    PLAYER_JUMP,
    PLAYER_MOVE,
    PLAYER_DEATH,
    ENTITY_KILL,
    /** Clic derecho sobre un bloque con la mano principal (labrar, por ejemplo). */
    BLOCK_INTERACT,
    /** El jugador para un golpe con el escudo. */
    SHIELD_BLOCK,
    /** Un hacha le desactiva el escudo al jugador. */
    SHIELD_DISABLE,
    /** El jugador recoge experiencia (lo que sobra tras el Reparación vanilla). */
    EXP_PICKUP,

    /** Dispara un arco o una ballesta, o lanza un tridente. */
    PROJECTILE_SHOOT,
    /** Su proyectil golpea a un ser vivo (cuenta el arma con la que lo disparó). */
    PROJECTILE_HIT,
    /** Su proyectil se clava en un bloque. */
    PROJECTILE_LAND,
    /** Un golpe lo mataría. */
    FATAL_DAMAGE,
    /** Lo que suelta el bloque que rompió, ya calculado (con Fortuna). */
    BLOCK_DROP,
    /** Clic derecho, al aire o a un bloque. */
    RIGHT_CLICK,
    /** Clic izquierdo al aire o a un bloque. */
    LEFT_CLICK,
    /** Empieza a agacharse. */
    SNEAK,
    /** Empieza a correr. */
    SPRINT,
    /** Saca algo con la caña. */
    FISH,
    /** Come o bebe. */
    CONSUME,
    /** El propio ítem pierde durabilidad. */
    ITEM_DAMAGE,
    /** Va a recibir un efecto de poción. */
    POTION_GAIN,
    /** Cada segundo mientras lo lleve puesto o en la mano. */
    PASSIVE
}
