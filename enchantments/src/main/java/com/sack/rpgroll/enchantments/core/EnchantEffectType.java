package com.sack.rpgroll.enchantments.core;

/**
 * Tipo de efecto que un encantamiento puede ejecutar cuando su trigger,
 * probabilidad y condiciones se cumplen.
 */
public enum EnchantEffectType {
    DAMAGE,
    HEAL,
    LIGHTNING,
    POTION,
    FIRE,
    EXPLOSION,
    TELEPORT,
    COMMAND,
    MESSAGE,
    PARTICLE,
    /** Efecto completo de RPGRoll-FX por id (formas, sonidos y tiempos ya compuestos). */
    PARTICLES,
    SOUND,
    PICKUP_ITEMS,

    // ---- herramientas (trigger BLOCK_BREAK o BLOCK_INTERACT, ítem en la mano principal)
    /** Rompe la veta entera de la mena golpeada. */
    VEIN_MINE,
    /** Tala el árbol entero y deshace sus hojas. */
    TREE_FELL,
    /** Rompe un cuadrado alrededor del bloque, de cara al jugador (martillo). */
    AREA_MINE,
    /** Lo que suelta el bloque sale ya fundido. */
    AUTO_SMELT,
    /** Labra un cuadrado de tierra, o cosecha y replanta un cuadrado de cultivos maduros. */
    TILL_AREA,

    // ---- equipo
    /** Repara con la experiencia recogida (trigger EXP_PICKUP). */
    REPAIR,
    /** Daño extra sobre el golpe, escalado por la carga del ataque. */
    DAMAGE_BONUS,
    /** Empuja al objetivo lejos del jugador. */
    KNOCKBACK,
    /** Devuelve el proyectil parado con el escudo a quien lo disparó. */
    REFLECT,
    /** Acorta el tiempo que un hacha deja el escudo desactivado (trigger SHIELD_DISABLE). */
    SHIELD_COOLDOWN,

    // ---- combate
    /** Quita daño al golpe recibido: percent y/o flat. */
    DAMAGE_REDUCTION,
    /** Cura un porcentaje del daño del golpe. */
    LIFESTEAL,
    /** Devuelve al atacante un porcentaje del golpe. */
    THORNS,
    /** Daño repartido en el tiempo. */
    BLEED,
    /** Daño que salta de un enemigo a otro. */
    CHAIN,
    /** Atrae hacia el jugador. */
    PULL,
    /** Lanza por los aires. */
    LAUNCH,
    /** Impulsa al jugador hacia donde mira. */
    DASH,
    /** Congela como la nieve en polvo. */
    FREEZE,
    /** Quita efectos de poción dañinos, beneficiosos o una lista. */
    CLEANSE,
    /** Apaga el fuego. */
    EXTINGUISH,
    /** Invoca criaturas aliadas durante un tiempo. */
    SUMMON,
    /** Evita la muerte y deja con la vida indicada (trigger FATAL_DAMAGE). */
    REVIVE,
    /** Anula el evento (el daño, el desgaste, la poción...). */
    CANCEL_EVENT,

    // ---- proyectiles
    /** Cambia el proyectil disparado: speed, damage, pierce, gravity, fire, glowing. */
    PROJECTILE_MODIFY,
    /** Flechas extra en abanico (trigger PROJECTILE_SHOOT). */
    VOLLEY,
    /** El proyectil persigue a su objetivo (trigger PROJECTILE_SHOOT). */
    HOMING,
    /** Dispara un proyectil nuevo hacia donde mira el jugador. */
    SHOOT,

    // ---- botín, experiencia y mundo
    /** Multiplica lo que suelta el bloque o la criatura. */
    DROP_MULTIPLIER,
    /** Suelta un ítem. */
    DROP_ITEM,
    /** Suelta la cabeza de la criatura. */
    DROP_HEAD,
    /** Lo que suelta el bloque o la criatura va al inventario. */
    TELEKINESIS,
    /** Da experiencia. */
    GIVE_EXP,
    /** Multiplica la experiencia del evento. */
    EXP_MULTIPLIER,
    /** Da dinero por Vault. */
    MONEY,
    /** Hace crecer los cultivos de alrededor. */
    GROW,

    // ---- jugador
    /** Llena la barra de comida. */
    FEED,
    /** Atributo vanilla mientras se cumpla (trigger PASSIVE). */
    ATTRIBUTE,
    /** Repara el propio ítem. */
    REPAIR_ITEM,
    /** El ítem se queda contigo al morir (trigger PLAYER_DEATH). */
    KEEP_ITEM,
    /** Mensaje sobre la barra de objetos. */
    ACTION_BAR,
    /** Título en pantalla. */
    TITLE
}
