package com.sack.rpgroll.mobs.overhaul.behavior;

/** Rasgos pasivos de una variante ({@code traits:} en su YAML). */
public enum Trait {
    /** Se entierra (invisible) sobre arena mientras no tiene objetivo. */
    BURROW,
    /** Salta obstáculos de hasta 2 bloques al perseguir. */
    LEAP_OBSTACLE,
    /** Sin sonido; sisea solo en el último segundo de la mecha. */
    SILENT_FUSE,
    /** Devuelve el 20 % del daño de proyectil a quien disparó. */
    PROJECTILE_REFLECT,
    /** Se teletransporta corto al recibir una flecha. */
    ARROW_BLINK,
    /** Se regenera en zonas con la etiqueta {@code corrupted}. */
    REGEN_IN_TAG,
    /** Deja esporas al andar. */
    SPORE_TRAIL,
    /** Inmune al fuego. */
    FIRE_IMMUNE,
    /** Inmune a la congelación. */
    FREEZE_IMMUNE,
    /** Respira bajo el agua. */
    WATER_BREATHING
}
